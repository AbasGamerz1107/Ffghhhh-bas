package com.example.ui

import android.app.Application
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ScanHistoryRecord
import com.example.data.SettingsRepository
import com.example.kline.DtcEntry
import com.example.kline.DtcReadResult
import com.example.kline.HondaKeylessModel
import com.example.kline.HondaModelCatalog
import com.example.kline.KlineLogEntry
import com.example.kline.KlineSessionManager
import com.example.kline.KlineSettings
import com.example.kline.LiveEngineData
import com.example.kline.LivePollResult
import com.example.kline.LogDirection
import com.example.kline.MotorcycleModel
import com.example.kline.ReadOperationResult
import com.example.kline.RenewOperationResult
import com.example.kline.VehicleBrand
import com.example.kline.VehicleCatalog
import com.example.kline.toHexString
import com.example.usb.FtdiUsbDriver
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed interface UsbConnectionState {
    data object NoDeviceDetected : UsbConnectionState
    data class DeviceReady(
        val device: UsbDevice,
        val chipName: String,
        val hasPermission: Boolean,
    ) : UsbConnectionState

    data class Connected(
        val device: UsbDevice,
        val chipName: String,
        val baudRate: Int,
    ) : UsbConnectionState
}

sealed interface IdTagState {
    data object Idle : IdTagState
    data class Busy(val statusMessage: String) : IdTagState
    data class ReadSuccess(
        val nineDigits: String,
        val modelName: String,
        val rawHex: String,
        val commandHex: String,
        val timestamp: String,
    ) : IdTagState

    data class RenewEmptyConfirmed(
        val modelName: String,
        val rawHex: String,
        val verifiedByPostRead: Boolean,
        val timestamp: String,
    ) : IdTagState

    data class Error(val message: String) : IdTagState
}

data class TpsSample(
    val percent: Double,
    val voltage: Double,
    val timestamp: String,
)

data class DiagnosticUiState(
    val isLivePolling: Boolean = false,
    val isInitializingEcu: Boolean = false,
    val liveData: LiveEngineData? = null,
    val tpsHistory: List<TpsSample> = emptyList(),
    val liveStatusMessage: String? = null,
    val liveError: String? = null,
    val dtcs: List<DtcEntry> = emptyList(),
    val dtcStatusMessage: String? = null,
    val isBusyDtc: Boolean = false,
    val showClearDtcDialog: Boolean = false,
)

data class ScannerUiState(
    val usbState: UsbConnectionState = UsbConnectionState.NoDeviceDetected,
    val isEcuConnected: Boolean = false,
    val idTagState: IdTagState = IdTagState.Idle,
    val selectedMotorcycle: MotorcycleModel = VehicleCatalog.models.first(),
    val diagnosticState: DiagnosticUiState = DiagnosticUiState(),
    val showRenewConfirmDialog: Boolean = false,
    val snackbarMessage: String? = null,
)

class SmartKeyViewModel(application: Application) : AndroidViewModel(application) {

    companion object {
        const val ACTION_USB_PERMISSION = "com.aistudio.hondascan.klinez.USB_PERMISSION"
    }

    private val usbManager = application.getSystemService(Context.USB_SERVICE) as UsbManager
    private val ftdiDriver = FtdiUsbDriver(usbManager)
    private val klineSession = KlineSessionManager(ftdiDriver)
    private val settingsRepo = SettingsRepository(application)

    private val _uiState = MutableStateFlow(ScannerUiState())
    val uiState: StateFlow<ScannerUiState> = _uiState.asStateFlow()

    val klineLogs: StateFlow<List<KlineLogEntry>> = klineSession.logs

