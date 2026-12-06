package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ScanHistoryRecord
import com.example.kline.MotorcycleModel
import com.example.kline.VehicleBrand
import com.example.ui.DiagnosticUiState
import com.example.ui.theme.CautionAmber
import com.example.ui.theme.CrimsonRedBright
import com.example.ui.theme.DiagnosticCyanBright
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.VerifiedEmerald

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RiwayatDtcBottomSheet(
    moto: MotorcycleModel,
    diag: DiagnosticUiState,
    history: List<ScanHistoryRecord>,
    isFtdiConnected: Boolean,
    onReadHistoryFromEcu: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val accent = if (moto.brand == VehicleBrand.HONDA) CrimsonRedBright else DiagnosticCyanBright
    val dtcLogs = remember(history) {
        history.filter { it.actionType.startsWith("DTC_") }
    }
    val ecuHistoryDtcs = remember(diag.dtcs) {
        diag.dtcs.filter { it.isHistory }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "Cek Riwayat DTC (${moto.brand.label})",
                style = MaterialTheme.typography.titleLarge,
                color = accent,
            )
            Text(
                text = "Baca riwayat kode kerusakan yang tersimpan di memori ECU ${moto.name} atau lihat catatan hasil cek DTC sebelumnya.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Button(
                onClick = onReadHistoryFromEcu,
                enabled = !diag.isBusyDtc,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("read_ecu_history_dtc_button"),
                shape = RoundedCornerShape(12.dp),
            ) {
                Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    if (isFtdiConnected) {
                        "BACA RIWAYAT DTC DARI ECU"
                    } else {
                        "BACA RIWAYAT DTC ECU (HUBUNGKAN FTDI)"
                    },
                )
            }

            if (diag.isBusyDtc) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            if (diag.dtcStatusMessage != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (diag.dtcs.isEmpty()) Icons.Default.CheckCircle else Icons.Default.WarningAmber,
                        contentDescription = null,
                        tint = if (diag.dtcs.isEmpty()) VerifiedEmerald else CautionAmber,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = diag.dtcStatusMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (diag.dtcs.isEmpty()) VerifiedEmerald else CautionAmber,
                    )
                }
            }

            if (diag.liveError != null) {
                Text(
                    text = diag.liveError,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))

            Text(
                text = "RIWAYAT PEMERIKSAAN DTC (${dtcLogs.size})",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(300.dp),
            ) {
                if (ecuHistoryDtcs.isNotEmpty()) {
                    items(ecuHistoryDtcs, key = { "ecu_${it.code}_${it.title}" }) { dtc ->
                        Surface(
                            color = CautionAmber.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, CautionAmber.copy(alpha = 0.55f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = "${dtc.code} • ${dtc.title}",
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = CautionAmber,
                                    )
                                    Text(
                                        text = "RIWAYAT ECU",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CautionAmber,
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = dtc.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "Solusi: ${dtc.fixHint}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = VerifiedEmerald,
                                )
                            }
                        }
                    }
                }

                if (dtcLogs.isEmpty() && ecuHistoryDtcs.isEmpty()) {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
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
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = "Belum ada catatan riwayat cek atau hapus DTC. Tekan BACA DTC atau BACA RIWAYAT DTC DARI ECU saat terhubung ke motor.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                } else {
                    items(dtcLogs, key = { it.id }) { log ->
                        val badgeColor = when (log.actionType) {
                            "DTC_CLEAR" -> VerifiedEmerald
                            "DTC_HISTORY" -> DiagnosticCyanBright
                            else -> CautionAmber
                        }
                        val badgeLabel = when (log.actionType) {
                            "DTC_CLEAR" -> "HAPUS DTC"
                            "DTC_HISTORY" -> "RIWAYAT ECU"
                            else -> "BACA DTC"
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Surface(
                                        color = badgeColor.copy(alpha = 0.2f),
                                        shape = RoundedCornerShape(6.dp),
                                    ) {
                                        Text(
                                            text = badgeLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = badgeColor,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                        )
                                    }
                                    Text(
                                        text = log.timestamp,
                                        fontFamily = JetBrainsMonoFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Text(
                                    text = "${log.modelName} (${log.chassisCode})",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = log.idTagNineDigits,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = badgeColor,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
