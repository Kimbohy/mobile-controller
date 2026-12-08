package io.github.kimbohy.tirety.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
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
    var host by rememberSaveable(settings.wifiHost) { mutableStateOf(settings.wifiHost) }
    var port by rememberSaveable(settings.wifiPort) { mutableStateOf(settings.wifiPort.toString()) }
    var wifiInvalid by remember { mutableStateOf(false) }
    val connected = connection is ConnectionState.Connected

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BackArrowButton(onClick = onBack, testTag = "settings_back")
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.headlineSmall)
        }

        // --- Canal MIDI (1..16) ---
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.settings_midi_channel),
                fontSize = 18.sp,
                modifier = Modifier.weight(1f),
            )
            OutlinedButton(
                onClick = { onChannelChange(settings.midiChannel - 1) },
                enabled = settings.midiChannel > 1,
                modifier = Modifier.testTag("channel_minus"),
            ) { Text("−", fontSize = 20.sp) }
            Text(
                text = settings.midiChannel.toString(),
                fontSize = 22.sp,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.width(56.dp).testTag("channel_value"),
            )
            OutlinedButton(
                onClick = { onChannelChange(settings.midiChannel + 1) },
                enabled = settings.midiChannel < 16,
                modifier = Modifier.testTag("channel_plus"),
            ) { Text("+", fontSize = 20.sp) }
        }

        // --- Mode de connexion : USB ou Wi-Fi ---
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.settings_transport), style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ChoiceButton(
                    text = stringResource(R.string.transport_usb),
                    selected = settings.transport == TransportMode.USB,
                    tag = "transport_usb",
                    onClick = { onTransportChange(TransportMode.USB) },
                )
                ChoiceButton(
                    text = stringResource(R.string.transport_wifi),
                    selected = settings.transport == TransportMode.WIFI,
                    tag = "transport_wifi",
                    onClick = { onTransportChange(TransportMode.WIFI) },
                )
            }
            OutlinedButton(onClick = onScanBridge, modifier = Modifier.testTag("scan_bridge")) {
                Text(stringResource(R.string.scan_bridge))
            }
            if (wifiPermissionDenied) {
                Text(
                    text = stringResource(R.string.wifi_permission_denied),
                    color = Color(0xFFFFB300),
                    fontSize = 14.sp,
                    modifier = Modifier.testTag("wifi_permission_denied"),
                )
            }
            if (settings.transport == TransportMode.WIFI) {
                OutlinedTextField(
                    value = host,
                    onValueChange = { host = it; wifiInvalid = false },
                    label = { Text(stringResource(R.string.wifi_host)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    modifier = Modifier.fillMaxWidth().testTag("wifi_host"),
                )
                OutlinedTextField(
                    value = port,
                    onValueChange = { port = it; wifiInvalid = false },
                    label = { Text(stringResource(R.string.wifi_port)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.width(160.dp).testTag("wifi_port"),
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(
                        onClick = { wifiInvalid = !onWifiApply(host, port) },
                        modifier = Modifier.testTag("wifi_apply"),
                    ) { Text(stringResource(R.string.wifi_apply)) }
                    if (wifiInvalid) {
                        Text(
                            text = stringResource(R.string.wifi_invalid),
                            color = Color(0xFFFF5252),
                            fontSize = 14.sp,
                            modifier = Modifier.testTag("wifi_invalid"),
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.wifi_help),
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // --- État détaillé de la connexion ---
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.settings_connection), style = MaterialTheme.typography.titleMedium)
            ConnectionIndicator(connection)
            if (settings.transport == TransportMode.USB) {
                Text(stringResource(R.string.settings_usb_cable, detected(usb.cableConnected)), fontSize = 14.sp)
                Text(stringResource(R.string.settings_usb_midi, detected(usb.midiMode)), fontSize = 14.sp)
                Text(
                    stringResource(R.string.settings_help),
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            // Grisé quand la liaison fonctionne : rien à rechercher.
            Button(
                onClick = onRescan,
                enabled = !connected,
                modifier = Modifier.testTag("settings_rescan"),
            ) { Text(stringResource(R.string.settings_rescan)) }
        }

        // --- Comportement ---
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.settings_behavior), style = MaterialTheme.typography.titleMedium)

            ToggleRow(
                title = stringResource(R.string.settings_receive),
                subtitle = stringResource(R.string.settings_receive_hint),
                checked = settings.receiveMidi,
                onChange = onReceiveChange,
                tag = "toggle_receive",
            )

            ToggleRow(
                title = stringResource(R.string.settings_smooth),
                checked = settings.smoothTransition,
                onChange = onSmoothChange,
                tag = "toggle_smooth",
            )
            if (settings.smoothTransition) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.settings_smooth_duration), fontSize = 16.sp, modifier = Modifier.padding(end = 8.dp))
                    Settings.TRANSITION_CHOICES_MS.forEach { ms ->
                        ChoiceButton(
                            text = "$ms ms",
                            selected = settings.transitionMillis == ms,
                            tag = "transition_$ms",
                            onClick = { onTransitionMillisChange(ms) },
                        )
                    }
                }
            }

            ToggleRow(
                title = stringResource(R.string.settings_switches_left),
                checked = settings.switchesOnLeft,
                onChange = onSwitchesOnLeftChange,
                tag = "toggle_switches_left",
            )
        }

        // --- Mapping MIDI ---
        Button(onClick = onOpenMapping, modifier = Modifier.testTag("open_mapping")) {
            Text(stringResource(R.string.settings_mapping))
        }

        // --- Langue ---
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(R.string.settings_language), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.settings_language_value), fontSize = 14.sp)
        }
    }
}

/** Bouton d'un choix exclusif : plein si choisi, contour sinon. */
@Composable
private fun RowScope.ChoiceButton(text: String, selected: Boolean, tag: String, onClick: () -> Unit) {
    if (selected) {
        Button(onClick = onClick, modifier = Modifier.testTag(tag)) { Text(text) }
    } else {
        OutlinedButton(onClick = onClick, modifier = Modifier.testTag(tag)) { Text(text) }
    }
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
