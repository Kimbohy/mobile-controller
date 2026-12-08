package io.github.kimbohy.mobilecontroller.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.kimbohy.mobilecontroller.R
import io.github.kimbohy.mobilecontroller.core.ConnectionState
import io.github.kimbohy.mobilecontroller.core.ErrorReason
import io.github.kimbohy.mobilecontroller.data.PresetStore
import io.github.kimbohy.mobilecontroller.model.ControlSpec
import io.github.kimbohy.mobilecontroller.model.ControlType
import io.github.kimbohy.mobilecontroller.model.Layout
import io.github.kimbohy.mobilecontroller.model.TransportMode

/**
 * Écran principal : tout se joue ici, en paysage. Sans état propre → facile à tester.
 * Les paramètres ajoutés depuis la v1.1 ont des valeurs par défaut neutres.
 */
@Composable
fun PerformanceScreen(
    layout: Layout,
    values: Map<String, Int>,
    connection: ConnectionState,
    onValueChange: (String, Int) -> Unit,
    onToggle: (String) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    locked: Boolean = false,
    activePreset: Int? = null,
    usedPresets: Set<Int> = emptySet(),
    onRecallPreset: (Int) -> Unit = {},
    onSavePreset: (Int) -> Unit = {},
    onSync: () -> Unit = {},
    onToggleLock: () -> Unit = {},
    switchesOnLeft: Boolean = false,
    transportMode: TransportMode = TransportMode.USB,
    onControlTouch: (String) -> Unit = {},
) {
    val drawbars = layout.controls.filter { it.type == ControlType.DRAWBAR }
    val switches = layout.controls.filter { it.type == ControlType.SWITCH }
    val faders = layout.controls.filter { it.type == ControlType.FADER }

    Column(modifier = modifier.fillMaxSize()) {
        TopBar(
            connection = connection,
            locked = locked,
            activePreset = activePreset,
            usedPresets = usedPresets,
            onRecallPreset = onRecallPreset,
            onSavePreset = onSavePreset,
            onSync = onSync,
            onToggleLock = onToggleLock,
            onOpenSettings = onOpenSettings,
        )

        ConnectionBanner(connection, transportMode)

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (switchesOnLeft) SwitchesBlock(switches, values, locked, onToggle)
            DrawbarsBlock(drawbars, values, locked, onValueChange, onControlTouch)
            if (!switchesOnLeft) SwitchesBlock(switches, values, locked, onToggle)

            // Volume : toujours à droite
            faders.forEach { spec ->
                Fader(
                    label = spec.label,
                    value = values[spec.id] ?: spec.defaultValue(),
                    knobColor = MaterialTheme.colorScheme.primary,
                    onTouch = { onControlTouch(spec.id) },
                    onValueChange = { onValueChange(spec.id, it) },
                    testTag = "fader_${spec.id}",
                    enabled = !locked,
                    modifier = Modifier.width(72.dp).fillMaxHeight(),
                )
            }
        }
    }
}

