package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import coil.ImageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.example.data.network.CozyNetworkClient
import com.example.ui.theme.CozyEditorialFont
import com.example.ui.theme.CozySansFont
import com.example.ui.theme.LocalCozyPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

val SpineTextColorPresets: List<Pair<String, Long>> = listOf(
    "Auto" to 0L,
    "Cream" to 0xFFFFF8EEL,
    "Deep Ink" to 0xFF2B1C14L,
    "Gold" to 0xFFE8C677L,
    "White" to 0xFFFFFFFFL,
)

fun autoContrastSpineInk(spineColorArgb: Long): Color {
    val spine = Color(spineColorArgb)
    return if (spine.luminance() > 0.42f) Color(0xFF2B1C14) else Color(0xFFFFF8EE)
}

fun resolveSpineTextColor(spineColorArgb: Long, spineTextColorArgb: Long): Color =
    if (spineTextColorArgb != 0L) Color(spineTextColorArgb) else autoContrastSpineInk(spineColorArgb)

fun argbToHexString(argb: Long): String =
    String.format(Locale.US, "#%06X", argb and 0xFFFFFFL)

fun parseHexToArgbOrNull(input: String): Long? {
    val clean = input.trim().removePrefix("#").uppercase(Locale.US)
    val expanded = when (clean.length) {
        3 -> buildString {
            clean.forEach { c ->
                append(c)
                append(c)
            }
        }
        6 -> clean
        else -> return null
    }
    val rgb = expanded.toLongOrNull(16) ?: return null
    return 0xFF000000L or rgb
}

fun argbToHsv(argb: Long): FloatArray {
    val hsv = FloatArray(3)
    AndroidColor.colorToHSV(argb.toInt(), hsv)
    return hsv
}

fun hsvToArgb(h: Float, s: Float, v: Float): Long {
    val intColor = AndroidColor.HSVToColor(
        floatArrayOf(
            h.coerceIn(0f, 360f),
            s.coerceIn(0f, 1f),
            v.coerceIn(0f, 1f),
        ),
    )
    return intColor.toLong() and 0xFFFFFFFFL
}

/**
 * Extracts a rich dominant/accent color from a book's real cover image via Coil.
 * Falls back cleanly to a curated deterministic Pantone spine color if no cover is available.
 */
suspend fun extractDominantCoverColor(
    context: Context,
    coverUrl: String,
    fallbackTitle: String,
): Long = withContext(Dispatchers.IO) {
    if (coverUrl.isBlank()) {
        return@withContext CozyNetworkClient.deterministicSpineColor(fallbackTitle)
    }
    val extracted = runCatching {
        val loader = ImageLoader(context)
        val req = ImageRequest.Builder(context)
            .data(coverUrl)
            .allowHardware(false)
            .size(64, 96)
            .build()
        val result = loader.execute(req)
        if (result !is SuccessResult) return@runCatching null
        val bitmap: Bitmap = result.drawable.toBitmap()
        sampleDominantBookColor(bitmap)
    }.getOrNull()

    extracted ?: CozyNetworkClient.deterministicSpineColor(fallbackTitle)
}

