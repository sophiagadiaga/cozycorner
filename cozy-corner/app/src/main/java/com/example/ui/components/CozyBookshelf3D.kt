package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.BookEntity
import com.example.data.model.HomeFilter
import com.example.data.model.MusicFormat
import com.example.data.model.MusicItemEntity
import com.example.ui.theme.CozyDisplayFont
import com.example.ui.theme.CozySansFont
import com.example.ui.theme.CozySpineFont
import com.example.ui.theme.LocalCozyPalette

/**
 * Grounded 3D Wooden Shelf Plank — every shelf item rests directly on top of this plank
 * with zero floating gap and soft ambient contact shadows.
 */
@Composable
fun WoodenShelfPlank(modifier: Modifier = Modifier) {
    val palette = LocalCozyPalette.current
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(22.dp),
    ) {
        val w = size.width
        val h = size.height
        // Top receding perspective bevel surface
        val topPath = Path().apply {
            moveTo(6.dp.toPx(), 0f)
            lineTo(w - 6.dp.toPx(), 0f)
            lineTo(w, 8.dp.toPx())
            lineTo(0f, 8.dp.toPx())
            close()
        }
        drawPath(
            path = topPath,
            brush = Brush.verticalGradient(
                listOf(
                    palette.shelfWoodTop.copy(alpha = 0.96f),
                    palette.shelfWoodTop,
                ),
            ),
        )
        // Soft contact shadow along back-top where items meet wood
        drawRect(
            brush = Brush.verticalGradient(
                listOf(Color.Black.copy(alpha = 0.14f), Color.Transparent),
                startY = 0f,
                endY = 5.dp.toPx(),
            ),
            topLeft = Offset(8.dp.toPx(), 0f),
            size = Size(w - 16.dp.toPx(), 5.dp.toPx()),
        )
        // Front solid wood plank face
        drawRoundRect(
            brush = Brush.verticalGradient(
                listOf(palette.shelfWoodFront, palette.shelfWoodShadow),
            ),
            topLeft = Offset(0f, 8.dp.toPx()),
            size = Size(w, 10.dp.toPx()),
            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
        )
        // Subtle horizontal wood grain lines
        drawLine(
            color = palette.shelfWoodShadow.copy(alpha = 0.38f),
            start = Offset(10.dp.toPx(), 12.dp.toPx()),
            end = Offset(w - 14.dp.toPx(), 12.dp.toPx()),
            strokeWidth = 1.dp.toPx(),
        )
        // Cast shadow under the plank
        drawRoundRect(
            brush = Brush.verticalGradient(
                listOf(palette.shelfWoodShadow.copy(alpha = 0.35f), Color.Transparent),
                startY = 18.dp.toPx(),
                endY = h,
            ),
            topLeft = Offset(6.dp.toPx(), 18.dp.toPx()),
            size = Size(w - 12.dp.toPx(), 4.dp.toPx()),
            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
        )
    }
}

/**
 * Home Unified Mixed-Media 3D Shelf: Vertical 3D Books + Vinyl Sleeves + Front-Facing Jewel-Case CDs
 * + Grounded Botanical Decor (Pink Tulips in Sculpted White Ripple Vase & Blooming Pink-Pot Cactus)
 * resting flush on the wooden shelf plank.
 */
