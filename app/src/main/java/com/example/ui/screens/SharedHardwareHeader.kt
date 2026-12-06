package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DirectionsBike
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.kline.MotorcycleModel
import com.example.kline.VehicleBrand
import com.example.kline.VehicleCatalog
import com.example.ui.UsbConnectionState
import com.example.ui.theme.CautionAmber
import com.example.ui.theme.CrimsonRedBright
import com.example.ui.theme.DiagnosticCyanBright
import com.example.ui.theme.VerifiedEmerald

@Composable
fun FtdiConnectionCard(
    usbState: UsbConnectionState,
    onRefreshUsb: () -> Unit,
    onConnectFtdi: () -> Unit,
    onDisconnectFtdi: () -> Unit,
) {
    val statusColor = when (usbState) {
        is UsbConnectionState.Connected -> VerifiedEmerald
        is UsbConnectionState.DeviceReady -> CautionAmber
        is UsbConnectionState.NoDeviceDetected -> MaterialTheme.colorScheme.error
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(statusColor.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Default.Usb,
                    contentDescription = "Status USB FTDI",
                    tint = statusColor,
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(statusColor),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = when (usbState) {
                            is UsbConnectionState.Connected -> "FTDI + K-Line Terhubung"
                            is UsbConnectionState.DeviceReady -> "FTDI Terdeteksi (Siap)"
                            is UsbConnectionState.NoDeviceDetected -> "FTDI OTG Belum Terpasang"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = when (usbState) {
                        is UsbConnectionState.Connected ->
                            "${usbState.chipName} • ${usbState.baudRate} bps (8N1)"
                        is UsbConnectionState.DeviceReady ->
                            "${usbState.chipName} • VID:0403 PID:${usbState.device.productId.toString(16).uppercase()}"
                        is UsbConnectionState.NoDeviceDetected ->
                            "Colokkan USB OTG FTDI (FT232R/FT231X) + Modul K-Line"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            IconButton(
                onClick = onRefreshUsb,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("refresh_usb_button"),
            ) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = "Pindai ulang USB OTG",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            when (usbState) {
                is UsbConnectionState.Connected -> {
                    OutlinedButton(
                        onClick = onDisconnectFtdi,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("connect_ftdi_button"),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.LinkOff,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Putus")
                    }
                }

                else -> {
                    FilledTonalButton(
                        onClick = onConnectFtdi,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("connect_ftdi_button"),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Text("Hubungkan")
                    }
                }
            }
        }
    }
}

@Composable
fun MotorcycleSelectorCard(
    selectedMoto: MotorcycleModel,
    onOpenBrandMenu: (VehicleBrand) -> Unit,
) {
    val isHonda = selectedMoto.brand == VehicleBrand.HONDA
    val hondaCount = remember { VehicleCatalog.models.count { it.brand == VehicleBrand.HONDA } }
    val yamahaCount = remember { VehicleCatalog.models.count { it.brand == VehicleBrand.YAMAHA } }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "PILIH MENU MOTOR (HONDA / YAMAHA)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                BrandChoiceButton(
                    title = "HONDA",
                    subtitle = if (isHonda) selectedMoto.name else "$hondaCount tipe motor Honda",
                    selected = isHonda,
                    accentColor = CrimsonRedBright,
                    onClick = { onOpenBrandMenu(VehicleBrand.HONDA) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("brand_menu_honda"),
                )
                BrandChoiceButton(
                    title = "YAMAHA",
                    subtitle = if (!isHonda) selectedMoto.name else "$yamahaCount tipe motor Yamaha",
                    selected = !isHonda,
                    accentColor = DiagnosticCyanBright,
                    onClick = { onOpenBrandMenu(VehicleBrand.YAMAHA) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("brand_menu_yamaha"),
                )
            }
        }
    }
}

@Composable
private fun BrandChoiceButton(
    title: String,
    subtitle: String,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .height(64.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        color = if (selected) accentColor.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(
            width = if (selected) 1.8.dp else 1.dp,
            color = if (selected) accentColor else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (selected) accentColor else MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(4.dp))
            Icon(
                imageVector = if (selected) Icons.Default.CheckCircle else Icons.Default.KeyboardArrowDown,
                contentDescription = "Buka menu $title",
                tint = if (selected) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrandMotorcycleMenuSheet(
    brand: VehicleBrand,
    selectedMoto: MotorcycleModel,
    onlyHondaKeyless: Boolean = false,
    onSelect: (MotorcycleModel) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by remember { mutableStateOf("") }
    val accent = if (brand == VehicleBrand.HONDA) CrimsonRedBright else DiagnosticCyanBright

    val brandModels = remember(brand, query, onlyHondaKeyless) {
        VehicleCatalog.models.filter { m ->
            val matchesBrand = m.brand == brand
            val matchesKeyless = !onlyHondaKeyless || brand != VehicleBrand.HONDA || m.supportsSmartKeyIdTag
            val q = query.trim().lowercase()
            val matchesQuery = q.isEmpty() ||
                m.name.lowercase().contains(q) ||
                m.chassisCode.lowercase().contains(q)
            matchesBrand && matchesKeyless && matchesQuery
        }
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
        ) {
            Text(
                text = "Menu Motor ${brand.label}",
                style = MaterialTheme.typography.titleLarge,
                color = accent,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (brand == VehicleBrand.HONDA) {
                    "Pilih tipe motor Honda (PGM-FI & SmartKey K-Line 10400 bps)"
                } else {
                    "Pilih tipe motor Yamaha (FI Classic 16040 bps & Euro4/5 KWP2000 10400 bps)"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(10.dp))

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = {
                    Text(
                        if (brand == VehicleBrand.HONDA) {
                            "Cari motor Honda (PCX, Vario, ADV, Scoopy, BeAT)..."
                        } else {
                            "Cari motor Yamaha (NMAX, Aerox, Lexi, Mio, Vixion)..."
                        },
                    )
                },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(10.dp))

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.height(380.dp),
            ) {
                items(brandModels, key = { it.id }) { moto ->
                    val isSelected = moto.id == selectedMoto.id
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                onSelect(moto)
                                onDismiss()
                            }
                            .testTag("model_item_${moto.id}"),
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        border = if (isSelected) {
                            BorderStroke(1.5.dp, accent)
                        } else {
                            null
                        },
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Default.DirectionsBike,
                                contentDescription = null,
                                tint = accent,
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${moto.name} (${moto.chassisCode})",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "${moto.yearRange} • ${moto.diagnosticProtocol.label}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accent,
                                )
                                Text(
                                    text = moto.ecuNote,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = "Terpilih",
                                    tint = accent,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
