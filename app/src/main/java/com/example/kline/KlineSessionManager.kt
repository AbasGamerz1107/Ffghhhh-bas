package com.example.kline

import com.example.usb.FtdiUsbDriver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class LogDirection {
    INFO,
    INIT,
    TX,
    RX,
    SUCCESS,
    ERROR,
}

data class KlineLogEntry(
    val id: Long,
    val timestamp: String,
    val direction: LogDirection,
    val message: String,
)

data class KlineSettings(
    val baudRate: Int = 10400,
    val wakeupLowMs: Int = 70,
    val wakeupHighMs: Int = 120,
    val interFrameDelayMs: Int = 25,
    val responseTimeoutMs: Int = 320,
    val echoCancelEnabled: Boolean = true,
    val dtrRtsPowerEnabled: Boolean = true,
    val autoVerifyAfterRenew: Boolean = true,
    val selectedModelId: String = "auto_all",
    val customReadHex: String = "",
    val customRenewHex: String = "",
)

sealed class ReadOperationResult {
    data class IdTagFound(
        val nineDigits: String,
        val rawHex: String,
        val matchedCommandHex: String,
    ) : ReadOperationResult()

    data class IdTagEmpty(
        val rawHex: String,
        val matchedCommandHex: String,
    ) : ReadOperationResult()

    data class Error(val message: String) : ReadOperationResult()
}

sealed class RenewOperationResult {
    data class RenewVerifiedEmpty(
        val rawHex: String,
        val verifiedByPostRead: Boolean,
    ) : RenewOperationResult()

    data class Error(val message: String) : RenewOperationResult()
}

sealed class LivePollResult {
    data class Success(val data: LiveEngineData) : LivePollResult()
    data class Error(val message: String) : LivePollResult()
}

sealed class DtcReadResult {
    data class Success(val dtcs: List<DtcEntry>) : DtcReadResult()
    data class Error(val message: String) : DtcReadResult()
}

class KlineSessionManager(private val ftdiDriver: FtdiUsbDriver) {

    private val _logs = MutableStateFlow<List<KlineLogEntry>>(emptyList())
    val logs: StateFlow<List<KlineLogEntry>> = _logs.asStateFlow()

    private var logSequence = 0L
    private val timeFormat = SimpleDateFormat("HH:mm:ss.SSS", Locale.getDefault())
    private var activeDiagProtocol: DiagnosticProtocolType? = null
    private var activeYamahaBaudRate: Int? = null
    private var cachedHondaLiveCmd: ByteArray? = null
    private var cachedYamahaLiveCmd: ByteArray? = null

    fun clearLogs() {
        _logs.value = emptyList()
    }

    fun resetDiagnosticSession() {
        activeDiagProtocol = null
        activeYamahaBaudRate = null
        cachedHondaLiveCmd = null
        cachedYamahaLiveCmd = null
    }

    private fun hasMeaningfulKlineBytes(rx: ByteArray): Boolean =
        rx.size >= 4 && rx.any { it != 0x00.toByte() && it != 0xFF.toByte() }

    fun appendLog(direction: LogDirection, message: String) {
        val entry = KlineLogEntry(
            id = ++logSequence,
            timestamp = timeFormat.format(Date()),
            direction = direction,
            message = message,
        )
        _logs.update { current ->
            (current + entry).takeLast(200)
        }
    }

    /**
     * Performs Honda K-Line Fast Init (70ms LOW + 120ms HIGH), sends Wake-Up & Start Diag frames.
     */
    private suspend fun initializeHondaKlineBus(settings: KlineSettings): Boolean {
        val baud = if (settings.baudRate == 16040) 10400 else settings.baudRate
        appendLog(
            LogDirection.INIT,
            "Honda K-Line Wake-Up: LOW ${settings.wakeupLowMs}ms -> HIGH ${settings.wakeupHighMs}ms ($baud bps)",
        )
        ftdiDriver.setBaudRate(baud)
        ftdiDriver.setDtrRts(settings.dtrRtsPowerEnabled)
        ftdiDriver.sendKlineWakeupPulse(
            lowMs = settings.wakeupLowMs.toLong(),
            highMs = settings.wakeupHighMs.toLong(),
        )

        transceive(
            txFrame = HondaKlineProtocol.WAKEUP_FRAME,
            settings = settings,
            label = "Honda Wake-Up",
        )
        delay(settings.interFrameDelayMs.toLong())

        val diagRx = transceive(
            txFrame = HondaKlineProtocol.START_DIAG_FRAME,
            settings = settings,
            label = "Honda Start Diag",
        )
        if (diagRx.isEmpty()) {
            appendLog(
                LogDirection.ERROR,
                "ECM Honda tidak merespon handshake. Pastikan kontak ON / kabel K-Line & GND terpasang.",
            )
            return false
        }
        if (HondaKlineProtocol.verifyChecksum(diagRx)) {
            appendLog(LogDirection.SUCCESS, "Handshake ECM Honda valid: ${diagRx.toHexString()}")
        } else {
            appendLog(LogDirection.INFO, "Respon handshake Honda diterima: ${diagRx.toHexString()}")
        }
        delay(settings.interFrameDelayMs.toLong())
        return true
    }

