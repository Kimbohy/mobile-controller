package io.github.kimbohy.tirety.ui

import android.app.Application
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.kimbohy.tirety.core.ConnectionState
import io.github.kimbohy.tirety.core.LocalNetworkPermission
import io.github.kimbohy.tirety.core.MidiEngine
import io.github.kimbohy.tirety.core.MidiParser
import io.github.kimbohy.tirety.core.RemoteUpdateGate
import io.github.kimbohy.tirety.core.TransportSwitch
import io.github.kimbohy.tirety.core.ValueQuantizer
import io.github.kimbohy.tirety.core.WifiTarget
import io.github.kimbohy.tirety.data.JsonFileStore
import io.github.kimbohy.tirety.data.MappingEdits
import io.github.kimbohy.tirety.data.PresetStore
import io.github.kimbohy.tirety.data.SavedState
import io.github.kimbohy.tirety.data.Settings
import io.github.kimbohy.tirety.data.SettingsMigration
import io.github.kimbohy.tirety.midi.UdpMidiTransport
import io.github.kimbohy.tirety.midi.UsbHostState
import io.github.kimbohy.tirety.midi.UsbMidiTransport
import io.github.kimbohy.tirety.midi.UsbStateMonitor
import io.github.kimbohy.tirety.model.BuiltInLayout
import io.github.kimbohy.tirety.model.BuiltInProfiles
import io.github.kimbohy.tirety.model.ControlSpec
import io.github.kimbohy.tirety.model.Layout
import io.github.kimbohy.tirety.model.MappingProfiles
import io.github.kimbohy.tirety.model.MappingResolver
import io.github.kimbohy.tirety.model.PresetOps
import io.github.kimbohy.tirety.model.PresetTransition
import io.github.kimbohy.tirety.model.ResolvedMapping
import io.github.kimbohy.tirety.model.TransportMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private const val TRANSITION_FRAME_MS = 20L

class MainViewModel(application: Application) : AndroidViewModel(application) {

    val layout: Layout = BuiltInLayout.load(application)
    val profiles: MappingProfiles = BuiltInProfiles.load(application)
    private val specsById = layout.controls.associateBy { it.id }

    private val settingsStore = JsonFileStore(
        File(application.filesDir, "settings.json"),
        Settings.serializer(),
        migrate = SettingsMigration::migrate,
    ) { Settings() }
    private val stateStore = JsonFileStore(
        File(application.filesDir, "state.json"), SavedState.serializer(),
    ) { SavedState() }
    private val presetStore = PresetStore(File(application.filesDir, "presets"))

    fun canUseWifi(): Boolean {
        val app = getApplication<Application>()
        return !LocalNetworkPermission.mustBeRequested(Build.VERSION.SDK_INT, app.applicationInfo.targetSdkVersion) ||
            ContextCompat.checkSelfPermission(app, LocalNetworkPermission.NAME) == PackageManager.PERMISSION_GRANTED
    }

    private val _settings = MutableStateFlow(settingsStore.load().let { saved ->
        if (saved.transport == TransportMode.WIFI && !canUseWifi()) {
            saved.copy(transport = TransportMode.USB).also { settingsStore.save(it) }
        } else saved
    })
    val settings: StateFlow<Settings> = _settings.asStateFlow()

    private val mainHandler = Handler(Looper.getMainLooper())

    private var usbParser = MidiParser()
    private val usbTransport = UsbMidiTransport(application, onInputOpened = { usbParser = MidiParser() })
    private val wifiTransport = UdpMidiTransport(post = { task -> mainHandler.post { task() } })
    private val transport = TransportSwitch(viewModelScope, usbTransport, wifiTransport, _settings.value.transport)
    private val usbMonitor = UsbStateMonitor(application)
    private val engine = MidiEngine(transport)
    private val gate = RemoteUpdateGate()

    /** Mapping effectif : profil + CC modifiés + inversion. Recalculé à chaque changement de réglage. */
    private val _mapping = MutableStateFlow(resolve(_settings.value))
    val mapping: StateFlow<ResolvedMapping> = _mapping.asStateFlow()

    /** SOURCE DE VÉRITÉ : id du contrôle → valeur d'écran 0..127. L'interface ne fait que l'afficher. */
    private val _values = MutableStateFlow(restore(stateStore.load()))
    val values: StateFlow<Map<String, Int>> = _values.asStateFlow()

