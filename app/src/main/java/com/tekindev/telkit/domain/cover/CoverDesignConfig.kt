package com.tekindev.telkit.domain.cover

enum class CoverTemplate(
    val displayName: String,
    val description: String,
) {
    CLASSIC_FRAME("Klasik Çerçeve", "Çift çerçeveli, ortalanmış klasik edebiyat düzeni"),
    MODERN_MINIMAL("Modern Minimal", "Sol hizalı güçlü tipografi ve vurgu şeridi"),
    NIGHT_FANTASY("Gece ve Yıldız", "Derin geçişli arka plan, ince yıldız ve çizgi detayı"),
    SPLIT_BLOCK("İki Renkli Blok", "Üst ve alt zıt renk bloğuyla keskin modern görünüm"),
    MAGAZINE_EDITORIAL("Editoryal", "Üst kategori bandı, başlık ve alt bilgi düzeni"),
    PHOTO_SCRIM("Fotoğraflı Kapak", "Seçilen fotoğraf üstünde okunaklı karartma katmanı"),
}

enum class CoverFontStyle(
    val displayName: String,
) {
    SERIF("Serif"),
    SANS("Sans"),
    CLASSIC_ITALIC("İtalik"),
    MONO("Daktilo"),
}

enum class CoverEmblem(
    val displayName: String,
) {
    NONE("Yok"),
    QUILL("Tüy Kalem"),
    BOOK("Kitap"),
    CRESCENT("Hilal"),
    STAR("Yıldız"),
    COMPASS("Pusula"),
    MOUNTAIN("Dağ"),
    FLOWER("Çiçek"),
}

data class CoverColorPreset(
    val name: String,
    val backgroundTop: Int,
    val backgroundBottom: Int,
    val surfaceAccent: Int,
    val textPrimary: Int,
    val textSecondary: Int,
)

