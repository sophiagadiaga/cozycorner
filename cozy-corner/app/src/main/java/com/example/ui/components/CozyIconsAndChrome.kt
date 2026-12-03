package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CozyStrings
import com.example.data.model.CozyLanguage
import com.example.ui.theme.CozyDisplayFont
import com.example.ui.theme.CozyEditorialFont
import com.example.ui.theme.CozySansFont
import com.example.ui.theme.LocalCozyPalette
import com.example.viewmodel.CozyTab
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun VerifiedFounderBadge(
    modifier: Modifier = Modifier,
    size: Dp = 18.dp,
) {
    val palette = LocalCozyPalette.current
    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = this.size.width / 2f
            val cy = this.size.height / 2f
            val outerR = this.size.minDimension / 2f
            val innerR = outerR * 0.80f
            val points = 16
            val path = Path()
            for (i in 0 until points) {
                val angle = (i * 2.0 * PI / points) - PI / 2.0
                val r = if (i % 2 == 0) outerR else innerR
                val x = cx + (r * cos(angle)).toFloat()
                val y = cy + (r * sin(angle)).toFloat()
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
            drawPath(path = path, color = palette.verifiedBlue)
        }
        Icon(
            imageVector = Icons.Rounded.Check,
            contentDescription = "Verified Founder",
            tint = Color.White,
            modifier = Modifier.size(size * 0.62f),
        )
    }
}

