package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.example.data.ScanHistoryRecord
import com.example.kline.KlineSettings
import com.example.ui.theme.CautionAmber
import com.example.ui.theme.DiagnosticCyanBright
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.VerifiedEmerald
import kotlin.math.roundToInt

@Composable
fun HistorySettingsScreen(
    history: List<ScanHistoryRecord>,
    settings: KlineSettings,
    darkTheme: Boolean,
    onUpdateSettings: ((KlineSettings) -> KlineSettings) -> Unit,
    onToggleDarkTheme: (Boolean) -> Unit,
    onClearHistory: () -> Unit,
    onCopyMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val clipboard = LocalClipboardManager.current
    var historyFilter by remember { mutableStateOf("ALL") } // ALL, SMARTKEY, DTC
    val filteredHistory = remember(history, historyFilter) {
        when (historyFilter) {
            "SMARTKEY" -> history.filter { !it.actionType.startsWith("DTC_") }
            "DTC" -> history.filter { it.actionType.startsWith("DTC_") }
            else -> history
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "RIWAYAT SMARTKEY & DTC (${filteredHistory.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    if (history.isNotEmpty()) {
                        TextButton(onClick = onClearHistory) {
                            Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Hapus Riwayat")
                        }
                    }
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = historyFilter == "ALL",
                        onClick = { historyFilter = "ALL" },
                        label = { Text("Semua (${history.size})") },
                    )
                    FilterChip(
                        selected = historyFilter == "DTC",
                        onClick = { historyFilter = "DTC" },
                        label = { Text("Riwayat DTC (${history.count { it.actionType.startsWith("DTC_") }})") },
                        modifier = Modifier.testTag("filter_history_dtc"),
                    )
                    FilterChip(
                        selected = historyFilter == "SMARTKEY",
                        onClick = { historyFilter = "SMARTKEY" },
                        label = { Text("SmartKey (${history.count { !it.actionType.startsWith("DTC_") }})") },
                    )
                }
            }

            if (filteredHistory.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Default.History,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = "Belum ada riwayat pembacaan DTC atau SmartKey pada kategori ini. Semua hasil sukses otomatis tercatat di sini.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                items(filteredHistory, key = { it.id }) { item ->
                    val isDtc = item.actionType.startsWith("DTC_")
                    val badgeColor = when (item.actionType) {
                        "RENEW", "DTC_CLEAR" -> VerifiedEmerald
                        "DTC_HISTORY" -> DiagnosticCyanBright
                        "DTC_READ" -> CautionAmber
                        else -> MaterialTheme.colorScheme.primary
                    }
                    val badgeText = when (item.actionType) {
                        "DTC_READ" -> "BACA DTC"
                        "DTC_HISTORY" -> "RIWAYAT DTC"
                        "DTC_CLEAR" -> "HAPUS DTC"
                        else -> item.actionType
                    }
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Surface(
                                        color = badgeColor.copy(alpha = 0.18f),
                                        shape = RoundedCornerShape(6.dp),
                                    ) {
                                        Text(
                                            text = badgeText,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = badgeColor,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "${item.modelName} (${item.chassisCode})",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = if (isDtc) {
                                        "Hasil: ${item.idTagNineDigits}"
                                    } else {
                                        "ID Tag: ${item.idTagNineDigits}"
                                    },
                                    fontFamily = if (isDtc) MaterialTheme.typography.bodyLarge.fontFamily else JetBrainsMonoFamily,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = badgeColor,
                                )
                                Text(
                                    text = "${item.timestamp} • ${item.rawHex}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(item.idTagNineDigits))
                                    onCopyMessage("Disalin: ${item.idTagNineDigits}")
                                },
                                modifier = Modifier.minimumInteractiveComponentSize(),
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = "Salin catatan")
                            }
                        }
                    }
                }
            }

            item {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "PENGATURAN FTDI & PROTOKOL K-LINE",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = "Baud Rate FTDI",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(10400, 16040, 9600).forEach { baud ->
                                FilterChip(
                                    selected = settings.baudRate == baud,
                                    onClick = { onUpdateSettings { it.copy(baudRate = baud) } },
                                    label = {
                                        Text(
                                            when (baud) {
                                                10400 -> "10400 (Honda/Euro5)"
                                                16040 -> "16040 (Yamaha FI)"
                                                else -> "$baud bps"
                                            },
                                        )
                                    },
                                )
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

                        SettingSliderRow(
                            title = "Pulse Wake-Up LOW",
                            valueText = "${settings.wakeupLowMs} ms",
                            value = settings.wakeupLowMs.toFloat(),
                            range = 50f..110f,
                            onValueChange = { v -> onUpdateSettings { it.copy(wakeupLowMs = v.roundToInt()) } },
                        )

                        SettingSliderRow(
                            title = "Pulse Wake-Up HIGH",
                            valueText = "${settings.wakeupHighMs} ms",
                            value = settings.wakeupHighMs.toFloat(),
                            range = 90f..200f,
                            onValueChange = { v -> onUpdateSettings { it.copy(wakeupHighMs = v.roundToInt()) } },
                        )

                        SettingSliderRow(
                            title = "Timeout Respon ECM",
                            valueText = "${settings.responseTimeoutMs} ms",
                            value = settings.responseTimeoutMs.toFloat(),
                            range = 150f..600f,
                            onValueChange = { v -> onUpdateSettings { it.copy(responseTimeoutMs = v.roundToInt()) } },
                        )

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

                        SettingSwitchRow(
                            title = "Verifikasi Baca Ulang Setelah Renew",
                            subtitle = "Pastikan otomatis 9 digit ID Tag benar-benar kosong di ECM",
                            checked = settings.autoVerifyAfterRenew,
                            onCheckedChange = { c -> onUpdateSettings { it.copy(autoVerifyAfterRenew = c) } },
                            testTag = "switch_auto_verify",
                        )

                        SettingSwitchRow(
                            title = "Echo Cancel Single-Wire K-Line",
                            subtitle = "Saring pantulan byte TX pada jalur K-Line 1-kabel",
                            checked = settings.echoCancelEnabled,
                            onCheckedChange = { c -> onUpdateSettings { it.copy(echoCancelEnabled = c) } },
                            testTag = "switch_echo_cancel",
                        )

                        SettingSwitchRow(
                            title = "Aktifkan DTR & RTS Power FTDI",
                            subtitle = "Suplai tegangan untuk modul transceiver K-Line via pin DTR/RTS",
                            checked = settings.dtrRtsPowerEnabled,
                            onCheckedChange = { c -> onUpdateSettings { it.copy(dtrRtsPowerEnabled = c) } },
                            testTag = "switch_dtr_rts",
                        )

                        SettingSwitchRow(
                            title = "Tema Gelap Bengkel",
                            subtitle = "Tampilan kontras tinggi ramah layar OLED bengkel",
                            checked = darkTheme,
                            onCheckedChange = onToggleDarkTheme,
                            testTag = "switch_dark_theme",
                        )

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

                        Text(
                            text = "Command Kustom (Opsional untuk ECU Varian Khusus)",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        OutlinedTextField(
                            value = settings.customReadHex,
                            onValueChange = { v -> onUpdateSettings { it.copy(customReadHex = v) } },
                            label = { Text("Command Read Hex (contoh: 72 05 71 D1)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = settings.customRenewHex,
                            onValueChange = { v -> onUpdateSettings { it.copy(customRenewHex = v) } },
                            label = { Text("Command Renew Hex (contoh: 72 09 73 D1 FF FF FF FF)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            item { Spacer(Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun SettingSliderRow(
    title: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = valueText,
                fontFamily = JetBrainsMonoFamily,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
        )
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
        )
    }
}