@Composable
fun HomeMixedMediaShelfWindow(
    books: List<BookEntity>,
    musicItems: List<MusicItemEntity>,
    filter: HomeFilter,
    showTulips: Boolean,
    showCactus: Boolean,
    onBookClick: (BookEntity) -> Unit,
    onMusicClick: (MusicItemEntity) -> Unit,
) {
    val palette = LocalCozyPalette.current
    val visibleBooks = when (filter) {
        HomeFilter.NOW_SPINNING -> emptyList()
        HomeFilter.CURRENTLY_READING -> books.take(5)
        HomeFilter.ALL_SHELF -> books.take(4)
    }
    val visibleMusic = when (filter) {
        HomeFilter.CURRENTLY_READING -> emptyList()
        HomeFilter.NOW_SPINNING -> musicItems.take(5)
        HomeFilter.ALL_SHELF -> musicItems.take(3)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.verticalGradient(
                    listOf(
                        palette.innerShelfBg.copy(alpha = 0.82f),
                        palette.innerShelfBg,
                    ),
                ),
            )
            .border(1.dp, palette.borderSubtle.copy(alpha = 0.7f), RoundedCornerShape(22.dp))
            .padding(top = 16.dp, bottom = 8.dp, start = 10.dp, end = 10.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Shelf items row strictly aligned to Bottom so every base touches the plank!
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (showTulips) {
                    PinkTulipsRippleVaseDecor(
                        modifier = Modifier
                            .width(46.dp)
                            .height(104.dp),
                    )
                }

                visibleBooks.forEachIndexed { idx, book ->
                    val bookHeight = (104 + (idx % 4) * 10).dp
                    BookSpine3DItem(
                        book = book,
                        height = bookHeight,
                        width = 30.dp,
                        onClick = { onBookClick(book) },
                    )
                }

                visibleMusic.forEach { music ->
                    if (music.format == MusicFormat.CD) {
                        JewelCaseCdMini(
                            item = music,
                            size = 86.dp,
                            onClick = { onMusicClick(music) },
                        )
                    } else {
                        VinylSleeveShelfItem(
                            item = music,
                            size = 94.dp,
                            onClick = { onMusicClick(music) },
                        )
                    }
                }

                if (showCactus) {
                    BloomingPinkPotCactusDecor(
                        modifier = Modifier
                            .width(44.dp)
                            .height(82.dp),
                    )
                }
            }

            // Wooden plank directly underneath with ZERO vertical spacing (physically flush!)
            WoodenShelfPlank()
        }
    }
}

/**
 * Library 3D Stepped Bookshelf Window:
 * Books arranged in ascending stepped heights (shortest on left to tallest on right)
 * resting flush on the wooden shelf plank, flanked by cozy candle on left, pastel flower on right,
 * and floating rounded-square steaming mug badge in bottom-right corner.
 */
@Composable
fun LibrarySteppedBookshelfWindow(
    books: List<BookEntity>,
    showCovers: Boolean,
    showCandle: Boolean,
    showFlower: Boolean,
    onBookClick: (BookEntity) -> Unit,
) {
    val palette = LocalCozyPalette.current
    val batch = books.take(7)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.verticalGradient(
                    listOf(
                        palette.innerShelfBg.copy(alpha = 0.78f),
                        palette.innerShelfBg,
                    ),
                ),
            )
            .border(1.dp, palette.borderSubtle.copy(alpha = 0.7f), RoundedCornerShape(22.dp))
            .padding(top = 18.dp, bottom = 10.dp, start = 10.dp, end = 10.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(152.dp)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(if (showCovers) 10.dp else 6.dp),
            ) {
                if (showCandle) {
                    CozyCandleDecor(
                        modifier = Modifier
                            .width(28.dp)
                            .height(58.dp),
                    )
                }

                if (batch.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .width(200.dp)
                            .height(110.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "No books on this shelf yet",
                            fontFamily = CozySansFont,
                            fontSize = 12.sp,
                            color = palette.mutedInk,
                        )
                    }
                } else {
                    batch.forEachIndexed { idx, book ->
                        // Ascending stepped heights from shortest on left to tallest on right
                        val stepFraction = if (batch.size <= 1) 1f else idx.toFloat() / (batch.size - 1).coerceAtLeast(1)
                        val bookHeight = (94 + (stepFraction * 48f).toInt()).dp
                        if (showCovers) {
                            BookFrontCover3DItem(
                                book = book,
                                height = bookHeight,
                                onClick = { onBookClick(book) },
                            )
                        } else {
                            BookSpine3DItem(
                                book = book,
                                height = bookHeight,
                                width = 31.dp,
                                onClick = { onBookClick(book) },
                            )
                        }
                    }
                }

                if (showFlower) {
                    PastelFlowerAccentDecor(
                        modifier = Modifier
                            .width(34.dp)
                            .height(64.dp),
                    )
                }
            }

            WoodenShelfPlank()
        }

        // Floating rounded-square steaming mug badge in bottom-right corner
        Surface(
            color = palette.surfaceCard,
            shape = RoundedCornerShape(14.dp),
            shadowElevation = 4.dp,
            border = BorderStroke(1.dp, palette.borderSubtle),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 6.dp, bottom = 14.dp)
                .size(36.dp),
        ) {
            SteamingMugBadgeIcon(
                inkColor = palette.primaryInk,
                steamColor = palette.secondaryAccent,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(6.dp),
            )
        }
    }
}

