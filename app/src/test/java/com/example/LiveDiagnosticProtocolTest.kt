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

    @Test
    fun `decodeYamahaLiveFrame supports 5B 6B 3B-header 1s-comp and alt KWP2000 ECU IDs`() {
        // 1) 5-byte Yamaha FI Classic stream: [RPM/100=14 (1400), Speed=0, Fault=15, Temp=115 (75C), 1s-comp CS]
        val body5 = byteArrayOf(14, 0, 15, 115)
        val sum5 = body5.sumOf { it.toInt() and 0xFF } and 0xFF
        val csOnesComp = (sum5 xor 0xFF).toByte()
        val live5 = LiveDiagnosticProtocol.decodeYamahaLiveFrame(byteArrayOf(0x00) + body5 + csOnesComp, "12:03:00")
        assertNotNull(live5)
        assertEquals(1400, live5!!.rpm)
        assertEquals(0, live5.speedKmh)
        assertEquals(75, live5.ectCelsius)
        assertEquals(true, live5.milOn)

        // 2) 6-byte Yamaha FI Classic stream with header [01, RPM_Hi, RPM_Lo, Fault, Temp, KWP_CS]
        val body6Hdr = byteArrayOf(0x01, 0x05, 0xDC.toByte(), 0x00, 120) // RPM=1500, Fault=0, ECT=80C
        val live6Hdr = LiveDiagnosticProtocol.decodeYamahaLiveFrame(
            body6Hdr + LiveDiagnosticProtocol.computeKwpChecksum(body6Hdr),
            "12:03:01",
        )
        assertNotNull(live6Hdr)
        assertEquals(1500, live6Hdr!!.rpm)
        assertEquals(80, live6Hdr.ectCelsius)
        assertEquals(false, live6Hdr.milOn)

        // 3) 6-byte compact Yamaha stream without header: [RPM_Hi, RPM_Lo, TPS, Temp, Batt, XOR_CS]
        val body6Raw = byteArrayOf(0x06, 0x40, 51, 118, 125) // RPM=1600, TPS~20%, ECT=78C, Batt=12.5V
        var xor6 = 0
        for (b in body6Raw) xor6 = xor6 xor (b.toInt() and 0xFF)
        val live6Raw = LiveDiagnosticProtocol.decodeYamahaLiveFrame(body6Raw + xor6.toByte(), "12:03:02")
        assertNotNull(live6Raw)
        assertEquals(1600, live6Raw!!.rpm)
        assertEquals(20.0, live6Raw.tpsPercent!!, 0.2)
        assertEquals(78, live6Raw.ectCelsius)
        assertEquals(12.5, live6Raw.batteryVoltage!!, 0.05)

        // 4) 3-byte Classic header [02, 01, 00, ...] + 0x61 byte inside MAP (97 kPa) must not falsely shift KWP offset
        val bodyClassic3Hdr = byteArrayOf(
            0x02, 0x01, 0x00,
            0x05, 0x78,          // RPM = 1400
            51,                  // TPS ~20%
            122,                 // ECT = 82C
            68,                  // IAT = 28C
            0x61,                // MAP = 97 kPa (0x61 in payload!)
            126,                 // Batt = 12.6V
        )
        val liveClassic3Hdr = LiveDiagnosticProtocol.decodeYamahaLiveFrame(
            bodyClassic3Hdr + LiveDiagnosticProtocol.computeKwpChecksum(bodyClassic3Hdr),
            "12:03:03",
        )
        assertNotNull(liveClassic3Hdr)
        assertEquals(1400, liveClassic3Hdr!!.rpm)
        assertEquals(97, liveClassic3Hdr.mapKpa)
        assertEquals(12.6, liveClassic3Hdr.batteryVoltage!!, 0.05)

        // 5) KWP2000 response from ECU ID 0x11
        val bodyKwp11 = byteArrayOf(
            0x89.toByte(), 0xF1.toByte(), 0x11, 0x61, 0x01,
            0x05, 0xDC.toByte(), // RPM=1500
            25,                  // TPS~10%
            120,                 // ECT=80C
            70,                  // IAT=30C
            96,                  // MAP=96
            129.toByte(),        // Batt=12.9V
        )
        val liveKwp11 = LiveDiagnosticProtocol.decodeYamahaLiveFrame(
            bodyKwp11 + LiveDiagnosticProtocol.computeKwpChecksum(bodyKwp11),
            "12:03:04",
        )
        assertNotNull(liveKwp11)
        assertEquals(1500, liveKwp11!!.rpm)
        assertEquals(12.9, liveKwp11.batteryVoltage!!, 0.05)
    }

    @Test
    fun `decodeHondaLiveFrame keeps accurate injectorMs when RPM and VSS rise`() {
        // Table 0x17 with p[10]=0xFF and Injector rising from 2.18ms (0x0221) to 4.50ms (0x0465, lo=101 in 50..185)
        val body17Rev = byteArrayOf(
            0x02, 25, 0x71, 0x17,
            0x13, 0x88.toByte(), // RPM = 5000
            0x60, 0x50,          // TPS = 40%
            0x40, 125.toByte(),  // ECT = 85C
            0xFF.toByte(), 0xFF.toByte(),
            0xFF.toByte(), 0xFF.toByte(),
            0xFF.toByte(),       // p[10] = 0xFF
            0x04, 0x65,          // p[11..12] Injector = 1125 * 0.004 = 4.50 ms
            0xA0.toByte(),       // p[13] Ign
            0x00,                // p[14] IACV = 0
            0x00,                // p[15] VSS = 0
            0x2D,                // p[16] O2
            0x00,                // p[17] Flags
            0x80.toByte(),       // p[18] STFT
            0x00,                // p[19]
        )
        val frame17Rev = body17Rev + HondaKlineProtocol.computeChecksum(body17Rev)
        val live17Rev = LiveDiagnosticProtocol.decodeHondaLiveFrame(frame17Rev, "12:05:00")
        assertNotNull(live17Rev)
        assertEquals(5000, live17Rev!!.rpm)
        assertEquals(4.50, live17Rev.injectorMs!!, 0.05)

        // Table 0x10 (20-byte payload) where p[10]=0xFF, p[11]=Batt 14.0V, p[12]=VSS 65 km/h (in 50..185!)
        val body10Spin = byteArrayOf(
            0x02, 25, 0x71, 0x10,
            0x17, 0x70,          // RPM = 6000
            0x80.toByte(), 0x64, // TPS = 50%
            0x40, 125.toByte(),  // ECT = 85C
            0x50, 72,            // IAT = 32C
            0x30, 98,            // MAP = 98
            0xFF.toByte(),       // p[10] = FF
            140.toByte(),        // p[11] = Batt 14.0V
            65,                  // p[12] = VSS = 65 km/h
            0x04, 0x1A,          // p[13..14] Injector = 1050 * 0.004 = 4.20 ms
            0xA2.toByte(),       // p[15] Ign
            0x20,                // p[16] IACV
            0x2D,                // p[17] O2
            0x00,                // p[18] Flags
            0x80.toByte(),       // p[19] STFT
        )
        val frame10Spin = body10Spin + HondaKlineProtocol.computeChecksum(body10Spin)
        val live10Spin = LiveDiagnosticProtocol.decodeHondaLiveFrame(frame10Spin, "12:05:01")
        assertNotNull(live10Spin)
        assertEquals(6000, live10Spin!!.rpm)
        assertEquals(14.0, live10Spin.batteryVoltage!!, 0.05)
        assertEquals(65, live10Spin.speedKmh)
        assertEquals(4.20, live10Spin.injectorMs!!, 0.05)
    }

    @Test
    fun `decodeYamahaLiveFrame rejects unanchored bogus 5B slices and decodes KWP 0_25rpm and AFR`() {
        // KWP2000 0x61 0x01 with raw RPM = 24000 (0.25 rpm/bit -> 6000 RPM) and O2 = 0.45V -> AFR ~ 14.7
        val bodyKwpScaled = byteArrayOf(
            0x8F.toByte(), 0xFE.toByte(), 0x12, 0x61, 0x01,
            0x5D, 0xC0.toByte(), // 24000 * 0.25 = 6000 RPM
            102,                 // TPS ~40%
            122,                 // ECT = 82C
            72,                  // IAT = 32C
            97,                  // MAP = 97 kPa
            141.toByte(),        // Batt = 14.1V
            90,                  // O2 = 0.45V
            0x03, 0x84.toByte(), // Inj = 900 * 0.004 = 3.60ms
            160.toByte(),        // Ign
            28,                  // ISC
            45,                  // Speed
            0x00,                // Flags
        )
        val liveKwpScaled = LiveDiagnosticProtocol.decodeYamahaLiveFrame(
            bodyKwpScaled + LiveDiagnosticProtocol.computeKwpChecksum(bodyKwpScaled),
            "12:06:00",
        )
        assertNotNull(liveKwpScaled)
        assertEquals(6000, liveKwpScaled!!.rpm)
        assertEquals(14.7, liveKwpScaled.afrRatio!!, 0.1)
        assertEquals("IDEAL (STOICH)", liveKwpScaled.afrCondition)
        assertEquals(3.60, liveKwpScaled.injectorMs!!, 0.05)
    }

    @Test
    fun `decodeYamahaLiveFrame rejects TX command echoes so ignition OFF never shows fake RPM`() {
        val txEchoes = listOf(
            LiveDiagnosticProtocol.YAMAHA_KWP_START_COMM,
            LiveDiagnosticProtocol.YAMAHA_KWP_ALT_START,
            LiveDiagnosticProtocol.YAMAHA_KWP_READ_DATA_01,
            LiveDiagnosticProtocol.YAMAHA_CLASSIC_INIT,
            LiveDiagnosticProtocol.YAMAHA_CLASSIC_POLL_LIVE,
            byteArrayOf(0x00) + LiveDiagnosticProtocol.YAMAHA_KWP_START_COMM,
        )
        for (echo in txEchoes) {
            assertEquals(null, LiveDiagnosticProtocol.extractYamahaValidSubframe(echo))
            assertEquals(null, LiveDiagnosticProtocol.decodeYamahaLiveFrame(echo, "12:07:00"))
        }

        assertTrue(LiveDiagnosticProtocol.isYamahaTxCommandFrame(LiveDiagnosticProtocol.YAMAHA_KWP_START_COMM))
        assertTrue(LiveDiagnosticProtocol.isYamahaTxCommandFrame(LiveDiagnosticProtocol.YAMAHA_KWP_READ_DATA_01))

        val genuineResp = byteArrayOf(
            0x8F.toByte(), 0xF1.toByte(), 0x12, 0x61, 0x01,
            0x05, 0x78, 51, 120, 70, 95, 128.toByte(), 100,
            0x02, 0x58, 150.toByte(), 32, 0, 0x00,
        ).let { it + LiveDiagnosticProtocol.computeKwpChecksum(it) }
        assertTrue(!LiveDiagnosticProtocol.isYamahaTxCommandFrame(genuineResp))
        assertNotNull(LiveDiagnosticProtocol.decodeYamahaLiveFrame(genuineResp, "12:07:01"))
    }

    @Test
    fun `decodeYamahaLiveFrame rejects idle ACK and corrupt misaligned slices while decoding all Classic sensors accurately`() {
        // 1) Classic idle ACK 00 00 00 01 01 must NOT be treated as RPM=0 live telemetry
        val idleAck = byteArrayOf(0x00, 0x00, 0x00, 0x01, 0x01)
        assertTrue(LiveDiagnosticProtocol.isYamahaIdleAck(idleAck))
        assertEquals(null, LiveDiagnosticProtocol.extractYamahaValidSubframe(idleAck))
        assertEquals(null, LiveDiagnosticProtocol.decodeYamahaLiveFrame(idleAck, "12:08:00"))

        // 2) Corrupt 16-byte buffer with valid XOR checksum but impossible IAT=215C / Batt=2.0V / Inj=98ms must be rejected
        val corruptBody = byteArrayOf(
            0x02, 0x01,
            0x2A, 0x00,          // bogus RPM
            50,                  // TPS
            120,                 // ECT = 80C
            0xFF.toByte(),       // IAT skipped
            20,                  // MAP = 20
            20,                  // Battery = 2.0V (impossible!)
            0xFF.toByte(),       // O2 = FF (AFR would vanish!)
            0x60, 0x00,          // Inj = 98.30ms (impossible!)
            10,                  // Ign = -59.0 deg (impossible!)
            20,
            90,                  // bogus Speed = 90 km/h
        )
        var corruptXor = 0
        for (b in corruptBody) corruptXor = corruptXor xor (b.toInt() and 0xFF)
        assertEquals(null, LiveDiagnosticProtocol.decodeYamahaLiveFrame(corruptBody + corruptXor.toByte(), "12:08:01"))

        // 3) Genuine Classic FI full frame with 0.25 rpm/bit (20000 -> 5000 RPM) and all 9 sensors valid
        val classicFull = byteArrayOf(
            0x02, 18, 0x00,
            0x4E, 0x20,          // RPM = 20000 * 0.25 = 5000 RPM
            128.toByte(),        // TPS = 50.2%
            124,                 // ECT = 84C
            74,                  // IAT = 34C
            88,                  // MAP = 88 kPa
            142.toByte(),        // Batt = 14.2 V
            90,                  // O2 = 0.45 V -> AFR = 14.7
            0x03, 0xE8.toByte(), // Inj = 1000 * 0.004 = 4.00 ms
            172.toByte(),        // Ign = 172 * 0.5 - 64 = 22.0 deg
            35,                  // ISC = 35
            62,                  // VSS = 62 km/h
            0x00,                // Flags
            128.toByte(),        // STFT = 1.00
        )
        val decodedFull = LiveDiagnosticProtocol.decodeYamahaLiveFrame(
            classicFull + LiveDiagnosticProtocol.computeKwpChecksum(classicFull),
            "12:08:02",
        )
        assertNotNull(decodedFull)
        assertEquals(5000, decodedFull!!.rpm)
        assertEquals(14.7, decodedFull.afrRatio!!, 0.1)
        assertEquals(14.2, decodedFull.batteryVoltage!!, 0.05)
        assertEquals(84, decodedFull.ectCelsius)
        assertEquals(34, decodedFull.iatCelsius)
        assertEquals(88, decodedFull.mapKpa)
        assertEquals(4.00, decodedFull.injectorMs!!, 0.05)
        assertEquals(22.0, decodedFull.ignitionAdvanceDeg!!, 0.1)
        assertEquals(62, decodedFull.speedKmh)

        // 4) Keihin AD-pair Classic response [02, 24, 71, 10, ...] also decodes all 9 sensors accurately
        val keihinBody = byteArrayOf(
            0x02, 24, 0x71, 0x10,
            0x05, 0xDC.toByte(), // RPM = 1500
            0x1E, 0x00,          // TPS
            0x40, 125.toByte(),  // ECT = 85C
            0x50, 72,            // IAT = 32C
            0x30, 96,            // MAP = 96 kPa
            100,                 // Atm
            138.toByte(),        // Batt = 13.8V
            12,                  // VSS = 12 km/h
            0x02, 0x8A.toByte(), // Inj = 2.60ms
            152.toByte(),        // Ign = 12.0 deg
            40,                  // ISC
            23,                  // O2 ~ 0.45V
            0x00,                // Flags
        )
        val keihinFrame = keihinBody + HondaKlineProtocol.computeChecksum(keihinBody)
        val decodedKeihin = LiveDiagnosticProtocol.decodeYamahaLiveFrame(keihinFrame, "12:08:03")
        assertNotNull(decodedKeihin)
        assertEquals(1500, decodedKeihin!!.rpm)
        assertNotNull(decodedKeihin.afrRatio)
        assertEquals(13.8, decodedKeihin.batteryVoltage!!, 0.05)
        assertEquals(85, decodedKeihin.ectCelsius)
        assertEquals(32, decodedKeihin.iatCelsius)
        assertEquals(96, decodedKeihin.mapKpa)
        assertEquals(2.60, decodedKeihin.injectorMs!!, 0.05)
        assertEquals(12.0, decodedKeihin.ignitionAdvanceDeg!!, 0.1)
        assertEquals(12, decodedKeihin.speedKmh)

        // 5) stripTxEcho handles leading baud glitch before TX echo followed by genuine KWP reply
        val tx = LiveDiagnosticProtocol.YAMAHA_KWP_READ_DATA_01
        val genuineReply = byteArrayOf(
            0x8F.toByte(), 0xF1.toByte(), 0x12, 0x61, 0x01,
            0x05, 0x78, 51, 120, 70, 95, 128.toByte(), 100,
            0x02, 0x58, 150.toByte(), 32, 0, 0x00,
        ).let { it + LiveDiagnosticProtocol.computeKwpChecksum(it) }
        val noisyRx = byteArrayOf(0xFE.toByte(), 0x00) + tx + byteArrayOf(0x00) + genuineReply
        val stripped = HondaKlineProtocol.stripTxEcho(tx, noisyRx)
        assertTrue(stripped.contentEquals(genuineReply))
    }
}