    private val _usedPresets = MutableStateFlow(presetStore.usedSlots())
    val usedPresets: StateFlow<Set<Int>> = _usedPresets.asStateFlow()

    /** Dernier preset rappelé ou sauvegardé, tant que rien n'a bougé depuis. */
    private val _activePreset = MutableStateFlow<Int?>(null)
    val activePreset: StateFlow<Int?> = _activePreset.asStateFlow()

    /** Verrou tactile. Volontairement non sauvegardé : l'app redémarre toujours déverrouillée. */
    private val _locked = MutableStateFlow(false)
    val locked: StateFlow<Boolean> = _locked.asStateFlow()

    val connection: StateFlow<ConnectionState> = transport.state
    val usbState: StateFlow<UsbHostState> = usbMonitor.state

    private var saveJob: Job? = null
    private var transitionJob: Job? = null

    init {
        engine.setChannel(_settings.value.midiChannel)
        if (_settings.value.receiveMidi) transport.onMessage = ::onMidiReceived
        wifiTransport.setTarget(targetFrom(_settings.value))
        usbMonitor.start()
        transport.start()

        // Dès que la liaison fonctionne une première fois, l'assistant disparaît pour toujours.
        viewModelScope.launch {
            transport.state.collect { state ->
                if (state is ConnectionState.Connected && !_settings.value.onboardingDone) {
                    updateSettings { it.copy(onboardingDone = true) }
                }
            }
        }
    }

    // ------------------------------------------------------------------
    // Mapping

    private fun targetFrom(s: Settings): WifiTarget? =
        if (s.wifiHost.isBlank()) null else WifiTarget.parse(s.wifiHost, s.wifiPort.toString())

    private fun resolve(s: Settings): ResolvedMapping =
        MappingResolver.resolve(layout, profiles.byId(s.mappingProfileId), s.ccOverrides, s.invertDrawbars)

    /** Valeurs sauvegardées, complétées par les valeurs par défaut du layout, bornées à 0..127. */
    private fun restore(saved: SavedState): Map<String, Int> =
        layout.controls.associate { spec ->
            spec.id to (saved.values[spec.id] ?: spec.defaultValue())
                .coerceIn(ValueQuantizer.MIN, ValueQuantizer.MAX)
        }

    /** Les paires (cc, valeur MIDI) de tous les contrôles pour un état donné. */
    private fun entriesFor(values: Map<String, Int>): List<Pair<Int, Int>> {
        val m = _mapping.value
        return layout.controls.map { spec ->
            m.mappingFor(spec).cc to m.ccValue(spec, values[spec.id] ?: spec.defaultValue())
        }
    }

    private fun sendControl(spec: ControlSpec, uiValue: Int) {
        val m = _mapping.value
        engine.sendControlChange(m.mappingFor(spec).cc, m.ccValue(spec, uiValue))
    }

    /** CC du profil choisi pour ce contrôle, sans les modifications de l'utilisateur. */
    fun profileCcFor(controlId: String): Int {
        val spec = specsById[controlId] ?: return 0
        return MappingResolver.profileCc(profiles.byId(_settings.value.mappingProfileId), spec)
    }

    /** Choisit un profil. Les CC modifiés et l'inversion personnalisée sont effacés. */
    fun selectProfile(profileId: String) = updateSettings { MappingEdits.withProfile(it, profileId) }

    /** F12 : change le CC d'un contrôle. Si c'est celui du profil, la modification est retirée. */
    fun setCc(controlId: String, cc: Int) {
        if (controlId !in specsById) return
        val base = profileCcFor(controlId)
        updateSettings { MappingEdits.withCc(it, controlId, cc, base) }
    }

    fun setInvertDrawbars(invert: Boolean) {
        val profileValue = profiles.byId(_settings.value.mappingProfileId).invertDrawbars
        updateSettings { MappingEdits.withInvert(it, invert, profileValue) }
    }

    /** Annule toutes les modifications : retour au profil tel quel. */
    fun resetMapping() = updateSettings { MappingEdits.reset(it) }

    // ------------------------------------------------------------------
    // Contrôles

    fun onControlTouch(controlId: String) {
        if (_locked.value) return
        if (specsById[controlId]?.includeInPreset == true) cancelTransition()
        gate.markLocal(controlId, SystemClock.elapsedRealtime())
    }