private fun Modifier.verticalSpineLayout() = layout { measurable, constraints ->
    val placeable = measurable.measure(
        Constraints(
            minWidth = 0,
            maxWidth = constraints.maxHeight,
            minHeight = 0,
            maxHeight = constraints.maxWidth,
        ),
    )
    layout(placeable.height, placeable.width) {
        placeable.placeWithLayer(
            x = -(placeable.width - placeable.height) / 2,
            y = -(placeable.height - placeable.width) / 2,
        ) {
            rotationZ = -90f
        }
    }
}

val CuratedSpineSwatches: List<Pair<String, Long>> = listOf(
    "Matcha Sage" to 0xFFB7CEB2L,
    "Peony Blush" to 0xFFEFC8D2L,
    "Chocolate Fondant" to 0xFF4D3629L,
    "Terracotta Clay" to 0xFFA65E46L,
    "Lilac Breeze" to 0xFFB7A7C5L,
    "Coral Rose" to 0xFFEE7B51L,
    "Cornsilk Honey" to 0xFFE8C677L,
    "Harvest Pumpkin" to 0xFFD06431L,
    "Rooibos Tea" to 0xFF8E3D23L,
    "Crystal Pink" to 0xFFDFC8C4L,
    "Coral Almond" to 0xFFD69B84L,
    "Forest Pine" to 0xFF5D7A68L,
    "Deep Espresso" to 0xFF382622L,
    "Butter Cream" to 0xFFEEDBB0L,
)

@Composable
fun BookSpine3DItem(
    book: BookEntity,
    height: Dp,
    width: Dp,
    onClick: () -> Unit,
) {
    val spineColor = Color(book.spineColorArgb)
    // Uses user-chosen custom spine title text color when set, or auto-contrasted cream/deep ink
    val textColor = resolveSpineTextColor(book.spineColorArgb, book.spineTextColorArgb)

    // Micro-scaled delicate font size (7.2sp–9.2sp) adapted to book height & title length
    val titleLen = book.title.length
    val heightFactor = (height.value / 116f).coerceIn(0.84f, 1.05f)
    val baseSizeSp = when {
        titleLen <= 14 -> 9.0f
        titleLen <= 22 -> 8.3f
        titleLen <= 32 -> 7.8f
        else -> 7.2f
    }
    val fittedFontSize = (baseSizeSp * heightFactor).coerceIn(7.0f, 9.5f).sp

    Box(
        modifier = Modifier
            .width(width)
            .height(height)
            .clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp, bottomStart = 2.dp, bottomEnd = 2.dp))
            .background(
                Brush.horizontalGradient(
                    listOf(
                        spineColor.copy(alpha = 0.84f),
                        spineColor,
                        spineColor.copy(alpha = 0.92f),
                        Color.Black.copy(alpha = 0.22f),
                    ),
                ),
            )
            .border(
                width = 0.6.dp,
                color = Color.Black.copy(alpha = 0.14f),
                shape = RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp, bottomStart = 2.dp, bottomEnd = 2.dp),
            )
            .clickable(onClick = onClick)
            .testTag("shelf_book_${book.id}"),
        contentAlignment = Alignment.Center,
    ) {
        // Spine top & bottom delicate foil bands
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp)
                .height(2.dp)
                .align(Alignment.TopCenter)
                .background(textColor.copy(alpha = 0.28f)),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 9.dp)
                .height(2.dp)
                .align(Alignment.BottomCenter)
                .background(textColor.copy(alpha = 0.28f)),
        )

        // Micro-fitted vertical title ONLY (no author name) strictly clipped inside inner spine bounds
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 13.dp, bottom = 14.dp, start = 3.dp, end = 4.dp)
                .clipToBounds(),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = book.title,
                fontFamily = CozySpineFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = fittedFontSize,
                lineHeight = (fittedFontSize.value + 1f).sp,
                letterSpacing = (-0.01).sp,
                color = textColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.verticalSpineLayout(),
            )
        }
    }
}