    val settings: StateFlow<KlineSettings> = settingsRepo.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = KlineSettings(),
    )

    val darkTheme: StateFlow<Boolean> = settingsRepo.darkThemeFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = true,
    )

    val history: StateFlow<List<ScanHistoryRecord>> = settingsRepo.historyFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = emptyList(),
    )

    private var pendingConnectAfterPermission: UsbDevice? = null
    private var livePollingJob: Job? = null
    private val historyTimeFormat = SimpleDateFormat("dd MMM HH:mm:ss", Locale.getDefault())

    private val usbReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                ACTION_USB_PERMISSION -> {
                    val device = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        intent.getParcelableExtra(UsbManager.EXTRA_DEVICE, UsbDevice::class.java)
                    } else {
                        @Suppress("DEPRECATION")
                        intent.getParcelableExtra(UsbManager.EXTRA_DEVICE)
                    }
                    val granted = intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false)
                    if (granted && device != null) {
                        klineSession.appendLog(
                            LogDirection.SUCCESS,
                            "Izin USB OTG diberikan untuk ${FtdiUsbDriver.chipNameForProductId(device.productId)}",
                        )
                        if (pendingConnectAfterPermission?.deviceId == device.deviceId) {
                            pendingConnectAfterPermission = null
                            openFtdiDevice(device)
                        } else {
                            refreshUsbDevices()
                        }
                    } else {
                        pendingConnectAfterPermission = null
                        _uiState.update {
                            it.copy(snackbarMessage = "Izin USB OTG ditolak. Ketuk Hubungkan lagi untuk mengizinkan.")
                        }
                        refreshUsbDevices()
                    }
                }

                UsbManager.ACTION_USB_DEVICE_ATTACHED -> {
                    klineSession.appendLog(LogDirection.INFO, "Perangkat USB OTG terpasang")
                    refreshUsbDevices()
                }

                UsbManager.ACTION_USB_DEVICE_DETACHED -> {
                    val detached = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        intent.getParcelableExtra(UsbManager.EXTRA_DEVICE, UsbDevice::class.java)
                    } else {
                        @Suppress("DEPRECATION")
                        intent.getParcelableExtra(UsbManager.EXTRA_DEVICE)
                    }
                    if (detached != null && ftdiDriver.connectedDevice()?.deviceId == detached.deviceId) {
                        stopLivePolling()
                        ftdiDriver.close()
                        klineSession.resetDiagnosticSession()
                        _uiState.update { it.copy(isEcuConnected = false) }
                        klineSession.appendLog(LogDirection.ERROR, "Kabel USB OTG FTDI dilepas.")
                    }
                    refreshUsbDevices()
                }
            }
        }
    }

    init {
        val filter = IntentFilter().apply {
            addAction(ACTION_USB_PERMISSION)
            addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
            addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
        }
        ContextCompat.registerReceiver(
            application,
            usbReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )

        viewModelScope.launch {
            settingsRepo.settingsFlow.collect { saved ->
                val moto = VehicleCatalog.findById(saved.selectedModelId)
                _uiState.update { it.copy(selectedMotorcycle = moto) }
            }
        }
        refreshUsbDevices()
    }

    fun refreshUsbDevices() {
        val currentConnected = ftdiDriver.connectedDevice()
        if (ftdiDriver.isOpen && currentConnected != null) {
            _uiState.update {
                it.copy(
                    usbState = UsbConnectionState.Connected(
                        device = currentConnected,
                        chipName = FtdiUsbDriver.chipNameForProductId(currentConnected.productId),
                        baudRate = _uiState.value.selectedMotorcycle.diagnosticProtocol.defaultBaudRate,
                    ),
                )
            }
            return
        }

        val devices = ftdiDriver.scanFtdiDevices()
        val first = devices.firstOrNull()
        if (first == null) {
            _uiState.update { it.copy(usbState = UsbConnectionState.NoDeviceDetected) }
        } else {
            _uiState.update {
                it.copy(
                    usbState = UsbConnectionState.DeviceReady(
                        device = first,
                        chipName = FtdiUsbDriver.chipNameForProductId(first.productId),
                        hasPermission = usbManager.hasPermission(first),
                    ),
                )
            }
        }
    }

    fun connectOrRequestPermission() {
        val devices = ftdiDriver.scanFtdiDevices()
        val device = devices.firstOrNull()
        if (device == null) {
            _uiState.update {
                it.copy(
                    usbState = UsbConnectionState.NoDeviceDetected,
                    snackbarMessage = "Adapter FTDI tidak terdeteksi. Pastikan kabel OTG & FTDI VID 0403 terpasang.",
                )
            }
            return
        }

        if (usbManager.hasPermission(device)) {
            openFtdiDevice(device)
        } else {
            pendingConnectAfterPermission = device
            val intent = Intent(ACTION_USB_PERMISSION).setPackage(getApplication<Application>().packageName)
            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            } else {
                PendingIntent.FLAG_UPDATE_CURRENT
            }
            val pi = PendingIntent.getBroadcast(getApplication(), 0, intent, flags)
            usbManager.requestPermission(device, pi)
            klineSession.appendLog(LogDirection.INFO, "Meminta izin akses USB OTG ke sistem Android...")
        }
    }

    private fun openFtdiDevice(device: UsbDevice) {
        val currentSettings = settings.value
        val activeBaud = _uiState.value.selectedMotorcycle.diagnosticProtocol.defaultBaudRate
        try {
            ftdiDriver.open(
                device = device,
                baudRate = activeBaud,
                enableDtrRts = currentSettings.dtrRtsPowerEnabled,
            )
            klineSession.resetDiagnosticSession()
            val chipName = FtdiUsbDriver.chipNameForProductId(device.productId)
            klineSession.appendLog(
                LogDirection.SUCCESS,
                "Terhubung ke $chipName @ $activeBaud bps (DTR/RTS=${currentSettings.dtrRtsPowerEnabled})",
            )
            _uiState.update {
                it.copy(
                    usbState = UsbConnectionState.Connected(device, chipName, activeBaud),
                    snackbarMessage = "FTDI terhubung ($chipName • $activeBaud bps)",
                )
            }
        } catch (e: Exception) {
            klineSession.appendLog(LogDirection.ERROR, "Gagal membuka FTDI: ${e.message}")
            _uiState.update {
                it.copy(snackbarMessage = "Gagal membuka FTDI: ${e.message}")
            }
            refreshUsbDevices()
        }
    }

    fun disconnectFtdi() {
        stopLivePolling()
        ftdiDriver.close()
        klineSession.resetDiagnosticSession()
        klineSession.appendLog(LogDirection.INFO, "Koneksi FTDI diputuskan.")
        _uiState.update {
            it.copy(
                isEcuConnected = false,
                snackbarMessage = "Koneksi FTDI diputuskan.",
            )
        }
        refreshUsbDevices()
    }

    private var lastHondaModelId: String = VehicleCatalog.models.first { it.brand == VehicleBrand.HONDA }.id
    private var lastYamahaModelId: String = VehicleCatalog.models.first { it.brand == VehicleBrand.YAMAHA }.id

    fun selectBrand(brand: VehicleBrand) {
        val targetId = if (brand == VehicleBrand.HONDA) lastHondaModelId else lastYamahaModelId
        selectMotorcycle(VehicleCatalog.findById(targetId))
    }

    fun selectMotorcycle(moto: MotorcycleModel) {
        if (moto.brand == VehicleBrand.HONDA) {
            lastHondaModelId = moto.id
        } else {
            lastYamahaModelId = moto.id
        }
        stopLivePolling()
        klineSession.resetDiagnosticSession()
        _uiState.update {
            it.copy(
                isEcuConnected = false,
                selectedMotorcycle = moto,
                diagnosticState = DiagnosticUiState(),
            )
        }
        viewModelScope.launch {
            settingsRepo.updateSettings {
                it.copy(
                    selectedModelId = moto.id,
                    baudRate = moto.diagnosticProtocol.defaultBaudRate,
                )
            }
        }
        refreshUsbDevices()
    }

    // === LIVE SCANNER DIAGNOSA (HONDA & YAMAHA) ===

    fun initEcuConnection() {
        if (_uiState.value.diagnosticState.isInitializingEcu) return
        stopLivePolling()
        val moto = _uiState.value.selectedMotorcycle
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    diagnosticState = it.diagnosticState.copy(
                        isInitializingEcu = true,
                        liveError = null,
                        liveStatusMessage = "Hidupkan Kunci Kontak ON • Mengirim pulsa ECU Init K-Line ke ${moto.name}...",
                    ),
                )
            }
            val result = klineSession.initializeEcuConnection(moto, settings.value)
            result.onSuccess { proto ->
                _uiState.update {
                    it.copy(
                        isEcuConnected = true,
                        diagnosticState = it.diagnosticState.copy(
                            isInitializingEcu = false,
                            liveError = null,
                            liveStatusMessage = "ECU Terhubung • ${proto.label}",
                        ),
                        snackbarMessage = "ECU ${moto.name} terhubung (${proto.label})",
                    )
                }
            }.onFailure { err ->
                val msg = err.message ?: "ECU tidak merespon Init K-Line."
                _uiState.update {
                    it.copy(
                        isEcuConnected = false,
                        diagnosticState = it.diagnosticState.copy(
                            isInitializingEcu = false,
                            liveError = msg,
                            liveStatusMessage = null,
                        ),
                        snackbarMessage = msg,
                    )
                }
            }
        }
    }

    fun toggleLivePolling() {
        if (_uiState.value.diagnosticState.isLivePolling) {
            stopLivePolling()
        } else {
            startLivePolling()
        }
    }

    fun startLivePolling() {
        if (!ftdiDriver.isOpen) {
            _uiState.update {
                it.copy(
                    diagnosticState = it.diagnosticState.copy(
                        isLivePolling = false,
                        liveError = "FTDI OTG belum terhubung. Hubungkan kabel USB OTG FTDI + Modul K-Line terlebih dahulu.",
                    ),
                )
            }
            return
        }

        livePollingJob?.cancel()
        val moto = _uiState.value.selectedMotorcycle
        _uiState.update {
            it.copy(
                diagnosticState = it.diagnosticState.copy(
                    isLivePolling = true,
                    liveError = null,
                    liveStatusMessage = "Menginisialisasi K-Line ${moto.brand.label}...",
                ),
            )
        }

        livePollingJob = viewModelScope.launch {
            while (isActive) {
                val res = klineSession.pollLiveEngineData(moto, settings.value)
                when (res) {
                    is LivePollResult.Success -> {
                        _uiState.update { state ->
                            val newSample = res.data.tpsPercent?.let { pct ->
                                TpsSample(
                                    percent = pct,
                                    voltage = res.data.tpsVoltage ?: 0.0,
                                    timestamp = res.data.timestamp,
                                )
                            }
                            val nextHistory = if (newSample != null) {
                                (state.diagnosticState.tpsHistory + newSample).takeLast(60)
                            } else {
                                state.diagnosticState.tpsHistory
                            }
                            state.copy(
                                isEcuConnected = true,
                                diagnosticState = state.diagnosticState.copy(
                                    isLivePolling = true,
                                    liveData = res.data,
                                    tpsHistory = nextHistory,
                                    liveError = null,
                                    liveStatusMessage = "Live Aktif • ${res.data.protocolLabel} (${res.data.timestamp})",
                                ),
                            )
                        }
                    }

                    is LivePollResult.Error -> {
                        _uiState.update {
                            it.copy(
                                isEcuConnected = false,
                                diagnosticState = it.diagnosticState.copy(
                                    isLivePolling = false,
                                    liveError = res.message,
                                    liveStatusMessage = null,
                                ),
                            )
                        }
                        break
                    }
                }
                delay(140L)
            }
        }
    }

    fun stopLivePolling() {
        livePollingJob?.cancel()
        livePollingJob = null
        _uiState.update {
            it.copy(
                diagnosticState = it.diagnosticState.copy(
                    isLivePolling = false,
                    liveStatusMessage = if (it.diagnosticState.liveData != null) {
                        "Live Scanner dijeda"
                    } else {
                        null
                    },
                ),
            )
        }
    }

    fun clearTpsHistory() {
        _uiState.update {
            it.copy(
                diagnosticState = it.diagnosticState.copy(tpsHistory = emptyList()),
            )
        }
    }

    fun readDtc() {
        stopLivePolling()
        val moto = _uiState.value.selectedMotorcycle
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    diagnosticState = it.diagnosticState.copy(
                        isBusyDtc = true,
                        dtcStatusMessage = "Membaca kode kerusakan (DTC) dari ECU ${moto.brand.label}...",
                        liveError = null,
                    ),
                )
            }
            when (val res = klineSession.readDtcCodes(moto, settings.value)) {
                is DtcReadResult.Success -> {
                    val statusMsg = if (res.dtcs.isEmpty()) {
                        "Tidak ada kode kerusakan (DTC Bersih / Normal)"
                    } else {
                        "Ditemukan ${res.dtcs.size} kode kerusakan pada ECU"
                    }
                    _uiState.update {
                        it.copy(
                            isEcuConnected = true,
                            diagnosticState = it.diagnosticState.copy(
                                isBusyDtc = false,
                                dtcs = res.dtcs,
                                dtcStatusMessage = statusMsg,
                            ),
                            snackbarMessage = statusMsg,
                        )
                    }
                    val ts = historyTimeFormat.format(Date())
                    val dtcSummary = if (res.dtcs.isEmpty()) {
                        "DTC Bersih / Normal"
                    } else {
                        res.dtcs.joinToString(", ") { d ->
                            val tag = if (d.isHistory) "Riwayat" else "Aktif"
                            "${d.code} ($tag)"
                        }
                    }
                    settingsRepo.appendHistory(
                        ScanHistoryRecord(
                            id = System.currentTimeMillis(),
                            timestamp = ts,
                            modelName = moto.name,
                            chassisCode = moto.chassisCode,
                            actionType = "DTC_READ",
                            idTagNineDigits = dtcSummary,
                            rawHex = "${moto.brand.label} • ${res.dtcs.size} kode",
                        ),
                    )
                }

                is DtcReadResult.Error -> {
                    _uiState.update {
                        it.copy(
                            diagnosticState = it.diagnosticState.copy(
                                isBusyDtc = false,
                                dtcStatusMessage = null,
                                liveError = res.message,
                            ),
                        )
                    }
                }
            }
        }
    }

    fun readDtcHistory() {
        stopLivePolling()
        val moto = _uiState.value.selectedMotorcycle
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    diagnosticState = it.diagnosticState.copy(
                        isBusyDtc = true,
                        dtcStatusMessage = "Mengecek riwayat kode kerusakan (History DTC) di memori ECU ${moto.brand.label}...",
                        liveError = null,
                    ),
                )
            }
            when (val res = klineSession.readHistoryDtcCodes(moto, settings.value)) {
                is DtcReadResult.Success -> {
                    val statusMsg = if (res.dtcs.isEmpty()) {
                        "Riwayat DTC pada memori ECU ${moto.brand.label} kosong / bersih."
                    } else {
                        "Ditemukan ${res.dtcs.size} riwayat kode kerusakan tersimpan di ECU."
                    }
                    _uiState.update {
                        it.copy(
                            isEcuConnected = true,
                            diagnosticState = it.diagnosticState.copy(
                                isBusyDtc = false,
                                dtcs = res.dtcs,
                                dtcStatusMessage = statusMsg,
                            ),
                            snackbarMessage = statusMsg,
                        )
                    }
                    val ts = historyTimeFormat.format(Date())
                    val dtcSummary = if (res.dtcs.isEmpty()) {
                        "Riwayat ECU Kosong / Bersih"
                    } else {
                        res.dtcs.joinToString(", ") { "${it.code} (${it.title})" }
                    }
                    settingsRepo.appendHistory(
                        ScanHistoryRecord(
                            id = System.currentTimeMillis(),
                            timestamp = ts,
                            modelName = moto.name,
                            chassisCode = moto.chassisCode,
                            actionType = "DTC_HISTORY",
                            idTagNineDigits = dtcSummary,
                            rawHex = "${moto.brand.label} • Cek Riwayat ECU",
                        ),
                    )
                }

                is DtcReadResult.Error -> {
                    _uiState.update {
                        it.copy(
                            diagnosticState = it.diagnosticState.copy(
                                isBusyDtc = false,
                                dtcStatusMessage = null,
                                liveError = res.message,
                            ),
                        )
                    }
                }
            }
        }
    }

    fun requestClearDtcDialog() {
        _uiState.update {
            it.copy(diagnosticState = it.diagnosticState.copy(showClearDtcDialog = true))
        }
    }

    fun dismissClearDtcDialog() {
        _uiState.update {
            it.copy(diagnosticState = it.diagnosticState.copy(showClearDtcDialog = false))
        }
    }

    fun confirmClearDtc() {
        stopLivePolling()
        _uiState.update {
            it.copy(
                diagnosticState = it.diagnosticState.copy(
                    showClearDtcDialog = false,
                    isBusyDtc = true,
                    dtcStatusMessage = "Menghapus kode DTC pada memori ECU...",
                ),
            )
        }
        val moto = _uiState.value.selectedMotorcycle
        viewModelScope.launch {
            val res = klineSession.clearDtcCodes(moto, settings.value)
            res.onSuccess { msg ->
                _uiState.update {
                    it.copy(
                        isEcuConnected = true,
                        diagnosticState = it.diagnosticState.copy(
                            isBusyDtc = false,
                            dtcs = emptyList(),
                            dtcStatusMessage = msg,
                        ),
                        snackbarMessage = msg,
                    )
                }
                val ts = historyTimeFormat.format(Date())
                settingsRepo.appendHistory(
                    ScanHistoryRecord(
                        id = System.currentTimeMillis(),
                        timestamp = ts,
                        modelName = moto.name,
                        chassisCode = moto.chassisCode,
                        actionType = "DTC_CLEAR",
                        idTagNineDigits = "Memori DTC Direset / MIL Mati",
                        rawHex = "${moto.brand.label} • Clear DTC",
                    ),
                )
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        diagnosticState = it.diagnosticState.copy(
                            isBusyDtc = false,
                            dtcStatusMessage = null,
                            liveError = err.message ?: "Gagal menghapus DTC",
                        ),
                    )
                }
            }
        }
    }

    // === HONDA SMARTKEY ID TAG (READ 9 DIGIT & RENEW) ===

    fun readIdTag() {
        if (_uiState.value.idTagState is IdTagState.Busy) return
        stopLivePolling()
        val moto = _uiState.value.selectedMotorcycle
        if (moto.brand != VehicleBrand.HONDA) {
            _uiState.update {
                it.copy(
                    idTagState = IdTagState.Error(
                        "Fitur Read/Renew 9 Digit ID Tag SmartKey khusus untuk motor Honda Keyless. Pilih tipe motor Honda terlebih dahulu.",
                    ),
                )
            }
            return
        }

        val hondaModel = HondaKeylessModel(
            id = moto.id,
            name = moto.name,
            chassisCode = moto.chassisCode,
            yearRange = moto.yearRange,
            generation = moto.smartKeyGeneration,
            ecuNote = moto.ecuNote,
        )
        val currentSettings = settings.value

        viewModelScope.launch {
            _uiState.update {
                it.copy(idTagState = IdTagState.Busy("Menyiapkan komunikasi K-Line..."))
            }
            val result = klineSession.readSmartKeyIdTag(hondaModel, currentSettings) { stepMsg ->
                _uiState.update { it.copy(idTagState = IdTagState.Busy(stepMsg)) }
            }

            val ts = historyTimeFormat.format(Date())
            when (result) {
                is ReadOperationResult.IdTagFound -> {
                    _uiState.update {
                        it.copy(
                            isEcuConnected = true,
                            idTagState = IdTagState.ReadSuccess(
                                nineDigits = result.nineDigits,
                                modelName = moto.name,
                                rawHex = result.rawHex,
                                commandHex = result.matchedCommandHex,
                                timestamp = ts,
                            ),
                            snackbarMessage = "ID Tag 9 digit berhasil dibaca: ${result.nineDigits}",
                        )
                    }
                    settingsRepo.appendHistory(
                        ScanHistoryRecord(
                            id = System.currentTimeMillis(),
                            timestamp = ts,
                            modelName = moto.name,
                            chassisCode = moto.chassisCode,
                            actionType = "READ",
                            idTagNineDigits = result.nineDigits,
                            rawHex = result.rawHex,
                        ),
                    )
                }

                is ReadOperationResult.IdTagEmpty -> {
                    _uiState.update {
                        it.copy(
                            isEcuConnected = true,
                            idTagState = IdTagState.RenewEmptyConfirmed(
                                modelName = moto.name,
                                rawHex = result.rawHex,
                                verifiedByPostRead = true,
                                timestamp = ts,
                            ),
                            snackbarMessage = "ID Tag pada ECM dalam kondisi KOSONG (9 digit kosong).",
                        )
                    }
                }

                is ReadOperationResult.Error -> {
                    _uiState.update {
                        it.copy(idTagState = IdTagState.Error(result.message))
                    }
                }
            }
        }
    }

    fun requestRenewConfirmation() {
        if (_uiState.value.idTagState is IdTagState.Busy) return
        if (_uiState.value.selectedMotorcycle.brand != VehicleBrand.HONDA) {
            _uiState.update {
                it.copy(
                    idTagState = IdTagState.Error(
                        "Fitur Renew 9 Digit ID Tag SmartKey khusus untuk motor Honda Keyless.",
                    ),
                )
            }
            return
        }
        _uiState.update { it.copy(showRenewConfirmDialog = true) }
    }

    fun dismissRenewDialog() {
        _uiState.update { it.copy(showRenewConfirmDialog = false) }
    }

    fun confirmAndRenewIdTag() {
        stopLivePolling()
        _uiState.update { it.copy(showRenewConfirmDialog = false) }
        val moto = _uiState.value.selectedMotorcycle
        val hondaModel = HondaKeylessModel(
            id = moto.id,
            name = moto.name,
            chassisCode = moto.chassisCode,
            yearRange = moto.yearRange,
            generation = moto.smartKeyGeneration,
            ecuNote = moto.ecuNote,
        )
        val currentSettings = settings.value

        viewModelScope.launch {
            _uiState.update {
                it.copy(idTagState = IdTagState.Busy("Memulai Renew ID Tag pada ECM..."))
            }
            val result = klineSession.renewSmartKeyIdTag(hondaModel, currentSettings) { stepMsg ->
                _uiState.update { it.copy(idTagState = IdTagState.Busy(stepMsg)) }
            }

            val ts = historyTimeFormat.format(Date())
            when (result) {
                is RenewOperationResult.RenewVerifiedEmpty -> {
                    _uiState.update {
                        it.copy(
                            isEcuConnected = true,
                            idTagState = IdTagState.RenewEmptyConfirmed(
                                modelName = moto.name,
                                rawHex = result.rawHex,
                                verifiedByPostRead = result.verifiedByPostRead,
                                timestamp = ts,
                            ),
                            snackbarMessage = "Renew selesai! Data 9 digit ID Tag pada ECM benar-benar kosong.",
                        )
                    }
                    settingsRepo.appendHistory(
                        ScanHistoryRecord(
                            id = System.currentTimeMillis(),
                            timestamp = ts,
                            modelName = moto.name,
                            chassisCode = moto.chassisCode,
                            actionType = "RENEW",
                            idTagNineDigits = "KOSONG (0xFF)",
                            rawHex = result.rawHex,
                        ),
                    )
                }

                is RenewOperationResult.Error -> {
                    _uiState.update {
                        it.copy(idTagState = IdTagState.Error(result.message))
                    }
                }
            }
        }
    }

    fun sendManualHex(hex: String, appendChecksum: Boolean) {
        stopLivePolling()
        viewModelScope.launch {
            val res = klineSession.sendRawHexFrame(hex, appendChecksum, settings.value)
            res.onSuccess { rx ->
                val msg = if (rx.isEmpty()) {
                    "Frame terkirim, belum ada respon dari ECU."
                } else {
                    "RX: ${rx.toHexString()}"
                }
                _uiState.update { it.copy(snackbarMessage = msg) }
            }.onFailure { err ->
                _uiState.update { it.copy(snackbarMessage = err.message ?: "Gagal mengirim frame hex") }
            }
        }
    }

    fun clearLogs() = klineSession.clearLogs()

    fun updateSettings(transform: (KlineSettings) -> KlineSettings) {
        viewModelScope.launch {
            settingsRepo.updateSettings(transform)
            if (ftdiDriver.isOpen) {
                val updated = settings.value
                try {
                    ftdiDriver.setBaudRate(updated.baudRate)
                    ftdiDriver.setDtrRts(updated.dtrRtsPowerEnabled)
                } catch (_: Exception) {
                }
            }
            refreshUsbDevices()
        }
    }

    fun toggleDarkTheme(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepo.setDarkTheme(enabled)
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            settingsRepo.clearHistory()
            _uiState.update { it.copy(snackbarMessage = "Riwayat pembacaan & renew dibersihkan.") }
        }
    }

    fun showMessage(message: String) {
        _uiState.update { it.copy(snackbarMessage = message) }
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    override fun onCleared() {
        super.onCleared()
        stopLivePolling()
        try {
            getApplication<Application>().unregisterReceiver(usbReceiver)
        } catch (_: Exception) {
        }
        ftdiDriver.close()
    }
}