    /** Une tirette ou un fader a bougé. Appelé sur le thread d'interface. */
    fun onValueChange(controlId: String, value: Int) {
        if (_locked.value) return
        val spec = specsById[controlId] ?: return
        val safe = value.coerceIn(ValueQuantizer.MIN, ValueQuantizer.MAX)
        onControlTouch(controlId)
        if (_values.value[controlId] == safe) return

        // D'abord le MIDI (latence), ensuite l'affichage.
        sendControl(spec, safe)
        _values.update { it + (controlId to safe) }
        if (spec.includeInPreset) _activePreset.value = null
        scheduleSave()
    }

    /** Un switch a été touché : 0 ↔ 127. */
    fun onToggle(controlId: String) {
        val current = _values.value[controlId] ?: 0
        onValueChange(controlId, if (current >= 64) 0 else 127)
    }

    // ------------------------------------------------------------------
    // Réception MIDI (F14) : les contrôles suivent le VST

    /** Octets reçus du VST. Toujours appelé sur le thread principal (contrat de MidiTransport). */
    private fun onMidiReceived(bytes: ByteArray) {
        val s = _settings.value
        if (!s.receiveMidi) return
        val events = if (s.transport == TransportMode.USB) usbParser.feed(bytes) else MidiParser.controlChanges(bytes)
        val transitioning = transitionJob?.isActive == true

        val now = SystemClock.elapsedRealtime()
        val m = _mapping.value
        if (events.isEmpty()) return
        val current = _values.value
        val updated = current.toMutableMap()
        for (event in events) {
            if (event.channel != s.midiChannel) continue
            for (controlId in m.controlIdsForCc(event.cc)) {
                if (!gate.accepts(controlId, now)) continue
                val spec = specsById.getValue(controlId)
                if (transitioning && spec.includeInPreset) continue
                engine.noteRemoteValue(event.cc, event.value)
                updated[controlId] = m.uiValue(spec, event.value)
            }
        }
        if (updated != current) {
            _values.value = updated
            if (layout.presetControls.any { updated[it.id] != current[it.id] }) _activePreset.value = null
            scheduleSave()
        }
    }

    // ------------------------------------------------------------------
    // F13 Sync

    /** Renvoie toutes les valeurs courantes au VST, même si elles n'ont pas changé. */
    fun sync() {
        if (_locked.value) return
        cancelTransition()
        engine.resendAll(entriesFor(_values.value))
    }

    // ------------------------------------------------------------------
    // F20 Presets

    /** Sauvegarde l'état courant dans l'emplacement [slot] (1..8). Aucune confirmation (pas de fenêtre en live). */
    fun savePreset(slot: Int) {
        if (_locked.value || slot !in 1..PresetStore.SLOTS) return
        cancelTransition()
        val preset = PresetOps.capture(layout, _values.value, PresetOps.defaultName(slot))
        if (presetStore.save(slot, preset)) {
            _usedPresets.update { it + slot }
            _activePreset.value = slot
        }
    }

    /**
     * Rappelle le preset [slot]. Avec la transition douce, les valeurs glissent vers le preset ;
     * sinon elles sautent. Dans les deux cas le VST reçoit les contrôles du preset.
     */
    fun recallPreset(slot: Int) {
        if (_locked.value || slot !in 1..PresetStore.SLOTS) return
        val preset = presetStore.load(slot) ?: return
        cancelTransition()
        val from = _values.value
        val target = PresetOps.recallValues(layout, from, preset)
        _activePreset.value = slot

        val s = _settings.value
        if (s.smoothTransition && s.transitionMillis > 0 && target.any { (id, value) -> from[id] != value }) {
            startTransition(from, target, s.transitionMillis)
        } else {
            applyPresetFrame(target, final = true)
            scheduleSave()
        }
    }

    private fun startTransition(from: Map<String, Int>, to: Map<String, Int>, durationMs: Int) {
        transitionJob = viewModelScope.launch {
            val start = SystemClock.elapsedRealtime()
            while (true) {
                val t = ((SystemClock.elapsedRealtime() - start) / durationMs.toFloat()).coerceAtMost(1f)
                if (t >= 1f) break
                applyPresetFrame(PresetTransition.valuesAt(layout, from, to, t), final = false)
                delay(TRANSITION_FRAME_MS)
            }
            // L'état final est garanti côté VST, même si des messages intermédiaires ont été perdus (Wi-Fi).
            applyPresetFrame(to, final = true)
            scheduleSave()
        }
    }

