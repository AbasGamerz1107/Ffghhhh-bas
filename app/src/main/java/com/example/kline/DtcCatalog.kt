package com.example.kline

data class DtcEntry(
    val code: String,
    val brand: VehicleBrand,
    val title: String,
    val description: String,
    val fixHint: String,
    val isHistory: Boolean = false,
)

object DtcCatalog {

    private val hondaDtcMap: Map<String, Triple<String, String, String>> = mapOf(
        "1-1" to Triple("Sensor MAP (Tekanan Udara)", "Tegangan MAP terlalu rendah / kabel putus", "Cek soket sensor MAP/TP & kabel ke ECM"),
        "1-2" to Triple("Sensor MAP (Tekanan Udara)", "Tegangan MAP terlalu tinggi / korslet", "Periksa jalur selang vakum & pin MAP"),
        "7-1" to Triple("Sensor ECT / EOT (Suhu Mesin)", "Tegangan sensor suhu terlalu rendah", "Cek soket sensor ECT/EOT di blok mesin"),
        "7-2" to Triple("Sensor ECT / EOT (Suhu Mesin)", "Tegangan sensor suhu terlalu tinggi", "Periksa kabel putus atau sensor suhu rusak"),
        "8-1" to Triple("Sensor TP (Throttle Position)", "Tegangan bukaan gas tidak terbaca / rendah", "Cek soket TPS di throttle body & lakukan reset TP"),
        "8-2" to Triple("Sensor TP (Throttle Position)", "Tegangan bukaan gas terlalu tinggi", "Periksa sensor TPS & korsleting kabel 5V"),
        "9-1" to Triple("Sensor IAT (Suhu Udara Masuk)", "Tegangan IAT terlalu rendah", "Cek soket sensor IAT di box filter udara"),
        "9-2" to Triple("Sensor IAT (Suhu Udara Masuk)", "Tegangan IAT terlalu tinggi", "Periksa kabel sensor IAT ke ECM"),
        "11-1" to Triple("Sensor Kecepatan (VSS)", "Tidak ada sinyal putaran roda / girboks", "Periksa sensor VSS, magnet, dan kabel speedo"),
        "12-1" to Triple("Injektor Bahan Bakar", "Rangkaian koil injektor bermasalah", "Cek soket injektor, tahanan ~10-12 Ohm, & kabel"),
        "21-1" to Triple("Sensor O2 (Oksigen Knalpot)", "Tegangan sensor O2 tidak merespon", "Bersihkan/ganti sensor O2 dan cek soket knalpot"),
        "29-1" to Triple("Katup IACV / ISC (Langsam)", "Rangkaian motor langsam macet / putus", "Bersihkan saluran udara IACV & cek soket 4-pin"),
        "52-1" to Triple("Sensor CKP (Crankshaft Position)", "Sinyal pulser CKP terganggu (ACG)", "Cek soket spul/CKP di sebelah kanan mesin"),
        "54-1" to Triple("Bank Angle Sensor (BAS)", "Sensor kemiringan mendeteksi jatuh/putus", "Tegakkan motor & periksa soket BAS"),
        "86-1" to Triple("Komunikasi SmartKey / SCU", "Kegagalan sinkronisasi sinyal ECM-SCU", "Periksa ID Tag SmartKey & kabel K-Line/SCU"),
    )

