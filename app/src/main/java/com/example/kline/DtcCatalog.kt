package com.example.kline

data class DtcEntry(
    val code: String,
    val brand: VehicleBrand,
    val title: String,
    val description: String,
    val fixHint: String,
    val isHistory: Boolean = false,
)

data class DtcDictionaryEntry(
    val code: String,
    val blinkPattern: String,
    val brand: VehicleBrand,
    val title: String,
    val description: String,
    val fixHint: String,
)

object DtcCatalog {

    val hondaMilDictionary: List<DtcDictionaryEntry> = listOf(
        DtcDictionaryEntry(
            code = "1-1",
            blinkPattern = "1 Kedipan Pendek",
            brand = VehicleBrand.HONDA,
            title = "Sensor MAP (Tekanan Udara Masuk)",
            description = "Tegangan sensor MAP terlalu rendah atau kabel putus",
            fixHint = "Cek soket sensor MAP/TP & kontinuitas kabel menuju ECM",
        ),
        DtcDictionaryEntry(
            code = "1-2",
            blinkPattern = "1 Kedipan Pendek",
            brand = VehicleBrand.HONDA,
            title = "Sensor MAP (Tekanan Udara Masuk)",
            description = "Tegangan sensor MAP terlalu tinggi atau korslet ke 5V",
            fixHint = "Periksa jalur selang vakum intake, soket, & pin sensor MAP",
        ),
        DtcDictionaryEntry(
            code = "7-1",
            blinkPattern = "7 Kedipan Pendek",
            brand = VehicleBrand.HONDA,
            title = "Sensor ECT / EOT (Suhu Mesin)",
            description = "Tegangan sensor suhu mesin terlalu rendah (korslet massa)",
            fixHint = "Cek soket sensor ECT di radiator/silinder atau EOT di blok mesin",
        ),
        DtcDictionaryEntry(
            code = "7-2",
            blinkPattern = "7 Kedipan Pendek",
            brand = VehicleBrand.HONDA,
            title = "Sensor ECT / EOT (Suhu Mesin)",
            description = "Tegangan sensor suhu mesin terlalu tinggi (rangkaian terbuka)",
            fixHint = "Periksa kabel sensor suhu putus atau ganti sensor ECT/EOT",
        ),
        DtcDictionaryEntry(
            code = "8-1",
            blinkPattern = "8 Kedipan Pendek",
            brand = VehicleBrand.HONDA,
            title = "Sensor TP (Throttle Position / Bukaan Gas)",
            description = "Tegangan bukaan gas tidak terbaca atau di bawah ambang 0.2V",
            fixHint = "Cek soket TPS di throttle body, pin kabel, & lakukan reset TP",
        ),
        DtcDictionaryEntry(
            code = "8-2",
            blinkPattern = "8 Kedipan Pendek",
            brand = VehicleBrand.HONDA,
            title = "Sensor TP (Throttle Position / Bukaan Gas)",
            description = "Tegangan bukaan gas terlalu tinggi (>4.8V)",
            fixHint = "Periksa sensor TPS rusak atau korsleting jalur VCC 5V",
        ),
        DtcDictionaryEntry(
            code = "9-1",
            blinkPattern = "9 Kedipan Pendek",
            brand = VehicleBrand.HONDA,
            title = "Sensor IAT (Suhu Udara Masuk)",
            description = "Tegangan sensor suhu udara masuk terlalu rendah",
            fixHint = "Cek soket sensor IAT di box filter udara / throttle body",
        ),
        DtcDictionaryEntry(
            code = "9-2",
            blinkPattern = "9 Kedipan Pendek",
            brand = VehicleBrand.HONDA,
            title = "Sensor IAT (Suhu Udara Masuk)",
            description = "Tegangan sensor suhu udara masuk terlalu tinggi / putus",
            fixHint = "Periksa kabel sensor IAT ke ECM & tahanan sensor",
        ),
        DtcDictionaryEntry(
            code = "11-1",
            blinkPattern = "1 Panjang, 1 Pendek (11)",
            brand = VehicleBrand.HONDA,
            title = "Sensor Kecepatan (VSS)",
            description = "Tidak ada sinyal putaran roda / girboks ke ECM",
            fixHint = "Periksa sensor VSS, magnet/rotor, sekring, & kabel speedo",
        ),
        DtcDictionaryEntry(
            code = "12-1",
            blinkPattern = "1 Panjang, 2 Pendek (12)",
            brand = VehicleBrand.HONDA,
            title = "Injektor Bahan Bakar",
            description = "Rangkaian koil injektor putus, soket kendor, atau korslet",
            fixHint = "Cek soket injektor, tahanan kumparan ~10-12 Ohm, & suplai +12V",
        ),
        DtcDictionaryEntry(
            code = "21-1",
            blinkPattern = "2 Panjang, 1 Pendek (21)",
            brand = VehicleBrand.HONDA,
            title = "Sensor O2 (Oksigen Knalpot)",
            description = "Tegangan sensor O2 tidak merespon atau campuran tidak terbaca",
            fixHint = "Bersihkan/ganti sensor O2, cek soket knalpot & kebocoran leher knalpot",
        ),
        DtcDictionaryEntry(
            code = "29-1",
            blinkPattern = "2 Panjang, 9 Pendek (29)",
            brand = VehicleBrand.HONDA,
            title = "Katup IACV / ISC (Langsam Otomatis)",
            description = "Rangkaian motor stepper langsam macet, putus, atau korslet",
            fixHint = "Bersihkan saluran udara IACV di throttle body & cek soket 4-pin",
        ),
        DtcDictionaryEntry(
            code = "33-1",
            blinkPattern = "3 Panjang, 3 Pendek (33)",
            brand = VehicleBrand.HONDA,
            title = "Memori EEPROM ECM",
            description = "Kesalahan pembacaan/penulisan memori EEPROM di dalam ECM",
            fixHint = "Hapus riwayat DTC, periksa kestabilan aki, atau periksa ECM",
        ),
        DtcDictionaryEntry(
            code = "52-1",
            blinkPattern = "5 Panjang, 2 Pendek (52)",
            brand = VehicleBrand.HONDA,
            title = "Sensor CKP (Crankshaft / ACG Starter)",
            description = "Sinyal pulser CKP terganggu sehingga starter ACG / pengapian mati",
            fixHint = "Cek soket spul/CKP di sisi kanan mesin, kabel terkelupas, & gap sensor",
        ),
        DtcDictionaryEntry(
            code = "54-1",
            blinkPattern = "5 Panjang, 4 Pendek (54)",
            brand = VehicleBrand.HONDA,
            title = "Bank Angle Sensor (BAS / Sensor Kemiringan)",
            description = "Sensor mendeteksi motor jatuh/miring >60° atau rangkaian putus",
            fixHint = "Tegakkan motor, matikan lalu nyalakan kontak, cek soket BAS",
        ),
        DtcDictionaryEntry(
            code = "67-1",
            blinkPattern = "6 Panjang, 7 Pendek (67)",
            brand = VehicleBrand.HONDA,
            title = "Sensor O2 / Katalis / Emisi",
            description = "Respon sensor O2 / heater di luar batas normal (varian Euro4/5)",
            fixHint = "Periksa kabel pemanas O2, kebocoran knalpot, & tekanan fuel pump",
        ),
        DtcDictionaryEntry(
            code = "86-1",
            blinkPattern = "8 Panjang, 6 Pendek (86)",
            brand = VehicleBrand.HONDA,
            title = "Komunikasi SmartKey / SCU",
            description = "Kegagalan sinkronisasi sinyal serial ECM dan modul SCU Keyless",
            fixHint = "Periksa ID Tag SmartKey 9 digit, kabel K-Line/IMMO ECM-SCU, & sekring",
        ),
        DtcDictionaryEntry(
            code = "91-1",
            blinkPattern = "9 Panjang, 1 Pendek (91)",
            brand = VehicleBrand.HONDA,
            title = "Koil Pengapian (Ignition Coil)",
            description = "Gangguan pada sirkuit primer koil pengapian busi",
            fixHint = "Periksa soket koil, cop busi, massa rangka, & kabel pemicu ECM",
        ),
    )