@Composable
fun BookFrontCover3DItem(
    book: BookEntity,
    height: Dp,
    onClick: () -> Unit,
) {
    val palette = LocalCozyPalette.current
    val coverWidth = (height.value * 0.66f).dp
    val fallbackColor = Color(book.spineColorArgb)
    Box(
        modifier = Modifier
            .width(coverWidth)
            .height(height)
            .shadow(4.dp, RoundedCornerShape(topStart = 3.dp, topEnd = 6.dp, bottomEnd = 6.dp, bottomStart = 2.dp))
            .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 6.dp, bottomEnd = 6.dp, bottomStart = 2.dp))
            .background(fallbackColor)
            .border(
                0.8.dp,
                palette.primaryInk.copy(alpha = 0.18f),
                RoundedCornerShape(topStart = 3.dp, topEnd = 6.dp, bottomEnd = 6.dp, bottomStart = 2.dp),
            )
            .clickable(onClick = onClick),
    ) {
        if (book.coverUrl.isNotBlank()) {
            AsyncImage(
                model = book.coverUrl,
                contentDescription = book.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(6.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = book.title,
                    fontFamily = CozySpineFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.5.sp,
                    color = if (fallbackColor.luminance() > 0.42f) Color(0xFF2B1C14) else Color.White,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = book.author,
                    fontFamily = CozySansFont,
                    fontSize = 8.sp,
                    color = (if (fallbackColor.luminance() > 0.42f) Color(0xFF2B1C14) else Color.White).copy(alpha = 0.8f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        // Subtle left binding crease highlight
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .width(4.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(Color.Black.copy(alpha = 0.25f), Color.White.copy(alpha = 0.2f), Color.Transparent),
                    ),
                ),
        )
    }
}

@Composable
fun VinylSleeveShelfItem(
    item: MusicItemEntity,
    size: Dp,
    onClick: () -> Unit,
) {
    val palette = LocalCozyPalette.current
    Box(
        modifier = Modifier
            .width(size + 22.dp)
            .height(size)
            .clickable(onClick = onClick)
            .testTag("shelf_vinyl_${item.id}"),
        contentAlignment = Alignment.BottomStart,
    ) {
        // Peeking black grooved vinyl record disc on the right
        Box(
            modifier = Modifier
                .size(size - 6.dp)
                .align(Alignment.CenterEnd)
                .clip(CircleShape)
                .background(Color(0xFF1A1918)),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val r = this.size.minDimension / 2f
                val c = Offset(r, r)
                for (i in 1..4) {
                    drawCircle(
                        color = Color.White.copy(alpha = 0.11f),
                        radius = r * (0.48f + i * 0.11f),
                        center = c,
                        style = Stroke(width = 1.dp.toPx()),
                    )
                }
                drawCircle(color = Color(item.accentColorArgb), radius = r * 0.32f, center = c)
                drawCircle(color = Color(0xFF1A1918), radius = r * 0.08f, center = c)
            }
        }

        // Front cardboard sleeve with real album artwork
        Box(
            modifier = Modifier
                .size(size)
                .shadow(4.dp, RoundedCornerShape(6.dp))
                .clip(RoundedCornerShape(6.dp))
                .background(Color(item.accentColorArgb))
                .border(0.8.dp, palette.primaryInk.copy(alpha = 0.18f), RoundedCornerShape(6.dp)),
        ) {
            if (item.coverUrl.isNotBlank()) {
                AsyncImage(
                    model = item.coverUrl,
                    contentDescription = "${item.title} vinyl sleeve",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(6.dp),
                    verticalArrangement = Arrangement.Bottom,
                ) {
                    Text(
                        text = item.title,
                        fontFamily = CozyDisplayFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp,
                        color = palette.primaryInk,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * Custom Botanical Shelf Decor #1:
 * Pink Tulips in a Sculpted White Ripple Ceramic Vase resting flush on the wooden shelf.
 */
@Composable
fun PinkTulipsRippleVaseDecor(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Lush green curved tulip stems & leaves
        val leafGreen = Color(0xFF6B9369)
        val deepLeaf = Color(0xFF4F7650)

        val leftLeaf = Path().apply {
            moveTo(w * 0.44f, h * 0.56f)
            quadraticTo(w * 0.08f, h * 0.42f, w * 0.14f, h * 0.24f)
            quadraticTo(w * 0.30f, h * 0.36f, w * 0.48f, h * 0.56f)
            close()
        }
        drawPath(leftLeaf, color = leafGreen)

        val rightLeaf = Path().apply {
            moveTo(w * 0.56f, h * 0.56f)
            quadraticTo(w * 0.92f, h * 0.40f, w * 0.88f, h * 0.24f)
            quadraticTo(w * 0.72f, h * 0.38f, w * 0.52f, h * 0.56f)
            close()
        }
        drawPath(rightLeaf, color = deepLeaf)

        // Three tulip stems
        drawLine(deepLeaf, Offset(w * 0.48f, h * 0.58f), Offset(w * 0.28f, h * 0.22f), 2.4.dp.toPx(), StrokeCap.Round)
        drawLine(leafGreen, Offset(w * 0.50f, h * 0.58f), Offset(w * 0.50f, h * 0.14f), 2.6.dp.toPx(), StrokeCap.Round)
        drawLine(deepLeaf, Offset(w * 0.53f, h * 0.58f), Offset(w * 0.74f, h * 0.24f), 2.4.dp.toPx(), StrokeCap.Round)

        // Three soft blush-pink tulip blossoms
        val tulipPositions = listOf(
            Triple(w * 0.27f, h * 0.20f, Color(0xFFF3B8C8)),
            Triple(w * 0.50f, h * 0.12f, Color(0xFFEDA2B7)),
            Triple(w * 0.74f, h * 0.22f, Color(0xFFF6C6D3)),
        )
        tulipPositions.forEach { (tx, ty, petalColor) ->
            drawOval(
                color = petalColor,
                topLeft = Offset(tx - w * 0.13f, ty - h * 0.08f),
                size = Size(w * 0.26f, h * 0.16f),
            )
            // Inner petal highlight
            drawOval(
                color = Color(0xFFFFE5EC).copy(alpha = 0.75f),
                topLeft = Offset(tx - w * 0.06f, ty - h * 0.06f),
                size = Size(w * 0.12f, h * 0.11f),
            )
        }

        // Matte cream-white stacked-ripple ceramic vase resting flush at y = h
        val vaseLight = Color(0xFFFDFBF6)
        val vaseShade = Color(0xFFE6DDD0)
        // Bottom ripple
        drawRoundRect(
            brush = Brush.horizontalGradient(listOf(vaseLight, vaseShade)),
            topLeft = Offset(w * 0.14f, h * 0.82f),
            size = Size(w * 0.72f, h * 0.18f),
            cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx()),
        )
        // Middle ripple
        drawRoundRect(
            brush = Brush.horizontalGradient(listOf(vaseLight, vaseShade)),
            topLeft = Offset(w * 0.18f, h * 0.67f),
            size = Size(w * 0.64f, h * 0.17f),
            cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx()),
        )
        // Top ripple neck
        drawRoundRect(
            brush = Brush.horizontalGradient(listOf(vaseLight, vaseShade)),
            topLeft = Offset(w * 0.24f, h * 0.53f),
            size = Size(w * 0.52f, h * 0.16f),
            cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
        )
    }
}

/**
 * Custom Botanical Shelf Decor #2:
 * Blooming Pink-Pot Cactus — three-armed green saguaro cactus topped with pastel-pink blossoms
 * planted in a textured rosy-pink terracotta pot resting flush on the wooden shelf.
 */
@Composable
fun BloomingPinkPotCactusDecor(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cactusGreen = Color(0xFF6FA072)
        val cactusDark = Color(0xFF4F7E54)
        val potPink = Color(0xFFE8A4B3)
        val potRim = Color(0xFFF1B8C5)

        // Left arm
        drawRoundRect(
            color = cactusGreen,
            topLeft = Offset(w * 0.12f, h * 0.28f),
            size = Size(w * 0.20f, h * 0.28f),
            cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
        )
        drawRoundRect(
            color = cactusGreen,
            topLeft = Offset(w * 0.16f, h * 0.44f),
            size = Size(w * 0.28f, h * 0.12f),
            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
        )
        // Right arm
        drawRoundRect(
            color = cactusGreen,
            topLeft = Offset(w * 0.68f, h * 0.34f),
            size = Size(w * 0.20f, h * 0.24f),
            cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
        )
        drawRoundRect(
            color = cactusGreen,
            topLeft = Offset(w * 0.56f, h * 0.46f),
            size = Size(w * 0.28f, h * 0.12f),
            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
        )
        // Center main cactus stem
        drawRoundRect(
            brush = Brush.horizontalGradient(listOf(cactusGreen, cactusDark)),
            topLeft = Offset(w * 0.36f, h * 0.14f),
            size = Size(w * 0.28f, h * 0.54f),
            cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx()),
        )
        // Vertical ribs
        drawLine(cactusDark, Offset(w * 0.50f, h * 0.18f), Offset(w * 0.50f, h * 0.64f), 1.2.dp.toPx())

        // Pastel-pink cactus blossoms on crown & arms
        val blossomPink = Color(0xFFFFB7CE)
        val blossomCore = Color(0xFFFFE787)
        listOf(
            Offset(w * 0.50f, h * 0.13f),
            Offset(w * 0.22f, h * 0.27f),
            Offset(w * 0.78f, h * 0.33f),
        ).forEach { pos ->
            drawCircle(blossomPink, radius = 4.8.dp.toPx(), center = pos)
            drawCircle(blossomCore, radius = 1.8.dp.toPx(), center = pos)
        }

        // Textured rosy-pink terracotta pot resting flush at y = h
        val potBody = Path().apply {
            moveTo(w * 0.20f, h * 0.68f)
            lineTo(w * 0.80f, h * 0.68f)
            lineTo(w * 0.72f, h)
            lineTo(w * 0.28f, h)
            close()
        }
        drawPath(potBody, color = potPink)
        drawRoundRect(
            color = potRim,
            topLeft = Offset(w * 0.15f, h * 0.62f),
            size = Size(w * 0.70f, h * 0.10f),
            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
        )
    }
}

@Composable
fun CozyCandleDecor(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        // Soft golden flame glow
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color(0x88FFCF70), Color.Transparent),
                center = Offset(w * 0.5f, h * 0.22f),
                radius = w * 0.45f,
            ),
            radius = w * 0.45f,
            center = Offset(w * 0.5f, h * 0.22f),
        )
        // Flame teardrop
        val flame = Path().apply {
            moveTo(w * 0.50f, h * 0.08f)
            quadraticTo(w * 0.68f, h * 0.24f, w * 0.50f, h * 0.32f)
            quadraticTo(w * 0.32f, h * 0.24f, w * 0.50f, h * 0.08f)
            close()
        }
        drawPath(flame, color = Color(0xFFFFB648))
        // Wick
        drawLine(Color(0xFF4A3428), Offset(w * 0.50f, h * 0.32f), Offset(w * 0.50f, h * 0.39f), 1.4.dp.toPx())
        // Wax body resting flush at y = h
        drawRoundRect(
            brush = Brush.horizontalGradient(listOf(Color(0xFFFFF7E6), Color(0xFFEBD9BC))),
            topLeft = Offset(w * 0.16f, h * 0.39f),
            size = Size(w * 0.68f, h * 0.61f),
            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
        )
    }
}