    /**
     * Performs Yamaha K-Line Init (ISO 14230 25ms/25ms KWP2000 @ 10400 bps or Classic @ 16040/15625 bps).
     */
    private suspend fun initializeYamahaKlineBus(
        protocolType: DiagnosticProtocolType,
        settings: KlineSettings,
    ): DiagnosticProtocolType? {
        val tryEuro5First = protocolType == DiagnosticProtocolType.YAMAHA_KWP2000_EURO5
        val order = if (tryEuro5First) {
            listOf(
                DiagnosticProtocolType.YAMAHA_KWP2000_EURO5,
                DiagnosticProtocolType.YAMAHA_CLASSIC_KLINE,
            )
        } else {
            listOf(
                DiagnosticProtocolType.YAMAHA_CLASSIC_KLINE,
                DiagnosticProtocolType.YAMAHA_KWP2000_EURO5,
            )
        }

        for (proto in order) {
            if (proto == DiagnosticProtocolType.YAMAHA_KWP2000_EURO5) {
                appendLog(LogDirection.INIT, "Yamaha KWP2000 Fast-Init: LOW 25ms -> HIGH 25ms (10400 bps)")
                ftdiDriver.setBaudRate(10400)
                ftdiDriver.setDtrRts(settings.dtrRtsPowerEnabled)
                ftdiDriver.sendKlineWakeupPulse(lowMs = 25L, highMs = 25L)

                val rx1 = transceive(LiveDiagnosticProtocol.YAMAHA_KWP_START_COMM, settings, "Yamaha KWP Init")
                if (rx1.isNotEmpty() && LiveDiagnosticProtocol.verifyAnyChecksum(rx1)) {
                    activeYamahaBaudRate = 10400
                    appendLog(LogDirection.SUCCESS, "ECU Yamaha KWP2000 terhubung: ${rx1.toHexString()}")
                    return proto
                }
                delay(40L)
                val rx2 = transceive(LiveDiagnosticProtocol.YAMAHA_KWP_ALT_START, settings, "Yamaha KWP Alt")
                if (rx2.isNotEmpty() && LiveDiagnosticProtocol.verifyAnyChecksum(rx2)) {
                    activeYamahaBaudRate = 10400
                    appendLog(LogDirection.SUCCESS, "ECU Yamaha Euro5 terhubung: ${rx2.toHexString()}")
                    return proto
                }
            } else {
                val preferredBaud = if (settings.baudRate in listOf(16040, 15625, 9600)) {
                    settings.baudRate
                } else {
                    16040
                }
                val classicBauds = listOf(preferredBaud, 16040, 15625).distinct()

                for (baud in classicBauds) {
                    appendLog(LogDirection.INIT, "Yamaha Classic FI K-Line Init ($baud bps)")
                    ftdiDriver.setBaudRate(baud)
                    ftdiDriver.setDtrRts(settings.dtrRtsPowerEnabled)
                    ftdiDriver.sendKlineWakeupPulse(lowMs = 50L, highMs = 50L)

                    // Check if ECU enters passive/broadcast stream immediately after wake-up
                    val passiveRx = ftdiDriver.read(timeoutMs = 90, maxBytes = 128)
                    if (hasMeaningfulKlineBytes(passiveRx) &&
                        LiveDiagnosticProtocol.extractYamahaValidSubframe(passiveRx, minSize = 5) != null
                    ) {
                        activeYamahaBaudRate = baud
                        appendLog(LogDirection.SUCCESS, "Stream Yamaha FI Classic terdeteksi ($baud bps): ${passiveRx.toHexString()}")
                        return proto
                    }

                    for (cmd in LiveDiagnosticProtocol.YAMAHA_CLASSIC_INIT_CANDIDATES) {
                        val rxClassic = transceive(cmd, settings, "Yamaha Classic Init ($baud)")
                        val validSub = LiveDiagnosticProtocol.extractYamahaValidSubframe(rxClassic, minSize = 5)
                        if (validSub != null || hasMeaningfulKlineBytes(rxClassic)) {
                            activeYamahaBaudRate = baud
                            if (LiveDiagnosticProtocol.decodeYamahaLiveFrame(rxClassic, timeFormat.format(Date())) != null) {
                                cachedYamahaLiveCmd = cmd
                            }
                            appendLog(LogDirection.SUCCESS, "ECU Yamaha FI Classic merespon ($baud bps): ${rxClassic.toHexString()}")
                            return proto
                        }
                        delay(20L)
                    }
                }
            }
        }
        return null
    }