    val yamahaDtcDictionary: List<DtcDictionaryEntry> = listOf(
        DtcDictionaryEntry(
            code = "12",
            blinkPattern = "1 Panjang, 2 Pendek",
            brand = VehicleBrand.YAMAHA,
            title = "Sensor CKP / Crankshaft",
            description = "Tidak ada sinyal pulser normal yang masuk dari sensor CKP",
            fixHint = "Periksa soket pulser CKP, tahanan kumparan, & tonjolan magnet",
        ),
        DtcDictionaryEntry(
            code = "13",
            blinkPattern = "1 Panjang, 3 Pendek",
            brand = VehicleBrand.YAMAHA,
            title = "Sensor Tekanan Udara Masuk (IAPS)",
            description = "Sirkuit sensor tekanan udara terbuka atau korsleting ke massa",
            fixHint = "Cek soket sensor 3-in-1/MAQS, kabel 5V, & pin ke ECU",
        ),
        DtcDictionaryEntry(
            code = "14",
            blinkPattern = "1 Panjang, 4 Pendek",
            brand = VehicleBrand.YAMAHA,
            title = "Sistem Saluran Udara Masuk",
            description = "Selang vakum sensor tekanan udara bocor, terlepas, atau tersumbat",
            fixHint = "Periksa selang sensor MAP/IAPS tidak retak, tertekuk, atau lepas",
        ),
        DtcDictionaryEntry(
            code = "15",
            blinkPattern = "1 Panjang, 5 Pendek",
            brand = VehicleBrand.YAMAHA,
            title = "Sensor TPS (Throttle Position)",
            description = "Sirkuit sensor bukaan gas TPS terbuka atau korsleting",
            fixHint = "Cek soket TPS pada throttle body & kabel biru/kuning/hitam",
        ),
        DtcDictionaryEntry(
            code = "16",
            blinkPattern = "1 Panjang, 6 Pendek",
            brand = VehicleBrand.YAMAHA,
            title = "Sensor TPS Macet (Stuck)",
            description = "Tegangan TPS tetap diam / tidak berubah saat mesin berakselerasi",
            fixHint = "Periksa mekanisme koin/skep throttle & ganti sensor TPS jika macet",
        ),
        DtcDictionaryEntry(
            code = "19",
            blinkPattern = "1 Panjang, 9 Pendek",
            brand = VehicleBrand.YAMAHA,
            title = "Saklar Standar Samping (Sidestand)",
            description = "Sirkuit kabel biru/hitam standar samping putus atau error",
            fixHint = "Cek switch standar samping, konektor bawah dek, & relay starter",
        ),
        DtcDictionaryEntry(
            code = "20",
            blinkPattern = "2 Panjang, 0 Pendek",
            brand = VehicleBrand.YAMAHA,
            title = "Sensor Tekanan Udara & Atmosfer",
            description = "Selisih nilai sensor intake & tekanan atmosfer di luar toleransi",
            fixHint = "Cek kondisi sensor MAQS / bersihkan lubang sensor throttle body",
        ),
        DtcDictionaryEntry(
            code = "21",
            blinkPattern = "2 Panjang, 1 Pendek",
            brand = VehicleBrand.YAMAHA,
            title = "Sensor Suhu Mesin / Coolant (ECT/EOT)",
            description = "Sirkuit sensor suhu mesin terbuka atau korsleting",
            fixHint = "Periksa soket sensor suhu di kepala silinder & tahanan NTC",
        ),
        DtcDictionaryEntry(
            code = "22",
            blinkPattern = "2 Panjang, 2 Pendek",
            brand = VehicleBrand.YAMAHA,
            title = "Sensor Suhu Udara Masuk (IAT)",
            description = "Sirkuit sensor suhu udara masuk terbuka atau korslet",
            fixHint = "Periksa soket sensor suhu di box filter udara / unit MAQS",
        ),
        DtcDictionaryEntry(
            code = "24",
            blinkPattern = "2 Panjang, 4 Pendek",
            brand = VehicleBrand.YAMAHA,
            title = "Sensor O2 (Oksigen Knalpot)",
            description = "Sinyal sensor O2 tidak normal atau di luar rentang kerja",
            fixHint = "Cek kabel sensor O2, kebersihan ujung sensor, & kebocoran knalpot",
        ),
        DtcDictionaryEntry(
            code = "28",
            blinkPattern = "2 Panjang, 8 Pendek",
            brand = VehicleBrand.YAMAHA,
            title = "Sensor Suhu Mesin / Sistem VVA",
            description = "Pembacaan sensor suhu blok tidak stabil / di luar rentang",
            fixHint = "Periksa sensor suhu, air radiator, & jalur kabel ke ECU",
        ),
        DtcDictionaryEntry(
            code = "30",
            blinkPattern = "3 Panjang, 0 Pendek",
            brand = VehicleBrand.YAMAHA,
            title = "Lean Angle Sensor (Sensor Jatuh Aktif)",
            description = "Sensor kemiringan mendeteksi motor terjatuh (>65°) lalu memutus mesin",
            fixHint = "Tegakkan motor, putar kunci kontak OFF lalu ON kembali & hapus DTC",
        ),
        DtcDictionaryEntry(
            code = "31",
            blinkPattern = "3 Panjang, 1 Pendek",
            brand = VehicleBrand.YAMAHA,
            title = "Koreksi Bahan Bakar Terlalu Irit (Lean)",
            description = "Umpan balik O2 menunjukkan campuran udara-bensin terlalu miskin",
            fixHint = "Cek tekanan pompa bensin (fuel pump), filter bensin, & injektor mampet",
        ),
        DtcDictionaryEntry(
            code = "32",
            blinkPattern = "3 Panjang, 2 Pendek",
            brand = VehicleBrand.YAMAHA,
            title = "Koreksi Bahan Bakar Terlalu Boros (Rich)",
            description = "Umpan balik O2 menunjukkan campuran udara-bensin terlalu kaya",
            fixHint = "Periksa filter udara kotor, injektor bocor, & setelan CO",
        ),
        DtcDictionaryEntry(
            code = "33",
            blinkPattern = "3 Panjang, 3 Pendek",
            brand = VehicleBrand.YAMAHA,
            title = "Koil Pengapian (Ignition Coil)",
            description = "Kegagalan sirkuit primer koil pengapian busi",
            fixHint = "Periksa soket koil, busi, cop busi, & kabel dari ECU",
        ),
        DtcDictionaryEntry(
            code = "37",
            blinkPattern = "3 Panjang, 7 Pendek",
            brand = VehicleBrand.YAMAHA,
            title = "Katup ISC (Idle Speed Control)",
            description = "Putaran langsam terlalu tinggi atau mekanisme katup ISC macet",
            fixHint = "Bersihkan saluran ISC pada throttle body & lakukan reset ISC",
        ),
        DtcDictionaryEntry(
            code = "39",
            blinkPattern = "3 Panjang, 9 Pendek",
            brand = VehicleBrand.YAMAHA,
            title = "Injektor Bahan Bakar",
            description = "Sirkuit injektor bahan bakar terbuka atau korsleting",
            fixHint = "Periksa soket injektor, tahanan ~12 Ohm, & suplai 12V dari main switch",
        ),
        DtcDictionaryEntry(
            code = "41",
            blinkPattern = "4 Panjang, 1 Pendek",
            brand = VehicleBrand.YAMAHA,
            title = "Saklar Lean Angle (Open / Short)",
            description = "Sirkuit terbuka atau korslet pada sensor kemiringan motor",
            fixHint = "Cek posisi pemasangan & soket kabel lean angle sensor",
        ),
        DtcDictionaryEntry(
            code = "42",
            blinkPattern = "4 Panjang, 2 Pendek",
            brand = VehicleBrand.YAMAHA,
            title = "Sensor Kecepatan Roda (VSS)",
            description = "Tidak ada sinyal kecepatan dari sensor roda depan/belakang",
            fixHint = "Periksa sensor speed/ABS, jarak rotor, & kabel speedometer",
        ),
        DtcDictionaryEntry(
            code = "43",
            blinkPattern = "4 Panjang, 3 Pendek",
            brand = VehicleBrand.YAMAHA,
            title = "Tegangan Sistem Bahan Bakar",
            description = "ECU gagal memonitor tegangan aki menuju injektor & fuel pump",
            fixHint = "Periksa kondisi aki, sekring utama, & relay pompa bahan bakar",
        ),
        DtcDictionaryEntry(
            code = "44",
            blinkPattern = "4 Panjang, 4 Pendek",
            brand = VehicleBrand.YAMAHA,
            title = "Kesalahan Baca/Tulis EEPROM ECU",
            description = "ECU gagal membaca atau menyimpan nilai penyetelan CO / memori",
            fixHint = "Hapus riwayat DTC, stabilkan tegangan aki, & cek nilai CO",
        ),
        DtcDictionaryEntry(
            code = "46",
            blinkPattern = "4 Panjang, 6 Pendek",
            brand = VehicleBrand.YAMAHA,
            title = "Tegangan Pengisian Aki Abnormal",
            description = "Tegangan pengisian kiprok ke sistem kelistrikan terlalu tinggi/rendah",
            fixHint = "Ukur output kiprok/regulator (~13.8-14.6V), cek spul, & kondisi aki",
        ),
        DtcDictionaryEntry(
            code = "48",
            blinkPattern = "4 Panjang, 8 Pendek",
            brand = VehicleBrand.YAMAHA,
            title = "Solenoid VVA (Variable Valve Actuation)",
            description = "Gangguan rangkaian solenoid penggerak VVA (NMAX/Aerox/R15)",
            fixHint = "Cek soket solenoid VVA di kepala silinder & tahanan kumparan",
        ),
        DtcDictionaryEntry(
            code = "50",
            blinkPattern = "5 Panjang, 0 Pendek",
            brand = VehicleBrand.YAMAHA,
            title = "Memori Internal ECU",
            description = "Terdeteksi kerusakan pada memori internal prosesor ECU",
            fixHint = "Periksa tegangan suplai & massa ECU; ganti unit ECU jika berulang",
        ),
        DtcDictionaryEntry(
            code = "61",
            blinkPattern = "6 Panjang, 1 Pendek",
            brand = VehicleBrand.YAMAHA,
            title = "Sirkuit Motor Stepper ISC",
            description = "Korsleting atau kabel putus pada motor stepper ISC 4-kabel",
            fixHint = "Periksa soket ISC 4-pin di throttle body & pin kabel ke ECU",
        ),
        DtcDictionaryEntry(
            code = "70",
            blinkPattern = "7 Panjang, 0 Pendek",
            brand = VehicleBrand.YAMAHA,
            title = "Sistem Stop & Start / SMG",
            description = "Idle timer / perintah pemutus mesin SMG melebihi batas kerja",
            fixHint = "Cek tegangan aki, sensor suhu mesin, & tombol Stop & Start System",
        ),
        DtcDictionaryEntry(
            code = "79",
            blinkPattern = "7 Panjang, 9 Pendek",
            brand = VehicleBrand.YAMAHA,
            title = "Overheating (Panas Berlebih)",
            description = "Suhu mesin melewati ambang batas aman dan memicu proteksi ECU",
            fixHint = "Periksa air radiator, kerja kipas radiator, waterpump, & thermostat",
        ),
        DtcDictionaryEntry(
            code = "84",
            blinkPattern = "8 Panjang, 4 Pendek",
            brand = VehicleBrand.YAMAHA,
            title = "Sirkuit Solenoid VVA (Open/Short)",
            description = "Sirkuit penggerak VVA terbuka atau korsleting ke massa/12V",
            fixHint = "Periksa kabel & soket aktuator VVA di sisi kiri silinder",
        ),
    )

    private val hondaDtcMap: Map<String, DtcDictionaryEntry> =
        hondaMilDictionary.associateBy { it.code }

    private val yamahaDtcMap: Map<String, DtcDictionaryEntry> =
        yamahaDtcDictionary.associateBy { it.code }

    fun lookupHondaDtc(codeByte1: Int, codeByte2: Int, isHistory: Boolean = false): DtcEntry {
        val codeStr = "${codeByte1}-${codeByte2}"
        val info = hondaDtcMap[codeStr]
        return if (info != null) {
            DtcEntry(
                code = "DTC $codeStr",
                brand = VehicleBrand.HONDA,
                title = info.title,
                description = "${info.description} (${info.blinkPattern})",
                fixHint = info.fixHint,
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
                title = info.title,
                description = "${info.description} (${info.blinkPattern})",
                fixHint = info.fixHint,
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
