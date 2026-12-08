package io.github.kimbohy.tirety.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.semantics.Role
import androidx.compose.material3.Surface
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.kimbohy.tirety.R
import io.github.kimbohy.tirety.core.ConnectionState
import io.github.kimbohy.tirety.data.Settings
import io.github.kimbohy.tirety.midi.UsbHostState
import io.github.kimbohy.tirety.model.TransportMode

private enum class SettingsPage(val title: Int) {
    Connection(R.string.settings_connection),
    Performance(R.string.settings_play),
    Midi(R.string.settings_midi),
}

@Composable
fun SettingsScreen(
    settings: Settings,
    connection: ConnectionState,
    usb: UsbHostState,
    onChannelChange: (Int) -> Unit,
    onRescan: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onScanBridge: () -> Unit = {},
    onOpenMapping: () -> Unit = {},
    onTransportChange: (TransportMode) -> Unit = {},
    /** Reçoit (adresse, port) tels que saisis ; retourne false s'ils sont invalides. */
    onWifiApply: (String, String) -> Boolean = { _, _ -> true },
    onReceiveChange: (Boolean) -> Unit = {},
    onSmoothChange: (Boolean) -> Unit = {},
    onTransitionMillisChange: (Int) -> Unit = {},
    onSwitchesOnLeftChange: (Boolean) -> Unit = {},
    wifiPermissionDenied: Boolean = false,
) {
    var page by rememberSaveable { mutableStateOf(SettingsPage.Connection) }
    val pages: @Composable (Boolean) -> Unit = { rail ->
        SettingsPage.entries.forEach { item ->
            val selected = page == item
            val shape = RoundedCornerShape(10.dp)
            val colors = MaterialTheme.colorScheme
            Surface(
                shape = shape,
                color = if (selected) colors.primary.copy(alpha = .16f) else Color.Transparent,
                contentColor = if (selected) colors.primary else colors.onSurfaceVariant,
                modifier = (if (rail) Modifier.fillMaxWidth() else Modifier)
                    .selectable(selected, role = Role.Tab, onClick = { page = item })
                    .testTag("settings_tab_${item.name}"),
            ) {
                Text(stringResource(item.title), Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
                    style = MaterialTheme.typography.titleSmall)
            }
        }
    }
    val back: @Composable () -> Unit = {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BackArrowButton(onClick = onBack, testTag = "settings_back", description = R.string.back_to_play)
            Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.titleLarge)
        }
    }
    val pageState = rememberSaveableStateHolder()
    val body: @Composable () -> Unit = {
        pageState.SaveableStateProvider(page.name) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                when (page) {
                    SettingsPage.Connection -> ConnectionSettings(
                        settings, connection, usb, wifiPermissionDenied,
                        onTransportChange, onScanBridge, onRescan, onWifiApply,
                    )
                    SettingsPage.Performance -> PerformanceSettings(
                        settings, onSmoothChange, onTransitionMillisChange, onSwitchesOnLeftChange,
                    )
                    SettingsPage.Midi -> MidiSettings(
                        settings, onChannelChange, onReceiveChange, onOpenMapping,
                    )
                }
                Text(stringResource(R.string.author_credit), Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    BoxWithConstraints(modifier.fillMaxSize()) {
        if (maxWidth >= 560.dp && maxWidth > maxHeight) {
            Row(Modifier.fillMaxSize()) {
                Column(Modifier.width(184.dp).fillMaxHeight().background(MaterialTheme.colorScheme.surface).padding(10.dp)) {
                    back()
                    Column(Modifier.verticalScroll(rememberScrollState()).selectableGroup().padding(top = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)) { pages(true) }
                }
                body()
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                back()
                Row(Modifier.horizontalScroll(rememberScrollState()).selectableGroup().padding(horizontal = 8.dp)) { pages(false) }
                HorizontalDivider()
                body()
            }
        }
    }
}

@Composable
private fun ConnectionSettings(
    settings: Settings,
    connection: ConnectionState,
    usb: UsbHostState,
    wifiPermissionDenied: Boolean,
    onTransportChange: (TransportMode) -> Unit,
    onScanBridge: () -> Unit,
    onRescan: () -> Unit,
    onWifiApply: (String, String) -> Boolean,
) {
    var host by rememberSaveable(settings.wifiHost) { mutableStateOf(settings.wifiHost) }
    var port by rememberSaveable(settings.wifiPort) { mutableStateOf(settings.wifiPort.toString()) }
    var wifiInvalid by remember { mutableStateOf(false) }
    SectionCard(R.string.settings_transport) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ChoiceButton(stringResource(R.string.transport_usb), settings.transport == TransportMode.USB,
                "transport_usb") { onTransportChange(TransportMode.USB) }
            ChoiceButton(stringResource(R.string.transport_wifi), settings.transport == TransportMode.WIFI,
                "transport_wifi") { onTransportChange(TransportMode.WIFI) }
        }
        Button(onClick = onScanBridge, modifier = Modifier.testTag("scan_bridge")) {
            Text(stringResource(R.string.scan_bridge))
        }
        if (wifiPermissionDenied) {
            Text(stringResource(R.string.wifi_permission_denied), Modifier.testTag("wifi_permission_denied"),
                color = MaterialTheme.colorScheme.primary)
        }
    }
    SectionCard(R.string.settings_connection) {
        ConnectionIndicator(connection)
        if (settings.transport == TransportMode.USB) {
            Detail(stringResource(R.string.settings_usb_cable, detected(usb.cableConnected)))
            Detail(stringResource(R.string.settings_usb_midi, detected(usb.midiMode)))
            Detail(stringResource(R.string.settings_help))
        }
        OutlinedButton(onRescan, Modifier.testTag("settings_rescan"),
            enabled = connection !is ConnectionState.Connected) { Text(stringResource(R.string.settings_rescan)) }
    }
    if (settings.transport == TransportMode.WIFI) {
        SectionCard(R.string.wifi_manual) {
            OutlinedTextField(value = host, onValueChange = { host = it; wifiInvalid = false },
                label = { Text(stringResource(R.string.wifi_host)) }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                modifier = Modifier.fillMaxWidth().testTag("wifi_host"))
            OutlinedTextField(value = port, onValueChange = { port = it; wifiInvalid = false },
                label = { Text(stringResource(R.string.wifi_port)) }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.width(136.dp).testTag("wifi_port"))
            if (wifiInvalid) {
                Text(stringResource(R.string.wifi_invalid), Modifier.testTag("wifi_invalid"),
                    color = MaterialTheme.colorScheme.error)
            }
            OutlinedButton(onClick = { wifiInvalid = !onWifiApply(host, port) },
                modifier = Modifier.testTag("wifi_apply")) { Text(stringResource(R.string.wifi_apply)) }
        }
    }
}

