package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.CozyDisplayFont
import com.example.ui.theme.CozyEditorialFont
import com.example.ui.theme.CozySansFont
import com.example.ui.theme.LocalCozyPalette

sealed class EmbedMediaSource {
    data class YouTubeAudioBridge(
        val videoId: String,
        val originalUrl: String,
        val isAutoMatched: Boolean,
        val autoPlay: Boolean,
        val requestId: Int,
        val alternateCount: Int = 0,
    ) : EmbedMediaSource()

    data class ItunesAudioStream(
        val streamUrl: String,
        val youtubeWatchUrl: String = "",
        val spotifyTrackUrl: String = "",
    ) : EmbedMediaSource()

    data class ResolvingYouTubeBridge(
        val trackTitle: String,
    ) : EmbedMediaSource()

    data class LocalFullAudio(
        val contentUri: String,
    ) : EmbedMediaSource()

    data object None : EmbedMediaSource()
}

/**
 * Animated 4-bar live audio equalizer wave that dances whenever real audio is playing.
 */
@Composable
fun AnimatedAudioEqualizerWave(
    isPlaying: Boolean,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "audioEqWave")
    val bar1 by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(380, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "eq1",
    )
    val bar2 by transition.animateFloat(
        initialValue = 0.9f,
        targetValue = 0.22f,
        animationSpec = infiniteRepeatable(
            animation = tween(460, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "eq2",
    )
    val bar3 by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(330, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "eq3",
    )
    val bar4 by transition.animateFloat(
        initialValue = 0.8f,
        targetValue = 0.28f,
        animationSpec = infiniteRepeatable(
            animation = tween(420, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "eq4",
    )

    val heights = if (isPlaying) listOf(bar1, bar2, bar3, bar4) else listOf(0.28f, 0.45f, 0.32f, 0.24f)
    Row(
        modifier = modifier.height(14.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        heights.forEach { fraction ->
            Box(
                modifier = Modifier
                    .width(2.5.dp)
                    .height((14f * fraction).dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(color),
            )
        }
    }
}

/**
 * Dual-Engine Audio Feedback Strip + Live Audio Equalizer Wave + Muted-Volume Warning +
 * Collapsible Visible "Full Track & Sources" Drawer rendered inside CozyMultiModePlayerCard.
 */
@Composable
fun CozyAudioBridgeStatusStrip(
    embedSource: EmbedMediaSource,
    trackTitle: String,
    trackArtist: String,
    isPlaying: Boolean,
    isDeviceMuted: Boolean,
    volume: Float,
    onUnmuteAndBoost: () -> Unit,
    onAttachLocalAudioFile: () -> Unit,
    onRetryAlternateMatch: () -> Unit,
    onQuickPasteYouTubeLink: (String) -> Unit,
    onOpenAudioOverride: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalCozyPalette.current
    val context = LocalContext.current
    var showFullTrackDrawer by remember { mutableStateOf(false) }
    var showPasteLinkDialog by remember { mutableStateOf(false) }
    var linkDraft by remember { mutableStateOf("") }

    val badgeText = when (embedSource) {
        is EmbedMediaSource.ResolvingYouTubeBridge -> "Loading Audio Stream..."
        is EmbedMediaSource.ItunesAudioStream -> "Instant Studio Audio · iTunes AAC"
        is EmbedMediaSource.LocalFullAudio -> "Full-Length Local Audio"
        is EmbedMediaSource.YouTubeAudioBridge -> "Full Track · YouTube Audio"
        EmbedMediaSource.None -> "Ready · Instant Audio"
    }

    val subtitleText = when (embedSource) {
        is EmbedMediaSource.ResolvingYouTubeBridge ->
            "Fetching audio for \"${embedSource.trackTitle}\"..."
        is EmbedMediaSource.ItunesAudioStream ->
            "Real audio streaming live · Open Full Track drawer to upload MP3/M4A or open full song."
        is EmbedMediaSource.LocalFullAudio ->
            "100% full-length local file playing · Karaoke lyrics & turntable synced live."
        is EmbedMediaSource.YouTubeAudioBridge ->
            "Full YouTube audio active · Karaoke lyrics & player synced live."
        EmbedMediaSource.None ->
            "Tap Play or open Full Track drawer to attach local audio or YouTube."
    }

    val youtubeUrl = when (embedSource) {
        is EmbedMediaSource.YouTubeAudioBridge -> "https://www.youtube.com/watch?v=${embedSource.videoId}"
        is EmbedMediaSource.ItunesAudioStream -> embedSource.youtubeWatchUrl.ifBlank {
            "https://music.youtube.com/search?q=${Uri.encode("$trackTitle $trackArtist")}"
        }
        else -> "https://music.youtube.com/search?q=${Uri.encode("$trackTitle $trackArtist")}"
    }

    val spotifyUrl = when (embedSource) {
        is EmbedMediaSource.ItunesAudioStream -> embedSource.spotifyTrackUrl
        else -> ""
    }

    Surface(
        color = palette.innerShelfBg,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = modifier
            .fillMaxWidth()
            .testTag("audio_bridge_status_strip"),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Top Status Row: Live Equalizer Wave + Engine Label + Collapsible Full Track Drawer Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    if (embedSource is EmbedMediaSource.ResolvingYouTubeBridge) {
                        CircularProgressIndicator(
                            color = palette.spotifyGreen,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(14.dp),
                        )
                    } else {
                        AnimatedAudioEqualizerWave(
                            isPlaying = isPlaying && !isDeviceMuted && volume > 0.05f,
                            color = if (isDeviceMuted || volume <= 0.05f) palette.secondaryAccent else palette.spotifyGreen,
                            modifier = Modifier.testTag("live_audio_equalizer_wave"),
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = badgeText,
                        fontFamily = CozySansFont,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 10.5.sp,
                        letterSpacing = 0.35.sp,
                        color = palette.primaryInk,
                    )
                }

                // Visible Drawer Toggle Pill ("Full Track")
                Surface(
                    color = if (showFullTrackDrawer) palette.primaryInk else palette.surfaceCard,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { showFullTrackDrawer = !showFullTrackDrawer }
                        .testTag("audio_full_track_drawer_toggle"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Full Track",
                            fontFamily = CozySansFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = if (showFullTrackDrawer) palette.surfaceCard else palette.primaryInk,
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Icon(
                            imageVector = if (showFullTrackDrawer) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = "Toggle full track drawer",
                            tint = if (showFullTrackDrawer) palette.surfaceCard else palette.primaryInk,
                            modifier = Modifier.size(13.dp),
                        )
                    }
                }
            }

            // Clear Muted / Low-Volume Warning Banner with 1-Tap Unmute & Boost
            if (isDeviceMuted || volume <= 0.05f) {
                Surface(
                    color = palette.secondaryAccent.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, palette.secondaryAccent.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("audio_muted_warning_banner"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.VolumeOff,
                                contentDescription = "Audio muted",
                                tint = palette.secondaryAccent,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Device or tab sound is muted",
                                fontFamily = CozySansFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = palette.primaryInk,
                            )
                        }
                        Surface(
                            color = palette.primaryInk,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = onUnmuteAndBoost)
                                .testTag("audio_unmute_boost_button"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                    contentDescription = "Unmute and boost volume",
                                    tint = palette.surfaceCard,
                                    modifier = Modifier.size(12.dp),
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = "Unmute",
                                    fontFamily = CozySansFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    color = palette.surfaceCard,
                                )
                            }
                        }
                    }
                }
            }

            Text(
                text = subtitleText,
                fontFamily = CozyEditorialFont,
                fontStyle = FontStyle.Italic,
                fontSize = 12.sp,
                color = palette.secondaryAccent,
            )

            // Visible Collapsible Full-Track & Audio Source Drawer (No hidden off-screen scraping)
            AnimatedVisibility(visible = showFullTrackDrawer) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    HorizontalDivider(color = palette.borderSubtle)

                    Text(
                        text = "FULL-LENGTH AUDIO OPTIONS",
                        fontFamily = CozySansFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.5.sp,
                        letterSpacing = 1.1.sp,
                        color = palette.mutedInk,
                    )

                    // 1. Upload/Attach Local Full Audio File (.mp3 / .m4a / .wav / .ogg)
                    Button(
                        onClick = onAttachLocalAudioFile,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.primaryInk,
                            contentColor = palette.surfaceCard,
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("drawer_attach_local_audio_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AudioFile,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Upload Local Full Audio (.mp3 / .m4a / .wav)",
                            fontFamily = CozySansFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp,
                        )
                    }

                    // 2. Paste YouTube Link & On-Demand Full YouTube Audio Stream
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                linkDraft = ""
                                showPasteLinkDialog = true
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, palette.borderSubtle),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("audio_bridge_paste_youtube_link"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Link,
                                contentDescription = null,
                                tint = palette.primaryInk,
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Paste YT Link",
                                fontFamily = CozySansFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = palette.primaryInk,
                            )
                        }

                        OutlinedButton(
                            onClick = onRetryAlternateMatch,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, palette.borderSubtle),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("audio_bridge_next_match"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayCircleOutline,
                                contentDescription = null,
                                tint = palette.primaryInk,
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Try YT Audio",
                                fontFamily = CozySansFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = palette.primaryInk,
                            )
                        }
                    }

                    // 3. Open Full Track Directly in YouTube Music or Spotify
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Surface(
                            color = palette.surfaceCard,
                            shape = RoundedCornerShape(11.dp),
                            border = BorderStroke(1.dp, palette.borderSubtle),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(11.dp))
                                .clickable {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(youtubeUrl)))
                                    }
                                }
                                .testTag("audio_bridge_open_youtube"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                Text(
                                    text = "Open YouTube",
                                    fontFamily = CozySansFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = palette.primaryInk,
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                    contentDescription = "Open full track in YouTube",
                                    tint = palette.mutedInk,
                                    modifier = Modifier.size(12.dp),
                                )
                            }
                        }

                        if (spotifyUrl.isNotBlank()) {
                            Surface(
                                color = palette.spotifyGreen.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(11.dp),
                                border = BorderStroke(1.dp, palette.spotifyGreen.copy(alpha = 0.4f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(11.dp))
                                    .clickable {
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(spotifyUrl)))
                                        }
                                    }
                                    .testTag("audio_bridge_open_spotify"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                ) {
                                    Text(
                                        text = "Open Spotify",
                                        fontFamily = CozySansFont,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = palette.primaryInk,
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                        contentDescription = "Open full track in Spotify",
                                        tint = palette.spotifyGreen,
                                        modifier = Modifier.size(12.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPasteLinkDialog) {
        AlertDialog(
            onDismissRequest = { showPasteLinkDialog = false },
            containerColor = palette.surfaceCard,
            title = {
                Text(
                    text = "Paste YouTube Link",
                    fontFamily = CozyDisplayFont,
                    fontWeight = FontWeight.Bold,
                    color = palette.primaryInk,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Attach any YouTube or YouTube Music URL to \"$trackTitle\" to stream or open the full song.",
                        fontFamily = CozyEditorialFont,
                        fontStyle = FontStyle.Italic,
                        fontSize = 13.5.sp,
                        color = palette.secondaryAccent,
                    )
                    OutlinedTextField(
                        value = linkDraft,
                        onValueChange = { linkDraft = it },
                        placeholder = { Text("https://www.youtube.com/watch?v=...") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("quick_paste_youtube_input"),
                    )
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                showPasteLinkDialog = false
                                onOpenAudioOverride()
                            }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = palette.primaryInk,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Open full track editor →",
                            fontFamily = CozySansFont,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            color = palette.primaryInk,
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = linkDraft.trim()
                        if (trimmed.isNotBlank()) {
                            onQuickPasteYouTubeLink(trimmed)
                            showPasteLinkDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.primaryInk,
                        contentColor = palette.surfaceCard,
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("quick_paste_youtube_confirm"),
                ) {
                    Text("Attach & Play", fontFamily = CozyDisplayFont, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showPasteLinkDialog = false }) {
                    Text("Cancel", fontFamily = CozySansFont, color = palette.mutedInk)
                }
            },
        )
    }
}
