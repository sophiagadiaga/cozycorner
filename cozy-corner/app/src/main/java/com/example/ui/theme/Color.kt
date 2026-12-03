package com.example.ui.theme

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import com.example.R

enum class PantoneThemeId(val key: String) {
    PEONY_MATCHA("peony_matcha"),
    SPRITZ_LILAC("spritz_lilac"),
    PAPAYA_ROOIBOS("papaya_rooibos"),
    CHOCO_THERAPY("choco_therapy");

    companion object {
        fun fromKey(key: String?): PantoneThemeId =
            entries.firstOrNull { it.key == key } ?: PEONY_MATCHA
    }
}

data class CozyPalette(
    val id: PantoneThemeId,
    val displayName: String,
    val subtitle: String,
    @DrawableRes val brandIconRes: Int,
    val background: Color,
    val surfaceCard: Color,
    val innerShelfBg: Color,
    val accentPrimary: Color,
    val accentSecondary: Color,
    val primaryInk: Color,
    val secondaryAccent: Color,
    val mutedInk: Color,
    val borderSubtle: Color,
    val shelfWoodTop: Color,
    val shelfWoodFront: Color,
    val shelfWoodShadow: Color,
    val playerChassis: Color,
    val playerBezel: Color,
    val notePaper: Color,
    val washiTape: Color,
    val verifiedBlue: Color = Color(0xFF1D9BF0),
    val spotifyGreen: Color = Color(0xFF1DB954),
    val swatches: List<Color>,
)

val PeonyMatchaPalette = CozyPalette(
    id = PantoneThemeId.PEONY_MATCHA,
    displayName = "Peony & Matcha",
    subtitle = "Vanilla Ice · Pastel Green · Pink-a-boo",
    brandIconRes = R.drawable.ic_brand_peony,
    background = Color(0xFFEFE6D5),
    surfaceCard = Color(0xFFFAF5EA),
    innerShelfBg = Color(0xFFE9E2D0),
    accentPrimary = Color(0xFFB7CEB2),
    accentSecondary = Color(0xFFEFC8D2),
    primaryInk = Color(0xFF4D3629),
    secondaryAccent = Color(0xFF9C543E),
    mutedInk = Color(0xFF7B6557),
    borderSubtle = Color(0xFFDCD0BD),
    shelfWoodTop = Color(0xFFD7B691),
    shelfWoodFront = Color(0xFFB78F66),
    shelfWoodShadow = Color(0xFF7F5B39),
    playerChassis = Color(0xFFD6E3D2),
    playerBezel = Color(0xFFF3DAE1),
    notePaper = Color(0xFFFFF8E8),
    washiTape = Color(0xCCB7CEB2),
    swatches = listOf(Color(0xFFEFE6D5), Color(0xFFB7CEB2), Color(0xFFEFC8D2), Color(0xFF4D3629)),
)

val SpritzLilacPalette = CozyPalette(
    id = PantoneThemeId.SPRITZ_LILAC,
    displayName = "Spritz & Lilac",
    subtitle = "Warm Cream · Lilac Breeze · Coral Rose",
    brandIconRes = R.drawable.ic_brand_spritz,
    background = Color(0xFFFDF9F2),
    surfaceCard = Color(0xFFF7EFE2),
    innerShelfBg = Color(0xFFEEE8F2),
    accentPrimary = Color(0xFFB7A7C5),
    accentSecondary = Color(0xFFEE7B51),
    primaryInk = Color(0xFF382622),
    secondaryAccent = Color(0xFFC85830),
    mutedInk = Color(0xFF6F5B57),
    borderSubtle = Color(0xFFE5D7C6),
    shelfWoodTop = Color(0xFFE0C29F),
    shelfWoodFront = Color(0xFFBC9670),
    shelfWoodShadow = Color(0xFF83603E),
    playerChassis = Color(0xFFE4DCEB),
    playerBezel = Color(0xFFF8DDD2),
    notePaper = Color(0xFFFFF6DC),
    washiTape = Color(0xCCB7A7C5),
    swatches = listOf(Color(0xFFFDF9F2), Color(0xFFB7A7C5), Color(0xFFEE7B51), Color(0xFFE8C677)),
)

