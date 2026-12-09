package com.example

import com.example.kline.HondaKlineProtocol
import com.example.kline.LiveDiagnosticProtocol
import com.example.kline.VehicleCatalog
import com.example.usb.FtdiUsbDriver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveDiagnosticProtocolTest {

    @Test
    fun `decodeHondaLiveFrame parses accurate RPM TPS ECT Battery Injector and flags`() {
        // Payload (19 bytes):
        // RPM=1500 (0x05, 0xDC), TPS V=0x1E (0.59V), TPS %=0x00 (0.0%),
        // ECT V=0x40, ECT=125 -> 85°C, IAT V=0x50, IAT=72 -> 32°C,
        // MAP V=0x30, MAP=98 kPa, Atm=100, Batt=142 -> 14.2V, VSS=0,
        // Inj=650 (0x02, 0x8A) -> 2.60ms, Ign=148 -> 10.0 deg, ISC=45, O2=0x28, Flags=0x00
        val body = byteArrayOf(
            0x02, 24, 0x71, 0x10,
            0x05, 0xDC.toByte(),
            0x1E, 0x00,
            0x40, 125.toByte(),
            0x50, 72,
            0x30, 98,
            100, 142.toByte(),
            0,
            0x02, 0x8A.toByte(),
            148.toByte(),
            45,
            0x28,
            0x00,
        )
        val frame = body + HondaKlineProtocol.computeChecksum(body)
        val live = LiveDiagnosticProtocol.decodeHondaLiveFrame(frame, "12:00:00")
        assertNotNull(live)
        assertEquals(1500, live!!.rpm)
        assertEquals(0.0, live.tpsPercent!!, 0.1)
        assertEquals(85, live.ectCelsius)
        assertEquals(32, live.iatCelsius)
        assertEquals(98, live.mapKpa)
        assertEquals(14.2, live.batteryVoltage!!, 0.05)
        assertEquals(2.60, live.injectorMs!!, 0.05)
        assertEquals(10.0, live.ignitionAdvanceDeg!!, 0.1)
        assertEquals(false, live.milOn)
    }

    @Test
    fun `decodeYamahaLiveFrame parses KWP2000 sensor data accurately`() {
        // KWP2000 response: [8F] [F1] [12] [61] [01] + payload(14 bytes) + KWP checksum
        // RPM=1400 (0x05, 0x78), TPS=51 (20%), ECT=120 (80°C), IAT=70 (30°C),
        // MAP=95 kPa, Batt=128 (12.8V), O2=100 (0.50V), Inj=600 (2.40ms), Ign=150 (11.0°), ISC=32, Speed=0, Flags=0x02 (SideStand)
        val body = byteArrayOf(
            0x8F.toByte(), 0xF1.toByte(), 0x12, 0x61, 0x01,
            0x05, 0x78,
            51,
            120,
            70,
            95,
            128.toByte(),
            100,
            0x02, 0x58,
            150.toByte(),
            32,
            0,
            0x02,
        )
        val frame = body + LiveDiagnosticProtocol.computeKwpChecksum(body)
        val live = LiveDiagnosticProtocol.decodeYamahaLiveFrame(frame, "12:01:00")
        assertNotNull(live)
        assertEquals(1400, live!!.rpm)
        assertEquals(20.0, live.tpsPercent!!, 0.2)
        assertEquals(80, live.ectCelsius)
        assertEquals(30, live.iatCelsius)
        assertEquals(95, live.mapKpa)
        assertEquals(12.8, live.batteryVoltage!!, 0.05)
        assertEquals(2.40, live.injectorMs!!, 0.05)
        assertEquals(true, live.sideStandDown)
        assertEquals(false, live.milOn)
    }

    @Test
    fun `decodeHondaDtcs and decodeYamahaDtcs parse fault codes properly`() {
        val hondaBody = byteArrayOf(0x02, 0x09, 0x73, 0x01, 0x08, 0x01, 0x07, 0x01)
        val hondaFrame = hondaBody + HondaKlineProtocol.computeChecksum(hondaBody)
        val hondaDtcs = LiveDiagnosticProtocol.decodeHondaDtcs(hondaFrame, isHistory = false)
        assertEquals(2, hondaDtcs.size)
        assertEquals("DTC 8-1", hondaDtcs[0].code)
        assertEquals("DTC 7-1", hondaDtcs[1].code)

        val yamahaBody = byteArrayOf(0x86.toByte(), 0xF1.toByte(), 0x12, 0x58, 0x02, 0x00, 15, 0x80.toByte(), 0x00, 39, 0x80.toByte())
        val yamahaFrame = yamahaBody + LiveDiagnosticProtocol.computeKwpChecksum(yamahaBody)
        val yamahaDtcs = LiveDiagnosticProtocol.decodeYamahaDtcs(yamahaFrame)
        assertEquals(2, yamahaDtcs.size)
        assertEquals("Kode 15", yamahaDtcs[0].code)
        assertEquals("Kode 39", yamahaDtcs[1].code)
    }

    @Test
    fun `ftdi supports yamaha 16040 baud and catalog contains honda and yamaha`() {
        val (value, _) = FtdiUsbDriver.computeBaudDivisor(16040, isHighSpeedChip = false)
        assertEquals(187, value and 0x3FFF)
        assertTrue(VehicleCatalog.models.any { it.id == "nmax_new_turbo" })
        assertTrue(VehicleCatalog.models.any { it.id == "pcx_160_k1z" })
    }

    @Test
    fun `decodeHondaLiveFrame Table 0x17 and extended Table 0x10 read Battery and Injector accurately`() {
        // Real Honda Table 0x17 response format:
        // [02, 18, 71, 17, RPM(2), TPS_V, TPS_%, ECT_V, ECT_C, IAT_V, IAT_C, MAP_V, MAP_kPa, Batt(0x7C=12.4V), Inj(02 71=625->2.50ms), Ign(0x90=8.0deg), IACV, VSS, O2, Flags] + CS
        val body17 = byteArrayOf(
            0x02, 24, 0x71, 0x17,
            0x05, 0xDC.toByte(), // RPM = 1500
            0x1E, 0x00,          // TPS
            0xFF.toByte(), 0x7D, // ECT = 85 C
            0xFF.toByte(), 0xFF.toByte(), // IAT not equipped -> null
            0xFF.toByte(), 0xFF.toByte(), // MAP not equipped -> null
            0x7C,                // Battery = 124 -> 12.4 V
            0x02, 0x71,          // Injector = 625 * 0.004 = 2.50 ms
            0x90.toByte(),       // Ign = 144 * 0.5 - 64 = 8.0 deg
            0x28,                // IACV = 40
            0x00,                // VSS = 0
            0x2D,                // O2
            0x00,                // Flags
            0x00,                // STFT
        )
        val frame17 = body17 + HondaKlineProtocol.computeChecksum(body17)
        val live17 = LiveDiagnosticProtocol.decodeHondaLiveFrame(frame17, "12:00:01")
        assertNotNull(live17)
        assertEquals(1500, live17!!.rpm)
        assertEquals(85, live17.ectCelsius)
        assertEquals(null, live17.iatCelsius)
        assertEquals(null, live17.mapKpa)
        assertEquals(12.4, live17.batteryVoltage!!, 0.05)
        assertEquals(2.50, live17.injectorMs!!, 0.05)
        assertEquals(8.0, live17.ignitionAdvanceDeg!!, 0.1)

        // Extended 20-byte Table 0x10 with 0xFF at p[10..11], Batt=12.6V at p[12], Inj=2.60ms at p[14..15]
        val body10Ext = byteArrayOf(
            0x02, 25, 0x71, 0x10,
            0x06, 0x40,          // RPM = 1600
            0x20, 0x04,          // TPS = 2.0%
            0x40, 120,           // ECT = 80 C
            0x50, 70,            // IAT = 30 C
            0x30, 96,            // MAP = 96 kPa
            0xFF.toByte(), 0xFF.toByte(), // p[10..11] = FF FF
            0x7E,                // p[12] = 126 -> 12.6 V
            0x00,                // p[13] = VSS = 0
            0x02, 0x8A.toByte(), // p[14..15] = 650 -> 2.60 ms
            0x92.toByte(),       // p[16] = Ign = 9.0 deg
            0x22,                // p[17] = ISC
            0x28,                // p[18] = O2
            0x00,                // p[19] = Flags
        )
        val frame10Ext = body10Ext + HondaKlineProtocol.computeChecksum(body10Ext)
        val live10Ext = LiveDiagnosticProtocol.decodeHondaLiveFrame(frame10Ext, "12:00:02")
        assertNotNull(live10Ext)
        assertEquals(12.6, live10Ext!!.batteryVoltage!!, 0.05)
        assertEquals(2.60, live10Ext.injectorMs!!, 0.05)
    }

    @Test
    fun `decodeYamahaLiveFrame and decodeYamahaDtcs support Yamaha FI Classic frames and XOR checksum`() {
        // Yamaha FI Classic packet with leading 0x00 break glitch + header [02 01 ...] + 2's complement checksum
        val bodyClassic = byteArrayOf(
            0x02, 0x01,
            0x05, 0xDC.toByte(), // RPM = 1500
            51,                  // TPS ~20%
            122,                 // ECT = 82 C
            68,                  // IAT = 28 C
            99,                  // MAP = 99 kPa
            127,                 // Batt = 12.7 V
            90,                  // O2 = 0.45 V
            0x02, 0x58,          // Inj = 600 -> 2.40 ms
            148.toByte(),        // Ign = 10.0 deg
            30,                  // ISC = 30
            0,                   // Speed = 0
            0x00,                // Flags
        )
        val classicWithGlitch = byteArrayOf(0x00, 0xFF.toByte()) + bodyClassic + HondaKlineProtocol.computeChecksum(bodyClassic)
        val liveClassic = LiveDiagnosticProtocol.decodeYamahaLiveFrame(classicWithGlitch, "12:02:00")
        assertNotNull(liveClassic)
        assertEquals(1500, liveClassic!!.rpm)
        assertEquals(12.7, liveClassic.batteryVoltage!!, 0.05)
        assertEquals(2.40, liveClassic.injectorMs!!, 0.05)
        assertEquals(82, liveClassic.ectCelsius)

        // Classic DTC frame using XOR checksum: [02 02 15 39 XOR]
        val dtcBody = byteArrayOf(0x02, 0x02, 15, 39)
        var xor = 0
        for (b in dtcBody) xor = xor xor (b.toInt() and 0xFF)
        val dtcFrame = dtcBody + xor.toByte()
        val dtcs = LiveDiagnosticProtocol.decodeYamahaDtcs(dtcFrame)
        assertEquals(2, dtcs.size)
        assertEquals("Kode 15", dtcs[0].code)
        assertEquals("Kode 39", dtcs[1].code)
    }

    @Test
    fun `calculateLiveAfr computes accurate stoich rich and lean AFR`() {
        val (idealAfr, idealCond) = LiveDiagnosticProtocol.calculateLiveAfr(0.45)
        assertEquals(14.7, idealAfr!!, 0.05)
        assertEquals("IDEAL (STOICH)", idealCond)

        val (richAfr, richCond) = LiveDiagnosticProtocol.calculateLiveAfr(0.88)
        assertTrue(richAfr!! < 13.8)
        assertEquals("BOROS (RICH)", richCond)

        val (leanAfr, leanCond) = LiveDiagnosticProtocol.calculateLiveAfr(0.10)
        assertTrue(leanAfr!! > 15.3)
        assertEquals("IRIT (LEAN)", leanCond)
    }
}
