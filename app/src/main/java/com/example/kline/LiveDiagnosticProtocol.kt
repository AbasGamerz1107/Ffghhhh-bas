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

    fun verifyXorChecksum(fullFrame: ByteArray): Boolean {
        if (fullFrame.size < 4) return false
        var xor = 0
        for (i in 0 until fullFrame.size - 1) {
            xor = xor xor (fullFrame[i].toInt() and 0xFF)
        }
        return (xor and 0xFF) == (fullFrame.last().toInt() and 0xFF)
    }

    fun verifyOnesCompChecksum(fullFrame: ByteArray): Boolean {
        if (fullFrame.size < 4) return false
        var sum = 0
        for (i in 0 until fullFrame.size - 1) {
            sum += (fullFrame[i].toInt() and 0xFF)
        }
        return ((sum and 0xFF) xor 0xFF) == (fullFrame.last().toInt() and 0xFF)
    }

    fun verifyAnyChecksum(fullFrame: ByteArray): Boolean {
        if (fullFrame.size < 4) return false
        return verifyKwpChecksum(fullFrame) ||
            HondaKlineProtocol.verifyChecksum(fullFrame) ||
            verifyXorChecksum(fullFrame) ||
            verifyOnesCompChecksum(fullFrame)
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
    val YAMAHA_KWP_START_11 = buildKwpFrame(0x81, 0x11, 0xF1, 0x81)
    val YAMAHA_KWP_START_10 = buildKwpFrame(0x81, 0x10, 0xF1, 0x81)
    val YAMAHA_KWP_ALT_START = buildKwpFrame(0xC1, 0x33, 0xF1, 0x81)
    val YAMAHA_KWP_READ_DATA_01 = buildKwpFrame(0x82, 0x12, 0xF1, 0x21, 0x01)
    val YAMAHA_KWP_READ_DATA_02 = buildKwpFrame(0x82, 0x12, 0xF1, 0x21, 0x02)
    val YAMAHA_KWP_READ_DATA_00 = buildKwpFrame(0x82, 0x12, 0xF1, 0x21, 0x00)
    val YAMAHA_KWP_READ_11_01 = buildKwpFrame(0x82, 0x11, 0xF1, 0x21, 0x01)
    val YAMAHA_KWP_READ_10_01 = buildKwpFrame(0x82, 0x10, 0xF1, 0x21, 0x01)
    val YAMAHA_KWP_READ_DTC = buildKwpFrame(0x84, 0x12, 0xF1, 0x18, 0x00, 0xFF, 0x00)
    val YAMAHA_KWP_CLEAR_DTC = buildKwpFrame(0x83, 0x12, 0xF1, 0x14, 0xFF, 0x00)

    val YAMAHA_KWP_START_CANDIDATES = listOf(
        YAMAHA_KWP_START_COMM,
        YAMAHA_KWP_ALT_START,
        YAMAHA_KWP_START_11,
        YAMAHA_KWP_START_10,
    )

    val YAMAHA_KWP_POLL_CANDIDATES = listOf(
        YAMAHA_KWP_READ_DATA_01,
        YAMAHA_KWP_READ_DATA_02,
        YAMAHA_KWP_READ_DATA_00,
        YAMAHA_KWP_READ_11_01,
        YAMAHA_KWP_READ_10_01,
    )

    // Yamaha Classic 16040 / 15625 bps single-wire diagnostic query frames
    val YAMAHA_CLASSIC_INIT = byteArrayOf(0x80.toByte(), 0x01, 0x00, 0x81.toByte())
    val YAMAHA_CLASSIC_POLL_LIVE = byteArrayOf(0x02, 0x01, 0x00, 0x03)
    val YAMAHA_CLASSIC_READ_DTC = byteArrayOf(0x02, 0x02, 0x00, 0x04)
    val YAMAHA_CLASSIC_CLEAR_DTC = byteArrayOf(0x02, 0x03, 0x00, 0x05)

    val YAMAHA_CLASSIC_INIT_CANDIDATES = listOf(
        YAMAHA_CLASSIC_INIT,
        YAMAHA_CLASSIC_POLL_LIVE,
        byteArrayOf(0x01, 0x01, 0x00, 0x02),
        YAMAHA_KWP_START_COMM,
        YAMAHA_KWP_START_11,
        YAMAHA_KWP_START_10,
        YAMAHA_KWP_ALT_START,
        byteArrayOf(0x01),
        byteArrayOf(0x02),
        byteArrayOf(0x80.toByte()),
        byteArrayOf(0xFE.toByte()),
    )

    val YAMAHA_CLASSIC_POLL_CANDIDATES = listOf(
        YAMAHA_CLASSIC_POLL_LIVE,
        YAMAHA_CLASSIC_INIT,
        byteArrayOf(0x01, 0x01, 0x00, 0x02),
        HondaKlineProtocol.buildFrame(0x80, 0x01, 0x00),
        HondaKlineProtocol.buildFrame(0x02, 0x01, 0x00),
        YAMAHA_KWP_READ_DATA_01,
        YAMAHA_KWP_READ_DATA_02,
        YAMAHA_KWP_READ_11_01,
        YAMAHA_KWP_READ_10_01,
        byteArrayOf(0x01),
        byteArrayOf(0x02),
        byteArrayOf(0x80.toByte()),
        byteArrayOf(0xFE.toByte()),
        byteArrayOf(0x05),
    )

    val YAMAHA_CLASSIC_DTC_CANDIDATES = listOf(
        YAMAHA_CLASSIC_READ_DTC,
        byteArrayOf(0x80.toByte(), 0x02, 0x00, 0x82.toByte()),
        byteArrayOf(0x01, 0x02, 0x00, 0x03),
        YAMAHA_KWP_READ_DTC,
        buildKwpFrame(0x84, 0x11, 0xF1, 0x18, 0x00, 0xFF, 0x00),
        buildKwpFrame(0x84, 0x10, 0xF1, 0x18, 0x00, 0xFF, 0x00),
    )

    val YAMAHA_CLASSIC_CLEAR_DTC_CANDIDATES = listOf(
        YAMAHA_CLASSIC_CLEAR_DTC,
        byteArrayOf(0x80.toByte(), 0x03, 0x00, 0x83.toByte()),
        YAMAHA_KWP_CLEAR_DTC,
    )

    private fun trimLeadingGlitch(rxRaw: ByteArray): ByteArray {
        var idx = 0
        while (idx < rxRaw.size && idx < 4) {
            val b = rxRaw[idx].toInt() and 0xFF
            if (b != 0x00 && b != 0xFF) break
            idx++
        }
        return if (idx in 1 until rxRaw.size) rxRaw.copyOfRange(idx, rxRaw.size) else rxRaw
    }

    /**
     * Extracts a checksum-validated Honda diagnostic response frame, tolerating
     * leading/trailing line noise.
     */
    fun extractHondaValidSubframe(rxRaw: ByteArray): ByteArray? {
        if (rxRaw.size < 10) return null
        val trimmed = trimLeadingGlitch(rxRaw)
        if (trimmed.size >= 10 && HondaKlineProtocol.verifyChecksum(trimmed)) {
            return trimmed
        }
        for (i in 0..(rxRaw.size - 10)) {
            val hdr = rxRaw[i].toInt() and 0xFF
            val len = rxRaw[i + 1].toInt() and 0xFF
            val cmd = rxRaw[i + 2].toInt() and 0xFF
            if (hdr == 0x02 && cmd == 0x71 && len in 10..(rxRaw.size - i)) {
                val slice = rxRaw.copyOfRange(i, i + len)
                if (HondaKlineProtocol.verifyChecksum(slice)) return slice
            }
        }
        return null
    }

    private fun hasRealPayloadData(slice: ByteArray): Boolean {
        if (slice.size < 4) return false
        var nonTrivial = 0
        for (i in 0 until slice.size - 1) {
            val b = slice[i].toInt() and 0xFF
            if (b != 0x00 && b != 0xFF) nonTrivial++
        }
        val minNonTrivial = if (slice.size >= 6) 2 else 1
        return nonTrivial >= minNonTrivial
    }

    /**
     * Rejects known non-telemetry Yamaha bus idle / handshake ACK patterns
     * (e.g. 00 00 00 01 01, 01 00 00 00 01, or empty-payload ACK frames)
     * so they are never misread as live RPM/ECT engine data.
     */
    fun isYamahaIdleAck(frame: ByteArray): Boolean {
        val clean = trimLeadingGlitch(frame)
        if (clean.isEmpty()) return true
        if (frame.size == 5 &&
            (frame[0].toInt() and 0xFF) == 0x00 &&
            (frame[1].toInt() and 0xFF) == 0x00 &&
            (frame[2].toInt() and 0xFF) == 0x00 &&
            (frame[3].toInt() and 0xFF) == 0x01 &&
            (frame[4].toInt() and 0xFF) == 0x01
        ) {
            return true
        }
        if (clean.size <= 5) {
            val nonTrivialInner = clean.dropLast(1).count { (it.toInt() and 0xFF) > 1 }
            if (nonTrivialInner == 0) return true
        }
        return false
    }

    /**
     * Returns true when [frame] matches a known Yamaha TX request command or ISO 14230 request packet
     * (tester 0xF0..0xFF as source byte[2] or request SID), preventing K-Line TX echo false positives.
     */
    fun isYamahaTxCommandFrame(frame: ByteArray): Boolean {
        val clean = trimLeadingGlitch(frame)
        if (clean.isEmpty()) return true
        val knownTx = YAMAHA_KWP_START_CANDIDATES +
            YAMAHA_KWP_POLL_CANDIDATES +
            YAMAHA_CLASSIC_INIT_CANDIDATES +
            YAMAHA_CLASSIC_POLL_CANDIDATES +
            YAMAHA_CLASSIC_DTC_CANDIDATES +
            YAMAHA_CLASSIC_CLEAR_DTC_CANDIDATES
        if (knownTx.any { it.contentEquals(clean) || it.contentEquals(frame) }) return true

        val b0 = clean[0].toInt() and 0xFF
        if ((b0 and 0x80) != 0 && clean.size >= 5) {
            val tgt = clean[1].toInt() and 0xFF
            val src = clean[2].toInt() and 0xFF
            val sidIdx = if (b0 == 0x80 || b0 == 0xC0) 4 else 3
            val sid = clean.getOrNull(sidIdx)?.toInt()?.and(0xFF)
            if (src in 0xF0..0xFF && tgt !in 0xF0..0xFF) return true
            if (sid in setOf(0x10, 0x14, 0x18, 0x21, 0x22, 0x3E, 0x81, 0x82)) return true
        }
        return false
    }

    /**
     * Extracts a checksum-validated Yamaha KWP2000 or Classic FI frame from a raw RX buffer.
     */
    fun extractYamahaValidSubframe(rxRaw: ByteArray, minSize: Int = 5): ByteArray? {
        if (rxRaw.size < minSize) return null
        val trimmed = trimLeadingGlitch(rxRaw)
        if (isYamahaTxCommandFrame(trimmed) || isYamahaIdleAck(trimmed)) return null

        // 1) Scan for structurally valid KWP2000 3-byte or 4-byte header packets first (strict KWP checksum)
        for (i in 0..(rxRaw.size - minSize)) {
            val b0 = rxRaw[i].toInt() and 0xFF
            if (b0 in 0x81..0xBF || b0 in 0xC1..0xFF) {
                val dataLen = b0 and 0x3F
                val totalLen = 3 + dataLen + 1
                if (dataLen >= 2 && totalLen >= minSize && i + totalLen <= rxRaw.size) {
                    val slice = rxRaw.copyOfRange(i, i + totalLen)
                    if (verifyKwpChecksum(slice) &&
                        hasRealPayloadData(slice) &&
                        !isYamahaTxCommandFrame(slice) &&
                        !isYamahaIdleAck(slice)
                    ) {
                        return slice
                    }
                }
            }
            if ((b0 == 0x80 || b0 == 0xC0) && i + 4 < rxRaw.size) {
                val dataLen = rxRaw[i + 3].toInt() and 0xFF
                val totalLen = 4 + dataLen + 1
                if (dataLen in 2..64 && totalLen >= minSize && i + totalLen <= rxRaw.size) {
                    val slice = rxRaw.copyOfRange(i, i + totalLen)
                    if (verifyKwpChecksum(slice) &&
                        hasRealPayloadData(slice) &&
                        !isYamahaTxCommandFrame(slice) &&
                        !isYamahaIdleAck(slice)
                    ) {
                        return slice
                    }
                }
            }
        }

        // 2) Direct buffer check when trimmed/raw itself is a complete checksum-valid packet
        val isTrimmedIsoKwpShape = trimmed.size >= 7 && (
            ((trimmed[0].toInt() and 0xFF).let { it in 0x81..0xBF || it in 0xC1..0xFF } &&
                3 + (trimmed[0].toInt() and 0x3F) + 1 == trimmed.size) ||
                ((trimmed[0].toInt() and 0xFF).let { it == 0x80 || it == 0xC0 } &&
                    4 + (trimmed[3].toInt() and 0xFF) + 1 == trimmed.size)
            )
        val trimmedChecksumOk = if (isTrimmedIsoKwpShape) {
            verifyKwpChecksum(trimmed)
        } else {
            verifyAnyChecksum(trimmed)
        }
        if (trimmed.size >= minSize && trimmedChecksumOk && hasRealPayloadData(trimmed)) {
            return trimmed
        }
        if (verifyAnyChecksum(rxRaw) &&
            hasRealPayloadData(rxRaw) &&
            !isYamahaTxCommandFrame(rxRaw) &&
            !isYamahaIdleAck(rxRaw)
        ) {
            return rxRaw
        }

        // 3) Scan for embedded Classic length-framed packets [0x02 / 0x80 / 0x01 / 0x55 / 0xAA] + len
        for (i in 0..(rxRaw.size - minSize)) {
            val b0 = rxRaw[i].toInt() and 0xFF
            if (b0 in setOf(0x02, 0x80, 0x01, 0x55, 0xAA) && i + 2 < rxRaw.size) {
                val lenByte = rxRaw[i + 1].toInt() and 0xFF
                if (lenByte < 2) continue
                val candidateSizes = listOf(lenByte, lenByte + 3, lenByte + 4).distinct()
                for (sz in candidateSizes) {
                    if (sz >= minSize && i + sz <= rxRaw.size) {
                        val slice = rxRaw.copyOfRange(i, i + sz)
                        val checksumValid = verifyKwpChecksum(slice) ||
                            HondaKlineProtocol.verifyChecksum(slice) ||
                            verifyXorChecksum(slice)
                        if (checksumValid &&
                            hasRealPayloadData(slice) &&
                            !isYamahaTxCommandFrame(slice) &&
                            !isYamahaIdleAck(slice)
                        ) {
                            return slice
                        }
                    }
                }
            }
        }

        // 4) Anchored embedded 5B/6B Yamaha YDS stream packet ONLY for short stream buffers (<= 12 bytes)
        if (minSize <= 6 && rxRaw.size in 5..12) {
            val streamHeaders = setOf(0x01, 0x02, 0x55, 0x80, 0xAA)
            for (winSize in listOf(6, 5)) {
                if (winSize >= minSize && rxRaw.size >= winSize) {
                    for (i in 0..(rxRaw.size - winSize)) {
                        val b0 = rxRaw[i].toInt() and 0xFF
                        if (b0 !in streamHeaders) continue
                        val slice = rxRaw.copyOfRange(i, i + winSize)
                        val strictValid = verifyKwpChecksum(slice) ||
                            HondaKlineProtocol.verifyChecksum(slice) ||
                            verifyXorChecksum(slice)
                        if (strictValid &&
                            hasRealPayloadData(slice) &&
                            !isYamahaTxCommandFrame(slice) &&
                            !isYamahaIdleAck(slice)
                        ) {
                            return slice
                        }
                    }
                }
            }
        }
        return null
    }

    /**
     * Decodes Honda PGM-FI Table 0x10 / 0x11 / 0x17 K-Line response into accurate sensor readings.
     * Frame structure: [02] [Len] [71] [Table] [Payload...] [Checksum]
     */
    fun decodeHondaLiveFrame(rxFrame: ByteArray, timestamp: String): LiveEngineData? {
        val frame = extractHondaValidSubframe(rxFrame) ?: return null
        if ((frame[2].toInt() and 0xFF) == 0x7F) return null

        val tableId = frame[3].toInt() and 0xFF
        val payloadStart = if ((frame[2].toInt() and 0xFF) == 0x71) 4 else 3
        val payloadEnd = frame.size - 1
        if (payloadEnd - payloadStart < 6) return null
        val p = frame.copyOfRange(payloadStart, payloadEnd)

        fun u8(idx: Int): Int? = p.getOrNull(idx)?.let { it.toInt() and 0xFF }
        fun u8Valid(idx: Int): Int? = u8(idx)?.takeIf { it != 0xFF }
        fun u16(idx: Int): Int? {
            val hi = u8(idx) ?: return null
            val lo = u8(idx + 1) ?: return null
            return (hi shl 8) or lo
        }
        fun u16Valid(idx: Int): Int? = u16(idx)?.takeIf { it != 0xFFFF }

        val rpm = u16Valid(0)
        val tpsVolt = u8Valid(2)?.let { (it * 5.0) / 256.0 }
        val tpsPct = u8Valid(3)?.let { raw ->
            val scaled = if (raw <= 200) raw * 0.5 else (raw * 100.0) / 255.0
            scaled.coerceIn(0.0, 100.0)
        } ?: tpsVolt?.let { ((it - 0.45) / 4.05 * 100.0).coerceIn(0.0, 100.0) }

        val ectC = u8Valid(5)?.let { it - 40 }
        val iatC = u8Valid(7)?.let { it - 40 }
        val mapKpa = u8Valid(9)

        // Distinguish real Honda Table layouts accurately:
        // 1) Table 0x17: p[10] = Battery (x0.1V), p[11..12] = Injector (u16 * 0.004ms), p[13] = Ign, p[14] = IACV, p[15] = VSS, p[16] = O2, p[17] = Flags
        // 2) Table 0x10/0x11 Extended (20+ payload bytes where p[10..11] = FF or p[11] out of batt range, p[12] in 5.0..18.5V):
        //    p[12] = Battery, p[13] = VSS, p[14..15] = Injector, p[16] = Ign, p[17] = IACV, p[18] = O2, p[19] = Flags
        // 3) Table 0x10/0x11 Compact (19 payload bytes, p[11] = Battery, p[12] = VSS, p[13..14] = Injector, ...)
        val batteryV: Double?
        val speed: Int?
        val injMs: Double?
        val ignDeg: Double?
        val iscVal: Int?
        val o2Volt: Double?
        val flags: Int?
        val stftByte: Int?

        val raw10 = u8(10)
        val raw11 = u8(11)
        val raw12 = u8(12)

        if (tableId == 0x17 && !(raw10 == 0xFF && raw11 == 0xFF && raw12 in 50..185)) {
            batteryV = raw10?.takeIf { it != 0xFF }?.let { it / 10.0 }
            injMs = u16Valid(11)?.let { it * 0.004 }
            ignDeg = u8Valid(13)?.let { it * 0.5 - 64.0 }
            iscVal = u8Valid(14)
            speed = u8Valid(15)
            o2Volt = u8Valid(16)?.let { (it * 5.0) / 256.0 }
            flags = u8(17)
            stftByte = u8Valid(18)
        } else if (raw10 in 50..185 && (raw11 ?: 0xFF) < 32 && raw12 != null) {
            batteryV = raw10?.let { it / 10.0 }
            injMs = u16Valid(11)?.let { it * 0.004 }
            ignDeg = u8Valid(13)?.let { it * 0.5 - 64.0 }
            iscVal = u8Valid(14)
            speed = u8Valid(15)
            o2Volt = u8Valid(16)?.let { (it * 5.0) / 256.0 }
            flags = u8(17)
            stftByte = u8Valid(18)
        } else if (p.size >= 20 && (raw11 == 0xFF || raw11 !in 50..185) && raw12 in 50..185) {
            batteryV = raw12?.let { it / 10.0 }
            speed = u8Valid(13)
            injMs = u16Valid(14)?.let { it * 0.004 }
            ignDeg = u8Valid(16)?.let { it * 0.5 - 64.0 }
            iscVal = u8Valid(17)
            o2Volt = u8Valid(18)?.let { (it * 5.0) / 256.0 }
            flags = u8(19)
            stftByte = u8Valid(20)
        } else {
            batteryV = raw11?.takeIf { it != 0xFF }?.let { it / 10.0 }
                ?: raw10?.takeIf { it in 50..185 }?.let { it / 10.0 }
            speed = u8Valid(12)
            injMs = u16Valid(13)?.let { it * 0.004 }
            ignDeg = u8Valid(15)?.let { it * 0.5 - 64.0 }
            iscVal = u8Valid(16)
            o2Volt = u8Valid(17)?.let { (it * 5.0) / 256.0 }
            flags = u8(18)
            stftByte = u8Valid(19)
        }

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
            milOn = flags?.takeIf { it != 0xFF }?.let { (it and 0x01) != 0 },
            sideStandDown = flags?.takeIf { it != 0xFF }?.let { (it and 0x02) != 0 },
            bankAngleTripped = flags?.takeIf { it != 0xFF }?.let { (it and 0x04) != 0 },
            rawFrameHex = frame.toHexString(),
            protocolLabel = "Honda PGM-FI Table 0x${tableId.toString(16).uppercase().padStart(2, '0')}",
            timestamp = timestamp,
        )
    }

    /**
     * Decodes Yamaha KWP2000 (0x61 0x01/0x02), Classic multi-byte, Keihin AD-pair,
     * or 5/6-byte stream response into verified LiveEngineData.
     */
    fun decodeYamahaLiveFrame(rxFrame: ByteArray, timestamp: String): LiveEngineData? {
        val frame = extractYamahaValidSubframe(rxFrame, minSize = 5) ?: return null
        if (isYamahaTxCommandFrame(frame) || isYamahaIdleAck(frame)) return null

        // Reject KWP2000 Negative Response (0x7F)
        val firstHeader = frame[0].toInt() and 0xFF
        val kwpNackIdx = frame.indexOfFirst { (it.toInt() and 0xFF) == 0x7F }
        if (kwpNackIdx in 1..4 && frame.size <= 8) return null

        // Compact 5-byte or 6-byte Yamaha FI Classic YDS/dash stream telemetry packets:
        if (frame.size in 5..6) {
            fun f8(idx: Int): Int = frame[idx].toInt() and 0xFF
            val meaningfulBytes = frame.dropLast(1).count { (it.toInt() and 0xFF) > 1 }
            if (meaningfulBytes < 2) return null

            if (frame.size == 5) {
                val b0 = f8(0)
                val b1 = f8(1)
                val b2 = f8(2)
                val b3 = f8(3)
                val rpm = (b0 * 100).takeIf { it <= 16500 } ?: return null
                val speed = b1.takeIf { it <= 220 } ?: return null
                val ectC = b3.takeIf { it != 0xFF }?.let { if (it >= 40) it - 40 else it }
                if (ectC != null && ectC !in -25..160) return null
                return LiveEngineData(
                    rpm = rpm,
                    ectCelsius = ectC,
                    speedKmh = speed,
                    milOn = b2 in 11..99,
                    rawFrameHex = frame.toHexString(),
                    protocolLabel = "Yamaha FI Classic Stream (5B)",
                    timestamp = timestamp,
                )
            } else {
                val b0 = f8(0)
                val b1 = f8(1)
                val b2 = f8(2)
                val b3 = f8(3)
                val b4 = f8(4)
                val hasHeaderByte = b0 in setOf(0x01, 0x02, 0x55, 0x80, 0xAA)
                val rpm: Int?
                val tpsPct: Double?
                val ectC: Int?
                val batteryV: Double?
                val milFlag: Boolean
                if (hasHeaderByte) {
                    val rawRpm = (b1 shl 8) or b2
                    rpm = when {
                        rawRpm <= 16500 -> rawRpm
                        rawRpm in 16501..65534 && (rawRpm / 4) <= 16500 -> rawRpm / 4
                        else -> return null
                    }
                    tpsPct = null
                    milFlag = b3 in 11..99
                    ectC = b4.takeIf { it != 0xFF }?.let { if (it >= 40) it - 40 else it }
                    batteryV = null
                } else {
                    val rawRpm = (b0 shl 8) or b1
                    rpm = when {
                        rawRpm <= 16500 -> rawRpm
                        rawRpm in 16501..65534 && (rawRpm / 4) <= 16500 -> rawRpm / 4
                        else -> return null
                    }
                    tpsPct = b2.takeIf { it != 0xFF }?.let { (it * 100.0 / 255.0).coerceIn(0.0, 100.0) }
                    ectC = b3.takeIf { it != 0xFF }?.let { if (it >= 40) it - 40 else it }
                    batteryV = b4.takeIf { it in 55..185 }?.let { it * 0.1 }
                    if (b4 !in 55..185 && b4 != 0xFF) return null
                    milFlag = false
                }
                if (ectC != null && ectC !in -25..160) return null
                return LiveEngineData(
                    rpm = rpm,
                    tpsPercent = tpsPct,
                    ectCelsius = ectC,
                    batteryVoltage = batteryV,
                    milOn = milFlag,
                    rawFrameHex = frame.toHexString(),
                    protocolLabel = "Yamaha FI Classic Stream (6B)",
                    timestamp = timestamp,
                )
            }
        }

        // KWP2000 ReadDataByLocalIdentifier positive response (0x61) after 3-byte or 4-byte KWP header
        val b1 = frame[1].toInt() and 0xFF
        val b2 = frame[2].toInt() and 0xFF
        val b3 = frame.getOrNull(3)?.let { it.toInt() and 0xFF }
        val is3ByteKwp = (firstHeader in 0x81..0xBF || firstHeader in 0xC1..0xFF) &&
            (3 + (firstHeader and 0x3F) + 1 == frame.size)
        val is4ByteKwp = (firstHeader == 0x80 || firstHeader == 0xC0) &&
            frame.size >= 6 &&
            (4 + (b3 ?: 0) + 1 == frame.size)
        val hasTesterAddr = b1 in 0xF0..0xFF || b2 in 0xF0..0xFF
        val kwpSidIdx = when {
            is4ByteKwp && ((frame[4].toInt() and 0xFF) in setOf(0x61, 0x62)) -> 4
            is3ByteKwp && ((frame[3].toInt() and 0xFF) in setOf(0x61, 0x62)) -> 3
            (firstHeader and 0x80) != 0 && hasTesterAddr ->
                (2..minOf(4, frame.size - 2)).firstOrNull { (frame[it].toInt() and 0xFF) in setOf(0x61, 0x62) } ?: -1
            else -> -1
        }
        val kwpSid = if (kwpSidIdx >= 0) frame[kwpSidIdx].toInt() and 0xFF else -1
        val kwpHeaderExtra = if (kwpSid == 0x62) 3 else 2
        val isKwpPayload = kwpSidIdx in 2..4 && kwpSidIdx + kwpHeaderExtra < frame.size - 1
        val isLenFramedClassic = b1 in setOf(frame.size, frame.size - 1, frame.size - 2, frame.size - 3)
        val payloadStart = when {
            isKwpPayload -> kwpSidIdx + kwpHeaderExtra
            frame.size >= 10 && firstHeader in setOf(0x02, 0x80, 0x01) &&
                isLenFramedClassic &&
                b2 in setOf(0x61, 0x71) &&
                b3 in setOf(0x00, 0x01, 0x02, 0x10, 0x11, 0x17) -> 4
            frame.size >= 8 && isLenFramedClassic &&
                (b2 in setOf(0x00, 0x01, 0x10, 0x21, 0x61)) -> 3
            frame.size >= 8 && firstHeader in setOf(0x02, 0x80, 0x01) &&
                b1 in setOf(0x01, 0x02) && b2 == 0x00 -> 3
            firstHeader in setOf(0x02, 0x80, 0x01) && b1 in setOf(0x00, 0x01) -> 2
            else -> 2
        }
        val payloadEnd = frame.size - 1
        if (payloadEnd - payloadStart < 3) return null
        val p = frame.copyOfRange(payloadStart, payloadEnd)

        fun decodeCompactBlock(bytes: ByteArray): LiveEngineData? {
            fun u8(idx: Int): Int? = bytes.getOrNull(idx)?.let { it.toInt() and 0xFF }
            fun u8Valid(idx: Int): Int? = u8(idx)?.takeIf { it != 0xFF }
            fun u16(idx: Int): Int? {
                val hi = u8(idx) ?: return null
                val lo = u8(idx + 1) ?: return null
                return (hi shl 8) or lo
            }
            fun u16Valid(idx: Int): Int? = u16(idx)?.takeIf { it != 0xFFFF }

            val rawRpmU16 = u16Valid(0)
            val rpm = when {
                rawRpmU16 == null -> null
                rawRpmU16 <= 16500 -> rawRpmU16
                rawRpmU16 in 16501..65534 && (rawRpmU16 / 4) <= 16500 -> rawRpmU16 / 4
                else -> return null
            }
            val tpsRaw = u8Valid(2)
            val tpsPct = tpsRaw?.let { (it * 100.0 / 255.0).coerceIn(0.0, 100.0) }
            val tpsVolt = tpsRaw?.let { (it * 5.0) / 255.0 }
            val ectC = u8Valid(3)?.let { it - 40 }
            if (ectC != null && ectC !in -25..160) return null

            val iatC = u8Valid(4)?.let { it - 40 }
            if (iatC != null && iatC !in -25..120) return null

            val mapKpa = u8Valid(5)
            if (mapKpa != null && mapKpa !in 12..145) return null

            val battRaw = u8Valid(6)
            val batteryV = battRaw?.let { it * 0.1 }
            if (batteryV != null && batteryV !in 5.5..18.5) return null

            val o2Volt = u8Valid(7)?.let { it * 0.005 }
            val injMs = u16Valid(8)?.let { it * 0.004 }
            if (injMs != null && injMs !in 0.0..45.0) return null

            val ignRaw = u8Valid(10)
            val ignDeg = when {
                ignRaw == null -> null
                ignRaw == 0 && (rpm == null || rpm == 0) -> null
                else -> (ignRaw * 0.5 - 64.0).also { if (it !in -20.0..65.0) return null }
            }
            val iscVal = u8Valid(11)
            val speed = u8Valid(12)
            val flags = u8Valid(13)
            val stftByte = u8Valid(14)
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
                rawFrameHex = frame.toHexString(),
                protocolLabel = if (isKwpPayload) "Yamaha KWP2000 K-Line" else "Yamaha FI Classic K-Line",
                timestamp = timestamp,
            )
        }

        fun decodeAdPairBlock(bytes: ByteArray): LiveEngineData? {
            if (bytes.size < 18) return null
            fun u8(idx: Int): Int? = bytes.getOrNull(idx)?.let { it.toInt() and 0xFF }
            fun u8Valid(idx: Int): Int? = u8(idx)?.takeIf { it != 0xFF }
            fun u16(idx: Int): Int? {
                val hi = u8(idx) ?: return null
                val lo = u8(idx + 1) ?: return null
                return (hi shl 8) or lo
            }
            fun u16Valid(idx: Int): Int? = u16(idx)?.takeIf { it != 0xFFFF }

            val rawRpmU16 = u16Valid(0)
            val rpm = when {
                rawRpmU16 == null -> null
                rawRpmU16 <= 16500 -> rawRpmU16
                rawRpmU16 in 16501..65534 && (rawRpmU16 / 4) <= 16500 -> rawRpmU16 / 4
                else -> return null
            }
            val tpsVolt = u8Valid(2)?.let { (it * 5.0) / 256.0 }
            val tpsPct = u8Valid(3)?.let { raw ->
                val scaled = if (raw <= 200) raw * 0.5 else (raw * 100.0) / 255.0
                scaled.coerceIn(0.0, 100.0)
            } ?: tpsVolt?.let { ((it - 0.45) / 4.05 * 100.0).coerceIn(0.0, 100.0) }

            val ectC = u8Valid(5)?.let { it - 40 }
            if (ectC != null && ectC !in -25..160) return null
            val iatC = u8Valid(7)?.let { it - 40 }
            if (iatC != null && iatC !in -25..120) return null
            val mapKpa = u8Valid(9)
            if (mapKpa != null && mapKpa !in 12..145) return null

            val raw10 = u8(10)
            val raw11 = u8(11)
            val raw12 = u8(12)
            val battIdx: Int
            val speedIdx: Int
            val injIdx: Int
            val ignIdx: Int
            val iscIdx: Int
            val o2Idx: Int
            val flagsIdx: Int
            val stftIdx: Int
            if (raw10 in 55..185 && (raw11 ?: 0xFF) < 40) {
                battIdx = 10; injIdx = 11; ignIdx = 13; iscIdx = 14; speedIdx = 15; o2Idx = 16; flagsIdx = 17; stftIdx = 18
            } else if (bytes.size >= 20 && (raw11 == 0xFF || raw11 !in 55..185) && raw12 in 55..185) {
                battIdx = 12; speedIdx = 13; injIdx = 14; ignIdx = 16; iscIdx = 17; o2Idx = 18; flagsIdx = 19; stftIdx = 20
            } else {
                battIdx = 11; speedIdx = 12; injIdx = 13; ignIdx = 15; iscIdx = 16; o2Idx = 17; flagsIdx = 18; stftIdx = 19
            }

            val batteryV = u8Valid(battIdx)?.let { it * 0.1 } ?: return null
            if (batteryV !in 5.5..18.5) return null
            val speed = u8Valid(speedIdx)
            val injMs = u16Valid(injIdx)?.let { it * 0.004 }
            if (injMs != null && injMs !in 0.0..45.0) return null
            val ignDeg = u8Valid(ignIdx)?.let { it * 0.5 - 64.0 }
            if (ignDeg != null && ignDeg !in -20.0..65.0) return null
            val iscVal = u8Valid(iscIdx)
            val o2Volt = u8Valid(o2Idx)?.let { (it * 5.0) / 256.0 }
            val flags = u8Valid(flagsIdx)
            val stftByte = u8Valid(stftIdx)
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
                rawFrameHex = frame.toHexString(),
                protocolLabel = if (isKwpPayload) "Yamaha KWP2000 K-Line" else "Yamaha FI Classic K-Line",
                timestamp = timestamp,
            )
        }

        if (b2 == 0x71 && p.size >= 18) {
            return decodeAdPairBlock(p) ?: decodeCompactBlock(p)
        }
        return decodeCompactBlock(p) ?: decodeAdPairBlock(p)
    }

    /**
     * Parses Honda DTC response frame (active or history).
     * Pairs of bytes [major, minor] inside payload represent Honda DTCs (e.g. 0x08 0x01 -> 8-1).
     */
    fun decodeHondaDtcs(rxFrame: ByteArray, isHistory: Boolean): List<DtcEntry> {
        val trimmed = trimLeadingGlitch(rxFrame)
        if (trimmed.size < 5 || !HondaKlineProtocol.verifyChecksum(trimmed)) return emptyList()
        val payload = HondaKlineProtocol.extractPayloadFromResponse(trimmed) ?: return emptyList()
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
        val frame = extractYamahaValidSubframe(rxFrame, minSize = 5) ?: return emptyList()
        val kwpNackIdx = frame.indexOfFirst { (it.toInt() and 0xFF) == 0x7F }
        if (kwpNackIdx in 1..4 && frame.size <= 8) return emptyList()

        val svcIdx = frame.indexOfFirst { (it.toInt() and 0xFF) == 0x58 }
        val result = mutableListOf<DtcEntry>()
        if (svcIdx >= 0 && svcIdx + 1 < frame.size - 1) {
            val count = frame[svcIdx + 1].toInt() and 0xFF
            var idx = svcIdx + 2
            var parsed = 0
            while (parsed < count && idx + 2 < frame.size - 1) {
                val hi = frame[idx].toInt() and 0xFF
                val lo = frame[idx + 1].toInt() and 0xFF
                val status = frame[idx + 2].toInt() and 0xFF
                val codeVal = if (hi == 0) lo else ((hi and 0x3F) * 10 + (lo and 0x0F))
                if (codeVal in 10..99) {
                    result.add(DtcCatalog.lookupYamahaDtc(codeVal, isHistory = (status and 0x80) == 0))
                }
                idx += 3
                parsed++
            }
        } else {
            // Classic Yamaha fault numbers inside payload after [header, len/sub, ...]
            val payloadStart = if (frame.size >= 6 &&
                ((frame[1].toInt() and 0xFF) == frame.size - 3 || (frame[1].toInt() and 0xFF) == frame.size)
            ) {
                3
            } else {
                2
            }
            for (i in payloadStart until frame.size - 1) {
                val codeVal = frame[i].toInt() and 0xFF
                if (codeVal in 11..99) {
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