val PapayaRooibosPalette = CozyPalette(
    id = PantoneThemeId.PAPAYA_ROOIBOS,
    displayName = "Papaya & Rooibos",
    subtitle = "Lemon Icing · Icy Pink · Harvest Pumpkin",
    brandIconRes = R.drawable.ic_brand_papaya,
    background = Color(0xFFEFE4C8),
    surfaceCard = Color(0xFFF9F2E1),
    innerShelfBg = Color(0xFFF3E2E5),
    accentPrimary = Color(0xFFECCCD3),
    accentSecondary = Color(0xFFD06431),
    primaryInk = Color(0xFF8E3D23),
    secondaryAccent = Color(0xFFC15524),
    mutedInk = Color(0xFF8F604C),
    borderSubtle = Color(0xFFE0CFAF),
    shelfWoodTop = Color(0xFFD9B086),
    shelfWoodFront = Color(0xFFB38054),
    shelfWoodShadow = Color(0xFF7A4D2A),
    playerChassis = Color(0xFFF1DCE0),
    playerBezel = Color(0xFFF2D4BE),
    notePaper = Color(0xFFFFF4DC),
    washiTape = Color(0xCCECCCD3),
    swatches = listOf(Color(0xFFEFE4C8), Color(0xFFECCCD3), Color(0xFFD06431), Color(0xFF8E3D23)),
)

val ChocoTherapyPalette = CozyPalette(
    id = PantoneThemeId.CHOCO_THERAPY,
    displayName = "Choco Therapy",
    subtitle = "Double Cream · Crystal Pink · Coral Almond",
    brandIconRes = R.drawable.ic_brand_choco,
    background = Color(0xFFEEDBB0),
    surfaceCard = Color(0xFFF8ECD0),
    innerShelfBg = Color(0xFFEBDCD8),
    accentPrimary = Color(0xFFDFC8C4),
    accentSecondary = Color(0xFFD69B84),
    primaryInk = Color(0xFF4B362A),
    secondaryAccent = Color(0xFFA05D46),
    mutedInk = Color(0xFF7A6154),
    borderSubtle = Color(0xFFDEC7A0),
    shelfWoodTop = Color(0xFFCBA279),
    shelfWoodFront = Color(0xFF9F754F),
    shelfWoodShadow = Color(0xFF6B482B),
    playerChassis = Color(0xFFE6D5D1),
    playerBezel = Color(0xFFEBD1C4),
    notePaper = Color(0xFFFAF0D6),
    washiTape = Color(0xCCD69B84),
    swatches = listOf(Color(0xFFEEDBB0), Color(0xFFDFC8C4), Color(0xFFD69B84), Color(0xFF4B362A)),
)

val AllCozyPalettes = listOf(
    PeonyMatchaPalette,
    SpritzLilacPalette,
    PapayaRooibosPalette,
    ChocoTherapyPalette,
)

fun paletteFor(id: PantoneThemeId): CozyPalette = when (id) {
    PantoneThemeId.PEONY_MATCHA -> PeonyMatchaPalette
    PantoneThemeId.SPRITZ_LILAC -> SpritzLilacPalette
    PantoneThemeId.PAPAYA_ROOIBOS -> PapayaRooibosPalette
    PantoneThemeId.CHOCO_THERAPY -> ChocoTherapyPalette
}

// Curated sticky-note pastel colors for Wall of Thoughts
val StickyNoteColors = listOf(
    Color(0xFFF7E4B6), // Vanilla Honey
    Color(0xFFF2CED8), // Peony Blush
    Color(0xFFC9DEC4), // Matcha Mist
    Color(0xFFD6CAE2), // Lilac Cloud
    Color(0xFFF5C9B6), // Apricot Spritz
    Color(0xFFEAD4C8), // Crystal Almond
)
