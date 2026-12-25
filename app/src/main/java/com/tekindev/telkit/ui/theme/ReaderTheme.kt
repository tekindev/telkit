package com.tekindev.telkit.ui.theme

enum class AppThemeMode(
    val displayName: String,
    val description: String,
) {
    LIGHT(
        displayName = "Açık",
        description = "Sıcak fildişi kağıt tonları ve yüksek okunabilirlik",
    ),
    DARK(
        displayName = "Koyu",
        description = "Göz yormayan sıcak kömür zemin ve yumuşak krem metin",
    ),
    SEPIA(
        displayName = "Sepya",
        description = "Uzun okuma oturumları için parşömen kağıt tonları",
    ),
    HIGH_CONTRAST(
        displayName = "Yüksek Kontrast",
        description = "Maksimum okunabilirlik için saf siyah zemin ve beyaz metin",
    ),
    ;

    companion object {
        fun fromName(name: String?): AppThemeMode =
            entries.firstOrNull { it.name == name } ?: LIGHT
    }
}