private fun sampleDominantBookColor(bitmap: Bitmap): Long? {
    val width = bitmap.width
    val height = bitmap.height
    if (width <= 0 || height <= 0) return null

    // Bucket quantized colors with vibrancy weight so rich cover pigments win over white margins
    val buckets = HashMap<Int, Double>()
    val rSum = HashMap<Int, Long>()
    val gSum = HashMap<Int, Long>()
    val bSum = HashMap<Int, Long>()
    val counts = HashMap<Int, Long>()

    var allR = 0L
    var allG = 0L
    var allB = 0L
    var allCount = 0L

    val hsv = FloatArray(3)
    val stepX = (width / 24).coerceAtLeast(1)
    val stepY = (height / 24).coerceAtLeast(1)

    var y = 0
    while (y < height) {
        var x = 0
        while (x < width) {
            val px = bitmap.getPixel(x, y)
            val alpha = AndroidColor.alpha(px)
            if (alpha >= 200) {
                val r = AndroidColor.red(px)
                val g = AndroidColor.green(px)
                val b = AndroidColor.blue(px)
                allR += r
                allG += g
                allB += b
                allCount++

                AndroidColor.RGBToHSV(r, g, b, hsv)
                val sat = hsv[1]
                val value = hsv[2]
                // Skip near-pure white paper borders and near-black shadows when scoring
                if (value in 0.14f..0.94f && !(value > 0.88f && sat < 0.08f)) {
                    val key = ((r shr 4) shl 8) or ((g shr 4) shl 4) or (b shr 4)
                    val weight = 1.0 + (sat * 2.4) + (1.0 - kotlin.math.abs(value - 0.55f)) * 0.6
                    buckets[key] = (buckets[key] ?: 0.0) + weight
                    rSum[key] = (rSum[key] ?: 0L) + r
                    gSum[key] = (gSum[key] ?: 0L) + g
                    bSum[key] = (bSum[key] ?: 0L) + b
                    counts[key] = (counts[key] ?: 0L) + 1L
                }
            }
            x += stepX
        }
        y += stepY
    }

    val bestKey = buckets.maxByOrNull { it.value }?.key
    if (bestKey != null) {
        val c = (counts[bestKey] ?: 1L).coerceAtLeast(1L)
        val r = ((rSum[bestKey] ?: 0L) / c).toInt().coerceIn(0, 255)
        val g = ((gSum[bestKey] ?: 0L) / c).toInt().coerceIn(0, 255)
        val b = ((bSum[bestKey] ?: 0L) / c).toInt().coerceIn(0, 255)
        return AndroidColor.rgb(r, g, b).toLong() and 0xFFFFFFFFL
    }

    if (allCount > 0L) {
        val r = (allR / allCount).toInt().coerceIn(0, 255)
        val g = (allG / allCount).toInt().coerceIn(0, 255)
        val b = (allB / allCount).toInt().coerceIn(0, 255)
        return AndroidColor.rgb(r, g, b).toLong() and 0xFFFFFFFFL
    }
    return null
}

/**
 * Full-Spectrum 3D Book Spine Color & Title Text Color Editor.
 * Gives 100% unrestricted control: interactive 2D Saturation × Brightness gradient box,
 * 360° rainbow Hue bar, direct #HEX input, curated Pantone quick swatches,
 * one-tap Auto-Match Cover, and Spine Title Text Color selector (Auto / Presets / Custom #HEX).
 */
