package com.example.kline

data class LiveEngineData(
    val rpm: Int? = null,
    val tpsPercent: Double? = null,
    val tpsVoltage: Double? = null,
    val afrRatio: Double? = null,
    val afrCondition: String? = null,
    val ectCelsius: Int? = null,
    val iatCelsius: Int? = null,
    val mapKpa: Int? = null,
    val batteryVoltage: Double? = null,
    val o2Voltage: Double? = null,
    val injectorMs: Double? = null,
    val ignitionAdvanceDeg: Double? = null,
    val iscValue: Int? = null,
    val speedKmh: Int? = null,
    val sideStandDown: Boolean? = null,
    val bankAngleTripped: Boolean? = null,
    val milOn: Boolean? = null,
    val rawFrameHex: String = "",
    val protocolLabel: String = "",
    val timestamp: String = "",
)

/**
 * Honda PGM-FI & Yamaha FI / KWP2000 K-Line Live Data and DTC protocol parser.
 */
object LiveDiagnosticProtocol {

    // === KWP2000 (ISO 14230) Checksum = sum(bytes) & 0xFF ===
    fun computeKwpChecksum(dataWithoutChecksum: ByteArray): Byte {
        var sum = 0
        for (b in dataWithoutChecksum) {
            sum += (b.toInt() and 0xFF)
        }
        return (sum and 0xFF).toByte()
    }

    fun buildKwpFrame(vararg bytesWithoutChecksum: Int): ByteArray {
        val body = ByteArray(bytesWithoutChecksum.size) { i ->
            (bytesWithoutChecksum[i] and 0xFF).toByte()
        }
        return body + computeKwpChecksum(body)
    }

    fun verifyKwpChecksum(fullFrame: ByteArray): Boolean {
        if (fullFrame.size < 4) return false
        var sum = 0
        for (i in 0 until fullFrame.size - 1) {
            sum += (fullFrame[i].toInt() and 0xFF)
        }
        return (sum and 0xFF) == (fullFrame.last().toInt() and 0xFF)
    }

    // === Honda Live Data & DTC Frames ===
    val HONDA_READ_TABLE_10 = HondaKlineProtocol.buildFrame(0x72, 0x05, 0x71, 0x10)
    val HONDA_READ_TABLE_11 = HondaKlineProtocol.buildFrame(0x72, 0x05, 0x71, 0x11)
    val HONDA_READ_TABLE_17 = HondaKlineProtocol.buildFrame(0x72, 0x05, 0x71, 0x17)
    val HONDA_READ_DTC_ACTIVE = HondaKlineProtocol.buildFrame(0x72, 0x05, 0x73, 0x01)
    val HONDA_READ_DTC_HISTORY = HondaKlineProtocol.buildFrame(0x72, 0x05, 0x74, 0x01)
    val HONDA_CLEAR_DTC = HondaKlineProtocol.buildFrame(0x72, 0x05, 0x60, 0x00)

    // === Yamaha KWP2000 & Classic FI Frames ===
    val YAMAHA_KWP_START_COMM = buildKwpFrame(0x81, 0x12, 0xF1, 0x81)
    val YAMAHA_KWP_ALT_START = buildKwpFrame(0xC1, 0x33, 0xF1, 0x81)
    val YAMAHA_KWP_READ_DATA_01 = buildKwpFrame(0x82, 0x12, 0xF1, 0x21, 0x01)
    val YAMAHA_KWP_READ_DATA_02 = buildKwpFrame(0x82, 0x12, 0xF1, 0x21, 0x02)
    val YAMAHA_KWP_READ_DTC = buildKwpFrame(0x84, 0x12, 0xF1, 0x18, 0x00, 0xFF, 0x00)
    val YAMAHA_KWP_CLEAR_DTC = buildKwpFrame(0x83, 0x12, 0xF1, 0x14, 0xFF, 0x00)

    // Yamaha Classic 16040 bps single-wire diagnostic query frames
    val YAMAHA_CLASSIC_INIT = byteArrayOf(0x80.toByte(), 0x01, 0x00, 0x81.toByte())
    val YAMAHA_CLASSIC_POLL_LIVE = byteArrayOf(0x02, 0x01, 0x00, 0x03)
    val YAMAHA_CLASSIC_READ_DTC = byteArrayOf(0x02, 0x02, 0x00, 0x04)
    val YAMAHA_CLASSIC_CLEAR_DTC = byteArrayOf(0x02, 0x03, 0x00, 0x05)