    /**
     * Explicitly runs Honda or Yamaha K-Line Wake-Up + Handshake to verify ECU connection (ECU Init).
     */
    suspend fun initializeEcuConnection(
        model: MotorcycleModel,
        settings: KlineSettings,
    ): Result<DiagnosticProtocolType> = withContext(Dispatchers.IO) {
        if (!ftdiDriver.isOpen) {
            return@withContext Result.failure(
                IOException("FTDI OTG belum terhubung. Hubungkan kabel USB OTG FTDI terlebih dahulu."),
            )
        }
        resetDiagnosticSession()
        return@withContext try {
            val proto = when (model.brand) {
                VehicleBrand.HONDA -> {
                    if (initializeHondaKlineBus(settings)) {
                        DiagnosticProtocolType.HONDA_PGM_FI_KLINE
                    } else {
                        null
                    }
                }

                VehicleBrand.YAMAHA -> {
                    initializeYamahaKlineBus(model.diagnosticProtocol, settings)
                }
            }
            if (proto != null) {
                activeDiagProtocol = proto
                Result.success(proto)
            } else {
                Result.failure(
                    IOException("ECU ${model.brand.label} tidak merespon Init K-Line. Cek kunci kontak ON, pin K-Line, & massa GND."),
                )
            }
        } catch (e: IOException) {
            resetDiagnosticSession()
            Result.failure(IOException("Gagal Init ECU via FTDI: ${e.message}", e))
        }
    }

    /**
     * Polls real-time ECU live sensor data for Honda or Yamaha motorcycles.
     */
    suspend fun pollLiveEngineData(
        model: MotorcycleModel,
        settings: KlineSettings,
    ): LivePollResult = withContext(Dispatchers.IO) {
        if (!ftdiDriver.isOpen) {
            return@withContext LivePollResult.Error(
                "FTDI belum terhubung. Hubungkan USB OTG FTDI + Modul K-Line terlebih dahulu.",
            )
        }

        try {
            if (activeDiagProtocol == null) {
                activeDiagProtocol = when (model.brand) {
                    VehicleBrand.HONDA -> {
                        if (initializeHondaKlineBus(settings)) {
                            DiagnosticProtocolType.HONDA_PGM_FI_KLINE
                        } else {
                            return@withContext LivePollResult.Error(
                                "ECM Honda tidak merespon inisialisasi K-Line. Cek kontak ON, K-Line, & GND.",
                            )
                        }
                    }

                    VehicleBrand.YAMAHA -> {
                        initializeYamahaKlineBus(model.diagnosticProtocol, settings)
                            ?: return@withContext LivePollResult.Error(
                                "ECU Yamaha tidak merespon inisialisasi K-Line (10400/16040 bps). Cek kontak ON, soket DLC Yamaha, & kabel K-Line.",
                            )
                    }
                }
            }

            val ts = timeFormat.format(Date())
            return@withContext when (activeDiagProtocol) {
                DiagnosticProtocolType.HONDA_PGM_FI_KLINE -> {
                    val baseFrames = listOf(
                        LiveDiagnosticProtocol.HONDA_READ_TABLE_17,
                        LiveDiagnosticProtocol.HONDA_READ_TABLE_10,
                        LiveDiagnosticProtocol.HONDA_READ_TABLE_11,
                    )
                    val orderedFrames = cachedHondaLiveCmd?.let { cached ->
                        listOf(cached) + baseFrames.filterNot { it.contentEquals(cached) }
                    } ?: baseFrames

                    var decoded: LiveEngineData? = null
                    for (cmd in orderedFrames) {
                        val rx = transceive(cmd, settings, "Honda Live")
                        decoded = LiveDiagnosticProtocol.decodeHondaLiveFrame(rx, ts)
                        if (decoded != null) {
                            cachedHondaLiveCmd = cmd
                            break
                        }
                        delay(15L)
                    }
                    if (decoded != null) {
                        LivePollResult.Success(decoded)
                    } else {
                        resetDiagnosticSession()
                        LivePollResult.Error("Data sensor Honda belum terbaca atau checksum tidak valid.")
                    }
                }

                DiagnosticProtocolType.YAMAHA_KWP2000_EURO5 -> {
                    ftdiDriver.setBaudRate(10400)
                    val frames = listOf(
                        LiveDiagnosticProtocol.YAMAHA_KWP_READ_DATA_01,
                        LiveDiagnosticProtocol.YAMAHA_KWP_READ_DATA_02,
                    )
                    var decoded: LiveEngineData? = null
                    for (cmd in frames) {
                        val rx = transceive(cmd, settings, "Yamaha KWP Live")
                        decoded = LiveDiagnosticProtocol.decodeYamahaLiveFrame(rx, ts)
                        if (decoded != null) break
                        delay(15L)
                    }
                    if (decoded != null) {
                        LivePollResult.Success(decoded)
                    } else {
                        resetDiagnosticSession()
                        LivePollResult.Error("Data sensor Yamaha KWP2000 belum terbaca.")
                    }
                }

                DiagnosticProtocolType.YAMAHA_CLASSIC_KLINE -> {
                    val classicBaud = activeYamahaBaudRate ?: 16040
                    ftdiDriver.setBaudRate(classicBaud)

                    val candidates = cachedYamahaLiveCmd?.let { cached ->
                        listOf(cached) + LiveDiagnosticProtocol.YAMAHA_CLASSIC_POLL_CANDIDATES.filterNot { it.contentEquals(cached) }
                    } ?: LiveDiagnosticProtocol.YAMAHA_CLASSIC_POLL_CANDIDATES

                    var decoded: LiveEngineData? = null
                    for (cmd in candidates) {
                        val rx = transceive(cmd, settings, "Yamaha Classic Live ($classicBaud)")
                        decoded = LiveDiagnosticProtocol.decodeYamahaLiveFrame(rx, ts)
                        if (decoded != null) {
                            cachedYamahaLiveCmd = cmd
                            break
                        }
                        delay(15L)
                    }

                    // Fallback: read passive broadcast stream if ECU streams continuously without poll ACK
                    if (decoded == null) {
                        val passiveRx = ftdiDriver.read(timeoutMs = settings.responseTimeoutMs, maxBytes = 256)
                        if (passiveRx.isNotEmpty()) {
                            decoded = LiveDiagnosticProtocol.decodeYamahaLiveFrame(passiveRx, ts)
                        }
                    }

                    if (decoded != null) {
                        LivePollResult.Success(decoded)
                    } else {
                        resetDiagnosticSession()
                        LivePollResult.Error("Data sensor Yamaha FI Classic ($classicBaud bps) belum terbaca.")
                    }
                }

                null -> LivePollResult.Error("Sesi diagnostik belum aktif.")
            }
        } catch (e: IOException) {
            resetDiagnosticSession()
            appendLog(LogDirection.ERROR, "Koneksi USB/FTDI terputus: ${e.message}")
            LivePollResult.Error("Koneksi FTDI terputus: ${e.message}")
        }
    }