@Composable
fun CozyTopHeaderBar(
    streakDays: Int,
    moodLabel: String,
    collectionCount: Int,
    language: CozyLanguage,
    onLogoClick: () -> Unit,
    onMoodClick: () -> Unit,
    onLanguageCycle: () -> Unit,
) {
    val palette = LocalCozyPalette.current
    Surface(
        color = palette.background.copy(alpha = 0.96f),
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onLogoClick)
                    .padding(end = 6.dp)
                    .testTag("header_brand_logo"),
            ) {
                Image(
                    painter = painterResource(palette.brandIconRes),
                    contentDescription = "Cozy Corner logo by sthar reid",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(40.dp)
                        .shadow(4.dp, RoundedCornerShape(11.dp))
                        .clip(RoundedCornerShape(11.dp)),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = "cozy corner",
                        fontFamily = CozyDisplayFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        color = palette.primaryInk,
                        maxLines = 1,
                    )
                    Text(
                        text = "by sthar reid · $collectionCount items",
                        fontFamily = CozyEditorialFont,
                        fontStyle = FontStyle.Italic,
                        fontSize = 12.sp,
                        color = palette.secondaryAccent,
                        maxLines = 1,
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                // Streak badge
                Surface(
                    color = palette.accentSecondary.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, palette.borderSubtle),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocalFireDepartment,
                            contentDescription = "Streak",
                            tint = palette.secondaryAccent,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        Text(
                            text = "${streakDays}d",
                            fontFamily = CozySansFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = palette.primaryInk,
                        )
                    }
                }

                // Mood pill
                Surface(
                    color = palette.surfaceCard,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable(onClick = onMoodClick)
                        .testTag("mood_selector_pill"),
                ) {
                    Text(
                        text = moodLabel,
                        fontFamily = CozyEditorialFont,
                        fontStyle = FontStyle.Italic,
                        fontSize = 12.sp,
                        color = palette.secondaryAccent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }

                // Language switcher EN / IT / FR / ES
                Surface(
                    color = palette.primaryInk,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable(onClick = onLanguageCycle)
                        .testTag("language_switcher_button"),
                ) {
                    Text(
                        text = language.code,
                        fontFamily = CozySansFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = palette.surfaceCard,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun CozyBottomNavBar(
    selectedTab: CozyTab,
    strings: CozyStrings,
    onSelectTab: (CozyTab) -> Unit,
) {
    val palette = LocalCozyPalette.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Surface(
            color = palette.surfaceCard.copy(alpha = 0.97f),
            shape = RoundedCornerShape(28.dp),
            shadowElevation = 10.dp,
            border = BorderStroke(1.2.dp, palette.borderSubtle),
            modifier = Modifier
                .fillMaxWidth()
                .height(72.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                // 1. Cozy Corner Tab — mini active extracted 3D star emblem
                BottomNavItem(
                    label = strings.tabHome,
                    selected = selectedTab == CozyTab.HOME,
                    testTag = "nav_tab_home",
                    onClick = { onSelectTab(CozyTab.HOME) },
                    modifier = Modifier.weight(1f),
                ) { _ ->
                    Image(
                        painter = painterResource(palette.brandIconRes),
                        contentDescription = strings.tabHome,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(if (selectedTab == CozyTab.HOME) 28.dp else 24.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .border(
                                width = if (selectedTab == CozyTab.HOME) 1.5.dp else 0.dp,
                                color = if (selectedTab == CozyTab.HOME) palette.primaryInk else Color.Transparent,
                                shape = RoundedCornerShape(7.dp),
                            ),
                    )
                }

                // 2. Library Tab — three stacked hardcover books
                BottomNavItem(
                    label = strings.tabLibrary,
                    selected = selectedTab == CozyTab.LIBRARY,
                    testTag = "nav_tab_library",
                    onClick = { onSelectTab(CozyTab.LIBRARY) },
                    modifier = Modifier.weight(1f),
                ) { tint ->
                    StackedBooksIcon(tint = tint, modifier = Modifier.size(24.dp))
                }

                // 3. Explore Tab — prominent center elevated rounded-square accent button
                Box(
                    modifier = Modifier
                        .weight(1.1f)
                        .testTag("nav_tab_explore"),
                    contentAlignment = Alignment.Center,
                ) {
                    val bg by animateColorAsState(
                        targetValue = if (selectedTab == CozyTab.EXPLORE) palette.primaryInk else palette.accentSecondary,
                        label = "exploreBtnBg",
                    )
                    val iconTint = if (selectedTab == CozyTab.EXPLORE) palette.surfaceCard else palette.primaryInk
                    Surface(
                        color = bg,
                        shape = RoundedCornerShape(18.dp),
                        shadowElevation = 6.dp,
                        border = BorderStroke(1.5.dp, palette.primaryInk.copy(alpha = 0.25f)),
                        modifier = Modifier
                            .size(52.dp)
                            .clickable(role = Role.Tab) { onSelectTab(CozyTab.EXPLORE) },
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = strings.tabExplore,
                                tint = iconTint,
                                modifier = Modifier.size(26.dp),
                            )
                        }
                    }
                }

                // 4. Music Tab — playful eighth-notes + treble clef
                BottomNavItem(
                    label = strings.tabMusic,
                    selected = selectedTab == CozyTab.MUSIC,
                    testTag = "nav_tab_music",
                    onClick = { onSelectTab(CozyTab.MUSIC) },
                    modifier = Modifier.weight(1f),
                ) { tint ->
                    MusicClefNotesIcon(tint = tint, modifier = Modifier.size(24.dp))
                }

                // 5. Profile Tab — clean rounded user silhouette
                BottomNavItem(
                    label = strings.tabProfile,
                    selected = selectedTab == CozyTab.PROFILE,
                    testTag = "nav_tab_profile",
                    onClick = { onSelectTab(CozyTab.PROFILE) },
                    modifier = Modifier.weight(1f),
                ) { tint ->
                    RoundedProfileIcon(tint = tint, modifier = Modifier.size(24.dp))
                }
            }
        }
    }
}

@Composable
private fun BottomNavItem(
    label: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: @Composable (Color) -> Unit,
) {
    val palette = LocalCozyPalette.current
    val tint by animateColorAsState(
        targetValue = if (selected) palette.primaryInk else palette.mutedInk.copy(alpha = 0.72f),
        label = "navTint",
    )
    Column(
        modifier = modifier
            .height(58.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(role = Role.Tab, onClick = onClick)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        icon(tint)
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            fontFamily = CozySansFont,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            fontSize = 10.sp,
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun StackedBooksIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.085f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        // Top book
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.14f, h * 0.12f),
            size = Size(w * 0.68f, h * 0.22f),
            cornerRadius = CornerRadius(w * 0.08f, w * 0.08f),
            style = stroke,
        )
        // Middle book shifted right
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.20f, h * 0.40f),
            size = Size(w * 0.68f, h * 0.22f),
            cornerRadius = CornerRadius(w * 0.08f, w * 0.08f),
            style = stroke,
        )
        // Bottom book
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.12f, h * 0.68f),
            size = Size(w * 0.74f, h * 0.22f),
            cornerRadius = CornerRadius(w * 0.08f, w * 0.08f),
            style = stroke,
        )
        // Spine bookmark ticks
        drawLine(tint, Offset(w * 0.30f, h * 0.15f), Offset(w * 0.30f, h * 0.31f), w * 0.07f)
        drawLine(tint, Offset(w * 0.72f, h * 0.43f), Offset(w * 0.72f, h * 0.59f), w * 0.07f)
        drawLine(tint, Offset(w * 0.28f, h * 0.71f), Offset(w * 0.28f, h * 0.87f), w * 0.07f)
    }
}