@Composable
fun FullSpectrumSpineColorEditor(
    spineColorArgb: Long,
    spineTextColorArgb: Long,
    isAutoMatchingCover: Boolean,
    showAutoMatchButton: Boolean,
    autoMatchLabel: String = "Auto-Match Cover",
    onSpineColorChange: (Long) -> Unit,
    onSpineTextColorChange: (Long) -> Unit,
    onAutoMatchCover: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalCozyPalette.current
    val initialHsv = remember { argbToHsv(spineColorArgb) }
    var hue by remember { mutableFloatStateOf(initialHsv[0]) }
    var sat by remember { mutableFloatStateOf(initialHsv[1]) }
    var brightness by remember { mutableFloatStateOf(initialHsv[2]) }
    var hexInput by remember { mutableStateOf(argbToHexString(spineColorArgb)) }

    // Keep HSV + HEX synced when caller changes spineColorArgb externally (swatch, auto-match, book switch)
    LaunchedEffect(spineColorArgb) {
        val fromCurrentHsv = hsvToArgb(hue, sat, brightness)
        if ((fromCurrentHsv and 0xFFFFFFL) != (spineColorArgb and 0xFFFFFFL)) {
            val next = argbToHsv(spineColorArgb)
            if (next[1] > 0.01f && next[2] > 0.01f) {
                hue = next[0]
            }
            sat = next[1]
            brightness = next[2]
        }
        val expectedHex = argbToHexString(spineColorArgb)
        if (!hexInput.equals(expectedHex, ignoreCase = true)) {
            hexInput = expectedHex
        }
    }

    val isPresetTextColor = SpineTextColorPresets.any { it.second == spineTextColorArgb }
    var showCustomTextColor by remember(spineTextColorArgb) {
        mutableStateOf(spineTextColorArgb != 0L && !isPresetTextColor)
    }

    Surface(
        color = palette.innerShelfBg,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = modifier
            .fillMaxWidth()
            .testTag("full_spectrum_spine_editor"),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Header row + one-tap Auto-Match Cover
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Palette,
                        contentDescription = null,
                        tint = palette.secondaryAccent,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "3D Spine Color",
                        fontFamily = CozySansFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = palette.primaryInk,
                    )
                }

                if (showAutoMatchButton) {
                    Surface(
                        color = palette.surfaceCard,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(enabled = !isAutoMatchingCover, onClick = onAutoMatchCover)
                            .testTag("spine_auto_match_cover_button"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            if (isAutoMatchingCover) {
                                CircularProgressIndicator(
                                    color = palette.secondaryAccent,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(13.dp),
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.AutoFixHigh,
                                    contentDescription = autoMatchLabel,
                                    tint = palette.secondaryAccent,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                            Text(
                                text = autoMatchLabel,
                                fontFamily = CozySansFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = palette.primaryInk,
                            )
                        }
                    }
                }
            }

            // Quick Curated Pantone Swatches
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CuratedSpineSwatches.forEach { (swatchName, argb) ->
                    val isSelected = (spineColorArgb and 0xFFFFFFL) == (argb and 0xFFFFFFL)
                    val swatchColor = Color(argb)
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(swatchColor)
                            .border(
                                width = if (isSelected) 2.5.dp else 1.dp,
                                color = if (isSelected) palette.primaryInk else palette.borderSubtle,
                                shape = CircleShape,
                            )
                            .clickable {
                                val nextHsv = argbToHsv(argb)
                                hue = nextHsv[0]
                                sat = nextHsv[1]
                                brightness = nextHsv[2]
                                hexInput = argbToHexString(argb)
                                onSpineColorChange(argb)
                            }
                            .testTag("spine_swatch_$swatchName"),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = swatchName,
                                tint = if (swatchColor.luminance() > 0.42f) Color(0xFF2B1C14) else Color.White,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }

            // Full-Spectrum 2D Saturation × Brightness Gradient Pad
            SaturationValueGradientPad(
                hue = hue,
                saturation = sat,
                value = brightness,
                onChange = { newSat, newVal ->
                    sat = newSat
                    brightness = newVal
                    val argb = hsvToArgb(hue, newSat, newVal)
                    hexInput = argbToHexString(argb)
                    onSpineColorChange(argb)
                },
                modifier = Modifier.testTag("spine_sv_gradient_pad"),
            )

            // 360° Full-Spectrum Rainbow Hue Bar
            RainbowHueBar(
                hue = hue,
                onHueChange = { newHue ->
                    hue = newHue
                    val argb = hsvToArgb(newHue, sat, brightness)
                    hexInput = argbToHexString(argb)
                    onSpineColorChange(argb)
                },
                modifier = Modifier.testTag("spine_hue_rainbow_bar"),
            )

            // Direct #HEX Input + Live Color Swatch & RGB Readout
            val r = AndroidColor.red(spineColorArgb.toInt())
            val g = AndroidColor.green(spineColorArgb.toInt())
            val b = AndroidColor.blue(spineColorArgb.toInt())

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(spineColorArgb))
                        .border(1.5.dp, palette.primaryInk.copy(alpha = 0.25f), RoundedCornerShape(12.dp)),
                )
                OutlinedTextField(
                    value = hexInput,
                    onValueChange = { raw ->
                        val cleaned = raw.uppercase(Locale.US).filter { it == '#' || it in '0'..'9' || it in 'A'..'F' }.take(7)
                        hexInput = cleaned
                        parseHexToArgbOrNull(cleaned)?.let { parsed ->
                            val nextHsv = argbToHsv(parsed)
                            if (nextHsv[1] > 0.01f && nextHsv[2] > 0.01f) hue = nextHsv[0]
                            sat = nextHsv[1]
                            brightness = nextHsv[2]
                            onSpineColorChange(parsed)
                        }
                    },
                    label = { Text("HEX Color") },
                    placeholder = { Text("#B7CEB2") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("spine_hex_input"),
                )
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "RGB",
                        fontFamily = CozySansFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.5.sp,
                        letterSpacing = 0.8.sp,
                        color = palette.secondaryAccent,
                    )
                    Text(
                        text = "$r · $g · $b",
                        fontFamily = CozySansFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                        color = palette.primaryInk,
                    )
                }
            }

            // Spine Title Text Color Selector (Auto-Contrast + Manual Presets + Custom #HEX)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.TextFields,
                            contentDescription = null,
                            tint = palette.secondaryAccent,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Spine Title Text Color",
                            fontFamily = CozySansFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = palette.primaryInk,
                        )
                    }
                    Text(
                        text = if (spineTextColorArgb == 0L) "Auto-Contrast" else argbToHexString(spineTextColorArgb),
                        fontFamily = CozyEditorialFont,
                        fontStyle = FontStyle.Italic,
                        fontSize = 12.5.sp,
                        color = palette.secondaryAccent,
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    SpineTextColorPresets.forEach { (label, presetArgb) ->
                        val selected = !showCustomTextColor && spineTextColorArgb == presetArgb
                        val dotColor = if (presetArgb == 0L) autoContrastSpineInk(spineColorArgb) else Color(presetArgb)
                        SpineTextColorChip(
                            label = label,
                            dotColor = dotColor,
                            selected = selected,
                            testTag = "spine_text_preset_$label",
                            onClick = {
                                showCustomTextColor = false
                                onSpineTextColorChange(presetArgb)
                            },
                        )
                    }
                    SpineTextColorChip(
                        label = "Custom",
                        dotColor = resolveSpineTextColor(spineColorArgb, spineTextColorArgb),
                        selected = showCustomTextColor,
                        testTag = "spine_text_preset_custom",
                        onClick = {
                            showCustomTextColor = true
                            if (spineTextColorArgb == 0L) {
                                val start = autoContrastSpineInk(spineColorArgb)
                                val argb = AndroidColor.rgb(
                                    (start.red * 255).toInt(),
                                    (start.green * 255).toInt(),
                                    (start.blue * 255).toInt(),
                                ).toLong() and 0xFFFFFFFFL
                                onSpineTextColorChange(argb)
                            }
                        },
                    )
                }

                AnimatedVisibility(visible = showCustomTextColor) {
                    CustomSpineTextColorSubPicker(
                        activeTextArgb = if (spineTextColorArgb != 0L) spineTextColorArgb else 0xFFFFF8EEL,
                        onTextColorChange = onSpineTextColorChange,
                    )
                }
            }
        }
    }
}