    /**
     * Reads active & historical DTC fault codes from Honda or Yamaha ECU.
     */
    suspend fun readDtcCodes(
        model: MotorcycleModel,
        settings: KlineSettings,
    ): DtcReadResult = withContext(Dispatchers.IO) {
        if (!ftdiDriver.isOpen) {
            return@withContext DtcReadResult.Error("FTDI belum terhubung.")
        }
        try {
            if (model.brand == VehicleBrand.HONDA) {
                if (activeDiagProtocol == null && !initializeHondaKlineBus(settings)) {
                    return@withContext DtcReadResult.Error("ECM Honda tidak merespon inisialisasi K-Line.")
                }
                activeDiagProtocol = DiagnosticProtocolType.HONDA_PGM_FI_KLINE
                val activeRx = transceive(LiveDiagnosticProtocol.HONDA_READ_DTC_ACTIVE, settings, "Honda DTC Aktif")
                delay(settings.interFrameDelayMs.toLong())
                val historyRx = transceive(LiveDiagnosticProtocol.HONDA_READ_DTC_HISTORY, settings, "Honda DTC Riwayat")

                val dtcs = LiveDiagnosticProtocol.decodeHondaDtcs(activeRx, isHistory = false) +
                    LiveDiagnosticProtocol.decodeHondaDtcs(historyRx, isHistory = true)

                if (activeRx.isEmpty() && historyRx.isEmpty()) {
                    return@withContext DtcReadResult.Error("Tidak ada respon DTC dari ECM Honda.")
                }
                appendLog(LogDirection.SUCCESS, "Pembacaan DTC Honda selesai (${dtcs.size} kode).")
                DtcReadResult.Success(dtcs.distinctBy { "${it.code}_${it.isHistory}" })
            } else {
                val proto = activeDiagProtocol ?: initializeYamahaKlineBus(model.diagnosticProtocol, settings)
                    ?: return@withContext DtcReadResult.Error("ECU Yamaha tidak merespon inisialisasi K-Line.")
                activeDiagProtocol = proto
                if (proto == DiagnosticProtocolType.YAMAHA_KWP2000_EURO5) {
                    ftdiDriver.setBaudRate(10400)
                    val rx = transceive(LiveDiagnosticProtocol.YAMAHA_KWP_READ_DTC, settings, "Yamaha Read DTC")
                    if (rx.isEmpty()) {
                        return@withContext DtcReadResult.Error("Tidak ada respon DTC dari ECU Yamaha.")
                    }
                    val dtcs = LiveDiagnosticProtocol.decodeYamahaDtcs(rx)
                    appendLog(LogDirection.SUCCESS, "Pembacaan DTC Yamaha selesai (${dtcs.size} kode).")
                    DtcReadResult.Success(dtcs)
                } else {
                    ftdiDriver.setBaudRate(activeYamahaBaudRate ?: 16040)
                    var bestValidRx: ByteArray? = null
                    for (cmd in LiveDiagnosticProtocol.YAMAHA_CLASSIC_DTC_CANDIDATES) {
                        val rx = transceive(cmd, settings, "Yamaha Classic Read DTC")
                        if (LiveDiagnosticProtocol.extractYamahaValidSubframe(rx, minSize = 5) != null ||
                            hasMeaningfulKlineBytes(rx)
                        ) {
                            bestValidRx = rx
                            break
                        }
                        delay(20L)
                    }
                    val rx = bestValidRx ?: return@withContext DtcReadResult.Error("Tidak ada respon DTC dari ECU Yamaha FI Classic.")
                    val dtcs = LiveDiagnosticProtocol.decodeYamahaDtcs(rx)
                    appendLog(LogDirection.SUCCESS, "Pembacaan DTC Yamaha FI Classic selesai (${dtcs.size} kode).")
                    DtcReadResult.Success(dtcs)
                }
            }
        } catch (e: IOException) {
            resetDiagnosticSession()
            DtcReadResult.Error("Error USB FTDI: ${e.message}")
        }
    }