@Composable
private fun RowScope.DrawbarsBlock(
    drawbars: List<ControlSpec>,
    values: Map<String, Int>,
    locked: Boolean,
    onValueChange: (String, Int) -> Unit,
    onControlTouch: (String) -> Unit,
) {
    Row(
        modifier = Modifier.weight(1f).fillMaxHeight(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        drawbars.forEach { spec ->
            Fader(
                label = spec.label,
                value = values[spec.id] ?: spec.defaultValue(),
                knobColor = drawbarColor(spec.color),
                onTouch = { onControlTouch(spec.id) },
                onValueChange = { onValueChange(spec.id, it) },
                testTag = "fader_${spec.id}",
                enabled = !locked,
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
        }
    }
}

/** Colonne Leslie / vibrato / percussion. */
@Composable
private fun SwitchesBlock(
    switches: List<ControlSpec>,
    values: Map<String, Int>,
    locked: Boolean,
    onToggle: (String) -> Unit,
) {
    Column(
        modifier = Modifier.width(140.dp).fillMaxHeight().padding(vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        switches.forEach { spec ->
            val on = (values[spec.id] ?: spec.defaultValue()) >= 64
            SwitchButton(
                label = spec.label,
                stateText = stateLabel(spec.states?.getOrNull(if (on) 1 else 0).orEmpty()),
                on = on,
                onToggle = { onToggle(spec.id) },
                testTag = "switch_${spec.id}",
                enabled = !locked,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun TopBar(
    connection: ConnectionState,
    locked: Boolean,
    activePreset: Int?,
    usedPresets: Set<Int>,
    onRecallPreset: (Int) -> Unit,
    onSavePreset: (Int) -> Unit,
    onSync: () -> Unit,
    onToggleLock: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Seulement le point : vert = connecté, orange = en attente, rouge = erreur.
        ConnectionIndicator(connection, showText = false)
        Spacer(Modifier.weight(1f))

        for (slot in 1..PresetStore.SLOTS) {
            PresetButton(
                slot = slot,
                used = slot in usedPresets,
                active = slot == activePreset,
                enabled = !locked,
                onRecall = { onRecallPreset(slot) },
                onSave = { onSavePreset(slot) },
            )
        }

        // Sync : un tap renvoie toutes les valeurs au VST.
        val syncLabel = stringResource(R.string.sync)
        val syncDescription = stringResource(R.string.sync_description)
        Box(
            modifier = Modifier
                .height(44.dp)
                .width(64.dp)
                .alpha(if (locked) 0.4f else 1f)
                .clip(RoundedCornerShape(10.dp))
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
                .testTag("sync_button")
                .semantics { contentDescription = syncDescription }
                .clickable(enabled = !locked, onClick = onSync),
            contentAlignment = Alignment.Center,
        ) {
            Text(syncLabel, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
        }

        LockButton(locked = locked, onToggle = onToggleLock)

        // Réglages : icône discrète, dans le coin.
        val settingsLabel = stringResource(R.string.open_settings)
        Box(
            modifier = Modifier
                .size(44.dp)
                .alpha(if (locked) 0.4f else 1f)
                .testTag("open_settings")
                .semantics { contentDescription = settingsLabel }
                .clickable(enabled = !locked, onClick = onOpenSettings),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_settings),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

/** Phrase d'aide sous la barre : quand on attend une liaison, ou en cas d'erreur. Rien si tout va bien. */
@Composable
private fun ConnectionBanner(connection: ConnectionState, transportMode: TransportMode) {
    val text = when (connection) {
        is ConnectionState.Connected -> null
        ConnectionState.Waiting -> stringResource(
            if (transportMode == TransportMode.WIFI) R.string.hint_wifi_waiting else R.string.hint_no_port,
        )
        is ConnectionState.Error -> stringResource(errorRes(connection.reason))
    }
    if (text != null) {
        Text(
            text = text,
            fontSize = 12.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        )
    }
}

private fun errorRes(reason: ErrorReason): Int = when (reason) {
    ErrorReason.NOT_SUPPORTED -> R.string.status_error_unsupported
    ErrorReason.OPEN_FAILED -> R.string.status_error_open
}

/** Preset : toucher = rappeler (si l'emplacement est plein), appui long = sauvegarder. */
@Composable
private fun PresetButton(
    slot: Int,
    used: Boolean,
    active: Boolean,
    enabled: Boolean,
    onRecall: () -> Unit,
    onSave: () -> Unit,
) {
    val currentRecall by rememberUpdatedState(onRecall)
    val currentSave by rememberUpdatedState(onSave)
    val shape = RoundedCornerShape(10.dp)
    val background = when {
        active -> MaterialTheme.colorScheme.primary
        used -> MaterialTheme.colorScheme.surfaceVariant
        else -> Color.Transparent
    }
    val foreground = when {
        active -> MaterialTheme.colorScheme.onPrimary
        used -> MaterialTheme.colorScheme.onSurface
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val description = stringResource(R.string.preset_description, slot)

    Box(
        modifier = Modifier
            .size(44.dp)
            .alpha(if (enabled) 1f else 0.4f)
            .clip(shape)
            .background(background)
            .border(1.dp, MaterialTheme.colorScheme.outline, shape)
            .testTag("preset_$slot")
            .semantics { contentDescription = description }
            .pointerInput(enabled, used) {
                if (!enabled) return@pointerInput // verrouillé : on n'écoute rien
                detectTapGestures(
                    onTap = { if (used) currentRecall() },
                    onLongPress = { currentSave() },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(text = slot.toString(), fontSize = 18.sp, color = foreground, textAlign = TextAlign.Center)
    }
}

/** Verrou tactile : UNIQUEMENT par appui long (verrouiller comme déverrouiller). Vraie icône, plus d'emoji. */
@Composable
private fun LockButton(locked: Boolean, onToggle: () -> Unit) {
    val currentToggle by rememberUpdatedState(onToggle)
    val shape = RoundedCornerShape(10.dp)
    val description = stringResource(R.string.lock_description)

    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(shape)
            .background(if (locked) MaterialTheme.colorScheme.primary else Color.Transparent)
            .border(1.dp, MaterialTheme.colorScheme.outline, shape)
            .testTag("lock_button")
            .semantics { contentDescription = description }
            .pointerInput(Unit) {
                detectTapGestures(onLongPress = { currentToggle() })
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(if (locked) R.drawable.ic_lock else R.drawable.ic_lock_open),
            contentDescription = null,
            tint = if (locked) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp),
        )
    }
}

/**
 * Indicateur d'état de la liaison : point de couleur (vert / orange / rouge).
 * Avec [showText] = false (écran Performance), seulement le point ; le texte reste dans sa description
 * pour les lecteurs d'écran. Les Réglages montrent point + texte.
 */
@Composable
fun ConnectionIndicator(
    connection: ConnectionState,
    modifier: Modifier = Modifier,
    showText: Boolean = true,
) {
    val (color, text) = when (connection) {
        is ConnectionState.Connected ->
            Color(0xFF3DDC84) to stringResource(R.string.status_connected, connection.deviceName)
        ConnectionState.Waiting ->
            Color(0xFFFFB300) to stringResource(R.string.status_waiting)
        is ConnectionState.Error -> Color(0xFFFF5252) to stringResource(errorRes(connection.reason))
    }
    if (showText) {
        Row(
            modifier = modifier.testTag("connection_indicator"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(12.dp).clip(CircleShape).background(color))
            Spacer(Modifier.width(8.dp))
            Text(
                text = text,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
        }
    } else {
        Box(
            modifier = modifier
                .testTag("connection_indicator")
                .semantics { contentDescription = text }
                .size(14.dp)
                .clip(CircleShape)
                .background(color),
        )
    }
}

/** Traduit les clés d'état du layout intégré ; un texte libre (layout importé) est affiché tel quel. */
@Composable
private fun stateLabel(key: String): String = when (key) {
    "slow" -> stringResource(R.string.state_slow)
    "fast" -> stringResource(R.string.state_fast)
    "off" -> stringResource(R.string.state_off)
    "on" -> stringResource(R.string.state_on)
    else -> key
}