@Composable
private fun MusicClefNotesIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.085f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        // Stylized treble clef swirl on left
        val clef = Path().apply {
            moveTo(w * 0.28f, h * 0.82f)
            cubicTo(w * 0.12f, h * 0.80f, w * 0.14f, h * 0.50f, w * 0.28f, h * 0.48f)
            cubicTo(w * 0.42f, h * 0.46f, w * 0.40f, h * 0.20f, w * 0.28f, h * 0.14f)
            lineTo(w * 0.28f, h * 0.88f)
        }
        drawPath(clef, color = tint, style = stroke)
        // Beamed eighth notes on right
        drawCircle(tint, radius = w * 0.095f, center = Offset(w * 0.54f, h * 0.74f))
        drawCircle(tint, radius = w * 0.095f, center = Offset(w * 0.80f, h * 0.66f))
        drawLine(tint, Offset(w * 0.62f, h * 0.72f), Offset(w * 0.62f, h * 0.28f), w * 0.085f, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.88f, h * 0.64f), Offset(w * 0.88f, h * 0.20f), w * 0.085f, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.62f, h * 0.28f), Offset(w * 0.88f, h * 0.20f), w * 0.11f, StrokeCap.Round)
    }
}

@Composable
private fun RoundedProfileIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.09f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawCircle(
            color = tint,
            radius = w * 0.19f,
            center = Offset(w * 0.50f, h * 0.31f),
            style = stroke,
        )
        val shoulders = Path().apply {
            moveTo(w * 0.18f, h * 0.84f)
            cubicTo(w * 0.18f, h * 0.58f, w * 0.82f, h * 0.58f, w * 0.82f, h * 0.84f)
        }
        drawPath(shoulders, color = tint, style = stroke)
    }
}

@Composable
fun FounderWelcomePostItDialog(
    strings: CozyStrings,
    onDismiss: () -> Unit,
) {
    val palette = LocalCozyPalette.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.45f))
            .clickable(onClick = onDismiss)
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = false) {}
                .rotate(-1.5f),
            contentAlignment = Alignment.TopCenter,
        ) {
            Surface(
                color = palette.notePaper,
                shape = RoundedCornerShape(22.dp),
                shadowElevation = 16.dp,
                border = BorderStroke(1.5.dp, palette.borderSubtle),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 14.dp),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Image(
                        painter = painterResource(palette.brandIconRes),
                        contentDescription = "Cozy Corner emblem",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(64.dp)
                            .shadow(6.dp, RoundedCornerShape(16.dp))
                            .clip(RoundedCornerShape(16.dp)),
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = strings.welcomeTitle.uppercase(),
                        fontFamily = CozySansFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        letterSpacing = 1.6.sp,
                        color = palette.secondaryAccent,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Cozy Corner",
                            fontFamily = CozyDisplayFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 24.sp,
                            color = palette.primaryInk,
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        VerifiedFounderBadge(size = 18.dp)
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = strings.welcomeBody,
                        fontFamily = CozySansFont,
                        fontSize = 14.sp,
                        lineHeight = 21.sp,
                        color = palette.primaryInk.copy(alpha = 0.92f),
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = strings.welcomeSignature,
                        fontFamily = CozyEditorialFont,
                        fontStyle = FontStyle.Italic,
                        fontSize = 16.sp,
                        color = palette.secondaryAccent,
                        modifier = Modifier.align(Alignment.End),
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.primaryInk,
                            contentColor = palette.surfaceCard,
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("welcome_note_enter_button"),
                    ) {
                        Text(
                            text = strings.enterCorner,
                            fontFamily = CozyDisplayFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                        )
                    }
                }
            }

            // Translucent washi tape at the top center
            Box(
                modifier = Modifier
                    .width(96.dp)
                    .height(26.dp)
                    .offset(y = 2.dp)
                    .rotate(2.5f)
                    .background(palette.washiTape, RoundedCornerShape(4.dp))
                    .border(0.6.dp, palette.primaryInk.copy(alpha = 0.12f), RoundedCornerShape(4.dp)),
            )
        }
    }
}