val CoverColorPresets: List<CoverColorPreset> = listOf(
    CoverColorPreset(
        name = "Gece Laciverti",
        backgroundTop = 0xFF1F3052.toInt(),
        backgroundBottom = 0xFF0E172A.toInt(),
        surfaceAccent = 0xFFE3B86A.toInt(),
        textPrimary = 0xFFF7F4EC.toInt(),
        textSecondary = 0xFFC5D0E6.toInt(),
    ),
    CoverColorPreset(
        name = "Bordo Kadife",
        backgroundTop = 0xFF6B2437.toInt(),
        backgroundBottom = 0xFF3A101C.toInt(),
        surfaceAccent = 0xFFE8BE82.toInt(),
        textPrimary = 0xFFFFF5F2.toInt(),
        textSecondary = 0xFFE6C6CC.toInt(),
    ),
    CoverColorPreset(
        name = "Orman Yeşili",
        backgroundTop = 0xFF214E41.toInt(),
        backgroundBottom = 0xFF0F2B23.toInt(),
        surfaceAccent = 0xFFD2E2B2.toInt(),
        textPrimary = 0xFFF2F8F4.toInt(),
        textSecondary = 0xFFB9D5C9.toInt(),
    ),
    CoverColorPreset(
        name = "Kiremit ve Altın",
        backgroundTop = 0xFFA23E24.toInt(),
        backgroundBottom = 0xFF652010.toInt(),
        surfaceAccent = 0xFFF0C97D.toInt(),
        textPrimary = 0xFFFFF7EF.toInt(),
        textSecondary = 0xFFF2D4BF.toInt(),
    ),
    CoverColorPreset(
        name = "Antrasit ve Amber",
        backgroundTop = 0xFF353941.toInt(),
        backgroundBottom = 0xFF1A1D22.toInt(),
        surfaceAccent = 0xFFF2A65A.toInt(),
        textPrimary = 0xFFF5F5F7.toInt(),
        textSecondary = 0xFFC7CCD6.toInt(),
    ),
    CoverColorPreset(
        name = "Krem ve Kiremit",
        backgroundTop = 0xFFF6EFE2.toInt(),
        backgroundBottom = 0xFFE8DCC7.toInt(),
        surfaceAccent = 0xFF9E3B24.toInt(),
        textPrimary = 0xFF241B15.toInt(),
        textSecondary = 0xFF624F42.toInt(),
    ),
    CoverColorPreset(
        name = "Derin Mor",
        backgroundTop = 0xFF472A5E.toInt(),
        backgroundBottom = 0xFF211131.toInt(),
        surfaceAccent = 0xFFDAB6F2.toInt(),
        textPrimary = 0xFFF9F4FF.toInt(),
        textSecondary = 0xFFD1BEDF.toInt(),
    ),
    CoverColorPreset(
        name = "Okyanus Mavisi",
        backgroundTop = 0xFF18566E.toInt(),
        backgroundBottom = 0xFF0A2E3E.toInt(),
        surfaceAccent = 0xFF9BE0EB.toInt(),
        textPrimary = 0xFFF0FAFC.toInt(),
        textSecondary = 0xFFB4DAE2.toInt(),
    ),
    CoverColorPreset(
        name = "Sepya Klasik",
        backgroundTop = 0xFFEAD9BC.toInt(),
        backgroundBottom = 0xFFD5BE97.toInt(),
        surfaceAccent = 0xFF6D4524.toInt(),
        textPrimary = 0xFF2E1E12.toInt(),
        textSecondary = 0xFF624936.toInt(),
    ),
    CoverColorPreset(
        name = "Zümrüt ve Altın",
        backgroundTop = 0xFF145E50.toInt(),
        backgroundBottom = 0xFF09322B.toInt(),
        surfaceAccent = 0xFFE6C36A.toInt(),
        textPrimary = 0xFFF3FAF7.toInt(),
        textSecondary = 0xFFB8DDD5.toInt(),
    ),
    CoverColorPreset(
        name = "Gece Siyahı",
        backgroundTop = 0xFF1E1E22.toInt(),
        backgroundBottom = 0xFF0B0B0D.toInt(),
        surfaceAccent = 0xFFE2E2E8.toInt(),
        textPrimary = 0xFFFFFFFF.toInt(),
        textSecondary = 0xFFB0B0BC.toInt(),
    ),
    CoverColorPreset(
        name = "Şarap ve Gümüş",
        backgroundTop = 0xFF561D35.toInt(),
        backgroundBottom = 0xFF2A0C18.toInt(),
        surfaceAccent = 0xFFD9DEE6.toInt(),
        textPrimary = 0xFFFDF5F8.toInt(),
        textSecondary = 0xFFDEC4CF.toInt(),
    ),
)

data class CoverDesignConfig(
    val title: String,
    val subtitle: String = "",
    val author: String = "",
    val genreTag: String = "",
    val template: CoverTemplate = CoverTemplate.CLASSIC_FRAME,
    val paletteIndex: Int = 0,
    val fontStyle: CoverFontStyle = CoverFontStyle.SERIF,
    val emblem: CoverEmblem = CoverEmblem.BOOK,
    val titleScale: Float = 1.0f,
    val scrimAlpha: Float = 0.55f,
    val backgroundPhotoPath: String? = null,
) {
    fun normalized(): CoverDesignConfig = copy(
        title = title.trim().ifBlank { "Adsız Kitap" },
        subtitle = subtitle.trim(),
        author = author.trim().ifBlank { "Yazar" },
        genreTag = genreTag.trim(),
        paletteIndex = paletteIndex.coerceIn(0, CoverColorPresets.lastIndex),
        titleScale = titleScale.coerceIn(MIN_TITLE_SCALE, MAX_TITLE_SCALE),
        scrimAlpha = scrimAlpha.coerceIn(MIN_SCRIM_ALPHA, MAX_SCRIM_ALPHA),
    )

    fun activePalette(): CoverColorPreset =
        CoverColorPresets[paletteIndex.coerceIn(0, CoverColorPresets.lastIndex)]

    companion object {
        const val MIN_TITLE_SCALE = 0.75f
        const val MAX_TITLE_SCALE = 1.35f
        const val MIN_SCRIM_ALPHA = 0.25f
        const val MAX_SCRIM_ALPHA = 0.85f
    }
}