    /**
     * Decodes Honda PGM-FI Table 0x10 / 0x11 / 0x17 K-Line response into accurate sensor readings.
     * Frame structure: [02] [Len] [71] [Table] [Payload...] [Checksum]
     */
    fun decodeHondaLiveFrame(rxFrame: ByteArray, timestamp: String): LiveEngineData? {
        if (rxFrame.size < 10 || !HondaKlineProtocol.verifyChecksum(rxFrame)) return null
        // Payload typically starts at index 4 (after header, len, 0x71, tableId)
        val payloadStart = if ((rxFrame[2].toInt() and 0xFF) == 0x71) 4 else 3
        val payloadEnd = rxFrame.size - 1
        if (payloadEnd - payloadStart < 6) return null
        val p = rxFrame.copyOfRange(payloadStart, payloadEnd)

        fun u8(idx: Int): Int? = p.getOrNull(idx)?.let { it.toInt() and 0xFF }
        fun u16(idx: Int): Int? {
            val hi = u8(idx) ?: return null
            val lo = u8(idx + 1) ?: return null
            return (hi shl 8) or lo
        }

        // Standard Honda PGM-FI Table 0x10 / 0x11 byte layout:
        // [0..1] RPM (uint16)
        // [2] TPS Voltage (byte * 5.0 / 255.0)
        // [3] TPS Angle % (byte * 0.5 or byte * 100 / 255)
        // [4] ECT Voltage
        // [5] ECT Temp (byte - 40 °C)
        // [6] IAT Voltage
        // [7] IAT Temp (byte - 40 °C)
        // [8] MAP Voltage
        // [9] MAP kPa (byte)
        // [10] Reserved / Atmospheric
        // [11] Battery Voltage (byte / 10.0)
        // [12] VSS km/h (byte)
        // [13..14] Injector Pulse Width (uint16 * 0.004 ms)
        // [15] Ignition Advance (byte * 0.5 - 64.0 deg)
        // [16] IACV / ISC
        // [17] O2 Voltage (byte * 5.0 / 255.0)
        // [18] Status Flags (bit0: MIL, bit1: SideStand, bit2: BankAngle)
        val rpm = u16(0)
        val tpsVolt = u8(2)?.let { (it * 5.0) / 255.0 }
        val tpsPct = u8(3)?.let { raw ->
            // Honda reports 0..200 (0.5%/bit) or 0..255 depending on table
            val scaled = if (raw <= 200) raw * 0.5 else (raw * 100.0) / 255.0
            scaled.coerceIn(0.0, 100.0)
        } ?: tpsVolt?.let { ((it - 0.45) / 4.05 * 100.0).coerceIn(0.0, 100.0) }

        val ectC = u8(5)?.let { it - 40 }
        val iatC = u8(7)?.let { it - 40 }
        val mapKpa = u8(9)
        val batteryV = u8(11)?.let { it / 10.0 }
        val speed = u8(12)
        val injMs = u16(13)?.let { it * 0.004 }
        val ignDeg = u8(15)?.let { it * 0.5 - 64.0 }
        val iscVal = u8(16)
        val o2Volt = u8(17)?.let { (it * 5.0) / 255.0 }
        val flags = u8(18)
        val stftByte = u8(19)
        val (afrRatio, afrCondition) = calculateLiveAfr(o2Volt, stftByte)

        return LiveEngineData(
            rpm = rpm,
            tpsPercent = tpsPct,
            tpsVoltage = tpsVolt,
            afrRatio = afrRatio,
            afrCondition = afrCondition,
            ectCelsius = ectC,
            iatCelsius = iatC,
            mapKpa = mapKpa,
            batteryVoltage = batteryV,
            o2Voltage = o2Volt,
            injectorMs = injMs,
            ignitionAdvanceDeg = ignDeg,
            iscValue = iscVal,
            speedKmh = speed,
            milOn = flags?.let { (it and 0x01) != 0 },
            sideStandDown = flags?.let { (it and 0x02) != 0 },
            bankAngleTripped = flags?.let { (it and 0x04) != 0 },
            rawFrameHex = rxFrame.toHexString(),
            protocolLabel = "Honda PGM-FI K-Line",
            timestamp = timestamp,
        )
    }

