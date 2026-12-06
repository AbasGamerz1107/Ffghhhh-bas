package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.kline.KlineLogEntry
import com.example.kline.MotorcycleModel
import com.example.kline.VehicleBrand
import com.example.kline.VehicleCatalog
import com.example.ui.IdTagState
import com.example.ui.ScannerUiState
import com.example.ui.theme.CautionAmber
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.VerifiedEmerald

@Composable
fun ScannerScreen(
    uiState: ScannerUiState,
    recentLogs: List<KlineLogEntry>,
    onRefreshUsb: () -> Unit,
    onConnectFtdi: () -> Unit,
    onDisconnectFtdi: () -> Unit,
    onSelectBrand: (VehicleBrand) -> Unit,
    onSelectModel: (MotorcycleModel) -> Unit,
    onReadIdTag: () -> Unit,
    onRequestRenew: () -> Unit,
    onConfirmRenew: () -> Unit,
    onDismissRenew: () -> Unit,
    onCopySuccess: (String) -> Unit,
    onOpenMonitor: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val clipboard = LocalClipboardManager.current
    var openMenuBrand by remember { mutableStateOf<VehicleBrand?>(null) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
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

            if (uiState.selectedMotorcycle.brand != VehicleBrand.HONDA) {
                Surface(
                    color = CautionAmber.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, CautionAmber.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Default.Info, contentDescription = null, tint = CautionAmber)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Read/Renew 9 Digit ID Tag khusus motor Honda Keyless.",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { onSelectModel(VehicleCatalog.models.first()) }) {
                            Text("Pilih Honda")
                        }
                    }
                }
            }

            IdTagVaultCard(
                idTagState = uiState.idTagState,
                onCopyNineDigits = { digits ->
                    clipboard.setText(AnnotatedString(digits))
                    onCopySuccess("9 digit ID Tag ($digits) disalin ke clipboard")
                },
            )

            val isBusy = uiState.idTagState is IdTagState.Busy
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Button(
                    onClick = onReadIdTag,
                    enabled = !isBusy,
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp)
                        .testTag("read_id_tag_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "READ ID TAG",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }

                Button(
                    onClick = onRequestRenew,
                    enabled = !isBusy,
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp)
                        .testTag("renew_id_tag_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = MaterialTheme.colorScheme.onSecondary,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteSweep,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "RENEW ID TAG",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }

            KlineMiniActivityCard(
                recentLogs = recentLogs,
                onOpenMonitor = onOpenMonitor,
            )

            Spacer(Modifier.height(8.dp))
        }
    }

    openMenuBrand?.let { brand ->
        BrandMotorcycleMenuSheet(
            brand = brand,
            selectedMoto = uiState.selectedMotorcycle,
            onlyHondaKeyless = brand == VehicleBrand.HONDA,
            onSelect = onSelectModel,
            onDismiss = { openMenuBrand = null },
        )
    }

    if (uiState.showRenewConfirmDialog) {
        AlertDialog(
            onDismissRequest = onDismissRenew,
            icon = {
                Icon(
                    imageVector = Icons.Default.WarningAmber,
                    contentDescription = null,
                    tint = CautionAmber,
                    modifier = Modifier.size(32.dp),
                )
            },
            title = {
                Text(
                    text = "Konfirmasi Renew ID Tag ECM",
                    style = MaterialTheme.typography.titleLarge,
                )
            },
            text = {
                Text(
                    text = "Proses Renew akan menghapus dan mengosongkan 9 digit ID Tag SmartKey yang tersimpan di dalam ECM (${uiState.selectedMotorcycle.name}) hingga benar-benar kosong (9 digit blank).\n\nPastikan kabel FTDI + modul K-Line terpasang stabil dan aki motor mencukupi. Lanjutkan?",
                    style = MaterialTheme.typography.bodyLarge,
                )
            },
            confirmButton = {
                Button(
                    onClick = onConfirmRenew,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = MaterialTheme.colorScheme.onSecondary,
                    ),
                    modifier = Modifier.testTag("confirm_renew_button"),
                ) {
                    Text("Ya, Renew & Kosongkan")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = onDismissRenew,
                    modifier = Modifier.testTag("cancel_renew_button"),
                ) {
                    Text("Batal")
                }
            },
        )
    }
}

