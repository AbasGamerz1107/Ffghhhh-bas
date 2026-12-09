package com.example.usb

import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbDeviceConnection
import android.hardware.usb.UsbEndpoint
import android.hardware.usb.UsbInterface
import android.hardware.usb.UsbManager
import kotlinx.coroutines.delay
import java.io.IOException

/**
 * Pure-Kotlin FTDI USB-to-Serial Host Driver using Android UsbManager.
 * Supports FT232R, FT232BM, FT2232, FT4232, FT232H, FT231X, FT230X (VID 0x0403)
 * with exact 10400 baud divisor and K-Line Break ON/OFF wake-up pulse support.
 */
class FtdiUsbDriver(private val usbManager: UsbManager) {

    companion object {
        const val FTDI_VENDOR_ID = 0x0403 // 1027

        private const val REQ_OUT_VENDOR_DEVICE =
            UsbConstants.USB_TYPE_VENDOR or UsbConstants.USB_DIR_OUT // 0x40

        private const val SIO_RESET = 0x00
        private const val SIO_SET_MODEM_CTRL = 0x01
        private const val SIO_SET_FLOW_CTRL = 0x02
        private const val SIO_SET_BAUDRATE = 0x03
        private const val SIO_SET_DATA = 0x04
        private const val SIO_SET_LATENCY_TIMER = 0x09

        private const val SIO_RESET_SIO = 0x0000
        private const val SIO_RESET_PURGE_RX = 0x0001
        private const val SIO_RESET_PURGE_TX = 0x0002

        private const val MODEM_DTR_RTS_ON = 0x0303
        private const val DATA_8N1 = 0x0008
        private const val DATA_8N1_BREAK_ON = 0x4008
        private const val CONTROL_TIMEOUT_MS = 1000
        private const val FTDI_HEADER_SIZE = 2

        fun isFtdiDevice(device: UsbDevice): Boolean = device.vendorId == FTDI_VENDOR_ID

        fun chipNameForProductId(productId: Int): String = when (productId) {
            0x6001 -> "FT232R / FT232BM"
            0x6010 -> "FT2232C/D/H"
            0x6011 -> "FT4232H"
            0x6014 -> "FT232H"
            0x6015 -> "FT231X / FT230X (FT-X)"
            else -> "FTDI Serial (0x${productId.toString(16).uppercase()})"
        }

        /**
         * Computes FTDI wValue and wIndex for SIO_SET_BAUDRATE.
         * Base clock = 3,000,000 Hz (48MHz / 16).
         * For 10400 baud: 3,000,000 / 10,400 = 288.4615 -> N=288, frac=0.5 (code=1) -> 10398.61 baud (0.013% error).
         */
        fun computeBaudDivisor(baudRate: Int, isHighSpeedChip: Boolean = false): Pair<Int, Int> {
            val safeBaud = baudRate.coerceIn(300, 3_000_000)
            val fracCodeTable = intArrayOf(0, 3, 2, 4, 1, 5, 6, 7)

            val baseClock = if (isHighSpeedChip && safeBaud > 1200) 12_000_000L else 3_000_000L
            val divisor8 = (baseClock * 8L + safeBaud / 2L) / safeBaud
            val integerDivisor = (divisor8 / 8L).toInt().coerceAtLeast(1)
            val subFracIndex = (divisor8 % 8L).toInt()
            val encodedFrac = fracCodeTable[subFracIndex]

            val value = (integerDivisor and 0x3FFF) or ((encodedFrac and 0x03) shl 14)
            var index = (encodedFrac shr 2) and 0x01
            if (isHighSpeedChip && safeBaud > 1200) {
                index = index or 0x0200
            }
            return value to index
        }
    }

    private var connection: UsbDeviceConnection? = null
    private var usbInterface: UsbInterface? = null
    private var readEndpoint: UsbEndpoint? = null
    private var writeEndpoint: UsbEndpoint? = null
    private var activeDevice: UsbDevice? = null
    private var activeIsHighSpeed: Boolean = false

    val isOpen: Boolean
        get() = connection != null && readEndpoint != null && writeEndpoint != null

    fun connectedDevice(): UsbDevice? = activeDevice

    fun scanFtdiDevices(): List<UsbDevice> {
        return usbManager.deviceList.values.filter { isFtdiDevice(it) }
    }