@Composable
private fun SpineTextColorChip(
    label: String,
    dotColor: Color,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit,
) {
    val palette = LocalCozyPalette.current
    Surface(
        color = if (selected) palette.primaryInk else palette.surfaceCard,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, if (selected) palette.primaryInk else palette.borderSubtle),
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(dotColor)
                    .border(
                        width = 0.8.dp,
                        color = if (selected) palette.surfaceCard.copy(alpha = 0.7f) else palette.primaryInk.copy(alpha = 0.25f),
                        shape = CircleShape,
                    ),
            )
            Text(
                text = label,
                fontFamily = CozySansFont,
                fontWeight = FontWeight.Bold,
                fontSize = 11.5.sp,
                color = if (selected) palette.surfaceCard else palette.primaryInk,
            )
        }
    }
}

@Composable
private fun CustomSpineTextColorSubPicker(
    activeTextArgb: Long,
    onTextColorChange: (Long) -> Unit,
) {
    val palette = LocalCozyPalette.current
    val initial = remember { argbToHsv(activeTextArgb) }
    var textHue by remember { mutableFloatStateOf(initial[0]) }
    var textSat by remember { mutableFloatStateOf(initial[1]) }
    var textVal by remember { mutableFloatStateOf(initial[2]) }
    var textHex by remember { mutableStateOf(argbToHexString(activeTextArgb)) }

    LaunchedEffect(activeTextArgb) {
        val current = hsvToArgb(textHue, textSat, textVal)
        if ((current and 0xFFFFFFL) != (activeTextArgb and 0xFFFFFFL)) {
            val next = argbToHsv(activeTextArgb)
            if (next[1] > 0.01f && next[2] > 0.01f) textHue = next[0]
            textSat = next[1]
            textVal = next[2]
        }
        val expected = argbToHexString(activeTextArgb)
        if (!textHex.equals(expected, ignoreCase = true)) textHex = expected
    }

    Surface(
        color = palette.surfaceCard,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SaturationValueGradientPad(
                hue = textHue,
                saturation = textSat,
                value = textVal,
                padHeightDp = 96,
                onChange = { s, v ->
                    textSat = s
                    textVal = v
                    val argb = hsvToArgb(textHue, s, v)
                    textHex = argbToHexString(argb)
                    onTextColorChange(argb)
                },
            )
            RainbowHueBar(
                hue = textHue,
                onHueChange = { h ->
                    textHue = h
                    val argb = hsvToArgb(h, textSat, textVal)
                    textHex = argbToHexString(argb)
                    onTextColorChange(argb)
                },
            )
            OutlinedTextField(
                value = textHex,
                onValueChange = { raw ->
                    val cleaned = raw.uppercase(Locale.US).filter { it == '#' || it in '0'..'9' || it in 'A'..'F' }.take(7)
                    textHex = cleaned
                    parseHexToArgbOrNull(cleaned)?.let { parsed ->
                        val next = argbToHsv(parsed)
                        if (next[1] > 0.01f && next[2] > 0.01f) textHue = next[0]
                        textSat = next[1]
                        textVal = next[2]
                        onTextColorChange(parsed)
                    }
                },
                label = { Text("Custom Text HEX") },
                placeholder = { Text("#FFF8EE") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("spine_text_hex_input"),
            )
        }
    }
}