    private fun applyPresetFrame(frame: Map<String, Int>, final: Boolean) {
        val previous = _values.value
        _values.value = previous + frame
        val mapping = _mapping.value
        for (spec in layout.presetControls) {
            val cc = mapping.mappingFor(spec).cc
            // Un mapping personnalisé peut partager le CC du Leslie avec une tirette.
            if (cc in mapping.liveOnlyCcs) continue
            val value = frame.getValue(spec.id)
            if (final) engine.forceControlChange(cc, mapping.ccValue(spec, value))
            else if (value != previous[spec.id]) sendControl(spec, value)
        }
    }

    private fun cancelTransition() {
        if (transitionJob?.isActive == true) {
            transitionJob?.cancel()
            _activePreset.value = null
            scheduleSave()
        }
        transitionJob = null
    }

    // ------------------------------------------------------------------
    // F21 Verrou

    fun toggleLock() {
        _locked.update { !it }
    }

    // ------------------------------------------------------------------
    // Réglages v1.2

    fun setTransportMode(mode: TransportMode) {
        if (mode == TransportMode.WIFI && !canUseWifi()) return
        if (mode == _settings.value.transport) return
        cancelTransition()
        updateSettings { it.copy(transport = mode) }
        transport.setMode(mode)
    }

    fun pairWithBridge(target: WifiTarget) {
        if (!canUseWifi()) return
        cancelTransition()
        updateSettings {
            it.copy(transport = TransportMode.WIFI, wifiHost = target.host, wifiPort = target.port, onboardingDone = true)
        }
        transport.setMode(TransportMode.WIFI)
    }

    /** @return false si l'adresse ou le port sont invalides (rien n'est enregistré). */
    fun setWifiTarget(host: String, port: String): Boolean {
        val target = WifiTarget.parse(host, port) ?: return false
        updateSettings { it.copy(wifiHost = target.host, wifiPort = target.port) }
        return true
    }

    fun setReceiveMidi(enabled: Boolean) {
        updateSettings { it.copy(receiveMidi = enabled) }
        transport.onMessage = if (enabled) ::onMidiReceived else null
    }

    fun setSmoothTransition(enabled: Boolean) = updateSettings { it.copy(smoothTransition = enabled) }

    fun setTransitionMillis(millis: Int) {
        if (millis in Settings.TRANSITION_CHOICES_MS) updateSettings { it.copy(transitionMillis = millis) }
    }

    fun setSwitchesOnLeft(onLeft: Boolean) = updateSettings { it.copy(switchesOnLeft = onLeft) }

    fun setMidiChannel(channel: Int) {
        val safe = channel.coerceIn(1, 16)
        engine.setChannel(safe)
        updateSettings { it.copy(midiChannel = safe) }
    }

    fun skipOnboarding() = updateSettings { it.copy(onboardingDone = true) }

    /** L'app revient au premier plan : on relance une recherche de liaison par sécurité. */
    fun onAppForeground() = transport.rescan()

    // ------------------------------------------------------------------
    // Sauvegarde et cycle de vie

    /** Écriture immédiate (appelée quand l'app quitte le premier plan). */
    fun saveNow() {
        saveJob?.cancel()
        stateStore.save(SavedState(values = _values.value))
    }

    private fun scheduleSave() {
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            delay(500) // on attend que le doigt s'arrête
            val snapshot = SavedState(values = _values.value)
            withContext(Dispatchers.IO) {
                synchronized(stateStore) {
                    if (isActive) stateStore.save(snapshot)
                }
            }
        }
    }

    private fun updateSettings(transform: (Settings) -> Settings) {
        val updated = transform(_settings.value)
        if (updated == _settings.value) return
        _settings.value = updated
        _mapping.value = resolve(updated)
        wifiTransport.setTarget(targetFrom(updated))
        engine.resetFilter() // numéros, mode ou pair ont peut-être changé : on repart d'un filtre vierge
        settingsStore.save(updated) // fichier minuscule : écriture immédiate, ordre garanti
    }

    override fun onCleared() {
        cancelTransition()
        saveNow()
        transport.onMessage = null
        transport.stop()
        usbMonitor.stop()
        super.onCleared()
    }
}
