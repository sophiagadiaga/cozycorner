package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CozyStrings
import com.example.data.local.CozySettingsState
import com.example.data.model.MusicFormat
import com.example.data.model.MusicItemEntity
import com.example.data.model.PlayerMode
import com.example.ui.components.CozyMultiModePlayerCard
import com.example.ui.components.JewelCaseCdMini
import com.example.ui.components.VinylSleeveShelfItem
import com.example.ui.theme.CozyDisplayFont
import com.example.ui.theme.CozyEditorialFont
import com.example.ui.theme.CozySansFont
import com.example.ui.theme.LocalCozyPalette
import com.example.viewmodel.PlayerUiState

@Composable
fun MusicScreen(
    musicItems: List<MusicItemEntity>,
    settings: CozySettingsState,
    playerState: PlayerUiState,
    strings: CozyStrings,
    isSyncingSpotify: Boolean,
    onAddMusic: () -> Unit,
    onSyncSpotifyFavorites: () -> Unit,
    onOpenSettingsForSpotify: () -> Unit,
    onSpinTrack: (MusicItemEntity, PlayerMode?) -> Unit,
    onEditMusic: (MusicItemEntity) -> Unit,
    onPlayerModeChange: (PlayerMode) -> Unit,
    onTogglePlay: () -> Unit,
    onNextTrack: () -> Unit,
    onPreviousTrack: () -> Unit,
    onEjectTrack: () -> Unit,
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
) {
    val palette = LocalCozyPalette.current
    val context = LocalContext.current
    var selectedFormat by remember { mutableStateOf<MusicFormat?>(null) }

    val filtered = remember(musicItems, selectedFormat) {
        if (selectedFormat == null) musicItems else musicItems.filter { it.format == selectedFormat }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Streaming Connection Banner (Spotify Full Favorites PKCE Sync + Apple & YouTube Music)
        item {
            Surface(
                color = palette.surfaceCard,
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, palette.borderSubtle),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = palette.spotifyGreen,
                                    modifier = Modifier.size(15.dp),
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = if (settings.isSpotifyOAuthConnected) {
                                        "Spotify Library Linked (${settings.spotifyFavoritesSyncedCount})"
                                    } else if (settings.userProfile.spotifyConnected) {
                                        strings.connectedViaSpotify
                                    } else {
                                        "Multi-Platform Music Lounge"
                                    },
                                    fontFamily = CozyDisplayFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = palette.primaryInk,
                                )
                            }
                            Text(
                                text = "${settings.userProfile.handle} · Spotify · Apple · YouTube · Local",
                                fontFamily = CozyEditorialFont,
                                fontStyle = FontStyle.Italic,
                                fontSize = 13.sp,
                                color = palette.secondaryAccent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.clickable {
                                    val url = settings.userProfile.spotifyUrl
                                    if (url.isNotBlank()) {
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                        }
                                    }
                                },
                            )
                        }
                        Button(
                            onClick = onAddMusic,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.primaryInk,
                                contentColor = palette.surfaceCard,
                            ),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .height(40.dp)
                                .testTag("music_add_button"),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(3.dp))
                            Text("Import", fontFamily = CozySansFont, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Surface(
                            color = palette.spotifyGreen.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, palette.spotifyGreen.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(enabled = !isSyncingSpotify) {
                                    if (settings.isSpotifyOAuthConnected) {
                                        onSyncSpotifyFavorites()
                                    } else {
                                        onOpenSettingsForSpotify()
                                    }
                                }
                                .testTag("music_sync_spotify_favorites"),
                        ) {
                            Text(
                                text = when {
                                    isSyncingSpotify -> "Syncing Spotify Favorites..."
                                    settings.isSpotifyOAuthConnected -> "Sync Spotify Liked & Albums"
                                    else -> "Connect Spotify Favorites →"
                                },
                                fontFamily = CozySansFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.5.sp,
                                color = palette.primaryInk,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            )
                        }
                    }
                }
            }
        }

        // Theme-Adaptive 3-Mode Player (Analog Turntable / Y2K Discman CD / Karaoke Machine + Free YouTube Audio Bridge)
        item {
            CozyMultiModePlayerCard(
                playerState = playerState,
                strings = strings,
                onModeChange = onPlayerModeChange,
                onTogglePlay = onTogglePlay,
                onNext = onNextTrack,
                onPrevious = onPreviousTrack,
                onEject = onEjectTrack,
                onSeek = onSeek,
                onVolumeChange = onVolumeChange,
                onEchoChange = onEchoChange,
                onAdjustLyricOffset = onAdjustLyricOffset,
                onSeekToLyricLine = onSeekToLyricLine,
                onRetryAlternateMatch = onRetryAlternateMatch,
                onQuickPasteYouTubeLink = onQuickPasteYouTubeLink,
                onOpenAudioOverride = onOpenAudioOverride,
                onUnmuteAndBoost = onUnmuteAndBoost,
                onAttachLocalAudioToActiveTrack = onAttachLocalAudioToActiveTrack,
            )
        }

        // Format Filter Pills: All, Liked Songs / Favorites, Vinyls (Albums), CDs & Playlists
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                QuickFilterPill(
                    label = "All (${musicItems.size})",
                    selected = selectedFormat == null,
                    testTag = "music_filter_all",
                    onClick = { selectedFormat = null },
                )
                QuickFilterPill(
                    label = "Liked Songs",
                    selected = selectedFormat == MusicFormat.TRACK,
                    testTag = "music_filter_track",
                    onClick = { selectedFormat = MusicFormat.TRACK },
                )
                QuickFilterPill(
                    label = "Vinyls & Albums",
                    selected = selectedFormat == MusicFormat.VINYL,
                    testTag = "music_filter_vinyl",
                    onClick = { selectedFormat = MusicFormat.VINYL },
                )
                QuickFilterPill(
                    label = "CDs & Playlists",
                    selected = selectedFormat == MusicFormat.CD,
                    testTag = "music_filter_cd",
                    onClick = { selectedFormat = MusicFormat.CD },
                )
            }
        }

        // Music Collection Cards (Front-Facing Translucent Jewel-Case CDs + Grooved Vinyl Sleeves)
        items(filtered, key = { it.id }) { item ->
            val isActive = playerState.activeTrack?.id == item.id
            Surface(
                color = if (isActive) palette.accentPrimary.copy(alpha = 0.42f) else palette.surfaceCard,
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(
                    width = if (isActive) 1.6.dp else 1.dp,
                    color = if (isActive) palette.primaryInk else palette.borderSubtle,
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (item.format == MusicFormat.CD) {
                        JewelCaseCdMini(
                            item = item,
                            size = 78.dp,
                            onClick = { onSpinTrack(item, PlayerMode.Y2K_CD_PLAYER) },
                        )
                    } else {
                        VinylSleeveShelfItem(
                            item = item,
                            size = 78.dp,
                            onClick = { onSpinTrack(item, PlayerMode.VINYL_TURNTABLE) },
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = item.title,
                            fontFamily = CozyDisplayFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = palette.primaryInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${item.artist} · ${item.platform.label}",
                            fontFamily = CozyEditorialFont,
                            fontStyle = FontStyle.Italic,
                            fontSize = 14.sp,
                            color = palette.secondaryAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (item.rating > 0f) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                repeat(5) { idx ->
                                    Icon(
                                        imageVector = Icons.Rounded.Star,
                                        contentDescription = null,
                                        tint = if (idx < item.rating.toInt()) Color(0xFFE6A532) else palette.borderSubtle,
                                        modifier = Modifier.size(13.dp),
                                    )
                                }
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "${item.rating}",
                                    fontFamily = CozySansFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = palette.primaryInk,
                                )
                            }
                        }
                        if (item.review.isNotBlank()) {
                            Text(
                                text = "\"${item.review}\"",
                                fontFamily = CozySansFont,
                                fontSize = 11.5.sp,
                                color = palette.mutedInk,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(top = 4.dp),
                        ) {
                            Surface(
                                color = palette.primaryInk,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        onSpinTrack(
                                            item,
                                            if (item.format == MusicFormat.CD) PlayerMode.Y2K_CD_PLAYER else PlayerMode.VINYL_TURNTABLE,
                                        )
                                    },
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = palette.surfaceCard, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(2.dp))
                                    Text("Play", fontFamily = CozySansFont, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = palette.surfaceCard)
                                }
                            }
                            Surface(
                                color = palette.accentSecondary.copy(alpha = 0.7f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onSpinTrack(item, PlayerMode.KARAOKE_MACHINE) },
                            ) {
                                Text(
                                    text = "Karaoke",
                                    fontFamily = CozySansFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = palette.primaryInk,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                )
                            }
                            Surface(
                                color = palette.innerShelfBg,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onEditMusic(item) }
                                    .testTag("music_edit_${item.id}"),
                            ) {
                                Box(modifier = Modifier.padding(6.dp)) {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = "Edit review & audio override",
                                        tint = palette.primaryInk,
                                        modifier = Modifier.size(14.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
