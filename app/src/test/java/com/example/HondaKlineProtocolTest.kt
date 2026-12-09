package com.example

import com.example.kline.DecodedIdTag
import com.example.kline.HondaKlineProtocol
import com.example.usb.FtdiUsbDriver
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HondaKlineProtocolTest {

    @Test
    fun `checksum matches Honda K-Line wakeup and start diag frames`() {
        assertTrue(HondaKlineProtocol.verifyChecksum(HondaKlineProtocol.WAKEUP_FRAME))
        assertTrue(HondaKlineProtocol.verifyChecksum(HondaKlineProtocol.START_DIAG_FRAME))

        val built = HondaKlineProtocol.buildFrame(0x72, 0x05, 0x71, 0xD1)
        assertTrue(HondaKlineProtocol.verifyChecksum(built))
        assertEquals(0x47.toByte(), built.last())
    }

    @Test
    fun `stripTxEcho removes single-wire K-Line echo bytes cleanly`() {
        val tx = byteArrayOf(0x72, 0x05, 0x71, 0xD1.toByte(), 0x47)
        val rxResponse = byteArrayOf(0x02, 0x09, 0x71, 0xD1.toByte(), 0x07, 0x5B, 0xCD.toByte(), 0x15, 0x8F.toByte())
        val rawCombined = tx + rxResponse

        val stripped = HondaKlineProtocol.stripTxEcho(tx, rawCombined)
        assertArrayEquals(rxResponse, stripped)

        val noisyCombined = byteArrayOf(0x00, 0xFF.toByte()) + tx + byteArrayOf(0x00) + rxResponse
        val strippedNoisy = HondaKlineProtocol.stripTxEcho(tx, noisyCombined)
        assertArrayEquals(rxResponse, strippedNoisy)
    }

    @Test
    fun `decodeSmartKeyIdTag decodes 4-byte uint32 into exact 9 digits`() {
        // 123456789 = 0x07 0x5B 0xCD 0x15
        val payload = byteArrayOf(0x07, 0x5B, 0xCD.toByte(), 0x15)
        val decoded = HondaKlineProtocol.decodeSmartKeyIdTag(payload)
        assertTrue(decoded is DecodedIdTag.Valid)
        assertEquals("123456789", (decoded as DecodedIdTag.Valid).nineDigits)

        // Leading-zero 9-digit tag: 004829173 = 0x00 0x49 0xAF 0xF5
        val payloadLeadingZero = byteArrayOf(0x00, 0x49, 0xAF.toByte(), 0xF5.toByte())
        val decodedZero = HondaKlineProtocol.decodeSmartKeyIdTag(payloadLeadingZero)
        assertTrue(decodedZero is DecodedIdTag.Valid)
        assertEquals("004829173", (decodedZero as DecodedIdTag.Valid).nineDigits)
    }

    @Test
    fun `decodeSmartKeyIdTag decodes 9 ASCII digits`() {
        val asciiPayload = "098765432".encodeToByteArray()
        val decoded = HondaKlineProtocol.decodeSmartKeyIdTag(asciiPayload)
        assertTrue(decoded is DecodedIdTag.Valid)
        assertEquals("098765432", (decoded as DecodedIdTag.Valid).nineDigits)
    }

    @Test
    fun `decodeSmartKeyIdTag detects completely empty blank state after renew`() {
        val ffBlank = byteArrayOf(0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte())
        assertTrue(HondaKlineProtocol.decodeSmartKeyIdTag(ffBlank) is DecodedIdTag.EmptyBlank)

        val zeroBlank = byteArrayOf(0x00, 0x00, 0x00, 0x00)
        assertTrue(HondaKlineProtocol.decodeSmartKeyIdTag(zeroBlank) is DecodedIdTag.EmptyBlank)

        val asciiZeroBlank = "000000000".encodeToByteArray()
        assertTrue(HondaKlineProtocol.decodeSmartKeyIdTag(asciiZeroBlank) is DecodedIdTag.EmptyBlank)
    }

    @Test
    fun `ftdi 10400 baud divisor computes exact value for K-Line`() {
        val (value, index) = FtdiUsbDriver.computeBaudDivisor(10400, isHighSpeedChip = false)
        assertEquals(0x4120, value)
        assertEquals(0, index)
    }
}
