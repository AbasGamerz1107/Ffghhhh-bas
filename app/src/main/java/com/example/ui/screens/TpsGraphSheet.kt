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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.TpsSample
import com.example.ui.theme.CrimsonRedBright
import com.example.ui.theme.DiagnosticCyanBright
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.VerifiedEmerald
import java.util.Locale

@Composable
fun TpsMiniSparkline(
    samples: List<TpsSample>,
    modifier: Modifier = Modifier,
) {
    val lineColor = VerifiedEmerald
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)

    Canvas(modifier = modifier) {
        // Baseline
        drawLine(
            color = gridColor,
            start = Offset(0f, size.height * 0.5f),
            end = Offset(size.width, size.height * 0.5f),
            strokeWidth = 1.5f,
        )
        if (samples.size < 2) return@Canvas

        val maxPoints = 30
        val slice = samples.takeLast(maxPoints)
        val stepX = size.width / (slice.size - 1).coerceAtLeast(1)

        val linePath = Path()
        slice.forEachIndexed { idx, sample ->
            val x = idx * stepX
            val y = size.height - ((sample.percent.toFloat().coerceIn(0f, 100f) / 100f) * size.height)
            if (idx == 0) linePath.moveTo(x, y) else linePath.lineTo(x, y)
        }

        drawPath(
            path = linePath,
            color = lineColor,
            style = Stroke(width = 3f, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TpsGraphBottomSheet(
    samples: List<TpsSample>,
    currentPercent: Double?,
    currentVoltage: Double?,
    isLivePolling: Boolean,
    onToggleLiveScan: () -> Unit,
    onResetGraph: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val minPct = samples.minOfOrNull { it.percent }
    val maxPct = samples.maxOfOrNull { it.percent }
    val avgPct = if (samples.isNotEmpty()) samples.map { it.percent }.average() else null

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 26.dp)
                .testTag("tps_graph_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.ShowChart,
                        contentDescription = null,
                        tint = VerifiedEmerald,
                    )
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Grafik Live Bukaan Gas (TPS)",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = if (isLivePolling) "Merekam sinyal TPS secara real-time" else "Mode Siaga • Ketuk Mulai Live untuk merekam",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (isLivePolling) VerifiedEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Current Live Value Banner
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, VerifiedEmerald.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "BUKAAN GAS SAAT INI",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = currentPercent?.let { String.format(Locale.US, "%.1f %%", it) } ?: "-- %",
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 30.sp,
                            color = VerifiedEmerald,
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "TEGANGAN SENSOR TPS",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = currentVoltage?.let { String.format(Locale.US, "%.2f V", it) } ?: "-- V",
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 24.sp,
                            color = DiagnosticCyanBright,
                        )
                    }
                }
            }

            // Main TPS Oscilloscope Canvas Chart
            Surface(
                color = MaterialTheme.colorScheme.background,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp),
            ) {
                Box(modifier = Modifier.fillMaxSize().padding(12.dp)) {
                    TpsFullCanvasChart(
                        samples = samples,
                        modifier = Modifier.fillMaxSize(),
                    )
                    if (samples.isEmpty()) {
                        Column(
                            modifier = Modifier.align(Alignment.Center),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = "Belum ada data grafik TPS",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Hubungkan FTDI & tekan MULAI LIVE lalu putar grip gas",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // TPS Bar Progress
            LinearProgressIndicator(
                progress = { ((currentPercent ?: 0.0) / 100.0).toFloat().coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = VerifiedEmerald,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
            )

            // Min / Max / Avg Stats
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StatChip(
                    label = "Min",
                    value = minPct?.let { String.format(Locale.US, "%.1f%%", it) } ?: "--",
                    modifier = Modifier.weight(1f),
                )
                StatChip(
                    label = "Rata-rata",
                    value = avgPct?.let { String.format(Locale.US, "%.1f%%", it) } ?: "--",
                    modifier = Modifier.weight(1f),
                )
                StatChip(
                    label = "Maks",
                    value = maxPct?.let { String.format(Locale.US, "%.1f%%", it) } ?: "--",
                    modifier = Modifier.weight(1f),
                )
                StatChip(
                    label = "Sampel",
                    value = "${samples.size}",
                    modifier = Modifier.weight(1f),
                )
            }

            // Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = onToggleLiveScan,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isLivePolling) CrimsonRedBright else MaterialTheme.colorScheme.primary,
                    ),
                ) {
                    Icon(
                        imageVector = if (isLivePolling) Icons.Default.Stop else Icons.Default.PlayArrow,
                        contentDescription = null,
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(if (isLivePolling) "STOP LIVE" else "MULAI LIVE")
                }

                OutlinedButton(
                    onClick = onResetGraph,
                    enabled = samples.isNotEmpty(),
                    modifier = Modifier.height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Reset")
                }
            }
        }
    }
}

@Composable
private fun TpsFullCanvasChart(
    samples: List<TpsSample>,
    modifier: Modifier = Modifier,
) {
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
    val lineColor = VerifiedEmerald
    val glowColor = DiagnosticCyanBright

    Box(modifier = modifier) {
        // Y-axis percentage labels
        Column(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(end = 6.dp)
                .height(186.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            listOf("100%", "75%", "50%", "25%", "0%").forEach { label ->
                Text(
                    text = label,
                    fontFamily = JetBrainsMonoFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 36.dp, top = 6.dp, bottom = 6.dp, end = 6.dp),
        ) {
            val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
            for (step in 0..4) {
                val y = size.height * (step / 4f)
                drawLine(
                    color = gridColor,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.5f,
                    pathEffect = if (step in 1..3) dashEffect else null,
                )
            }

            if (samples.isEmpty()) return@Canvas

            val points = samples.takeLast(60).mapIndexed { index, sample ->
                val denom = (samples.takeLast(60).size - 1).coerceAtLeast(1)
                val x = if (samples.size == 1) size.width else (index.toFloat() / denom) * size.width
                val y = size.height - ((sample.percent.toFloat().coerceIn(0f, 100f) / 100f) * size.height)
                Offset(x, y)
            }

            if (points.size >= 2) {
                val linePath = Path().apply {
                    moveTo(points.first().x, points.first().y)
                    for (i in 1 until points.size) {
                        lineTo(points[i].x, points[i].y)
                    }
                }
                val areaPath = Path().apply {
                    addPath(linePath)
                    lineTo(points.last().x, size.height)
                    lineTo(points.first().x, size.height)
                    close()
                }

                drawPath(
                    path = areaPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            lineColor.copy(alpha = 0.35f),
                            Color.Transparent,
                        ),
                    ),
                )
                drawPath(
                    path = linePath,
                    brush = Brush.horizontalGradient(listOf(glowColor, lineColor)),
                    style = Stroke(width = 4.5f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            }

            val lastPt = points.last()
            drawCircle(
                color = lineColor.copy(alpha = 0.28f),
                radius = 12f,
                center = lastPt,
            )
            drawCircle(
                color = lineColor,
                radius = 6f,
                center = lastPt,
            )
        }
    }
}

@Composable
private fun StatChip(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
            .padding(vertical = 8.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            fontFamily = JetBrainsMonoFamily,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