    /**
     * Decodes Yamaha KWP2000 (0x61 0x01 / 0x61 0x02) or Yamaha Classic FI response into LiveEngineData.
     */
    fun decodeYamahaLiveFrame(rxFrame: ByteArray, timestamp: String): LiveEngineData? {
        if (rxFrame.size < 8) return null
        val isKwpValid = verifyKwpChecksum(rxFrame)
        val isClassicValid = !isKwpValid && verifyKwpChecksum(rxFrame)
        if (!isKwpValid && !isClassicValid) return null

        // KWP2000 ReadDataByLocalIdentifier positive response has 0x61 after header [8x/Cx target src]
        val svcIdx = rxFrame.indexOfFirst { (it.toInt() and 0xFF) == 0x61 }
        val payloadStart = if (svcIdx >= 0 && svcIdx + 2 < rxFrame.size - 1) svcIdx + 2 else 2
        val payloadEnd = rxFrame.size - 1
        if (payloadEnd - payloadStart < 5) return null
        val p = rxFrame.copyOfRange(payloadStart, payloadEnd)

        fun u8(idx: Int): Int? = p.getOrNull(idx)?.let { it.toInt() and 0xFF }
        fun u16(idx: Int): Int? {
            val hi = u8(idx) ?: return null
            val lo = u8(idx + 1) ?: return null
            return (hi shl 8) or lo
        }

        // Standard Yamaha KWP2000 / FI diagnostic block mapping:
        // [0..1] RPM (uint16 or uint8 * 50)
        // [2] TPS (0..125 degrees or 0..255)
        // [3] Engine/Coolant Temp (byte - 40 °C)
        // [4] Intake Air Temp (byte - 40 °C)
        // [5] Intake Air Pressure MAP (kPa)
        // [6] Battery Voltage (byte * 0.1 V)
        // [7] O2 Voltage (byte * 0.005 V)
        // [8..9] Injector Duration (uint16 * 0.004 ms)
        // [10] Ignition Advance (byte * 0.5 - 64.0 deg)
        // [11] ISC Step
        // [12] Vehicle Speed (km/h)
        // [13] Switch Flags (bit0: MIL, bit1: SideStand, bit2: LeanAngle)
        val rpm = u16(0)
        val tpsRaw = u8(2)
        val tpsPct = tpsRaw?.let { (it * 100.0 / 255.0).coerceIn(0.0, 100.0) }
        val tpsVolt = tpsRaw?.let { (it * 5.0) / 255.0 }
        val ectC = u8(3)?.let { it - 40 }
        val iatC = u8(4)?.let { it - 40 }
        val mapKpa = u8(5)
        val batteryV = u8(6)?.let { it * 0.1 }
        val o2Volt = u8(7)?.let { it * 0.005 }
        val injMs = u16(8)?.let { it * 0.004 }
        val ignDeg = u8(10)?.let { it * 0.5 - 64.0 }
        val iscVal = u8(11)
        val speed = u8(12)
        val flags = u8(13)
        val stftByte = u8(14)
        val (afrRatio, afrCondition) = calculateLiveAfr(o2Volt, stftByte)

        return LiveEngineData(
            rpm = rpm,
            tpsPercent = tpsPct,
            tpsVoltage = tpsVolt,
            afrRatio = afrRatio,
            afrCondition = afrCondition,
            ectCelsius = ectC,
            iatCelsius = iatC,
            mapKpa = mapKpa,
            batteryVoltage = batteryV,
            o2Voltage = o2Volt,
            injectorMs = injMs,
            ignitionAdvanceDeg = ignDeg,
            iscValue = iscVal,
            speedKmh = speed,
            milOn = flags?.let { (it and 0x01) != 0 },
            sideStandDown = flags?.let { (it and 0x02) != 0 },
            bankAngleTripped = flags?.let { (it and 0x04) != 0 },
            rawFrameHex = rxFrame.toHexString(),
            protocolLabel = "Yamaha FI K-Line",
            timestamp = timestamp,
        )
    }

