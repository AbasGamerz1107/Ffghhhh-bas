package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ScanHistoryRecord
import com.example.kline.DtcEntry
import com.example.kline.LiveEngineData
import com.example.kline.MotorcycleModel
import com.example.kline.VehicleBrand
import com.example.ui.DiagnosticUiState
import com.example.ui.ScannerUiState
import com.example.ui.UsbConnectionState
import com.example.ui.theme.CautionAmber
import com.example.ui.theme.CrimsonRedBright
import com.example.ui.theme.DiagnosticCyanBright
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.VerifiedEmerald
import java.util.Locale

@Composable
fun DiagnosaScreen(
    uiState: ScannerUiState,
    history: List<ScanHistoryRecord>,
    onRefreshUsb: () -> Unit,
    onConnectFtdi: () -> Unit,
    onDisconnectFtdi: () -> Unit,
    onSelectBrand: (VehicleBrand) -> Unit,
    onSelectMotorcycle: (MotorcycleModel) -> Unit,
    onInitEcu: () -> Unit,
    onStartLiveScan: () -> Unit,
    onStopLiveScan: () -> Unit,
    onToggleLiveScan: () -> Unit,
    onResetTpsHistory: () -> Unit,
    onReadDtc: () -> Unit,
    onReadDtcHistory: () -> Unit,
    onRequestClearDtc: () -> Unit,
    onConfirmClearDtc: () -> Unit,
    onDismissClearDtc: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var openMenuBrand by remember { mutableStateOf<VehicleBrand?>(null) }
    var isLiveMenuOpen by rememberSaveable { mutableStateOf(false) }
    var showTpsGraphSheet by remember { mutableStateOf(false) }
    var showDtcHistorySheet by remember { mutableStateOf(false) }
    var showIgnitionPromptDialog by remember { mutableStateOf(false) }
    val diag = uiState.diagnosticState
    val live = diag.liveData

    if (isLiveMenuOpen) {
        BackHandler {
            onStopLiveScan()
            isLiveMenuOpen = false
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!isLiveMenuOpen) {
                FtdiConnectionCard(
                    usbState = uiState.usbState,
                    onRefreshUsb = onRefreshUsb,
                    onConnectFtdi = onConnectFtdi,
                    onDisconnectFtdi = onDisconnectFtdi,
                )

                MotorcycleSelectorCard(
                    selectedMoto = uiState.selectedMotorcycle,
                    onOpenBrandMenu = { brand ->
                        onSelectBrand(brand)
                        openMenuBrand = brand
                    },
                )

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "CARA MEMBUKA MENU LIVE DATA",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "Pilih menu HONDA atau YAMAHA di atas, lalu tekan salah satu tipe motor untuk langsung membuka Menu Live Data, Grafik TPS, AFR, dan Diagnosa DTC.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                DiagnosaLandingOverview()
            } else {
                LiveMenuHeaderCard(
                    moto = uiState.selectedMotorcycle,
                    onBack = {
                        onStopLiveScan()
                        isLiveMenuOpen = false
                    },
                    onChangeMotor = { openMenuBrand = uiState.selectedMotorcycle.brand },
                )

                FtdiConnectionCard(
                    usbState = uiState.usbState,
                    onRefreshUsb = onRefreshUsb,
                    onConnectFtdi = onConnectFtdi,
                    onDisconnectFtdi = onDisconnectFtdi,
                )

                // Live Scanner Control Bar + Hubungkan ECU (Init)
                LiveScannerControlCard(
                    diag = diag,
                    isEcuConnected = uiState.isEcuConnected,
                    onInitEcu = { showIgnitionPromptDialog = true },
                    onToggleLiveScan = onToggleLiveScan,
                )

                // Primary Hero Telemetry (RPM & Live AFR)
                HeroTelemetryCard(live = live)

                // Detailed Live Sensor Grid (2 columns, TPS clickable for graph)
                LiveSensorGrid(
                    live = live,
                    tpsHistory = diag.tpsHistory,
                    onClickTpsTile = { showTpsGraphSheet = true },
                )

                // Switch & Indicator Flags Strip
                SwitchStatusStrip(live = live)

                // DTC Fault Code Reader, History & Clearer
                DtcSectionCard(
                    diag = diag,
                    dtcHistoryCount = history.count { it.actionType.startsWith("DTC_") },
                    onReadDtc = onReadDtc,
                    onCheckDtcHistory = { showDtcHistorySheet = true },
                    onRequestClearDtc = onRequestClearDtc,
                )
            }

            Spacer(Modifier.height(10.dp))
        }
    }

    openMenuBrand?.let { brand ->
        BrandMotorcycleMenuSheet(
            brand = brand,
            selectedMoto = uiState.selectedMotorcycle,
            onlyHondaKeyless = false,
            onSelect = { moto ->
                onSelectMotorcycle(moto)
                isLiveMenuOpen = true
                if (uiState.usbState is UsbConnectionState.Connected) {
                    onStartLiveScan()
                }
            },
            onDismiss = { openMenuBrand = null },
        )
    }

    if (showTpsGraphSheet) {
        TpsGraphBottomSheet(
            samples = diag.tpsHistory,
            currentPercent = live?.tpsPercent,
            currentVoltage = live?.tpsVoltage,
            isLivePolling = diag.isLivePolling,
            onToggleLiveScan = onToggleLiveScan,
            onResetGraph = onResetTpsHistory,
            onDismiss = { showTpsGraphSheet = false },
        )
    }

    if (showDtcHistorySheet) {
        RiwayatDtcBottomSheet(
            moto = uiState.selectedMotorcycle,
            diag = diag,
            history = history,
            isFtdiConnected = uiState.usbState is UsbConnectionState.Connected,
            onReadHistoryFromEcu = onReadDtcHistory,
            onDismiss = { showDtcHistorySheet = false },
        )
    }

    if (diag.showClearDtcDialog) {
        AlertDialog(
            onDismissRequest = onDismissClearDtc,
            icon = {
                Icon(
                    imageVector = Icons.Default.WarningAmber,
                    contentDescription = null,
                    tint = CautionAmber,
                )
            },
            title = { Text("Hapus Kode Kerusakan (DTC)?") },
            text = {
                Text(
                    "Semua kode kerusakan (DTC) yang tersimpan di memori ECU ${uiState.selectedMotorcycle.name} akan dihapus dan lampu MIL akan direset. Lanjutkan?",
                    style = MaterialTheme.typography.bodyLarge,
                )
            },
            confirmButton = {
                Button(
                    onClick = onConfirmClearDtc,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = MaterialTheme.colorScheme.onSecondary,
                    ),
                    modifier = Modifier.testTag("confirm_clear_dtc_button"),
                ) {
                    Text("Ya, Hapus DTC")
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissClearDtc) {
                    Text("Batal")
                }
            },
        )
    }

    if (showIgnitionPromptDialog) {
        val selectedMoto = uiState.selectedMotorcycle
        val connectorHint = if (selectedMoto.brand == VehicleBrand.HONDA) {
            "4-Pin DLC Honda"
        } else {
            "3-Pin / Euro5 DLC Yamaha"
        }
        AlertDialog(
            onDismissRequest = { showIgnitionPromptDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Default.Key,
                    contentDescription = null,
                    tint = CautionAmber,
                    modifier = Modifier.size(30.dp),
                )
            },
            title = { Text("Hidupkan Kunci Kontak (ON)") },
            text = {
                Text(
                    text = "Putar kunci kontak motor ${selectedMoto.name} (${selectedMoto.brand.label}) ke posisi ON sebelum memulai koneksi ECU.\n\nPastikan kabel FTDI OTG + Modul K-Line terpasang ke $connectorHint dengan pin K-Line dan massa (GND) terhubung baik.",
                    style = MaterialTheme.typography.bodyLarge,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showIgnitionPromptDialog = false
                        onInitEcu()
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("confirm_init_ecu_button"),
                ) {
                    Text("Kontak ON • Hubungkan")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showIgnitionPromptDialog = false },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("cancel_init_ecu_button"),
                ) {
                    Text("Batal")
                }
            },
        )
    }
}