    /**
     * Queries stored / historical DTC fault codes specifically from Honda ECM (Table 0x74) or Yamaha ECU.
     */
    suspend fun readHistoryDtcCodes(
        model: MotorcycleModel,
        settings: KlineSettings,
    ): DtcReadResult = withContext(Dispatchers.IO) {
        if (!ftdiDriver.isOpen) {
            return@withContext DtcReadResult.Error("FTDI belum terhubung.")
        }
        try {
            if (model.brand == VehicleBrand.HONDA) {
                if (activeDiagProtocol == null && !initializeHondaKlineBus(settings)) {
                    return@withContext DtcReadResult.Error("ECM Honda tidak merespon inisialisasi K-Line.")
                }
                activeDiagProtocol = DiagnosticProtocolType.HONDA_PGM_FI_KLINE
                val historyRx = transceive(LiveDiagnosticProtocol.HONDA_READ_DTC_HISTORY, settings, "Honda Riwayat DTC")
                if (historyRx.isEmpty()) {
                    return@withContext DtcReadResult.Error("Tidak ada respon Riwayat DTC dari ECM Honda.")
                }
                val dtcs = LiveDiagnosticProtocol.decodeHondaDtcs(historyRx, isHistory = true)
                appendLog(LogDirection.SUCCESS, "Cek Riwayat DTC Honda selesai (${dtcs.size} kode tersimpan).")
                DtcReadResult.Success(dtcs.distinctBy { it.code })
            } else {
                val proto = activeDiagProtocol ?: initializeYamahaKlineBus(model.diagnosticProtocol, settings)
                    ?: return@withContext DtcReadResult.Error("ECU Yamaha tidak merespon inisialisasi K-Line.")
                activeDiagProtocol = proto
                val rx = if (proto == DiagnosticProtocolType.YAMAHA_KWP2000_EURO5) {
                    ftdiDriver.setBaudRate(10400)
                    transceive(LiveDiagnosticProtocol.YAMAHA_KWP_READ_DTC, settings, "Yamaha Riwayat DTC")
                } else {
                    ftdiDriver.setBaudRate(activeYamahaBaudRate ?: 16040)
                    var found: ByteArray = byteArrayOf()
                    for (cmd in LiveDiagnosticProtocol.YAMAHA_CLASSIC_DTC_CANDIDATES) {
                        val candidateRx = transceive(cmd, settings, "Yamaha Classic Riwayat DTC")
                        if (LiveDiagnosticProtocol.extractYamahaValidSubframe(candidateRx, minSize = 5) != null ||
                            hasMeaningfulKlineBytes(candidateRx)
                        ) {
                            found = candidateRx
                            break
                        }
                        delay(20L)
                    }
                    found
                }
                if (rx.isEmpty()) {
                    return@withContext DtcReadResult.Error("Tidak ada respon Riwayat DTC dari ECU Yamaha.")
                }
                val allDtcs = LiveDiagnosticProtocol.decodeYamahaDtcs(rx)
                val historyDtcs = allDtcs.filter { it.isHistory }.ifEmpty {
                    allDtcs.map { it.copy(isHistory = true) }
                }
                appendLog(LogDirection.SUCCESS, "Cek Riwayat DTC Yamaha selesai (${historyDtcs.size} kode).")
                DtcReadResult.Success(historyDtcs)
            }
        } catch (e: IOException) {
            resetDiagnosticSession()
            DtcReadResult.Error("Error USB FTDI: ${e.message}")
        }
    }