    private val yamahaDtcMap: Map<String, Triple<String, String, String>> = mapOf(
        "12" to Triple("Sensor CKP / Crankshaft", "Tidak ada sinyal normal dari pulser CKP", "Periksa kabel & tahanan pulser CKP"),
        "13" to Triple("Sensor Tekanan Udara Masuk", "Sirkuit terbuka atau korsleting ke massa", "Cek soket & selang sensor tekanan udara"),
        "14" to Triple("Sistem Saluran Udara Masuk", "Selang vakum bocor / tersumbat", "Periksa selang sensor MAP tidak retak/lepas"),
        "15" to Triple("Sensor TPS (Throttle Position)", "Sirkuit sensor TPS terbuka / korslet", "Cek soket TPS & kalibrasi bukaan gas"),
        "16" to Triple("Sensor TPS Macet", "Nilai TPS tidak berubah saat mesin hidup", "Periksa mekanisme skep/kupu-kupu throttle"),
        "19" to Triple("Saklar Standar Samping", "Sirkuit biru/hitam standar samping putus", "Cek switch standar samping & relay starter"),
        "21" to Triple("Sensor Suhu Mesin / Coolant", "Sirkuit sensor suhu terbuka atau korslet", "Periksa soket sensor suhu di silinder"),
        "22" to Triple("Sensor Suhu Udara (IAT)", "Sirkuit sensor suhu udara bermasalah", "Periksa soket sensor di box filter udara"),
        "24" to Triple("Sensor O2 (Oksigen)", "Sinyal sensor O2 di luar batas normal", "Cek kabel O2 & kondisi pembakaran/knalpot"),
        "28" to Triple("Sensor Suhu Mesin / VVA", "Pembacaan suhu mesin tidak normal", "Cek sensor suhu & jalur pendingin"),
        "30" to Triple("Lean Angle Sensor (Kemiringan)", "Motor pernah terjatuh / sensor miring aktif", "Tegakkan motor, matikan lalu nyalakan kontak"),
        "33" to Triple("Koil Pengapian", "Kegagalan sirkuit primer koil busi", "Periksa soket koil, busi, & kabel ke ECU"),
        "37" to Triple("Katup ISC (Idle Speed Control)", "Putaran langsam terlalu tinggi/macet", "Bersihkan throttle body & reset ISC"),
        "39" to Triple("Injektor Bahan Bakar", "Sirkuit injektor terbuka atau korslet", "Periksa soket injektor & suplai 12V"),
        "41" to Triple("Saklar Lean Angle", "Sirkuit terbuka / korslet pada sensor jatuh", "Cek posisi & soket lean angle sensor"),
        "42" to Triple("Sensor Kecepatan Roda", "Tidak ada sinyal kecepatan dari roda depan/belakang", "Periksa sensor speed & kabel"),
        "43" to Triple("Tegangan Sistem Bahan Bakar", "ECU gagal memonitor tegangan aki/pompa", "Periksa aki, sekring utama, & relay fuel pump"),
        "44" to Triple("Kesalahan Baca/Tulis EEPROM ECU", "Gagal menyimpan nilai CO / memori ECU", "Reset ECU atau periksa kestabilan tegangan aki"),
        "46" to Triple("Tegangan Pengisian Aki Abnormal", "Tegangan kiprok/aki terlalu tinggi/rendah", "Cek kiprok/regulator, spul, & kondisi aki"),
        "50" to Triple("Memori Internal ECU", "Kesalahan memori internal ECU", "Periksa tegangan suplai ECU atau ganti ECU"),
        "61" to Triple("Sirkuit Motor ISC", "Korsleting / putus kabel motor ISC", "Periksa soket ISC 4-kabel di throttle body"),
        "79" to Triple("Overheating / Deteksi Panas Berlebih", "Suhu mesin melewati ambang batas aman", "Cek air radiator, kipas, & thermostat"),
    )

    fun lookupHondaDtc(codeByte1: Int, codeByte2: Int, isHistory: Boolean = false): DtcEntry {
        val codeStr = "${codeByte1}-${codeByte2}"
        val info = hondaDtcMap[codeStr]
        return if (info != null) {
            DtcEntry(
                code = "DTC $codeStr",
                brand = VehicleBrand.HONDA,
                title = info.first,
                description = info.second,
                fixHint = info.third,
                isHistory = isHistory,
            )
        } else {
            DtcEntry(
                code = "DTC $codeStr",
                brand = VehicleBrand.HONDA,
                title = "Kode Kerusakan Honda $codeStr",
                description = "Terdeteksi kode gangguan pada memori ECM Honda",
                fixHint = "Periksa kabel sensor terkait & tegangan suplai 5V ECM",
                isHistory = isHistory,
            )
        }
    }

    fun lookupYamahaDtc(codeNumber: Int, isHistory: Boolean = false): DtcEntry {
        val key = codeNumber.toString()
        val info = yamahaDtcMap[key]
        return if (info != null) {
            DtcEntry(
                code = "Kode $key",
                brand = VehicleBrand.YAMAHA,
                title = info.first,
                description = info.second,
                fixHint = info.third,
                isHistory = isHistory,
            )
        } else {
            DtcEntry(
                code = "Kode $key",
                brand = VehicleBrand.YAMAHA,
                title = "Kode Kerusakan Yamaha $key",
                description = "Terdeteksi kode gangguan pada memori ECU Yamaha",
                fixHint = "Periksa soket sensor terkait & lakukan penghapusan DTC setelah perbaikan",
                isHistory = isHistory,
            )
        }
    }
}