    @Throws(IOException::class)
    fun open(device: UsbDevice, baudRate: Int = 10400, enableDtrRts: Boolean = true): Unit {
        close()
        if (!usbManager.hasPermission(device)) {
            throw IOException("Izin USB OTG belum diberikan untuk perangkat ${device.deviceName}")
        }

        val conn = usbManager.openDevice(device)
            ?: throw IOException("Gagal membuka koneksi USB ke perangkat FTDI")

        var chosenInterface: UsbInterface? = null
        var inEp: UsbEndpoint? = null
        var outEp: UsbEndpoint? = null

        for (i in 0 until device.interfaceCount) {
            val iface = device.getInterface(i)
            var tempIn: UsbEndpoint? = null
            var tempOut: UsbEndpoint? = null
            for (e in 0 until iface.endpointCount) {
                val ep = iface.getEndpoint(e)
                if (ep.type == UsbConstants.USB_ENDPOINT_XFER_BULK) {
                    if (ep.direction == UsbConstants.USB_DIR_IN) tempIn = ep
                    if (ep.direction == UsbConstants.USB_DIR_OUT) tempOut = ep
                }
            }
            if (tempIn != null && tempOut != null) {
                chosenInterface = iface
                inEp = tempIn
                outEp = tempOut
                break
            }
        }

        if (chosenInterface == null || inEp == null || outEp == null) {
            conn.close()
            throw IOException("Endpoint Bulk IN/OUT FTDI tidak ditemukan")
        }

        if (!conn.claimInterface(chosenInterface, true)) {
            conn.close()
            throw IOException("Gagal mengklaim USB interface FTDI (sedang dipakai aplikasi lain)")
        }

        connection = conn
        usbInterface = chosenInterface
        readEndpoint = inEp
        writeEndpoint = outEp
        activeDevice = device

        try {
            controlTransfer(SIO_RESET, SIO_RESET_SIO, 0)
            controlTransfer(SIO_SET_FLOW_CTRL, 0x0000, 0)
            controlTransfer(SIO_SET_DATA, DATA_8N1, 0)
            val isHighSpeed = device.productId == 0x6010 ||
                device.productId == 0x6011 ||
                device.productId == 0x6014
            activeIsHighSpeed = isHighSpeed
            setBaudRate(baudRate, isHighSpeed)
            setLatencyTimer(2)
            setDtrRts(enableDtrRts)
            purgeBuffers()
        } catch (e: Exception) {
            close()
            throw IOException("Konfigurasi awal chip FTDI gagal: ${e.message}", e)
        }
    }

    @Throws(IOException::class)
    fun setBaudRate(baudRate: Int, isHighSpeedChip: Boolean = activeIsHighSpeed) {
        val (value, index) = computeBaudDivisor(baudRate, isHighSpeedChip)
        controlTransfer(SIO_SET_BAUDRATE, value, index)
    }

    @Throws(IOException::class)
    fun setDtrRts(enabled: Boolean) {
        val value = if (enabled) MODEM_DTR_RTS_ON else 0x0300 // high byte selects DTR+RTS, low byte clears
        controlTransfer(SIO_SET_MODEM_CTRL, value, 0)
    }

    @Throws(IOException::class)
    fun setLatencyTimer(ms: Int) {
        val clamped = ms.coerceIn(1, 255)
        controlTransfer(SIO_SET_LATENCY_TIMER, clamped, 0)
    }

    @Throws(IOException::class)
    fun setBreak(breakOn: Boolean) {
        val value = if (breakOn) DATA_8N1_BREAK_ON else DATA_8N1
        controlTransfer(SIO_SET_DATA, value, 0)
    }

    /**
     * Generates the Honda/Yamaha K-Line Fast Init wake-up pulse:
     * Pull K-Line LOW for [lowMs] (default 70ms), then release HIGH for [highMs] (default 120ms).
     */
    suspend fun sendKlineWakeupPulse(lowMs: Long = 70L, highMs: Long = 120L) {
        purgeBuffers()
        setBreak(true)
        delay(lowMs)
        setBreak(false)
        delay(highMs)
        purgeBuffers()
    }