    /**
     * Parses Honda DTC response frame (active or history).
     * Pairs of bytes [major, minor] inside payload represent Honda DTCs (e.g. 0x08 0x01 -> 8-1).
     */
    fun decodeHondaDtcs(rxFrame: ByteArray, isHistory: Boolean): List<DtcEntry> {
        if (rxFrame.size < 5 || !HondaKlineProtocol.verifyChecksum(rxFrame)) return emptyList()
        val payload = HondaKlineProtocol.extractPayloadFromResponse(rxFrame) ?: return emptyList()
        val result = mutableListOf<DtcEntry>()
        var i = 0
        while (i + 1 < payload.size) {
            val major = payload[i].toInt() and 0xFF
            val minor = payload[i + 1].toInt() and 0xFF
            if (major in 1..99 && minor in 1..9) {
                result.add(DtcCatalog.lookupHondaDtc(major, minor, isHistory = isHistory))
            }
            i += 2
        }
        return result.distinctBy { "${it.code}_${it.isHistory}" }
    }

    /**
     * Parses Yamaha KWP2000 (0x58 count [dtcHi dtcLo status]...) or Classic FI DTC list.
     */
    fun decodeYamahaDtcs(rxFrame: ByteArray): List<DtcEntry> {
        if (rxFrame.size < 5 || !verifyKwpChecksum(rxFrame)) return emptyList()
        val svcIdx = rxFrame.indexOfFirst { (it.toInt() and 0xFF) == 0x58 }
        val result = mutableListOf<DtcEntry>()
        if (svcIdx >= 0 && svcIdx + 1 < rxFrame.size - 1) {
            val count = rxFrame[svcIdx + 1].toInt() and 0xFF
            var idx = svcIdx + 2
            var parsed = 0
            while (parsed < count && idx + 2 < rxFrame.size - 1) {
                val hi = rxFrame[idx].toInt() and 0xFF
                val lo = rxFrame[idx + 1].toInt() and 0xFF
                val status = rxFrame[idx + 2].toInt() and 0xFF
                val codeVal = if (hi == 0) lo else ((hi and 0x3F) * 10 + (lo and 0x0F))
                if (codeVal in 10..99) {
                    result.add(DtcCatalog.lookupYamahaDtc(codeVal, isHistory = (status and 0x80) == 0))
                }
                idx += 3
                parsed++
            }
        } else {
            // Classic single-byte Yamaha fault numbers inside payload
            for (i in 2 until rxFrame.size - 1) {
                val codeVal = rxFrame[i].toInt() and 0xFF
                if (codeVal in 10..99) {
                    result.add(DtcCatalog.lookupYamahaDtc(codeVal, isHistory = false))
                }
            }
        }
        return result.distinctBy { it.code }
    }

    /**
     * Computes live Air-Fuel Ratio (AFR) from O2 sensor voltage (and optional fuel trim byte).
     * Stoichiometric gasoline AFR = 14.7:1 at ~0.45V narrowband switching point.
     */
    fun calculateLiveAfr(o2Voltage: Double?, stftByte: Int? = null): Pair<Double?, String?> {
        if (o2Voltage == null && stftByte == null) return null to null

        val afr = when {
            stftByte != null && stftByte in 1..254 -> {
                val trimLambda = stftByte / 128.0
                val o2Adjust = if (o2Voltage != null && o2Voltage in 0.0..1.25) {
                    (0.45 - o2Voltage) * 0.14
                } else {
                    0.0
                }
                ((trimLambda + o2Adjust) * 14.7).coerceIn(10.5, 19.0)
            }

            o2Voltage != null -> {
                // Narrowband O2 (0.05V lean -> ~16.4, 0.45V stoich -> 14.7, 0.90V rich -> ~12.8)
                val clampedV = o2Voltage.coerceIn(0.0, 1.25)
                val lambda = (1.0 - (clampedV - 0.45) * 0.28).coerceIn(0.75, 1.28)
                (lambda * 14.7).coerceIn(11.0, 18.8)
            }

            else -> return null to null
        }

        val condition = when {
            afr < 13.8 -> "BOROS (RICH)"
            afr > 15.3 -> "IRIT (LEAN)"
            else -> "IDEAL (STOICH)"
        }
        return afr to condition
    }
}
