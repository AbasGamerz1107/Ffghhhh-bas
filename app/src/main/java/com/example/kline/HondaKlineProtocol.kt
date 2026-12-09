package com.example.kline

/**
 * Result of decoding an ECM/SCU SmartKey ID Tag payload.
 */
sealed class DecodedIdTag {
    /** Valid 9-digit SmartKey ID Tag (exact match to motorcycle's original barcode ID Tag). */
    data class Valid(
        val nineDigits: String,
        val rawPayloadHex: String,
    ) : DecodedIdTag()

    /** Confirmed empty/cleared 9-digit ID Tag state (after Renew or virgin ECM). */
    data class EmptyBlank(
        val rawPayloadHex: String,
    ) : DecodedIdTag()

    /** Response frame did not match a valid 9-digit or blank ID Tag format. */
    data class Unrecognized(
        val rawPayloadHex: String,
        val reason: String,
    ) : DecodedIdTag()
}

/**
 * Honda K-Line (ISO 9141-2 / Honda PGM-FI Diagnostic) protocol builder,
 * checksum verifier, TX-echo stripper, and 9-digit SmartKey ID Tag parser.
 */
object HondaKlineProtocol {

    // Standard Honda K-Line Wake-Up & Session Start frames
    val WAKEUP_FRAME = byteArrayOf(0xFE.toByte(), 0x04, 0x72, 0x8C.toByte())
    val START_DIAG_FRAME = byteArrayOf(0x72, 0x05, 0x00, 0xF0.toByte(), 0x99.toByte())

    /**
     * Honda 8-bit two's complement checksum:
     * checksum = (256 - (sum(bytes) & 0xFF)) & 0xFF
     */
    fun computeChecksum(dataWithoutChecksum: ByteArray): Byte {
        var sum = 0
        for (b in dataWithoutChecksum) {
            sum += (b.toInt() and 0xFF)
        }
        return ((256 - (sum and 0xFF)) and 0xFF).toByte()
    }

    fun buildFrame(vararg bytesWithoutChecksum: Int): ByteArray {
        val body = ByteArray(bytesWithoutChecksum.size) { i ->
            (bytesWithoutChecksum[i] and 0xFF).toByte()
        }
        val cs = computeChecksum(body)
        return body + cs
    }

    fun verifyChecksum(fullFrame: ByteArray): Boolean {
        if (fullFrame.size < 3) return false
        var sum = 0
        for (b in fullFrame) {
            sum += (b.toInt() and 0xFF)
        }
        return (sum and 0xFF) == 0
    }

    /**
     * Single-wire K-Line ties TX and RX together, causing every transmitted byte
     * to echo back immediately on RX (sometimes preceded by 1-4 break/idle 0x00/0xFF bytes).
     * Strips leading noise + TX echo cleanly if present.
     */
    fun stripTxEcho(txFrame: ByteArray, rxRaw: ByteArray): ByteArray {
        if (txFrame.isEmpty() || rxRaw.isEmpty()) return rxRaw

        // Skip up to 4 leading 0x00 / 0xFF glitch bytes from K-Line bus turn-around
        var startOffset = 0
        while (startOffset < rxRaw.size && startOffset < 4) {
            val b = rxRaw[startOffset].toInt() and 0xFF
            if (b != 0x00 && b != 0xFF) break
            startOffset++
        }

        // Build candidate offsets: 0, first non-00/FF byte, and small leading noise offsets for multi-byte TX
        val maxSearchOffset = if (txFrame.size >= 3) minOf(6, rxRaw.size - txFrame.size) else minOf(startOffset, rxRaw.size - txFrame.size)
        val candidateOffsets = LinkedHashSet<Int>()
        candidateOffsets.add(0)
        if (startOffset in 1..maxSearchOffset) candidateOffsets.add(startOffset)
        if (txFrame.size >= 3) {
            for (o in 1..maxSearchOffset) candidateOffsets.add(o)
        }
        for (offset in candidateOffsets) {
            if (offset >= 0 && rxRaw.size - offset >= txFrame.size) {
                var matches = true
                for (i in txFrame.indices) {
                    if (rxRaw[offset + i] != txFrame[i]) {
                        matches = false
                        break
                    }
                }
                if (matches) {
                    val afterEcho = rxRaw.copyOfRange(offset + txFrame.size, rxRaw.size)
                    // Also trim any stray leading 0x00/0xFF between echo and start of ECU frame
                    var cleanStart = 0
                    while (cleanStart < afterEcho.size && cleanStart < 2) {
                        val b = afterEcho[cleanStart].toInt() and 0xFF
                        if (b != 0x00 && b != 0xFF) break
                        cleanStart++
                    }
                    return if (cleanStart > 0 && cleanStart < afterEcho.size) {
                        afterEcho.copyOfRange(cleanStart, afterEcho.size)
                    } else {
                        afterEcho
                    }
                }
            }
        }

        return if (startOffset in 1 until rxRaw.size) {
            rxRaw.copyOfRange(startOffset, rxRaw.size)
        } else {
            rxRaw
        }
    }

