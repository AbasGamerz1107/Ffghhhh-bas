package com.example.kline

enum class ProtocolGeneration(
    val label: String,
    val description: String,
) {
    AUTO(
        label = "Auto-Detect (Semua Keyless)",
        description = "Mendeteksi otomatis tipe ECM Keihin / Shindengen Gen-1 & Gen-2",
    ),
    GEN1_KEIHIN(
        label = "Honda Keyless Gen-1 (Keihin)",
        description = "Vario 125/150 K59J/K60R, PCX 150 K97, ADV 150 K0W, Scoopy K2F",
    ),
    GEN2_SHINDENGEN(
        label = "Honda Keyless Gen-2 / Euro5",
        description = "PCX 160 K1Z, Vario 160 K2S, ADV 160 K2V, Stylo 160 K3V",
    ),
    FORZA_SPORT(
        label = "Honda Forza / Sport Keyless",
        description = "Forza 250 K0B, SH150i, Super Cub C125, CBR250RR",
    ),
}

data class HondaKeylessModel(
    val id: String,
    val name: String,
    val chassisCode: String,
    val yearRange: String,
    val generation: ProtocolGeneration,
    val ecuNote: String,
)

object HondaModelCatalog {
    val models: List<HondaKeylessModel> = listOf(
        HondaKeylessModel(
            id = "auto_all",
            name = "Semua Motor Honda Keyless (Auto)",
            chassisCode = "ALL",
            yearRange = "2018–2026",
            generation = ProtocolGeneration.AUTO,
            ecuNote = "Probing otomatis urutan K-Line Gen-1 & Gen-2",
        ),
        HondaKeylessModel(
            id = "pcx_150_k97",
            name = "Honda PCX 150",
            chassisCode = "K97",
            yearRange = "2018–2020",
            generation = ProtocolGeneration.GEN1_KEIHIN,
            ecuNote = "ECM Keihin K97 + SCU SmartKey 2/3 tombol",
        ),
        HondaKeylessModel(
            id = "pcx_160_k1z",
            name = "Honda PCX 160",
            chassisCode = "K1Z",
            yearRange = "2021–Sekarang",
            generation = ProtocolGeneration.GEN2_SHINDENGEN,
            ecuNote = "ECM eSP+ K1Z Euro5 DLC 6-Pin / 4-Pin",
        ),
        HondaKeylessModel(
            id = "adv_150_k0w",
            name = "Honda ADV 150",
            chassisCode = "K0W",
            yearRange = "2019–2022",
            generation = ProtocolGeneration.GEN1_KEIHIN,
            ecuNote = "ECM K0W Keyless 150cc",
        ),
        HondaKeylessModel(
            id = "adv_160_k2v",
            name = "Honda ADV 160",
            chassisCode = "K2V / K0W",
            yearRange = "2022–Sekarang",
            generation = ProtocolGeneration.GEN2_SHINDENGEN,
            ecuNote = "ECM eSP+ 4-Valve K2V Keyless",
        ),
        HondaKeylessModel(
            id = "vario_150_k59j",
            name = "Honda Vario 125 / 150 Keyless",
            chassisCode = "K59J / K60R",
            yearRange = "2018–2022",
            generation = ProtocolGeneration.GEN1_KEIHIN,
            ecuNote = "ECM Keihin K59J / K60R SmartKey",
        ),
        HondaKeylessModel(
            id = "vario_160_k2s",
            name = "Honda Vario 160",
            chassisCode = "K2S",
            yearRange = "2022–Sekarang",
            generation = ProtocolGeneration.GEN2_SHINDENGEN,
            ecuNote = "ECM eSP+ K2S ABS / CBS Keyless",
        ),
        HondaKeylessModel(
            id = "scoopy_k2f",
            name = "Honda Scoopy Keyless",
            chassisCode = "K2F",
            yearRange = "2020–Sekarang",
            generation = ProtocolGeneration.GEN1_KEIHIN,
            ecuNote = "ECM K2F SmartKey System",
        ),
        HondaKeylessModel(
            id = "stylo_160_k3v",
            name = "Honda Stylo 160",
            chassisCode = "K3V",
            yearRange = "2024–Sekarang",
            generation = ProtocolGeneration.GEN2_SHINDENGEN,
            ecuNote = "ECM eSP+ K3V Keyless",
        ),
        HondaKeylessModel(
            id = "forza_250_k0b",
            name = "Honda Forza 250 / SH150i / C125",
            chassisCode = "K0B / K77 / K0G",
            yearRange = "2018–Sekarang",
            generation = ProtocolGeneration.FORZA_SPORT,
            ecuNote = "ECM Shindengen / Keihin K-Line High-Line",
        ),
    )

    fun findById(id: String): HondaKeylessModel =
        models.firstOrNull { it.id == id } ?: models.first()
}
