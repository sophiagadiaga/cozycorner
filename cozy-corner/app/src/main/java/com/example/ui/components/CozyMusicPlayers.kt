package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.DiscFull
import androidx.compose.material.icons.rounded.Eject
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.CozyStrings
import com.example.data.model.MusicItemEntity
import com.example.data.model.PlayerMode
import com.example.ui.theme.CozyDisplayFont
import com.example.ui.theme.CozyEditorialFont
import com.example.ui.theme.CozyMonoFont
import com.example.ui.theme.CozySansFont
import com.example.ui.theme.LocalCozyPalette
import com.example.viewmodel.PlayerUiState

/**
 * Front-Facing Translucent Plastic Jewel-Case CD with molded corner hinges, clear tray teeth,
 * center black spindle hub, and real album artwork printed across the circular disc surface.
 */
@Composable
fun JewelCaseCdMini(
    item: MusicItemEntity,
    size: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalCozyPalette.current
    Box(
        modifier = modifier
            .width(size + 8.dp)
            .height(size)
            .shadow(4.dp, RoundedCornerShape(6.dp))
            .clip(RoundedCornerShape(6.dp))
            .background(
                Brush.linearGradient(
                    listOf(
                        Color.White.copy(alpha = 0.72f),
                        palette.surfaceCard.copy(alpha = 0.55f),
                        Color.White.copy(alpha = 0.65f),
                    ),
                ),
            )
            .border(1.2.dp, Color.White.copy(alpha = 0.85f), RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .testTag("jewel_cd_${item.id}"),
    ) {
        // Left clear vertical spine with molded tray teeth
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .width(10.dp)
                .background(Color.White.copy(alpha = 0.35f))
                .border(0.6.dp, palette.primaryInk.copy(alpha = 0.14f)),
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val teethCount = 12
                val step = this.size.height / teethCount
                for (i in 1 until teethCount) {
                    drawLine(
                        color = Color.Black.copy(alpha = 0.14f),
                        start = Offset(2f, i * step),
                        end = Offset(this.size.width - 2f, i * step),
                        strokeWidth = 1.dp.toPx(),
                    )
                }
            }
        }

        // Circular CD disc inside tray
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 5.dp)
                .size(size - 12.dp)
                .clip(CircleShape)
                .background(Color(item.accentColorArgb))
                .border(1.dp, Color.White.copy(alpha = 0.75f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (item.coverUrl.isNotBlank()) {
                AsyncImage(
                    model = item.coverUrl,
                    contentDescription = "${item.title} CD disc",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            // Iridescent specular CD sheen
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.sweepGradient(
                            listOf(
                                Color.White.copy(alpha = 0.22f),
                                Color.Transparent,
                                Color(0x33A8E6CF),
                                Color.Transparent,
                                Color(0x33FFD3B6),
                                Color.White.copy(alpha = 0.22f),
                            ),
                        ),
                    ),
            )
            // Center black spindle hub + clear inner ring
            Box(
                modifier = Modifier
                    .size(size * 0.28f)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.55f))
                    .border(1.dp, Color.Black.copy(alpha = 0.2f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(size * 0.16f)
                        .clip(CircleShape)
                        .background(Color(0xFF1E1D1C)),
                )
            }
        }

        // Molded clear plastic corner hinge tabs & glossy reflection
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height
            drawRect(Color.White.copy(alpha = 0.6f), Offset(10.dp.toPx(), 2.dp.toPx()), Size(6.dp.toPx(), 3.dp.toPx()))
            drawRect(Color.White.copy(alpha = 0.6f), Offset(10.dp.toPx(), h - 5.dp.toPx()), Size(6.dp.toPx(), 3.dp.toPx()))
            drawLine(
                color = Color.White.copy(alpha = 0.45f),
                start = Offset(w * 0.25f, 0f),
                end = Offset(w, h * 0.45f),
                strokeWidth = 6.dp.toPx(),
            )
        }
    }
}

/**
 * Unified 3-Mode Interactive Music Player Switcher:
 * 1. Square Minimalist Analog Turntable (Vinyl)
 * 2. Retro Y2K Discman & Windowed CD Player
 * 3. Karaoke Machine with Live Rhythm-Synced LRCLIB Lyrics
 */
