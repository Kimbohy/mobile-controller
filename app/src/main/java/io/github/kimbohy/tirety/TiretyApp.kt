package io.github.kimbohy.tirety

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import io.github.kimbohy.tirety.ui.BridgeScannerActivity
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import io.github.kimbohy.tirety.core.WifiTarget
import io.github.kimbohy.tirety.core.LocalNetworkPermission
import io.github.kimbohy.tirety.data.MappingEdits
import io.github.kimbohy.tirety.model.TransportMode
import io.github.kimbohy.tirety.ui.MainViewModel
import io.github.kimbohy.tirety.ui.MappingScreen
import io.github.kimbohy.tirety.ui.OnboardingScreen
import io.github.kimbohy.tirety.ui.PerformanceScreen
import io.github.kimbohy.tirety.ui.SettingsScreen
import io.github.kimbohy.tirety.ui.theme.TiretyTheme

private enum class Screen { PERFORMANCE, SETTINGS, MAPPING }

@Composable
fun TiretyApp(vm: MainViewModel) {
    val settings by vm.settings.collectAsState()
    val values by vm.values.collectAsState()
    val connection by vm.connection.collectAsState()
    val usb by vm.usbState.collectAsState()
    val mapping by vm.mapping.collectAsState()
    val usedPresets by vm.usedPresets.collectAsState()
    val activePreset by vm.activePreset.collectAsState()
    val locked by vm.locked.collectAsState()
    var screen by rememberSaveable { mutableStateOf(Screen.PERFORMANCE) }
    var wifiPermissionDenied by rememberSaveable { mutableStateOf(false) }

    val navigationState = rememberSaveableStateHolder()
    val context = LocalContext.current
    var pendingCode by rememberSaveable { mutableStateOf<String?>(null) }
    fun pair(target: WifiTarget) {
        wifiPermissionDenied = false
        vm.pairWithBridge(target)
        screen = Screen.PERFORMANCE
    }

    // Android 17 : demande de la permission « réseau local » (seulement si elle est exigée).
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        wifiPermissionDenied = !granted
        val target = pendingCode?.let(WifiTarget::fromPairingCode)
        pendingCode = null
        if (granted) {
            if (target != null) pair(target) else vm.setTransportMode(TransportMode.WIFI)
        } else if (target != null) {
            Toast.makeText(context, R.string.wifi_permission_denied, Toast.LENGTH_LONG).show()
        }
    }
    val scanner = rememberLauncherForActivityResult(ScanContract()) { result ->
        val code = result.contents ?: return@rememberLauncherForActivityResult
        val target = WifiTarget.fromPairingCode(code)
        when {
            target == null -> Toast.makeText(context, R.string.qr_invalid, Toast.LENGTH_LONG).show()
            vm.canUseWifi() -> pair(target)
            else -> {
                pendingCode = code
                permissionLauncher.launch(LocalNetworkPermission.NAME)
            }
        }
    }
    val scanBridge = {
        scanner.launch(ScanOptions().apply {
            setDesiredBarcodeFormats(ScanOptions.QR_CODE)
            setCaptureActivity(BridgeScannerActivity::class.java)
            setOrientationLocked(false)
            setBeepEnabled(false)
            setBarcodeImageEnabled(false)
        })
    }
    val onTransportChange: (TransportMode) -> Unit = { mode ->
        if (mode == TransportMode.WIFI && !vm.canUseWifi()) {
            permissionLauncher.launch(LocalNetworkPermission.NAME)
        } else {
            wifiPermissionDenied = false
            vm.setTransportMode(mode)
        }
    }

    TiretyTheme {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Box(
                Modifier
                    .fillMaxSize()
                    .systemGestureExclusion()
                    .windowInsetsPadding(WindowInsets.safeDrawing),
            ) {
                when {
                    !settings.onboardingDone -> OnboardingScreen(
                        connection = connection,
                        usb = usb,
                        onSkip = vm::skipOnboarding,
                        onScanBridge = scanBridge,
                    )

                    screen == Screen.MAPPING -> {
                        BackHandler { screen = Screen.SETTINGS }
                        MappingScreen(
                            layout = vm.layout,
                            profiles = vm.profiles.profiles,
                            selectedProfileId = vm.profiles.byId(settings.mappingProfileId).id,
                            mapping = mapping,
                            overrides = settings.ccOverrides,
                            onSelectProfile = vm::selectProfile,
                            onCcChange = vm::setCc,
                            onInvertChange = vm::setInvertDrawbars,
                            onReset = vm::resetMapping,
                            onBack = { screen = Screen.SETTINGS },
                            hasChanges = MappingEdits.hasChanges(settings),
                        )
                    }

                    screen == Screen.SETTINGS -> {
                        BackHandler { screen = Screen.PERFORMANCE }
                        navigationState.SaveableStateProvider("settings") {
                            SettingsScreen(
                                settings = settings,
                                connection = connection,
                                usb = usb,
                                onChannelChange = vm::setMidiChannel,
                                onRescan = vm::onAppForeground,
                                onBack = { screen = Screen.PERFORMANCE },
                                onOpenMapping = { screen = Screen.MAPPING },
                                onTransportChange = onTransportChange,
                                onWifiApply = vm::setWifiTarget,
                                onScanBridge = scanBridge,
                                onReceiveChange = vm::setReceiveMidi,
                                onSmoothChange = vm::setSmoothTransition,
                                onTransitionMillisChange = vm::setTransitionMillis,
                                onSwitchesOnLeftChange = vm::setSwitchesOnLeft,
                                wifiPermissionDenied = wifiPermissionDenied,
                            )
                        }
                    }

                    else -> {
                        BackHandler { /* Retour ignoré pendant la performance */ }
                        PerformanceScreen(
                            layout = vm.layout,
                            values = values,
                            connection = connection,
                            onValueChange = vm::onValueChange,
                            onControlTouch = vm::onControlTouch,
                            onToggle = vm::onToggle,
                            onOpenSettings = { screen = Screen.SETTINGS },
                            locked = locked,
                            activePreset = activePreset,
                            usedPresets = usedPresets,
                            onRecallPreset = vm::recallPreset,
                            onSavePreset = vm::savePreset,
                            onSync = vm::sync,
                            onToggleLock = vm::toggleLock,
                            switchesOnLeft = settings.switchesOnLeft,
                            transportMode = settings.transport,
                        )
                    }
                }
            }
        }
    }
}