@Composable
private fun SaturationValueGradientPad(
    hue: Float,
    saturation: Float,
    value: Float,
    onChange: (saturation: Float, value: Float) -> Unit,
    modifier: Modifier = Modifier,
    padHeightDp: Int = 148,
) {
    val palette = LocalCozyPalette.current
    val currentOnChange by rememberUpdatedState(onChange)
    val pureHueColor = Color(hsvToArgb(hue, 1f, 1f))
    val activeColor = Color(hsvToArgb(hue, saturation, value))

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(padHeightDp.dp)
            .clip(RoundedCornerShape(14.dp))
            .border(1.dp, palette.borderSubtle, RoundedCornerShape(14.dp))
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val s = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                    val v = (1f - (offset.y / size.height.toFloat())).coerceIn(0f, 1f)
                    currentOnChange(s, v)
                }
            }
            .pointerInput(Unit) {
                detectDragGestures { change, _ ->
                    change.consume()
                    val pos = change.position
                    val s = (pos.x / size.width.toFloat()).coerceIn(0f, 1f)
                    val v = (1f - (pos.y / size.height.toFloat())).coerceIn(0f, 1f)
                    currentOnChange(s, v)
                }
            },
    ) {
        // Horizontal white -> pure hue gradient
        drawRect(
            brush = Brush.horizontalGradient(listOf(Color.White, pureHueColor)),
            size = size,
        )
        // Vertical transparent -> pure black overlay
        drawRect(
            brush = Brush.verticalGradient(listOf(Color.Transparent, Color.Black)),
            size = size,
        )

        // Thumb indicator
        val cx = (saturation * size.width).coerceIn(0f, size.width)
        val cy = ((1f - value) * size.height).coerceIn(0f, size.height)
        val thumbCenter = Offset(cx, cy)
        drawCircle(
            color = Color.Black.copy(alpha = 0.35f),
            radius = 11.dp.toPx(),
            center = thumbCenter,
        )
        drawCircle(
            color = Color.White,
            radius = 9.5.dp.toPx(),
            center = thumbCenter,
            style = Stroke(width = 2.6.dp.toPx()),
        )
        drawCircle(
            color = activeColor,
            radius = 7.dp.toPx(),
            center = thumbCenter,
        )
    }
}

@Composable
private fun RainbowHueBar(
    hue: Float,
    onHueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentOnHue by rememberUpdatedState(onHueChange)
    val rainbowColors = remember {
        listOf(
            Color(0xFFFF0000),
            Color(0xFFFFFF00),
            Color(0xFF00FF00),
            Color(0xFF00FFFF),
            Color(0xFF0000FF),
            Color(0xFFFF00FF),
            Color(0xFFFF0000),
        )
    }
    val thumbColor = Color(hsvToArgb(hue, 1f, 1f))

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(34.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val h = ((offset.x / size.width.toFloat()).coerceIn(0f, 1f)) * 360f
                    currentOnHue(h)
                }
            }
            .pointerInput(Unit) {
                detectDragGestures { change, _ ->
                    change.consume()
                    val h = ((change.position.x / size.width.toFloat()).coerceIn(0f, 1f)) * 360f
                    currentOnHue(h)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(22.dp),
        ) {
            val radius = size.height / 2f
            drawRoundRect(
                brush = Brush.horizontalGradient(rainbowColors),
                cornerRadius = CornerRadius(radius, radius),
                size = size,
            )
            drawRoundRect(
                color = Color.Black.copy(alpha = 0.14f),
                cornerRadius = CornerRadius(radius, radius),
                size = size,
                style = Stroke(width = 1.dp.toPx()),
            )
            val thumbX = ((hue / 360f).coerceIn(0f, 1f) * size.width)
                .coerceIn(radius, (size.width - radius).coerceAtLeast(radius))
            val center = Offset(thumbX, size.height / 2f)
            drawCircle(
                color = Color.Black.copy(alpha = 0.28f),
                radius = 12.dp.toPx(),
                center = center,
            )
            drawCircle(
                color = Color.White,
                radius = 10.5.dp.toPx(),
                center = center,
            )
            drawCircle(
                color = thumbColor,
                radius = 7.5.dp.toPx(),
                center = center,
            )
        }
    }
}