    /**
     * Returns candidate Read SmartKey ID Tag K-Line request frames ordered for the selected generation.
     */
    fun readIdTagCommands(generation: ProtocolGeneration): List<ByteArray> {
        val gen1Cmds = listOf(
            // Honda K-Line SmartKey ECM ID block read commands (Table 0xD1 / 0x71 / 0x72)
            buildFrame(0x72, 0x05, 0x71, 0xD1),
            buildFrame(0x72, 0x06, 0x72, 0xD1, 0x00),
            buildFrame(0x72, 0x05, 0x73, 0xD1),
            buildFrame(0x72, 0x05, 0x71, 0x20),
        )
        val gen2Cmds = listOf(
            buildFrame(0x72, 0x05, 0x71, 0xD0),
            buildFrame(0x72, 0x06, 0x72, 0xD0, 0x00),
            buildFrame(0x72, 0x05, 0x72, 0x01),
            buildFrame(0x72, 0x05, 0x71, 0xD1),
        )
        val forzaCmds = listOf(
            buildFrame(0x72, 0x06, 0x72, 0xD1, 0x01),
            buildFrame(0x72, 0x05, 0x71, 0xD1),
            buildFrame(0x72, 0x05, 0x71, 0xD0),
        )
        return when (generation) {
            ProtocolGeneration.GEN1_KEIHIN -> gen1Cmds
            ProtocolGeneration.GEN2_SHINDENGEN -> gen2Cmds
            ProtocolGeneration.FORZA_SPORT -> forzaCmds
            ProtocolGeneration.AUTO -> (gen1Cmds + gen2Cmds + forzaCmds).distinctBy { it.contentHashCode() }
        }
    }

    /**
     * Returns candidate Renew / Clear SmartKey ID Tag K-Line write/erase sequences.
     * Clears the ECM stored 9-digit SmartKey ID Tag to blank state (0xFF / 0x00).
     */
    fun renewIdTagCommands(generation: ProtocolGeneration): List<ByteArray> {
        val gen1Renew = listOf(
            buildFrame(0x72, 0x09, 0x73, 0xD1, 0xFF, 0xFF, 0xFF, 0xFF),
            buildFrame(0x72, 0x09, 0x74, 0xD1, 0x00, 0x00, 0x00, 0x00),
            buildFrame(0x72, 0x05, 0x74, 0xD1),
        )
        val gen2Renew = listOf(
            buildFrame(0x72, 0x09, 0x73, 0xD0, 0xFF, 0xFF, 0xFF, 0xFF),
            buildFrame(0x72, 0x09, 0x74, 0xD0, 0x00, 0x00, 0x00, 0x00),
            buildFrame(0x72, 0x05, 0x74, 0xD0),
        )
        val forzaRenew = listOf(
            buildFrame(0x72, 0x09, 0x73, 0xD1, 0xFF, 0xFF, 0xFF, 0xFF),
            buildFrame(0x72, 0x05, 0x74, 0xD1),
        )
        return when (generation) {
            ProtocolGeneration.GEN1_KEIHIN -> gen1Renew
            ProtocolGeneration.GEN2_SHINDENGEN -> gen2Renew
            ProtocolGeneration.FORZA_SPORT -> forzaRenew
            ProtocolGeneration.AUTO -> (gen1Renew + gen2Renew).distinctBy { it.contentHashCode() }
        }
    }

    /**
     * Extracts payload bytes from a validated Honda K-Line response frame:
     * Expected structure: [Header (e.g. 0x02/0x72)] [Length] [Cmd/Sub...] [Payload...] [Checksum]
     */
    fun extractPayloadFromResponse(rxFrame: ByteArray): ByteArray? {
        if (rxFrame.size < 5) return null
        if (!verifyChecksum(rxFrame)) return null

        val declaredLen = rxFrame[1].toInt() and 0xFF
        val cleanFrame = if (declaredLen in 4..rxFrame.size) {
            rxFrame.copyOfRange(0, declaredLen)
        } else {
            rxFrame
        }

        // Reject negative response / NACK frames (e.g. length=4 with 0x7F or 0xFF error)
        if (cleanFrame.size <= 4) return null
        val payloadStart = when {
            cleanFrame.size >= 9 && (cleanFrame[2].toInt() and 0xFF) in setOf(0x71, 0x72, 0x73) -> 4
            cleanFrame.size >= 8 -> 3
            else -> 2
        }
        val payloadEnd = cleanFrame.size - 1 // exclude checksum byte
        if (payloadEnd <= payloadStart) return null
        return cleanFrame.copyOfRange(payloadStart, payloadEnd)
    }

