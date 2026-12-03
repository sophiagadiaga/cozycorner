package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.example.R

/**
 * STRICT 3-FONT TYPOGRAPHY LOCK:
 * Only the 3 curated fonts are bundled in res/font/ (no Fraunces, no OBO Star, no extra fonts):
 * 1. CozyDisplayFont  — Bold geometric display sans (Clash Display visual system)
 * 2. CozyEditorialFont — Instrument Serif (Regular & Italic) for hero accents, subtitles & 3D book spines
 * 3. CozySansFont     — Expressive grotesk UI sans (Cabinet Grotesk visual system) for eyebrows, tabs, pills & body
 */

// 1. Primary Display Sans (bold hero titles, shelf headings, bold numbers: -0.04em tracking, 0.95lh)
val CozyDisplayFont = FontFamily(
    Font(R.font.syne, FontWeight.SemiBold),
    Font(R.font.syne, FontWeight.Bold),
    Font(R.font.syne, FontWeight.ExtraBold),
)

// 2. Editorial Serif Accent — Instrument Serif (Regular & Italic)
// Used for hero accent ("that make you feel."), emotional subtitles, AND micro-fitted 3D book spine titles.
val CozyEditorialFont = FontFamily(
    Font(R.font.instrument_serif, FontWeight.Normal),
    Font(R.font.instrument_serif, FontWeight.Normal, FontStyle.Italic),
)

// Book Spine Serif aliases strictly to Instrument Serif (no Fraunces)
val CozySpineFont: FontFamily = CozyEditorialFont

// 3. UI, Eyebrows & Body Sans — Cabinet Grotesk visual system
// Used for uppercase eyebrows (+0.12em tracking), navigation tabs, filter pills, buttons, and body copy.
val CozySansFont = FontFamily(
    Font(R.font.bricolage_grotesque, FontWeight.Normal),
    Font(R.font.bricolage_grotesque, FontWeight.Medium),
    Font(R.font.bricolage_grotesque, FontWeight.SemiBold),
    Font(R.font.bricolage_grotesque, FontWeight.Bold),
    Font(R.font.bricolage_grotesque, FontWeight.ExtraBold),
)

// Numeric / LED readouts alias strictly to CozySansFont (no extra 4th font family)
val CozyMonoFont: FontFamily = CozySansFont

// Reusable exact typographic styles from the strict 3-font mixed-heading system
object CozyTextStyles {
    val heroDisplay = TextStyle(
        fontFamily = CozyDisplayFont,
        fontWeight = FontWeight.Bold,
        fontSize = 31.sp,
        lineHeight = 0.95.em,
        letterSpacing = (-0.04).em,
    )

    val heroEditorialAccent = TextStyle(
        fontFamily = CozyEditorialFont,
        fontWeight = FontWeight.Normal,
        fontStyle = FontStyle.Italic,
        fontSize = 35.sp,
        lineHeight = 1.02.em,
        letterSpacing = (-0.02).em,
    )

    val shelfTitle = TextStyle(
        fontFamily = CozyDisplayFont,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 0.95.em,
        letterSpacing = (-0.04).em,
    )

    val statNumber = TextStyle(
        fontFamily = CozyDisplayFont,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 0.95.em,
        letterSpacing = (-0.04).em,
    )

    val eyebrow = TextStyle(
        fontFamily = CozySansFont,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 10.5.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.12.em,
    )

    val actionLink = TextStyle(
        fontFamily = CozySansFont,
        fontWeight = FontWeight.Bold,
        fontSize = 12.5.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.01.em,
    )

    val pillLabel = TextStyle(
        fontFamily = CozySansFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.5.sp,
        lineHeight = 16.sp,
    )

    val editorialSubtitle = TextStyle(
        fontFamily = CozyEditorialFont,
        fontWeight = FontWeight.Normal,
        fontStyle = FontStyle.Italic,
        fontSize = 15.sp,
        lineHeight = 19.sp,
        letterSpacing = (-0.02).em,
    )
}

val CozyTypography = Typography(
    displaySmall = CozyTextStyles.heroDisplay,
    headlineMedium = CozyTextStyles.shelfTitle,
    headlineSmall = TextStyle(
        fontFamily = CozyDisplayFont,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 0.98.em,
        letterSpacing = (-0.04).em,
    ),
    titleLarge = TextStyle(
        fontFamily = CozyDisplayFont,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        lineHeight = 1.02.em,
        letterSpacing = (-0.03).em,
    ),
    titleMedium = TextStyle(
        fontFamily = CozyDisplayFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 1.05.em,
        letterSpacing = (-0.02).em,
    ),
    titleSmall = TextStyle(
        fontFamily = CozySansFont,
        fontWeight = FontWeight.Bold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = CozySansFont,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = CozySansFont,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = CozySansFont,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 16.sp,
    ),
    labelLarge = CozyTextStyles.pillLabel,
    labelMedium = CozyTextStyles.eyebrow,
    labelSmall = CozyTextStyles.editorialSubtitle,
)
