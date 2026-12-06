package com.example

import android.content.Intent
import android.hardware.usb.UsbManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import com.example.ui.theme.CrimsonRedBright
import com.example.ui.theme.VerifiedEmerald
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.SmartKeyViewModel
import com.example.ui.UsbConnectionState
import com.example.ui.screens.DiagnosaScreen
import com.example.ui.screens.HistorySettingsScreen
import com.example.ui.screens.MonitorWiringScreen
import com.example.ui.screens.ScannerScreen
import com.example.ui.theme.BasuniScenTheme

private enum class AppTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
) {
    DIAGNOSA("Diagnosa", Icons.Filled.Speed, Icons.Outlined.Speed, "tab_diagnosa"),
    SMARTKEY("SmartKey", Icons.Filled.Key, Icons.Outlined.Key, "tab_smartkey"),
    MONITOR("K-Line", Icons.Filled.Terminal, Icons.Outlined.Terminal, "tab_monitor"),
    SETTINGS("Riwayat", Icons.Filled.History, Icons.Outlined.History, "tab_settings"),
}

class MainActivity : ComponentActivity() {

    private val viewModel: SmartKeyViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleUsbIntent(intent)

        setContent {
            val darkTheme by viewModel.darkTheme.collectAsStateWithLifecycle()
            BasuniScenTheme(darkTheme = darkTheme) {
                BasuniScenApp(viewModel = viewModel, darkTheme = darkTheme)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleUsbIntent(intent)
    }

    private fun handleUsbIntent(intent: Intent?) {
        if (intent?.action == UsbManager.ACTION_USB_DEVICE_ATTACHED) {
            viewModel.refreshUsbDevices()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BasuniScenApp(
    viewModel: SmartKeyViewModel,
    darkTheme: Boolean,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val logs by viewModel.klineLogs.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()

    var currentTab by rememberSaveable { mutableStateOf(AppTab.DIAGNOSA) }
    val snackbarHostState = remember { SnackbarHostState() }

    if (currentTab != AppTab.DIAGNOSA) {
        BackHandler { currentTab = AppTab.DIAGNOSA }
    }

    LaunchedEffect(uiState.snackbarMessage) {
        val msg = uiState.snackbarMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 680.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(end = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "Basuni Scen OTG",
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            val ecuConnected = uiState.isEcuConnected
                            val badgeColor = if (ecuConnected) VerifiedEmerald else CrimsonRedBright
                            Surface(
                                color = badgeColor.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.7f)),
                                modifier = Modifier.testTag("ecu_status_badge"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(badgeColor),
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = if (ecuConnected) "ECU TERHUBUNG" else "ECU TERPUTUS",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = badgeColor,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label,
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.testTag),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useRail) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label,
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.testTag),
                            )
                        }
                    }
                }

                when (currentTab) {
                    AppTab.DIAGNOSA -> DiagnosaScreen(
                        uiState = uiState,
                        history = history,
                        onRefreshUsb = viewModel::refreshUsbDevices,
                        onConnectFtdi = viewModel::connectOrRequestPermission,
                        onDisconnectFtdi = viewModel::disconnectFtdi,
                        onSelectBrand = viewModel::selectBrand,
                        onSelectMotorcycle = viewModel::selectMotorcycle,
                        onInitEcu = viewModel::initEcuConnection,
                        onStartLiveScan = viewModel::startLivePolling,
                        onStopLiveScan = viewModel::stopLivePolling,
                        onToggleLiveScan = viewModel::toggleLivePolling,
                        onResetTpsHistory = viewModel::clearTpsHistory,
                        onReadDtc = viewModel::readDtc,
                        onReadDtcHistory = viewModel::readDtcHistory,
                        onRequestClearDtc = viewModel::requestClearDtcDialog,
                        onConfirmClearDtc = viewModel::confirmClearDtc,
                        onDismissClearDtc = viewModel::dismissClearDtcDialog,
                        modifier = Modifier.weight(1f),
                    )

                    AppTab.SMARTKEY -> ScannerScreen(
                        uiState = uiState,
                        recentLogs = logs,
                        onRefreshUsb = viewModel::refreshUsbDevices,
                        onConnectFtdi = viewModel::connectOrRequestPermission,
                        onDisconnectFtdi = viewModel::disconnectFtdi,
                        onSelectBrand = viewModel::selectBrand,
                        onSelectModel = viewModel::selectMotorcycle,
                        onReadIdTag = viewModel::readIdTag,
                        onRequestRenew = viewModel::requestRenewConfirmation,
                        onConfirmRenew = viewModel::confirmAndRenewIdTag,
                        onDismissRenew = viewModel::dismissRenewDialog,
                        onCopySuccess = viewModel::showMessage,
                        onOpenMonitor = { currentTab = AppTab.MONITOR },
                        modifier = Modifier.weight(1f),
                    )

                    AppTab.MONITOR -> MonitorWiringScreen(
                        logs = logs,
                        isFtdiConnected = uiState.usbState is UsbConnectionState.Connected,
                        onClearLogs = viewModel::clearLogs,
                        onSendManualHex = viewModel::sendManualHex,
                        onCopyMessage = viewModel::showMessage,
                        modifier = Modifier.weight(1f),
                    )

                    AppTab.SETTINGS -> HistorySettingsScreen(
                        history = history,
                        settings = settings,
                        darkTheme = darkTheme,
                        onUpdateSettings = viewModel::updateSettings,
                        onToggleDarkTheme = viewModel::toggleDarkTheme,
                        onClearHistory = viewModel::clearHistory,
                        onCopyMessage = viewModel::showMessage,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}