@Composable
fun CozyMultiModePlayerCard(
    playerState: PlayerUiState,
    strings: CozyStrings,
    onModeChange: (PlayerMode) -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onEject: () -> Unit,
    onSeek: (Long) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onEchoChange: (Float) -> Unit,
    onAdjustLyricOffset: (Long) -> Unit,
    onSeekToLyricLine: (Long) -> Unit,
    onRetryAlternateMatch: () -> Unit,
    onQuickPasteYouTubeLink: (String) -> Unit,
    onOpenAudioOverride: () -> Unit,
    onUnmuteAndBoost: () -> Unit,
    onAttachLocalAudioToActiveTrack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalCozyPalette.current
    Surface(
        color = palette.surfaceCard,
        shape = RoundedCornerShape(28.dp),
        border = BorderStroke(1.2.dp, palette.borderSubtle),
        shadowElevation = 4.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Top mode switcher pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "NOW SPINNING",
                        fontFamily = CozySansFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        letterSpacing = 1.4.sp,
                        color = palette.secondaryAccent,
                    )
                    Text(
                        text = playerState.activeTrack?.title ?: "Select a vinyl or CD",
                        fontFamily = CozyDisplayFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = palette.primaryInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                // 3-Mode Segmented Pill Switcher
                Surface(
                    color = palette.innerShelfBg,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, palette.borderSubtle),
                ) {
                    Row(modifier = Modifier.padding(3.dp)) {
                        PlayerModeChip(
                            label = strings.turntableMode,
                            selected = playerState.mode == PlayerMode.VINYL_TURNTABLE,
                            testTag = "player_mode_vinyl",
                            onClick = { onModeChange(PlayerMode.VINYL_TURNTABLE) },
                        )
                        PlayerModeChip(
                            label = strings.cdPlayerMode,
                            selected = playerState.mode == PlayerMode.Y2K_CD_PLAYER,
                            testTag = "player_mode_cd",
                            onClick = { onModeChange(PlayerMode.Y2K_CD_PLAYER) },
                        )
                        PlayerModeChip(
                            label = strings.karaokeMode,
                            selected = playerState.mode == PlayerMode.KARAOKE_MACHINE,
                            testTag = "player_mode_karaoke",
                            onClick = { onModeChange(PlayerMode.KARAOKE_MACHINE) },
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            when (playerState.mode) {
                PlayerMode.VINYL_TURNTABLE -> AnalogVinylTurntable(
                    playerState = playerState,
                    onTogglePlay = onTogglePlay,
                    onNext = onNext,
                    onSeek = onSeek,
                )

                PlayerMode.Y2K_CD_PLAYER -> RetroY2KCdPlayer(
                    playerState = playerState,
                    onTogglePlay = onTogglePlay,
                    onPrevious = onPrevious,
                    onNext = onNext,
                    onEject = onEject,
                    onSeek = onSeek,
                )

                PlayerMode.KARAOKE_MACHINE -> KaraokeMachineConsole(
                    playerState = playerState,
                    onTogglePlay = onTogglePlay,
                    onPrevious = onPrevious,
                    onNext = onNext,
                    onVolumeChange = onVolumeChange,
                    onEchoChange = onEchoChange,
                    onAdjustLyricOffset = onAdjustLyricOffset,
                    onSeekToLyricLine = onSeekToLyricLine,
                )
            }

            // Always-available Audio Stream Status Badge + 1-Click "Paste YouTube Link" action
            if (playerState.activeTrack != null) {
                Spacer(modifier = Modifier.height(12.dp))
                CozyAudioBridgeStatusStrip(
                    embedSource = playerState.embedSource,
                    trackTitle = playerState.activeTrack.title,
                    trackArtist = playerState.activeTrack.artist,
                    isPlaying = playerState.isPlaying,
                    isDeviceMuted = playerState.isDeviceMuted,
                    volume = playerState.volume,
                    onUnmuteAndBoost = onUnmuteAndBoost,
                    onAttachLocalAudioFile = onAttachLocalAudioToActiveTrack,
                    onRetryAlternateMatch = onRetryAlternateMatch,
                    onQuickPasteYouTubeLink = onQuickPasteYouTubeLink,
                    onOpenAudioOverride = onOpenAudioOverride,
                )
            }
        }
    }
}

@Composable
private fun PlayerModeChip(
    label: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit,
) {
    val palette = LocalCozyPalette.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) palette.primaryInk else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontFamily = CozySansFont,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            color = if (selected) palette.surfaceCard else palette.primaryInk,
        )
    }
}