    /**
     * Generates ISO 9141-2 / KWP2000 5-baud Slow Init (200ms per bit, LSB first)
     * for older Yamaha / ISO K-Line ECUs (default address 0x33).
     */
    suspend fun sendSlowInitByte(address: Int = 0x33) {
        purgeBuffers()
        setBreak(false)
        delay(300L) // W0 idle HIGH
        // Start bit (LOW)
        setBreak(true)
        delay(200L)
        for (bit in 0 until 8) {
            val isOne = ((address ushr bit) and 0x01) == 1
            setBreak(!isOne)
            delay(200L)
        }
        // Stop bit (HIGH)
        setBreak(false)
        purgeBuffers()
        delay(200L)
    }

    @Throws(IOException::class)
    fun purgeBuffers() {
        controlTransfer(SIO_RESET, SIO_RESET_PURGE_RX, 0)
        controlTransfer(SIO_RESET, SIO_RESET_PURGE_TX, 0)
    }

    @Throws(IOException::class)
    fun write(data: ByteArray, timeoutMs: Int = 500): Int {
        val conn = connection ?: throw IOException("Koneksi FTDI belum terbuka")
        val ep = writeEndpoint ?: throw IOException("Write endpoint tidak tersedia")
        var offset = 0
        while (offset < data.size) {
            val chunkLen = minOf(data.size - offset, ep.maxPacketSize.coerceAtLeast(64))
            val chunk = data.copyOfRange(offset, offset + chunkLen)
            val sent = conn.bulkTransfer(ep, chunk, chunk.size, timeoutMs)
            if (sent < 0) {
                throw IOException("Gagal menulis data ke FTDI (bulkTransfer=$sent)")
            }
            offset += sent
        }
        return offset
    }

    /**
     * Reads available serial bytes from FTDI Bulk IN endpoint, stripping 2-byte modem status headers.
     * Exits promptly once bytes have arrived and the bus stays silent for [interByteSilenceMs].
     */
    @Throws(IOException::class)
    fun read(timeoutMs: Int = 250, maxBytes: Int = 512, interByteSilenceMs: Long = 95L): ByteArray {
        val conn = connection ?: throw IOException("Koneksi FTDI belum terbuka")
        val ep = readEndpoint ?: throw IOException("Read endpoint tidak tersedia")
        val packetSize = ep.maxPacketSize.coerceAtLeast(64)
        val rawBuffer = ByteArray(packetSize)
        val output = ArrayList<Byte>(maxBytes)

        val deadline = System.currentTimeMillis() + timeoutMs
        var lastByteAt = 0L
        while (output.size < maxBytes) {
            val now = System.currentTimeMillis()
            if (now >= deadline) break
            val remaining = (deadline - now).toInt().coerceAtLeast(10)
            val transferTimeout = if (output.isNotEmpty()) minOf(remaining, 20) else minOf(remaining, 60)
            val len = conn.bulkTransfer(ep, rawBuffer, rawBuffer.size, transferTimeout)
            if (len > FTDI_HEADER_SIZE) {
                for (i in FTDI_HEADER_SIZE until len) {
                    output.add(rawBuffer[i])
                }
                lastByteAt = System.currentTimeMillis()
            } else if (len < 0) {
                break
            } else {
                // Only 2-byte FTDI status header (no serial payload in this USB frame)
                if (output.isNotEmpty() && (System.currentTimeMillis() - lastByteAt) >= interByteSilenceMs) {
                    break
                }
            }
        }
        return output.toByteArray()
    }

    fun close() {
        try {
            usbInterface?.let { iface ->
                connection?.releaseInterface(iface)
            }
        } catch (_: Exception) {
        }
        try {
            connection?.close()
        } catch (_: Exception) {
        }
        connection = null
        usbInterface = null
        readEndpoint = null
        writeEndpoint = null
        activeDevice = null
        activeIsHighSpeed = false
    }

    @Throws(IOException::class)
    private fun controlTransfer(request: Int, value: Int, index: Int) {
        val conn = connection ?: throw IOException("Koneksi FTDI tidak aktif")
        val result = conn.controlTransfer(
            REQ_OUT_VENDOR_DEVICE,
            request,
            value,
            index,
            null,
            0,
            CONTROL_TIMEOUT_MS,
        )
        if (result < 0) {
            throw IOException("FTDI controlTransfer(req=0x${request.toString(16)}) gagal ($result)")
        }
    }
}