@Composable
private fun PerformanceSettings(
    settings: Settings,
    onSmoothChange: (Boolean) -> Unit,
    onTransitionMillisChange: (Int) -> Unit,
    onSwitchesOnLeftChange: (Boolean) -> Unit,
) {
    SectionCard(R.string.preset_recall) {
        ToggleRow(stringResource(R.string.settings_smooth), settings.smoothTransition,
            onSmoothChange, "toggle_smooth")
        if (settings.smoothTransition) {
            Detail(stringResource(R.string.settings_smooth_duration))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Settings.TRANSITION_CHOICES_MS.forEach { ms ->
                    ChoiceButton("$ms ms", settings.transitionMillis == ms, "transition_$ms") {
                        onTransitionMillisChange(ms)
                    }
                }
            }
        }
    }
    SectionCard(R.string.settings_controls) {
        ToggleRow(stringResource(R.string.settings_switches_left), settings.switchesOnLeft,
            onSwitchesOnLeftChange, "toggle_switches_left")
    }
    SectionCard(R.string.settings_language) { Detail(stringResource(R.string.settings_language_value)) }
}

@Composable
private fun MidiSettings(
    settings: Settings,
    onChannelChange: (Int) -> Unit,
    onReceiveChange: (Boolean) -> Unit,
    onOpenMapping: () -> Unit,
) {
    SectionCard(R.string.settings_midi_channel) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton({ onChannelChange(settings.midiChannel - 1) }, Modifier.testTag("channel_minus"),
                enabled = settings.midiChannel > 1) { Text("−") }
            Text(settings.midiChannel.toString(), Modifier.width(56.dp).testTag("channel_value"),
                style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
            OutlinedButton({ onChannelChange(settings.midiChannel + 1) }, Modifier.testTag("channel_plus"),
                enabled = settings.midiChannel < 16) { Text("+") }
        }
        HorizontalDivider()
        ToggleRow(stringResource(R.string.settings_receive), settings.receiveMidi, onReceiveChange,
            "toggle_receive", stringResource(R.string.settings_receive_hint))
    }
    OutlinedButton(onOpenMapping, Modifier.testTag("open_mapping")) { Text(stringResource(R.string.settings_mapping)) }
}

@Composable
private fun SectionCard(title: Int, content: @Composable ColumnScope.() -> Unit) {
    Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
private fun Detail(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun ChoiceButton(text: String, selected: Boolean, tag: String, onClick: () -> Unit) {
    FilterChip(selected = selected, onClick = onClick,
        label = { Text(text) }, modifier = Modifier.testTag(tag))
}

/** Ligne « titre (+ explication) à gauche, interrupteur à droite ». */
@Composable
private fun ToggleRow(
    title: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    tag: String,
    subtitle: String? = null,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
            Text(text = title, fontSize = 16.sp)
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Switch(checked = checked, onCheckedChange = onChange, modifier = Modifier.testTag(tag))
    }
}

@Composable
private fun detected(value: Boolean): String =
    stringResource(if (value) R.string.detected else R.string.not_detected)