    /**
     * Clears stored DTC fault codes on Honda or Yamaha ECU.
     */
    suspend fun clearDtcCodes(
        model: MotorcycleModel,
        settings: KlineSettings,
    ): Result<String> = withContext(Dispatchers.IO) {
        if (!ftdiDriver.isOpen) {
            return@withContext Result.failure(IOException("FTDI belum terhubung."))
        }
        try {
            if (model.brand == VehicleBrand.HONDA) {
                if (activeDiagProtocol == null && !initializeHondaKlineBus(settings)) {
                    return@withContext Result.failure(IOException("ECM Honda tidak merespon inisialisasi."))
                }
                val rx = transceive(LiveDiagnosticProtocol.HONDA_CLEAR_DTC, settings, "Honda Clear DTC")
                if (rx.isEmpty()) {
                    return@withContext Result.failure(IOException("ECM Honda tidak merespon perintah Hapus DTC."))
                }
                appendLog(LogDirection.SUCCESS, "Perintah Hapus DTC / Reset ECM Honda terkirim: ${rx.toHexString()}")
                Result.success("Kode DTC Honda berhasil dihapus.")
            } else {
                val proto = activeDiagProtocol ?: initializeYamahaKlineBus(model.diagnosticProtocol, settings)
                    ?: return@withContext Result.failure(IOException("ECU Yamaha tidak merespon inisialisasi."))
                activeDiagProtocol = proto
                val rx = if (proto == DiagnosticProtocolType.YAMAHA_KWP2000_EURO5) {
                    ftdiDriver.setBaudRate(10400)
                    transceive(LiveDiagnosticProtocol.YAMAHA_KWP_CLEAR_DTC, settings, "Yamaha Clear DTC")
                } else {
                    ftdiDriver.setBaudRate(activeYamahaBaudRate ?: 16040)
                    var found: ByteArray = byteArrayOf()
                    for (cmd in LiveDiagnosticProtocol.YAMAHA_CLASSIC_CLEAR_DTC_CANDIDATES) {
                        val candidateRx = transceive(cmd, settings, "Yamaha Classic Clear DTC")
                        if (hasMeaningfulKlineBytes(candidateRx) || candidateRx.isNotEmpty()) {
                            found = candidateRx
                            break
                        }
                        delay(20L)
                    }
                    found
                }
                if (rx.isEmpty()) {
                    return@withContext Result.failure(IOException("ECU Yamaha tidak merespon perintah Hapus DTC."))
                }
                appendLog(LogDirection.SUCCESS, "Perintah Hapus DTC Yamaha terkirim: ${rx.toHexString()}")
                Result.success("Kode DTC Yamaha berhasil dihapus.")
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Executes Read SmartKey ID Tag against the connected Honda ECM over FTDI + K-Line.
     */
    suspend fun readSmartKeyIdTag(
        model: HondaKeylessModel,
        settings: KlineSettings,
        onStep: (String) -> Unit,
    ): ReadOperationResult = withContext(Dispatchers.IO) {
        if (!ftdiDriver.isOpen) {
            return@withContext ReadOperationResult.Error(
                "Interface FTDI belum terhubung. Hubungkan kabel USB OTG FTDI + Modul K-Line terlebih dahulu.",
            )
        }

        try {
            onStep("Menginisialisasi bus K-Line (${settings.wakeupLowMs}ms/${settings.wakeupHighMs}ms)...")
            val initOk = initializeHondaKlineBus(settings)
            if (!initOk) {
                return@withContext ReadOperationResult.Error(
                    "ECM tidak merespon inisialisasi K-Line (10400 bps). Periksa pin K-Line, +12V, GND, dan posisi kunci/ECM ON.",
                )
            }

            onStep("Membaca blok ID Tag SmartKey dari ECM ${model.chassisCode}...")
            val candidates = buildReadCandidateFrames(model, settings)

            for (cmd in candidates) {
                val rx = transceive(cmd, settings, label = "Read ID Tag")
                if (rx.isEmpty()) {
                    delay(settings.interFrameDelayMs.toLong())
                    continue
                }

                val payload = HondaKlineProtocol.extractPayloadFromResponse(rx)
                if (payload == null) {
                    appendLog(LogDirection.INFO, "Frame belum berisi payload ID Tag: ${rx.toHexString()}")
                    delay(settings.interFrameDelayMs.toLong())
                    continue
                }

                when (val decoded = HondaKlineProtocol.decodeSmartKeyIdTag(payload)) {
                    is DecodedIdTag.Valid -> {
                        appendLog(
                            LogDirection.SUCCESS,
                            "ID Tag SmartKey ECM terbaca: ${decoded.nineDigits} (RAW: ${decoded.rawPayloadHex})",
                        )
                        return@withContext ReadOperationResult.IdTagFound(
                            nineDigits = decoded.nineDigits,
                            rawHex = decoded.rawPayloadHex,
                            matchedCommandHex = cmd.toHexString(),
                        )
                    }

                    is DecodedIdTag.EmptyBlank -> {
                        appendLog(
                            LogDirection.SUCCESS,
                            "Status ID Tag SmartKey ECM: KOSONG / 9 DIGIT BLANK (RAW: ${decoded.rawPayloadHex})",
                        )
                        return@withContext ReadOperationResult.IdTagEmpty(
                            rawHex = decoded.rawPayloadHex,
                            matchedCommandHex = cmd.toHexString(),
                        )
                    }

                    is DecodedIdTag.Unrecognized -> {
                        appendLog(LogDirection.INFO, "${decoded.reason}: ${decoded.rawPayloadHex}")
                    }
                }
                delay(settings.interFrameDelayMs.toLong())
            }

            ReadOperationResult.Error(
                "ECM terhubung namun tidak mengembalikan blok 9 digit ID Tag yang valid. Cek Monitor K-Line atau sesuaikan tipe motor/command.",
            )
        } catch (e: IOException) {
            appendLog(LogDirection.ERROR, "Error komunikasi USB/FTDI: ${e.message}")
            ReadOperationResult.Error("Komunikasi FTDI terputus: ${e.message}")
        }
    }

    /**
     * Executes Renew SmartKey ID Tag (clears the 9-digit ID Tag in ECM),
     * then performs mandatory verification read to guarantee all 9 digits are completely empty.
     */
    suspend fun renewSmartKeyIdTag(
        model: HondaKeylessModel,
        settings: KlineSettings,
        onStep: (String) -> Unit,
    ): RenewOperationResult = withContext(Dispatchers.IO) {
        if (!ftdiDriver.isOpen) {
            return@withContext RenewOperationResult.Error(
                "Interface FTDI belum terhubung. Hubungkan kabel USB OTG FTDI + Modul K-Line terlebih dahulu.",
            )
        }

        try {
            onStep("Menginisialisasi K-Line untuk proses Renew ECM...")
            val initOk = initializeHondaKlineBus(settings)
            if (!initOk) {
                return@withContext RenewOperationResult.Error(
                    "ECM tidak merespon inisialisasi K-Line. Renew dibatalkan demi keamanan ECU.",
                )
            }

            onStep("Mengirim perintah pengosongan (Renew) 9 digit ID Tag...")
            val renewCommands = buildRenewCandidateFrames(model, settings)
            var ackReceived = false
            var lastRxHex = ""

            for (cmd in renewCommands) {
                val rx = transceive(cmd, settings, label = "Renew ID Tag")
                if (rx.isNotEmpty() && HondaKlineProtocol.verifyChecksum(rx)) {
                    ackReceived = true
                    lastRxHex = rx.toHexString()
                    appendLog(LogDirection.INFO, "Respon perintah Renew diterima: $lastRxHex")
                }
                delay(80L)
            }

            if (!ackReceived) {
                return@withContext RenewOperationResult.Error(
                    "Tidak ada konfirmasi ACK dari ECM saat mengirim perintah Renew ID Tag. Cek wiring K-Line dan tegangan aki.",
                )
            }

            onStep("Menyimpan perubahan EEPROM ECM (300ms)...")
            delay(320L)

            if (!settings.autoVerifyAfterRenew) {
                appendLog(LogDirection.SUCCESS, "Perintah Renew selesai dikirim (tanpa verifikasi baca ulang).")
                return@withContext RenewOperationResult.RenewVerifiedEmpty(
                    rawHex = lastRxHex,
                    verifiedByPostRead = false,
                )
            }

            onStep("Memverifikasi ulang ECM agar 9 digit benar-benar kosong...")
            val verifyRead = readSmartKeyIdTag(model, settings, onStep)
            return@withContext when (verifyRead) {
                is ReadOperationResult.IdTagEmpty -> {
                    appendLog(
                        LogDirection.SUCCESS,
                        "VERIFIKASI RENEW SUKSES: 9 digit ID Tag pada ECM benar-benar kosong!",
                    )
                    RenewOperationResult.RenewVerifiedEmpty(
                        rawHex = verifyRead.rawHex,
                        verifiedByPostRead = true,
                    )
                }

                is ReadOperationResult.IdTagFound -> {
                    appendLog(
                        LogDirection.ERROR,
                        "Verifikasi gagal: ID Tag ${verifyRead.nineDigits} masih terbaca di ECM setelah Renew.",
                    )
                    RenewOperationResult.Error(
                        "Renew belum berhasil mengosongkan ID Tag (masih terbaca ${verifyRead.nineDigits}). Coba lagi atau pilih profil ECM yang sesuai.",
                    )
                }

                is ReadOperationResult.Error -> {
                    RenewOperationResult.Error(
                        "Perintah Renew terkirim, tetapi verifikasi baca ulang gagal: ${verifyRead.message}",
                    )
                }
            }
        } catch (e: IOException) {
            appendLog(LogDirection.ERROR, "Error USB/FTDI saat Renew: ${e.message}")
            RenewOperationResult.Error("Komunikasi FTDI terputus saat Renew: ${e.message}")
        }
    }

    suspend fun sendRawHexFrame(
        rawHexInput: String,
        appendChecksum: Boolean,
        settings: KlineSettings,
    ): Result<ByteArray> = withContext(Dispatchers.IO) {
        if (!ftdiDriver.isOpen) {
            return@withContext Result.failure(IOException("FTDI belum terhubung"))
        }
        val parsed = HondaKlineProtocol.parseHexString(rawHexInput)
            ?: return@withContext Result.failure(IllegalArgumentException("Format hex tidak valid. Contoh: 72 05 71 D1"))

        val frameToSend = if (appendChecksum) {
            parsed + HondaKlineProtocol.computeChecksum(parsed)
        } else {
            parsed
        }

        return@withContext try {
            val rx = transceive(frameToSend, settings, label = "Manual Hex")
            Result.success(rx)
        } catch (e: Exception) {
            appendLog(LogDirection.ERROR, "Gagal kirim hex manual: ${e.message}")
            Result.failure(e)
        }
    }

    private fun buildReadCandidateFrames(
        model: HondaKeylessModel,
        settings: KlineSettings,
    ): List<ByteArray> {
        val list = ArrayList<ByteArray>()
        HondaKlineProtocol.parseHexString(settings.customReadHex)?.let { custom ->
            val withCs = if (HondaKlineProtocol.verifyChecksum(custom)) custom else custom + HondaKlineProtocol.computeChecksum(custom)
            list.add(withCs)
        }
        list.addAll(HondaKlineProtocol.readIdTagCommands(model.generation))
        return list
    }

    private fun buildRenewCandidateFrames(
        model: HondaKeylessModel,
        settings: KlineSettings,
    ): List<ByteArray> {
        val list = ArrayList<ByteArray>()
        HondaKlineProtocol.parseHexString(settings.customRenewHex)?.let { custom ->
            val withCs = if (HondaKlineProtocol.verifyChecksum(custom)) custom else custom + HondaKlineProtocol.computeChecksum(custom)
            list.add(withCs)
        }
        list.addAll(HondaKlineProtocol.renewIdTagCommands(model.generation))
        return list
    }

    private fun transceive(
        txFrame: ByteArray,
        settings: KlineSettings,
        label: String,
    ): ByteArray {
        ftdiDriver.purgeBuffers()
        appendLog(LogDirection.TX, "[$label] -> ${txFrame.toHexString()}")
        ftdiDriver.write(txFrame, timeoutMs = 400)
        val rawRx = ftdiDriver.read(timeoutMs = settings.responseTimeoutMs, maxBytes = 256)
        val cleanedRx = if (settings.echoCancelEnabled) {
            HondaKlineProtocol.stripTxEcho(txFrame, rawRx)
        } else {
            rawRx
        }
        if (cleanedRx.isNotEmpty()) {
            appendLog(LogDirection.RX, "[$label] <- ${cleanedRx.toHexString()}")
        } else {
            appendLog(LogDirection.INFO, "[$label] <- (Timeout / Tanpa Respon)")
        }
        return cleanedRx
    }
}
