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