    /**
     * Decodes a 9-digit SmartKey ID Tag from raw ECM payload bytes.
     * Supports:
     * 1) Blank state detection: all 0xFF or all 0x00 (or ASCII '-' / '0' / 'F' blank patterns) -> EmptyBlank
     * 2) 9 ASCII digit bytes ('0'..'9') -> exact 9-digit string
     * 3) 4-byte unsigned 32-bit Big-Endian integer in 1..999_999_999 -> zero-padded 9 digits
     * 4) 5-byte BCD encoded digits -> 9 digits
     */
    fun decodeSmartKeyIdTag(payload: ByteArray): DecodedIdTag {
        val hexStr = payload.toHexString()
        if (payload.isEmpty()) {
            return DecodedIdTag.Unrecognized(hexStr, "Payload kosong dari ECM")
        }

        // 1. Check strict Blank / Cleared state (0xFF..0xFF or 0x00..0x00)
        val allFf = payload.all { (it.toInt() and 0xFF) == 0xFF }
        val allZero = payload.all { (it.toInt() and 0xFF) == 0x00 }
        if (allFf || allZero) {
            return DecodedIdTag.EmptyBlank(hexStr)
        }

        // 2. Check 9+ ASCII digits or blank ASCII markers
        if (payload.size >= 9) {
            val firstNine = payload.copyOfRange(0, 9)
            if (firstNine.all { it == '-'.code.toByte() || it == 'F'.code.toByte() || it == 0xFF.toByte() || it == 0x00.toByte() }) {
                return DecodedIdTag.EmptyBlank(hexStr)
            }
            if (firstNine.all { (it.toInt() and 0xFF) in '0'.code..'9'.code }) {
                val asciiDigits = firstNine.map { (it.toInt() and 0xFF).toChar() }.joinToString("")
                return if (asciiDigits == "000000000") {
                    DecodedIdTag.EmptyBlank(hexStr)
                } else {
                    DecodedIdTag.Valid(asciiDigits, hexStr)
                }
            }
        }

        // 3. Check 4-byte Big-Endian uint32 (0..999,999,999)
        if (payload.size >= 4) {
            val fourBytes = if (payload.size == 4) payload else payload.copyOfRange(payload.size - 4, payload.size)
            val allSubFf = fourBytes.all { (it.toInt() and 0xFF) == 0xFF }
            val allSubZero = fourBytes.all { (it.toInt() and 0xFF) == 0x00 }
            if (allSubFf || allSubZero) {
                return DecodedIdTag.EmptyBlank(hexStr)
            }
            val value = ((fourBytes[0].toLong() and 0xFF) shl 24) or
                ((fourBytes[1].toLong() and 0xFF) shl 16) or
                ((fourBytes[2].toLong() and 0xFF) shl 8) or
                (fourBytes[3].toLong() and 0xFF)
            if (value in 1L..999_999_999L) {
                return DecodedIdTag.Valid(value.toString().padStart(9, '0'), hexStr)
            }
        }

        // 4. Check 5-byte BCD (nibbles 0..9)
        if (payload.size >= 5) {
            val sb = StringBuilder()
            var validBcd = true
            for (i in 0 until 5) {
                val b = payload[i].toInt() and 0xFF
                val hi = (b ushr 4) and 0x0F
                val lo = b and 0x0F
                if (hi > 9 || lo > 9) {
                    validBcd = false
                    break
                }
                sb.append(hi).append(lo)
            }
            if (validBcd) {
                val digits = sb.toString().takeLast(9)
                return if (digits == "000000000") {
                    DecodedIdTag.EmptyBlank(hexStr)
                } else {
                    DecodedIdTag.Valid(digits, hexStr)
                }
            }
        }

        return DecodedIdTag.Unrecognized(
            hexStr,
            "Format byte respons ECM tidak cocok dengan struktur ID Tag 9 digit",
        )
    }

    fun parseHexString(hex: String): ByteArray? {
        val cleaned = hex.replace(Regex("[\\s,:-]+"), "").uppercase()
        if (cleaned.isEmpty() || cleaned.length % 2 != 0) return null
        if (!cleaned.all { it in '0'..'9' || it in 'A'..'F' }) return null
        return ByteArray(cleaned.length / 2) { i ->
            cleaned.substring(i * 2, i * 2 + 2).toInt(16).toByte()
        }
    }
}

fun ByteArray.toHexString(): String =
    joinToString(" ") { "%02X".format(it.toInt() and 0xFF) }