/**
 * Mode 1: Square Minimalist Analog Turntable tinted to the active Pantone palette.
 */
@Composable
private fun AnalogVinylTurntable(
    playerState: PlayerUiState,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onSeek: (Long) -> Unit,
) {
    val palette = LocalCozyPalette.current
    val track = playerState.activeTrack

    val infiniteTransition = rememberInfiniteTransition(label = "vinylSpin")
    val spinAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "platterAngle",
    )
    val tonearmAngle by animateFloatAsState(
        targetValue = if (playerState.isPlaying) 24f else 0f,
        animationSpec = tween(420),
        label = "tonearmSwing",
    )

    Surface(
        color = palette.playerChassis,
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.5.dp, palette.primaryInk.copy(alpha = 0.14f)),
        shadowElevation = 6.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(228.dp),
            ) {
                // Recessed platter well & spinning grooved black vinyl record
                Box(
                    modifier = Modifier
                        .size(204.dp)
                        .align(Alignment.CenterStart)
                        .padding(start = 6.dp)
                        .clip(CircleShape)
                        .background(palette.primaryInk.copy(alpha = 0.14f))
                        .padding(7.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .rotate(if (playerState.isPlaying) spinAngle else 0f)
                            .clip(CircleShape)
                            .background(Color(0xFF191716))
                            .clickable(onClick = onTogglePlay),
                        contentAlignment = Alignment.Center,
                    ) {
                        // Grooves & vinyl sheen
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val r = size.minDimension / 2f
                            val c = Offset(r, r)
                            for (i in 1..6) {
                                drawCircle(
                                    color = Color.White.copy(alpha = 0.09f),
                                    radius = r * (0.45f + i * 0.085f),
                                    center = c,
                                    style = Stroke(width = 1.dp.toPx()),
                                )
                            }
                            drawArc(
                                color = Color.White.copy(alpha = 0.10f),
                                startAngle = -40f,
                                sweepAngle = 45f,
                                useCenter = false,
                                topLeft = Offset(10f, 10f),
                                size = Size(size.width - 20f, size.height - 20f),
                                style = Stroke(width = 16.dp.toPx()),
                            )
                        }

                        // Oversized circular center label showing real album artwork
                        Box(
                            modifier = Modifier
                                .size(86.dp)
                                .clip(CircleShape)
                                .background(palette.accentSecondary)
                                .border(2.dp, palette.surfaceCard, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (!track?.coverUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = track.coverUrl,
                                    contentDescription = track.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                            // Metal center spindle
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFE5DFD5))
                                    .border(1.5.dp, Color(0xFF2E2A28), CircleShape),
                            )
                        }
                    }
                }

                // Top-right curved metallic S-tonearm pivoting onto the grooves
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 8.dp, end = 10.dp)
                        .size(width = 86.dp, height = 160.dp),
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val pivot = Offset(size.width * 0.68f, 22.dp.toPx())
                        // Base mount
                        drawCircle(Color(0xFF6B6560), radius = 16.dp.toPx(), center = pivot)
                        drawCircle(Color(0xFFDCD6CE), radius = 10.dp.toPx(), center = pivot)

                        // Compute rotated arm tip
                        val rad = Math.toRadians(tonearmAngle.toDouble())
                        val armLen = 112.dp.toPx()
                        val dx = (-Math.sin(rad) * armLen).toFloat()
                        val dy = (Math.cos(rad) * armLen).toFloat()
                        val end = Offset(pivot.x + dx, pivot.y + dy)
                        val mid = Offset((pivot.x + end.x) / 2f + 10.dp.toPx(), (pivot.y + end.y) / 2f)

                        val armPath = androidx.compose.ui.graphics.Path().apply {
                            moveTo(pivot.x, pivot.y)
                            quadraticTo(mid.x, mid.y, end.x, end.y)
                        }
                        drawPath(
                            path = armPath,
                            color = Color(0xFFC9C3BA),
                            style = Stroke(width = 4.5.dp.toPx(), cap = StrokeCap.Round),
                        )
                        // Cartridge headshell
                        drawRoundRect(
                            color = Color(0xFF3A3431),
                            topLeft = Offset(end.x - 7.dp.toPx(), end.y - 4.dp.toPx()),
                            size = Size(14.dp.toPx(), 18.dp.toPx()),
                            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Bottom mechanical controls: On/Off toggle switch on left + cue/seek & Next on right
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                // Mechanical On/Off toggle switch
                Surface(
                    color = if (playerState.isPlaying) palette.primaryInk else palette.surfaceCard,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.2.dp, palette.primaryInk.copy(alpha = 0.25f)),
                    modifier = Modifier
                        .height(48.dp)
                        .clickable(onClick = onTogglePlay)
                        .testTag("turntable_power_toggle"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(if (playerState.isPlaying) Color(0xFF7BE495) else palette.mutedInk.copy(alpha = 0.4f)),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (playerState.isPlaying) "ON · 33 RPM" else "OFF · SPIN",
                            fontFamily = CozyMonoFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = if (playerState.isPlaying) palette.surfaceCard else palette.primaryInk,
                        )
                    }
                }

                // Cue slider + Next
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Slider(
                        value = if (playerState.durationMs > 0) {
                            (playerState.positionMs.toFloat() / playerState.durationMs.toFloat()).coerceIn(0f, 1f)
                        } else {
                            0f
                        },
                        onValueChange = { frac -> onSeek((frac * playerState.durationMs).toLong()) },
                        colors = SliderDefaults.colors(
                            thumbColor = palette.primaryInk,
                            activeTrackColor = palette.secondaryAccent,
                            inactiveTrackColor = palette.primaryInk.copy(alpha = 0.16f),
                        ),
                        modifier = Modifier.weight(1f),
                    )
                    Surface(
                        color = palette.surfaceCard,
                        shape = CircleShape,
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        modifier = Modifier
                            .size(40.dp)
                            .clickable(onClick = onNext),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.SkipNext,
                                contentDescription = "Next record",
                                tint = palette.primaryInk,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "${track?.artist ?: "Cozy Vinyl Lounge"} · ${track?.album ?: "Analog Stereo"}",
                fontFamily = CozyEditorialFont,
                fontStyle = FontStyle.Italic,
                fontSize = 14.sp,
                color = palette.secondaryAccent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Mode 2: Retro Y2K Open-Lid Discman + Classic Windowed CD Player styled in active Pantone palette.
 */
@Composable
private fun RetroY2KCdPlayer(
    playerState: PlayerUiState,
    onTogglePlay: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onEject: () -> Unit,
    onSeek: (Long) -> Unit,
) {
    val palette = LocalCozyPalette.current
    val track = playerState.activeTrack

    val infiniteTransition = rememberInfiniteTransition(label = "cdSpin")
    val cdAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "discmanAngle",
    )

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Top: Open-Lid Portable Y2K Discman spinning the translucent CD
        Surface(
            color = palette.playerChassis,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.5.dp, palette.primaryInk.copy(alpha = 0.18f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                contentAlignment = Alignment.Center,
            ) {
                // Circular Discman chassis
                Box(
                    modifier = Modifier
                        .size(164.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                listOf(palette.surfaceCard, palette.playerBezel),
                            ),
                        )
                        .border(2.dp, palette.primaryInk.copy(alpha = 0.22f), CircleShape)
                        .padding(12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    // Spinning translucent CD
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .rotate(if (playerState.isPlaying) cdAngle else 0f)
                            .clip(CircleShape)
                            .background(palette.accentPrimary)
                            .border(1.5.dp, Color.White.copy(alpha = 0.85f), CircleShape)
                            .clickable(onClick = onTogglePlay),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (!track?.coverUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = track.coverUrl,
                                contentDescription = track.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.sweepGradient(
                                        listOf(
                                            Color.White.copy(alpha = 0.28f),
                                            Color.Transparent,
                                            Color(0x44A0E7E5),
                                            Color.Transparent,
                                            Color(0x44FFAEBC),
                                            Color.White.copy(alpha = 0.28f),
                                        ),
                                    ),
                                ),
                        )
                        // Center spindle hub
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.72f))
                                .border(1.5.dp, palette.primaryInk.copy(alpha = 0.25f), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF231F1E)),
                            )
                        }
                    }
                }

                Text(
                    text = "ANTI-SHOCK 45s",
                    fontFamily = CozyMonoFont,
                    fontSize = 9.sp,
                    color = palette.primaryInk.copy(alpha = 0.7f),
                    modifier = Modifier.align(Alignment.TopEnd),
                )
            }
        }

        // Bottom: Charming Retro Windowed CD Control Panel
        Surface(
            color = palette.playerBezel,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.8.dp, palette.primaryInk.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column {
                // Retro window title bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(palette.primaryInk)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "COZY_DISC_99.EXE",
                        fontFamily = CozyMonoFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = palette.surfaceCard,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        repeat(3) { idx ->
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(
                                        when (idx) {
                                            0 -> palette.accentPrimary
                                            1 -> palette.accentSecondary
                                            else -> palette.surfaceCard
                                        },
                                    ),
                            )
                        }
                    }
                }

                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        // Square album cover thumbnail
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(palette.accentPrimary)
                                .border(1.dp, palette.primaryInk.copy(alpha = 0.3f), RoundedCornerShape(8.dp)),
                        ) {
                            if (!track?.coverUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = track.coverUrl,
                                    contentDescription = track.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = track?.title ?: "No Disc",
                                fontFamily = CozyDisplayFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = palette.primaryInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = track?.artist ?: "Insert a CD",
                                fontFamily = CozyEditorialFont,
                                fontStyle = FontStyle.Italic,
                                fontSize = 13.sp,
                                color = palette.secondaryAccent,
                                maxLines = 1,
                            )
                            // Retro LED Time Counter
                            Surface(
                                color = Color(0xFF1F2421),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.padding(top = 4.dp),
                            ) {
                                Text(
                                    text = "${formatTimeMs(playerState.positionMs)} / ${formatTimeMs(playerState.durationMs)}",
                                    fontFamily = CozyMonoFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = Color(0xFF9DF7B2),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }

                    Slider(
                        value = if (playerState.durationMs > 0) {
                            (playerState.positionMs.toFloat() / playerState.durationMs.toFloat()).coerceIn(0f, 1f)
                        } else {
                            0f
                        },
                        onValueChange = { frac -> onSeek((frac * playerState.durationMs).toLong()) },
                        colors = SliderDefaults.colors(
                            thumbColor = palette.primaryInk,
                            activeTrackColor = palette.primaryInk,
                            inactiveTrackColor = palette.primaryInk.copy(alpha = 0.2f),
                        ),
                    )

                    // Tactile 3D beveled Y2K transport buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        BeveledY2KButton(
                            icon = Icons.Rounded.SkipPrevious,
                            contentDescription = "Previous",
                            onClick = onPrevious,
                            modifier = Modifier.weight(1f),
                        )
                        BeveledY2KButton(
                            icon = if (playerState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (playerState.isPlaying) "Pause" else "Play",
                            highlighted = playerState.isPlaying,
                            onClick = onTogglePlay,
                            modifier = Modifier
                                .weight(1.3f)
                                .testTag("y2k_play_pause_button"),
                        )
                        BeveledY2KButton(
                            icon = Icons.Rounded.SkipNext,
                            contentDescription = "Next",
                            onClick = onNext,
                            modifier = Modifier.weight(1f),
                        )
                        BeveledY2KButton(
                            icon = Icons.Rounded.Eject,
                            contentDescription = "Eject",
                            onClick = onEject,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BeveledY2KButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
) {
    val palette = LocalCozyPalette.current
    Surface(
        color = if (highlighted) palette.primaryInk else palette.surfaceCard,
        shape = RoundedCornerShape(10.dp),
        shadowElevation = 3.dp,
        border = BorderStroke(1.5.dp, palette.primaryInk.copy(alpha = 0.35f)),
        modifier = modifier
            .height(44.dp)
            .clickable(onClick = onClick),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (highlighted) palette.surfaceCard else palette.primaryInk,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/**
 * Mode 3: Retro-Modern Karaoke Machine Console with Live LRCLIB Rhythm-Synced CRT Lyrics,
 * docked side microphone, glowing red track LED (`12`), rotary Volume & Echo dials,
 * front CD slot, and bottom subwoofer speaker grille.
 */
@Composable
private fun KaraokeMachineConsole(
    playerState: PlayerUiState,
    onTogglePlay: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onEchoChange: (Float) -> Unit,
    onAdjustLyricOffset: (Long) -> Unit,
    onSeekToLyricLine: (Long) -> Unit,
) {
    val palette = LocalCozyPalette.current
    val listState = rememberLazyListState()

    LaunchedEffect(playerState.activeLyricIndex) {
        if (playerState.lyrics.isNotEmpty()) {
            val target = (playerState.activeLyricIndex - 1).coerceAtLeast(0)
            listState.animateScrollToItem(target)
        }
    }

    val syncBadge = when {
        playerState.isLoadingLyrics -> "SYNCING LRCLIB..."
        playerState.clockSource == com.example.data.AudioClockSource.EMBEDDED_FULL_PLAYER -> "FULL SONG · LIVE SYNC"
        playerState.embedSource is EmbedMediaSource.LocalFullAudio -> "LOCAL FULL · LIVE SYNC"
        else -> "LRCLIB SYNC · LIVE"
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Main Karaoke Console Cabinet
        Surface(
            color = palette.playerChassis,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.6.dp, palette.primaryInk.copy(alpha = 0.28f)),
            shadowElevation = 6.dp,
            modifier = Modifier.weight(1f),
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                // Top panel: Track LED + Live Timecode + Play/Skip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Glowing red live timecode LED
                    Surface(
                        color = Color(0xFF1A1111),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, palette.primaryInk.copy(alpha = 0.4f)),
                    ) {
                        Text(
                            text = "${formatTimeMs(playerState.positionMs)} / ${formatTimeMs(playerState.durationMs)}",
                            fontFamily = CozyMonoFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.5.sp,
                            color = Color(0xFFFF6B6B),
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                        )
                    }

                    Text(
                        text = syncBadge,
                        fontFamily = CozyMonoFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 8.5.sp,
                        color = palette.secondaryAccent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        BeveledY2KButton(
                            icon = Icons.Rounded.SkipPrevious,
                            contentDescription = "Prev",
                            onClick = onPrevious,
                            modifier = Modifier.width(32.dp),
                        )
                        BeveledY2KButton(
                            icon = if (playerState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = "Play Karaoke",
                            highlighted = playerState.isPlaying,
                            onClick = onTogglePlay,
                            modifier = Modifier
                                .width(38.dp)
                                .testTag("karaoke_play_button"),
                        )
                        BeveledY2KButton(
                            icon = Icons.Rounded.SkipNext,
                            contentDescription = "Next",
                            onClick = onNext,
                            modifier = Modifier.width(32.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Central CRT-Style Synced Lyric Screen (tap any lyric line to seek directly!)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(152.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xFF162120), Color(0xFF1E2D2B), Color(0xFF141D1C)),
                            ),
                        )
                        .border(2.5.dp, palette.primaryInk.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    if (playerState.lyrics.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                text = "Loading rhythm-synced lyrics...",
                                fontFamily = CozyMonoFont,
                                fontSize = 12.sp,
                                color = Color(0xFFA8E6CF),
                            )
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            itemsIndexed(playerState.lyrics) { index, line ->
                                val isActive = index == playerState.activeLyricIndex
                                val isPast = index < playerState.activeLyricIndex
                                Text(
                                    text = line.text,
                                    fontFamily = if (isActive) CozyDisplayFont else CozySansFont,
                                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = if (isActive) 16.sp else 12.5.sp,
                                    color = when {
                                        isActive -> Color(0xFFFFE58F)
                                        isPast -> Color(0xFF8CC4B0).copy(alpha = 0.55f)
                                        else -> Color(0xFFD6EFE6).copy(alpha = 0.78f)
                                    },
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { onSeekToLyricLine(line.timeMs) }
                                        .padding(vertical = 2.dp),
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Real-time Lyric Sync Fine-Tuner (-0.5s / Reset / +0.5s)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val offsetSec = playerState.lyricOffsetMs / 1000.0
                    val offsetLabel = if (playerState.lyricOffsetMs == 0L) {
                        "SYNC 0.0s"
                    } else {
                        String.format(java.util.Locale.US, "SYNC %+.1fs", offsetSec)
                    }
                    Text(
                        text = "Tap any lyric to seek",
                        fontFamily = CozyEditorialFont,
                        fontStyle = FontStyle.Italic,
                        fontSize = 11.5.sp,
                        color = palette.secondaryAccent,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            color = palette.surfaceCard,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, palette.borderSubtle),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onAdjustLyricOffset(-500L) }
                                .testTag("karaoke_sync_minus"),
                        ) {
                            Text(
                                text = "-0.5s",
                                fontFamily = CozySansFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                color = palette.primaryInk,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            )
                        }
                        Surface(
                            color = palette.innerShelfBg,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onAdjustLyricOffset(0L) },
                        ) {
                            Text(
                                text = offsetLabel,
                                fontFamily = CozySansFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.5.sp,
                                color = palette.primaryInk,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                            )
                        }
                        Surface(
                            color = palette.surfaceCard,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, palette.borderSubtle),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onAdjustLyricOffset(500L) }
                                .testTag("karaoke_sync_plus"),
                        ) {
                            Text(
                                text = "+0.5s",
                                fontFamily = CozySansFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                color = palette.primaryInk,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Front CD Slot + Rotary Volume & Echo Controls
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0xFF231D1A)),
                )
                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "MASTER VOL ${(playerState.volume * 100).toInt()}%",
                            fontFamily = CozyMonoFont,
                            fontSize = 9.sp,
                            color = palette.primaryInk,
                        )
                        Slider(
                            value = playerState.volume,
                            onValueChange = onVolumeChange,
                            colors = SliderDefaults.colors(
                                thumbColor = palette.primaryInk,
                                activeTrackColor = palette.secondaryAccent,
                            ),
                            modifier = Modifier.height(26.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "MIC ECHO ${(playerState.echoLevel * 100).toInt()}%",
                            fontFamily = CozyMonoFont,
                            fontSize = 9.sp,
                            color = palette.primaryInk,
                        )
                        Slider(
                            value = playerState.echoLevel,
                            onValueChange = onEchoChange,
                            colors = SliderDefaults.colors(
                                thumbColor = palette.primaryInk,
                                activeTrackColor = palette.accentSecondary,
                            ),
                            modifier = Modifier.height(26.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Bottom perforated subwoofer speaker grille
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(26.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.primaryInk.copy(alpha = 0.14f)),
                ) {
                    val cols = 16
                    val rows = 3
                    val dx = size.width / (cols + 1)
                    val dy = size.height / (rows + 1)
                    for (r in 1..rows) {
                        for (c in 1..cols) {
                            drawCircle(
                                color = palette.primaryInk.copy(alpha = 0.42f),
                                radius = 2.dp.toPx(),
                                center = Offset(c * dx, r * dy),
                            )
                        }
                    }
                }
            }
        }

        // Docked Side Handheld Karaoke Microphone
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.width(34.dp),
        ) {
            // Silver mesh microphone head
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(listOf(Color(0xFFF3EFEA), Color(0xFF8C8680))),
                    )
                    .border(1.2.dp, palette.primaryInk.copy(alpha = 0.4f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Mic,
                    contentDescription = "Docked Microphone",
                    tint = palette.primaryInk,
                    modifier = Modifier.size(16.dp),
                )
            }
            // Microphone handle docked in holster
            Box(
                modifier = Modifier
                    .width(14.dp)
                    .height(68.dp)
                    .clip(RoundedCornerShape(bottomStart = 8.dp, bottomEnd = 8.dp))
                    .background(palette.primaryInk),
            )
            // Holster clip
            Box(
                modifier = Modifier
                    .width(24.dp)
                    .height(14.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(palette.accentSecondary)
                    .border(1.dp, palette.primaryInk.copy(alpha = 0.25f), RoundedCornerShape(6.dp)),
            )
        }
    }
}

private fun formatTimeMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return "${min.toString().padStart(2, '0')}:${sec.toString().padStart(2, '0')}"
}
