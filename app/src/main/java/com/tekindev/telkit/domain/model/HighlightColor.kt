package com.tekindev.telkit.domain.model

enum class HighlightColor(
    val displayName: String,
    val lightBgHex: Long,
    val darkBgHex: Long,
    val accentHex: Long,
    val cssBg: String,
    val cssBorder: String,
) {
    YELLOW(
        displayName = "Sarı",
        lightBgHex = 0x55FFD54F,
        darkBgHex = 0x44FFD54F,
        accentHex = 0xFFF9A825,
        cssBg = "#FFF4CC",
        cssBorder = "#D49B00",
    ),
    GREEN(
        displayName = "Yeşil",
        lightBgHex = 0x4D81C784,
        darkBgHex = 0x4081C784,
        accentHex = 0xFF2E7D32,
        cssBg = "#E1F4E5",
        cssBorder = "#2E7D32",
    ),
    BLUE(
        displayName = "Mavi",
        lightBgHex = 0x4D64B5F6,
        darkBgHex = 0x4064B5F6,
        accentHex = 0xFF1565C0,
        cssBg = "#E3F0FC",
        cssBorder = "#1565C0",
    ),
    PINK(
        displayName = "Pembe",
        lightBgHex = 0x4DF06292,
        darkBgHex = 0x40F06292,
        accentHex = 0xFFC2185B,
        cssBg = "#FCE4EC",
        cssBorder = "#C2185B",
    ),
    ;

    companion object {
        fun fromName(value: String?): HighlightColor =
            entries.firstOrNull { it.name == value } ?: YELLOW
    }
}
