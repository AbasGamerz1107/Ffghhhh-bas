package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.example.kline.KlineLogEntry
import com.example.kline.LogDirection
import com.example.ui.theme.CautionAmber
import com.example.ui.theme.DiagnosticCyanBright
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.VerifiedEmerald

@Composable
fun MonitorWiringScreen(
    logs: List<KlineLogEntry>,
    isFtdiConnected: Boolean,
    onClearLogs: () -> Unit,
    onSendManualHex: (String, Boolean) -> Unit,
    onCopyMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val clipboard = LocalClipboardManager.current
    var manualHex by remember { mutableStateOf("72 05 71 D1") }
    var appendCs by remember { mutableStateOf(true) }
    val listState = rememberLazyListState()

    LaunchedEffect(logs.size) {
        if (logs.isNotEmpty()) {
            listState.animateScrollToItem(logs.lastIndex)
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                WiringGuideCard()
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "TES FRAME K-LINE MANUAL (WORKSHOP)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedTextField(
                                value = manualHex,
                                onValueChange = { manualHex = it },
                                label = { Text("Byte Hex (tanpa/dengan CS)") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("manual_hex_input"),
                            )
                            Button(
                                onClick = { onSendManualHex(manualHex, appendCs) },
                                enabled = isFtdiConnected && manualHex.isNotBlank(),
                                modifier = Modifier
                                    .height(52.dp)
                                    .testTag("send_hex_button"),
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Kirim Hex")
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Tambah Checksum Honda otomatis",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Switch(
                                checked = appendCs,
                                onCheckedChange = { appendCs = it },
                            )
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "MONITOR LOG K-LINE (${logs.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Row {
                        IconButton(
                            onClick = {
                                val text = logs.joinToString("\n") { "[${it.timestamp}] ${it.direction}: ${it.message}" }
                                clipboard.setText(AnnotatedString(text))
                                onCopyMessage("Log K-Line disalin ke clipboard")
                            },
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Salin log")
                        }
                        IconButton(
                            onClick = onClearLogs,
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        ) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "Bersihkan log")
                        }
                    }
                }
            }

            if (logs.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    ) {
                        Text(
                            text = "Belum ada log komunikasi FTDI / K-Line. Log TX/RX hex akan tampil secara real-time di sini.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                }
            } else {
                items(logs, key = { it.id }) { entry ->
                    val color = when (entry.direction) {
                        LogDirection.TX -> DiagnosticCyanBright
                        LogDirection.RX -> VerifiedEmerald
                        LogDirection.INIT -> CautionAmber
                        LogDirection.SUCCESS -> VerifiedEmerald
                        LogDirection.ERROR -> MaterialTheme.colorScheme.error
                        LogDirection.INFO -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Text(
                            text = entry.timestamp,
                            fontFamily = JetBrainsMonoFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = entry.direction.name,
                            fontFamily = JetBrainsMonoFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = color,
                            modifier = Modifier.width(56.dp),
                        )
                        Text(
                            text = entry.message,
                            fontFamily = JetBrainsMonoFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = color,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            item { Spacer(Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun WiringGuideCard() {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val outline = MaterialTheme.colorScheme.outline

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = "SKEMA WIRING FTDI + MODUL K-LINE KE DLC HONDA & YAMAHA",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(10.dp))
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp),
            ) {
                val boxW = size.width * 0.27f
                val boxH = size.height * 0.72f
                val topY = (size.height - boxH) / 2f

                val x1 = 0f
                val x2 = (size.width - boxW) / 2f
                val x3 = size.width - boxW

                // Draw connection lines
                drawLine(primary, Offset(x1 + boxW, topY + boxH * 0.35f), Offset(x2, topY + boxH * 0.35f), strokeWidth = 5f)
                drawLine(secondary, Offset(x1 + boxW, topY + boxH * 0.65f), Offset(x2, topY + boxH * 0.65f), strokeWidth = 5f)
                drawLine(tertiary, Offset(x2 + boxW, topY + boxH * 0.5f), Offset(x3, topY + boxH * 0.5f), strokeWidth = 6f)

                // Draw 3 hardware stage boxes
                listOf(x1 to primary, x2 to secondary, x3 to tertiary).forEach { (x, color) ->
                    drawRoundRect(
                        color = color.copy(alpha = 0.14f),
                        topLeft = Offset(x, topY),
                        size = Size(boxW, boxH),
                        cornerRadius = CornerRadius(18f, 18f),
                    )
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(x, topY),
                        size = Size(boxW, boxH),
                        cornerRadius = CornerRadius(18f, 18f),
                        style = Stroke(width = 3f),
                    )
                }
                // Ground rail indicator
                drawLine(
                    color = outline.copy(alpha = 0.6f),
                    start = Offset(x1 + boxW * 0.5f, topY + boxH),
                    end = Offset(x3 + boxW * 0.5f, topY + boxH),
                    strokeWidth = 3f,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("1. FTDI USB OTG\n(TXD / RXD / GND)", style = MaterialTheme.typography.labelSmall, color = primary)
                Text("2. Modul K-Line\n(L9637D / MC33290)", style = MaterialTheme.typography.labelSmall, color = secondary)
                Text("3. DLC Honda/Yamaha\n(K-Line / +12V / GND)", style = MaterialTheme.typography.labelSmall, color = tertiary)
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = "• FTDI TXD -> TX Modul K-Line  |  FTDI RXD -> RX Modul K-Line\n" +
                    "• Honda DLC 4-Pin: K-Line (Oranye/Putih), +12V (Merah/Hitam), GND (Hijau)\n" +
                    "• Honda DLC 6-Pin Euro5: Pin 6 K-Line, Pin 4 GND, Pin 5 +12V\n" +
                    "• Yamaha DLC 3-Pin / 4-Pin: K-Line (Kuning/Biru), GND (Hitam), +12V (Merah)\n" +
                    "• Yamaha DLC 6-Pin Euro5: Pin 6 K-Line, Pin 4 GND, Pin 5 +12V\n" +
                    "• Pastikan kontak / knob SmartKey ON atau ECU diberi suplai 12V DC stabil.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