@Composable
private fun DiagnosaLandingOverview() {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "FITUR UTAMA SCANNER BASUNI SCEN OTG",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    LandingFeatureTile(
                        icon = Icons.Default.Speed,
                        title = "RPM & Live AFR",
                        desc = "Pantau putaran mesin & campuran bahan bakar real-time",
                        tint = DiagnosticCyanBright,
                        modifier = Modifier.weight(1f),
                    )
                    LandingFeatureTile(
                        icon = Icons.Default.ShowChart,
                        title = "Grafik TPS Live",
                        desc = "Ketuk kartu Bukaan Gas (TPS) untuk grafik osiloskop",
                        tint = VerifiedEmerald,
                        modifier = Modifier.weight(1f),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    LandingFeatureTile(
                        icon = Icons.Default.Search,
                        title = "Baca, Hapus & Riwayat DTC",
                        desc = "Cek kode aktif, riwayat DTC ECU & kamus MIL Honda/Yamaha",
                        tint = CautionAmber,
                        modifier = Modifier.weight(1f),
                    )
                    LandingFeatureTile(
                        icon = Icons.Default.Tune,
                        title = "Sensor Lengkap",
                        desc = "ECT/EOT, MAP, Injektor, Pengapian, IAT, O2, ISC & Aki",
                        tint = CrimsonRedBright,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "LANGKAH PERSIAPAN KONEKSI K-LINE",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                PreparationStepRow(
                    number = "1",
                    text = "Sambungkan kabel USB OTG FTDI + Modul K-Line lalu tekan Hubungkan.",
                )
                PreparationStepRow(
                    number = "2",
                    text = "Colokkan konektor DLC motor (4-pin Honda / 3-pin atau OBD Yamaha) dan putar Kontak ON.",
                )
                PreparationStepRow(
                    number = "3",
                    text = "Pilih merek HONDA atau YAMAHA, pilih tipe motor, lalu tekan HUBUNGKAN ECU.",
                )
            }
        }
    }
}