@Composable
fun PastelFlowerAccentDecor(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        // Small bud vase resting flush at y = h
        drawRoundRect(
            color = Color(0xFFF3D5DC),
            topLeft = Offset(w * 0.24f, h * 0.60f),
            size = Size(w * 0.52f, h * 0.40f),
            cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
        )
        // Stem
        drawLine(Color(0xFF6B9369), Offset(w * 0.50f, h * 0.60f), Offset(w * 0.50f, h * 0.28f), 2.dp.toPx(), StrokeCap.Round)
        // 5 pastel petals
        val center = Offset(w * 0.50f, h * 0.25f)
        val petalOffsets = listOf(
            Offset(0f, -5.5.dp.toPx()),
            Offset(5.2.dp.toPx(), -1.5.dp.toPx()),
            Offset(3.2.dp.toPx(), 4.8.dp.toPx()),
            Offset(-3.2.dp.toPx(), 4.8.dp.toPx()),
            Offset(-5.2.dp.toPx(), -1.5.dp.toPx()),
        )
        petalOffsets.forEach { off ->
            drawCircle(Color(0xFFF7C9D6), radius = 4.2.dp.toPx(), center = center + off)
        }
        drawCircle(Color(0xFFF2CF66), radius = 3.2.dp.toPx(), center = center)
    }
}

@Composable
private fun SteamingMugBadgeIcon(
    inkColor: Color,
    steamColor: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round)
        // Steam wisps
        drawLine(steamColor, Offset(w * 0.34f, h * 0.28f), Offset(w * 0.38f, h * 0.12f), 1.5.dp.toPx(), StrokeCap.Round)
        drawLine(steamColor, Offset(w * 0.52f, h * 0.25f), Offset(w * 0.56f, h * 0.08f), 1.5.dp.toPx(), StrokeCap.Round)
        // Mug body
        drawRoundRect(
            color = inkColor,
            topLeft = Offset(w * 0.16f, h * 0.36f),
            size = Size(w * 0.54f, h * 0.52f),
            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
            style = stroke,
        )
        // Handle
        drawArc(
            color = inkColor,
            startAngle = -90f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(w * 0.62f, h * 0.44f),
            size = Size(w * 0.24f, h * 0.30f),
            style = stroke,
        )
    }
}