@Composable
private fun IdTagVaultCard(
    idTagState: IdTagState,
    onCopyNineDigits: (String) -> Unit,
) {
    val accentColor = when (idTagState) {
        is IdTagState.ReadSuccess -> MaterialTheme.colorScheme.primary
        is IdTagState.RenewEmptyConfirmed -> VerifiedEmerald
        is IdTagState.Error -> MaterialTheme.colorScheme.error
        is IdTagState.Busy -> CautionAmber
        is IdTagState.Idle -> MaterialTheme.colorScheme.outline
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.5.dp, accentColor.copy(alpha = 0.7f)),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp),
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_smartkey_hero_1796567465217),
                    contentDescription = "Ilustrasi koneksi SmartKey ECU",
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(0.45f),
                    contentScale = ContentScale.Crop,
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    MaterialTheme.colorScheme.surface,
                                ),
                            ),
                        ),
                )
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Key,
                            contentDescription = null,
                            tint = accentColor,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "ID TAG SMARTKEY (9 DIGIT)",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    StatusPillBadge(idTagState = idTagState, accentColor = accentColor)
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val digitsList: List<String> = when (idTagState) {
                    is IdTagState.ReadSuccess ->
                        idTagState.nineDigits.padEnd(9, '-').take(9).map { it.toString() }
                    is IdTagState.RenewEmptyConfirmed -> List(9) { "" }
                    else -> List(9) { "-" }
                }

                val isBlankConfirmed = idTagState is IdTagState.RenewEmptyConfirmed

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp)
                        .testTag("id_tag_nine_digits_box"),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    for (group in 0 until 3) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            for (offset in 0 until 3) {
                                val idx = group * 3 + offset
                                DigitCell(
                                    charText = digitsList[idx],
                                    accentColor = accentColor,
                                    isBlankCleared = isBlankConfirmed,
                                    isFilled = idTagState is IdTagState.ReadSuccess,
                                )
                            }
                        }
                        if (group < 2) {
                            Spacer(Modifier.width(10.dp))
                        }
                    }
                }

                AnimatedVisibility(
                    visible = idTagState is IdTagState.Busy,
                    enter = fadeIn(),
                    exit = fadeOut(),
                ) {
                    if (idTagState is IdTagState.Busy) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(4.dp)),
                                color = CautionAmber,
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = idTagState.statusMessage,
                                style = MaterialTheme.typography.bodyMedium,
                                color = CautionAmber,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }

                when (idTagState) {
                    is IdTagState.Idle -> {
                        Text(
                            text = "Tekan READ ID TAG untuk membaca 9 angka ID Tag SmartKey yang tersimpan di ECM, atau RENEW ID TAG untuk mengosongkan 9 angka tersebut.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }

                    is IdTagState.ReadSuccess -> {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Cocok dengan Barcode ID Tag Remote Baru & Memori ECM (${idTagState.modelName})",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "RAW ECM: ${idTagState.rawHex}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(10.dp))
                        FilledTonalButton(
                            onClick = { onCopyNineDigits(idTagState.nineDigits) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("copy_id_tag_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Default.ContentCopy,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Salin 9 Digit (${idTagState.nineDigits})")
                        }
                    }

                    is IdTagState.RenewEmptyConfirmed -> {
                        Spacer(Modifier.height(6.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = VerifiedEmerald,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (idTagState.verifiedByPostRead) {
                                    "Terverifikasi: 9 digit ID Tag pada ECM benar-benar KOSONG"
                                } else {
                                    "Perintah Renew berhasil dikirim (9 digit kosong)"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = VerifiedEmerald,
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "ECM ${idTagState.modelName} siap untuk registrasi ID Tag SmartKey baru • RAW: ${idTagState.rawHex.ifBlank { "FF FF FF FF" }}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }

                    is IdTagState.Error -> {
                        Spacer(Modifier.height(6.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ErrorOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = idTagState.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                )
                            }
                        }
                    }

                    is IdTagState.Busy -> Unit
                }
            }
        }
    }
}

@Composable
private fun DigitCell(
    charText: String,
    accentColor: Color,
    isBlankCleared: Boolean,
    isFilled: Boolean,
) {
    val bgColor = when {
        isFilled -> accentColor.copy(alpha = 0.14f)
        isBlankCleared -> VerifiedEmerald.copy(alpha = 0.08f)
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val borderColor = when {
        isFilled -> accentColor
        isBlankCleared -> VerifiedEmerald.copy(alpha = 0.65f)
        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
    }

    Box(
        modifier = Modifier
            .size(width = 31.dp, height = 46.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(bgColor)
            .border(1.5.dp, borderColor, RoundedCornerShape(8.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = charText.ifEmpty { "·" },
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 22.sp,
            color = when {
                isFilled -> MaterialTheme.colorScheme.onSurface
                isBlankCleared -> VerifiedEmerald.copy(alpha = 0.6f)
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
    }
}

@Composable
private fun StatusPillBadge(
    idTagState: IdTagState,
    accentColor: Color,
) {
    val label = when (idTagState) {
        is IdTagState.Idle -> "SIAP"
        is IdTagState.Busy -> "PROSES"
        is IdTagState.ReadSuccess -> "TERBACA"
        is IdTagState.RenewEmptyConfirmed -> "KOSONG / RENEW"
        is IdTagState.Error -> "GAGAL"
    }
    Surface(
        color = accentColor.copy(alpha = 0.2f),
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.7f)),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = accentColor,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun KlineMiniActivityCard(
    recentLogs: List<KlineLogEntry>,
    onOpenMonitor: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onOpenMonitor),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "AKTIVITAS K-LINE TERAKHIR",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "Buka Monitor ->",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Spacer(Modifier.height(8.dp))
            if (recentLogs.isEmpty()) {
                Text(
                    text = "Belum ada trafik K-Line. Hubungkan FTDI & tekan READ ID TAG.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                recentLogs.takeLast(3).forEach { entry ->
                    Text(
                        text = "${entry.timestamp}  ${entry.message}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                }
            }
        }
    }
}