@Composable
private fun LandingFeatureTile(
    icon: ImageVector,
    title: String,
    desc: String,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.35f)),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(tint.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(18.dp),
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = desc,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun PreparationStepRow(
    number: String,
    text: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = number,
                fontFamily = JetBrainsMonoFamily,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun LiveMenuHeaderCard(
    moto: MotorcycleModel,
    onBack: () -> Unit,
    onChangeMotor: () -> Unit,
) {
    val accent = if (moto.brand == VehicleBrand.HONDA) CrimsonRedBright else DiagnosticCyanBright
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("live_data_menu_header"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.5.dp, accent.copy(alpha = 0.65f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("back_to_brand_menu_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Kembali ke menu merek",
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = accent.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(6.dp),
                    ) {
                        Text(
                            text = "LIVE DATA ${moto.brand.label.uppercase()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = moto.chassisCode,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = moto.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            TextButton(onClick = onChangeMotor) {
                Text("Ganti Motor")
            }
        }
    }
}

@Composable
private fun LiveScannerControlCard(
    diag: DiagnosticUiState,
    isEcuConnected: Boolean,
    onInitEcu: () -> Unit,
    onToggleLiveScan: () -> Unit,
) {
    val activeColor = when {
        diag.isLivePolling -> VerifiedEmerald
        isEcuConnected -> VerifiedEmerald
        else -> MaterialTheme.colorScheme.primary
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, activeColor.copy(alpha = 0.55f)),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column {
                Text(
                    text = "LIVE DATA SCANNER & ECU INIT",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = diag.liveStatusMessage ?: if (isEcuConnected) {
                        "ECU terhubung. Tekan MULAI LIVE untuk membaca sensor."
                    } else {
                        "Hidupkan Kunci Kontak (ON), lalu tekan HUBUNGKAN ECU untuk inisialisasi K-Line."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (diag.isLivePolling || isEcuConnected) {
                        VerifiedEmerald
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onInitEcu,
                    enabled = !diag.isInitializingEcu && !diag.isLivePolling,
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("init_ecu_button"),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(
                        1.5.dp,
                        if (isEcuConnected) VerifiedEmerald else MaterialTheme.colorScheme.primary,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Default.Bolt,
                        contentDescription = null,
                        tint = if (isEcuConnected) VerifiedEmerald else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (diag.isInitializingEcu) "INIT..." else "HUBUNGKAN ECU",
                        color = if (isEcuConnected) VerifiedEmerald else MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Button(
                    onClick = onToggleLiveScan,
                    enabled = !diag.isInitializingEcu,
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("toggle_live_scan_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (diag.isLivePolling) CrimsonRedBright else MaterialTheme.colorScheme.primary,
                    ),
                ) {
                    Icon(
                        imageVector = if (diag.isLivePolling) Icons.Default.Stop else Icons.Default.PlayArrow,
                        contentDescription = null,
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (diag.isLivePolling) "STOP LIVE" else "MULAI LIVE",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (diag.isLivePolling || diag.isInitializingEcu) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(4.dp)),
                    color = if (diag.isInitializingEcu) CautionAmber else VerifiedEmerald,
                )
            }

            if (diag.liveError != null) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            imageVector = Icons.Default.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = diag.liveError,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroTelemetryCard(live: LiveEngineData?) {
    val rpmValue = live?.rpm
    val afrValue = live?.afrRatio
    val rpmFraction = ((rpmValue ?: 0) / 11000f).coerceIn(0f, 1f)
    // AFR gauge maps 10.5 (Rich) .. 19.0 (Lean), ideal 14.7 near center
    val afrFraction = afrValue?.let { ((it - 10.5) / 8.5).toFloat().coerceIn(0f, 1f) } ?: 0f
    val afrColor = when {
        afrValue == null -> MaterialTheme.colorScheme.onSurfaceVariant
        afrValue < 13.8 -> CautionAmber
        afrValue > 15.3 -> CrimsonRedBright
        else -> VerifiedEmerald
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Column {
                    Text(
                        text = "PUTARAN MESIN (RPM)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = rpmValue?.toString() ?: "--",
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 36.sp,
                            color = DiagnosticCyanBright,
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "rpm",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 6.dp),
                        )
                    }
                }
                Column(
                    horizontalAlignment = Alignment.End,
                    modifier = Modifier.testTag("live_afr_card"),
                ) {
                    Text(
                        text = "LIVE AFR (CAMPURAN)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = afrValue?.let { String.format(Locale.US, "%.1f", it) } ?: "--",
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 30.sp,
                            color = afrColor,
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = ":1",
                            fontFamily = JetBrainsMonoFamily,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 5.dp),
                        )
                    }
                    Text(
                        text = live?.afrCondition ?: "O2: ${live?.o2Voltage?.let { String.format(Locale.US, "%.2f V", it) } ?: "-- V"}",
                        fontFamily = JetBrainsMonoFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = afrColor,
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                LinearProgressIndicator(
                    progress = { rpmFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = if ((rpmValue ?: 0) > 8500) CrimsonRedBright else DiagnosticCyanBright,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                )
                LinearProgressIndicator(
                    progress = { afrFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = afrColor,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun LiveSensorGrid(
    live: LiveEngineData?,
    tpsHistory: List<com.example.ui.TpsSample>,
    onClickTpsTile: () -> Unit,
) {
    val battColor = when {
        live?.batteryVoltage == null -> MaterialTheme.colorScheme.onSurface
        live.batteryVoltage < 11.8 || live.batteryVoltage > 15.2 -> CautionAmber
        else -> VerifiedEmerald
    }
    val ectColor = when {
        live?.ectCelsius == null -> MaterialTheme.colorScheme.onSurface
        live.ectCelsius >= 108 -> CrimsonRedBright
        else -> MaterialTheme.colorScheme.primary
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            TpsInteractiveTile(
                live = live,
                tpsHistory = tpsHistory,
                onClick = onClickTpsTile,
                modifier = Modifier.weight(1f),
            )
            SensorTile(
                icon = Icons.Default.BatteryChargingFull,
                label = "Tegangan Aki",
                value = live?.batteryVoltage?.let { String.format(Locale.US, "%.1f V", it) } ?: "-- V",
                valueColor = battColor,
                modifier = Modifier.weight(1f),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SensorTile(
                icon = Icons.Default.Thermostat,
                label = "Suhu Mesin (ECT/EOT)",
                value = live?.ectCelsius?.let { "$it °C" } ?: "-- °C",
                valueColor = ectColor,
                modifier = Modifier.weight(1f),
            )
            SensorTile(
                icon = Icons.Default.Speed,
                label = "Tekanan Udara (MAP)",
                value = live?.mapKpa?.let { "$it kPa" } ?: "-- kPa",
                valueColor = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SensorTile(
                icon = Icons.Default.Tune,
                label = "Durasi Injektor",
                value = live?.injectorMs?.let { String.format(Locale.US, "%.2f ms", it) } ?: "-- ms",
                valueColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
            )
            SensorTile(
                icon = Icons.Default.Tune,
                label = "Timing Pengapian",
                value = live?.ignitionAdvanceDeg?.let { String.format(Locale.US, "%.1f°", it) } ?: "-- °",
                valueColor = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SensorTile(
                icon = Icons.Default.Thermostat,
                label = "Suhu Udara Masuk (IAT)",
                value = live?.iatCelsius?.let { "$it °C" } ?: "-- °C",
                valueColor = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            SensorTile(
                icon = Icons.Default.Tune,
                label = "Sensor O2",
                value = live?.o2Voltage?.let { String.format(Locale.US, "%.2f V", it) } ?: "-- V",
                valueColor = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SensorTile(
                icon = Icons.Default.Tune,
                label = "Katup ISC / IACV",
                value = live?.iscValue?.let { "$it step" } ?: "-- step",
                valueColor = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            SensorTile(
                icon = Icons.Default.Speed,
                label = "Kecepatan (VSS)",
                value = live?.speedKmh?.let { "$it km/h" } ?: "-- km/h",
                valueColor = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun TpsInteractiveTile(
    live: LiveEngineData?,
    tpsHistory: List<com.example.ui.TpsSample>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("tps_tile_button"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, VerifiedEmerald.copy(alpha = 0.55f)),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.ShowChart,
                        contentDescription = null,
                        tint = VerifiedEmerald,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "Bukaan Gas (TPS)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (live?.tpsPercent != null) {
                    String.format(Locale.US, "%.1f%% / %.2fV", live.tpsPercent, live.tpsVoltage ?: 0.0)
                } else {
                    "-- % / -- V"
                },
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp,
                color = VerifiedEmerald,
            )
            Spacer(Modifier.height(6.dp))
            TpsMiniSparkline(
                samples = tpsHistory,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(20.dp),
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "Ketuk untuk grafik ->",
                style = MaterialTheme.typography.labelSmall,
                color = VerifiedEmerald,
            )
        }
    }
}

@Composable
private fun SensorTile(
    icon: ImageVector,
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = value,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = valueColor,
            )
        }
    }
}

@Composable
private fun SwitchStatusStrip(live: LiveEngineData?) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            StatusChip(
                label = "Lampu MIL",
                status = when (live?.milOn) {
                    true -> "NYALA"
                    false -> "MATI"
                    null -> "--"
                },
                highlightAlert = live?.milOn == true,
            )
            StatusChip(
                label = "Standar Samping",
                status = when (live?.sideStandDown) {
                    true -> "TURUN"
                    false -> "NAIK"
                    null -> "--"
                },
                highlightAlert = live?.sideStandDown == true,
            )
            StatusChip(
                label = "Sensor Jatuh",
                status = when (live?.bankAngleTripped) {
                    true -> "AKTIF"
                    false -> "NORMAL"
                    null -> "--"
                },
                highlightAlert = live?.bankAngleTripped == true,
            )
        }
    }
}

@Composable
private fun StatusChip(
    label: String,
    status: String,
    highlightAlert: Boolean,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = status,
            fontFamily = JetBrainsMonoFamily,
            style = MaterialTheme.typography.labelMedium,
            color = if (highlightAlert) CautionAmber else MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun DtcSectionCard(
    diag: DiagnosticUiState,
    dtcHistoryCount: Int,
    onReadDtc: () -> Unit,
    onCheckDtcHistory: () -> Unit,
    onRequestClearDtc: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "KODE KERUSAKAN ECU (DTC)",
                style = MaterialTheme.typography.titleMedium,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = onReadDtc,
                    enabled = !diag.isBusyDtc,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("read_dtc_button"),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("BACA DTC")
                }

                OutlinedButton(
                    onClick = onRequestClearDtc,
                    enabled = !diag.isBusyDtc,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("clear_dtc_button"),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("HAPUS DTC")
                }
            }

            OutlinedButton(
                onClick = onCheckDtcHistory,
                enabled = !diag.isBusyDtc,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("check_dtc_history_button"),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, DiagnosticCyanBright.copy(alpha = 0.65f)),
            ) {
                Icon(
                    imageVector = Icons.Default.History,
                    contentDescription = null,
                    tint = DiagnosticCyanBright,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (dtcHistoryCount > 0) {
                        "CEK RIWAYAT DTC ($dtcHistoryCount)"
                    } else {
                        "CEK RIWAYAT DTC"
                    },
                    color = DiagnosticCyanBright,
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

            diag.dtcs.forEach { dtc ->
                DtcItemCard(dtc = dtc)
            }
        }
    }
}

@Composable
private fun DtcItemCard(dtc: DtcEntry) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, CautionAmber.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    color = CautionAmber.copy(alpha = 0.2f),
                    shape = RoundedCornerShape(6.dp),
                ) {
                    Text(
                        text = dtc.code,
                        fontFamily = JetBrainsMonoFamily,
                        style = MaterialTheme.typography.labelMedium,
                        color = CautionAmber,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
                Text(
                    text = if (dtc.isHistory) "RIWAYAT" else "AKTIF",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (dtc.isHistory) MaterialTheme.colorScheme.onSurfaceVariant else CrimsonRedBright,
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = dtc.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = dtc.description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Saran Perbaikan: ${dtc.fixHint}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}
