package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.CozyStrings
import com.example.data.local.CozySettingsState
import com.example.data.model.BookEntity
import com.example.data.model.MusicFormat
import com.example.data.model.MusicItemEntity
import com.example.data.model.SearchBookResult
import com.example.data.model.SearchMusicResult
import com.example.data.model.ShelfDivision
import com.example.data.model.StreamingPlatform
import com.example.ui.components.BookSpine3DItem
import com.example.ui.components.FullSpectrumSpineColorEditor
import com.example.ui.components.VerifiedFounderBadge
import com.example.ui.components.extractDominantCoverColor
import com.example.ui.theme.AllCozyPalettes
import com.example.ui.theme.CozyDisplayFont
import com.example.ui.theme.CozyEditorialFont
import com.example.ui.theme.CozySansFont
import com.example.ui.theme.LocalCozyPalette
import com.example.ui.theme.PantoneThemeId
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivateSettingsBottomSheet(
    settings: CozySettingsState,
    cloudSyncStatus: String,
    hardcoverSyncStatus: String?,
    isSyncingHardcover: Boolean,
    spotifySyncStatus: String?,
    isSyncingSpotify: Boolean,
    strings: CozyStrings,
    onDismiss: () -> Unit,
    onSelectTheme: (PantoneThemeId) -> Unit,
    onSyncHardcover: (String) -> Unit,
    onConnectSpotifyPkce: (String) -> Unit,
    onSyncSpotifyFavorites: () -> Unit,
    onDisconnectSpotify: () -> Unit,
    onUpdateProfilePrefs: (String, String, Boolean, Boolean, Boolean, Boolean) -> Unit,
    onExportCsv: () -> Unit,
    onImportCsv: () -> Unit,
    onSubmitSupport: (String) -> Unit,
    onSignOut: () -> Unit,
) {
    val palette = LocalCozyPalette.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var tokenInput by remember(settings.hardcoverToken) { mutableStateOf(settings.hardcoverToken) }
    var spotifyClientIdInput by remember(settings.spotifyClientId) { mutableStateOf(settings.spotifyClientId) }
    var displayName by remember(settings.userProfile.displayName) { mutableStateOf(settings.userProfile.displayName) }
    var bio by remember(settings.userProfile.bio) { mutableStateOf(settings.userProfile.bio) }
    var isPublic by remember(settings.userProfile.isPublicProfile) { mutableStateOf(settings.userProfile.isPublicProfile) }
    var spotifyOn by remember(settings.userProfile.spotifyConnected) { mutableStateOf(settings.userProfile.spotifyConnected) }
    var appleOn by remember(settings.userProfile.appleMusicConnected) { mutableStateOf(settings.userProfile.appleMusicConnected) }
    var youtubeOn by remember(settings.userProfile.youtubeMusicConnected) { mutableStateOf(settings.userProfile.youtubeMusicConnected) }
    var supportDraft by remember { mutableStateOf("") }
    var supportSent by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.surfaceCard,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "OWNER ONLY",
                        fontFamily = CozySansFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        letterSpacing = 1.4.sp,
                        color = palette.secondaryAccent,
                    )
                    Text(
                        text = strings.settingsTitle,
                        fontFamily = CozyDisplayFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                        color = palette.primaryInk,
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = palette.primaryInk)
                }
            }

            // Cloud Sync Status Indicator (Firebase Auth + Cloud Firestore)
            Surface(
                color = palette.innerShelfBg,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, palette.borderSubtle),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_cloud_sync_card"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CloudDone,
                        contentDescription = null,
                        tint = palette.spotifyGreen,
                        modifier = Modifier.size(20.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = cloudSyncStatus,
                            fontFamily = CozySansFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = palette.primaryInk,
                        )
                        Text(
                            text = "${settings.userProfile.handle} · ${settings.userProfile.email.ifBlank { "Remembered Session" }}",
                            fontFamily = CozySansFont,
                            fontSize = 11.5.sp,
                            color = palette.mutedInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (settings.userProfile.isVerified && settings.userProfile.isFounder) {
                        VerifiedFounderBadge(size = 18.dp)
                    }
                }
            }

            // 1. 4 Curated Pantone Palette Switcher + Dynamic Logo Icon Switch
            Text(
                text = "Pantone Palette & App Icon",
                fontFamily = CozyDisplayFont,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                color = palette.primaryInk,
            )
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                AllCozyPalettes.forEach { p ->
                    val selected = p.id == settings.themeId
                    Surface(
                        color = p.background,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(if (selected) 2.2.dp else 1.dp, if (selected) p.primaryInk else p.borderSubtle),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { onSelectTheme(p.id) }
                            .testTag("settings_palette_${p.id.key}"),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Image(
                                painter = painterResource(p.brandIconRes),
                                contentDescription = p.displayName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(12.dp)),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = p.displayName,
                                    fontFamily = CozyDisplayFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = p.primaryInk,
                                )
                                Text(
                                    text = p.subtitle,
                                    fontFamily = CozyEditorialFont,
                                    fontStyle = FontStyle.Italic,
                                    fontSize = 13.sp,
                                    color = p.secondaryAccent,
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                p.swatches.forEach { sw ->
                                    Box(
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clip(CircleShape)
                                            .background(sw)
                                            .border(0.6.dp, p.primaryInk.copy(alpha = 0.25f), CircleShape),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = palette.borderSubtle)

            // 2. Interactive 'How to Use Cozy Corner' User Guide
            HowToUseCozyCornerCard()

            // 3. Terms, Conditions & Safe Community Policy
            TermsAndSafeSpaceCard()

            HorizontalDivider(color = palette.borderSubtle)

            // 4. Live Hardcover API Sync (@soooophhhhhhhh + Auto Daily 00:00 Sync)
            Text(
                text = "Live Hardcover Sync (@${settings.userProfile.hardcoverUsername})",
                fontFamily = CozyDisplayFont,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                color = palette.primaryInk,
            )
            OutlinedTextField(
                value = tokenInput,
                onValueChange = { tokenInput = it },
                label = { Text("Hardcover Personal Access Token") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = hardcoverSyncStatus
                            ?: "Cached books: ${settings.hardcoverSyncedCount} · Auto daily 00:00 sync active",
                        fontFamily = CozySansFont,
                        fontSize = 12.sp,
                        color = palette.secondaryAccent,
                    )
                }
                Button(
                    onClick = { onSyncHardcover(tokenInput) },
                    enabled = !isSyncingHardcover,
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primaryInk, contentColor = palette.surfaceCard),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.testTag("settings_hardcover_sync_now"),
                ) {
                    if (isSyncingHardcover) {
                        CircularProgressIndicator(color = palette.surfaceCard, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                    } else {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Sync Now", fontFamily = CozySansFont, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }

            HorizontalDivider(color = palette.borderSubtle)

            // 5. Spotify PKCE Full Favorites Library Sync (Liked Songs, Saved Albums & Playlists)
            Text(
                text = "Music Platforms & Full Favorites Sync",
                fontFamily = CozyDisplayFont,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                color = palette.primaryInk,
            )
            Surface(
                color = palette.innerShelfBg,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, palette.borderSubtle),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Spotify Liked Songs, Albums & Playlists (PKCE OAuth)",
                        fontFamily = CozySansFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = palette.primaryInk,
                    )
                    Text(
                        text = "Enter your Spotify App Client ID (Redirect URI: cozycorner://spotify-callback) to import your entire Liked Songs library, saved albums & playlists.",
                        fontFamily = CozySansFont,
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                        color = palette.mutedInk,
                    )
                    OutlinedTextField(
                        value = spotifyClientIdInput,
                        onValueChange = { spotifyClientIdInput = it },
                        label = { Text("Spotify Client ID") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_spotify_client_id"),
                    )
                    Text(
                        text = spotifySyncStatus
                            ?: if (settings.isSpotifyOAuthConnected) {
                                "Connected · ${settings.spotifyFavoritesSyncedCount} Spotify items synced to Cloud"
                            } else {
                                "Not connected yet · You can also paste any Spotify, YouTube Music, or Apple Music playlist URL in Import"
                            },
                        fontFamily = CozySansFont,
                        fontSize = 11.5.sp,
                        color = palette.secondaryAccent,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = {
                                if (settings.isSpotifyOAuthConnected) {
                                    onSyncSpotifyFavorites()
                                } else {
                                    onConnectSpotifyPkce(spotifyClientIdInput)
                                }
                            },
                            enabled = !isSyncingSpotify,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.spotifyGreen,
                                contentColor = Color.White,
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_spotify_pkce_button"),
                        ) {
                            if (isSyncingSpotify) {
                                CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                            } else {
                                Text(
                                    text = if (settings.isSpotifyOAuthConnected) "Sync Spotify Library" else "Connect Spotify OAuth",
                                    fontFamily = CozySansFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                )
                            }
                        }
                        if (settings.isSpotifyOAuthConnected) {
                            OutlinedButton(
                                onClick = onDisconnectSpotify,
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Text("Disconnect", fontFamily = CozySansFont, fontSize = 11.5.sp, color = palette.secondaryAccent)
                            }
                        }
                    }
                }
            }

            SettingsToggleRow("Spotify (${settings.userProfile.handle})", spotifyOn) { spotifyOn = it }
            SettingsToggleRow("Apple Music", appleOn) { appleOn = it }
            SettingsToggleRow("YouTube Music", youtubeOn) { youtubeOn = it }
            SettingsToggleRow("Public Cozy Corner Profile", isPublic) { isPublic = it }

            OutlinedTextField(
                value = displayName,
                onValueChange = { displayName = it },
                label = { Text("Display Name") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = bio,
                onValueChange = { bio = it },
                label = { Text("Bio") },
                maxLines = 2,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = { onUpdateProfilePrefs(displayName, bio, isPublic, spotifyOn, appleOn, youtubeOn) },
                colors = ButtonDefaults.buttonColors(containerColor = palette.primaryInk, contentColor = palette.surfaceCard),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Save Profile & Music Links", fontFamily = CozyDisplayFont, fontWeight = FontWeight.Bold)
            }

            HorizontalDivider(color = palette.borderSubtle)

            // 4. One-Click CSV Export / Import
            Text(
                text = "Backup · One-Click CSV Export / Import",
                fontFamily = CozyDisplayFont,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                color = palette.primaryInk,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onExportCsv,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).height(46.dp),
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Export CSV", fontFamily = CozySansFont, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
                OutlinedButton(
                    onClick = onImportCsv,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).height(46.dp),
                ) {
                    Icon(Icons.Rounded.Upload, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Import CSV", fontFamily = CozySansFont, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }

            HorizontalDivider(color = palette.borderSubtle)

            // 5. Anonymous Support Form -> sthar.reid@protonmail.com
            Text(
                text = "Anonymous Support",
                fontFamily = CozyDisplayFont,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                color = palette.primaryInk,
            )
            Text(
                text = "Send anonymous feedback directly to sthar.reid@protonmail.com",
                fontFamily = CozyEditorialFont,
                fontStyle = FontStyle.Italic,
                fontSize = 14.sp,
                color = palette.secondaryAccent,
            )
            OutlinedTextField(
                value = supportDraft,
                onValueChange = { supportDraft = it; supportSent = false },
                placeholder = { Text("Share an idea, bug, or cozy wish...") },
                minLines = 2,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = {
                    if (supportDraft.isNotBlank()) {
                        onSubmitSupport(supportDraft)
                        supportDraft = ""
                        supportSent = true
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = palette.secondaryAccent, contentColor = Color.White),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    if (supportSent) "Delivered to sthar.reid@protonmail.com ✓" else "Send Anonymously",
                    fontFamily = CozySansFont,
                    fontWeight = FontWeight.Bold,
                )
            }

            OutlinedButton(
                onClick = onSignOut,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp),
            ) {
                Text("Sign Out", fontFamily = CozySansFont, fontWeight = FontWeight.Bold, color = palette.secondaryAccent)
            }
        }
    }
}

@Composable
private fun SettingsToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val palette = LocalCozyPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            fontFamily = CozySansFont,
            fontWeight = FontWeight.Medium,
            fontSize = 14.sp,
            color = palette.primaryInk,
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = palette.surfaceCard,
                checkedTrackColor = palette.primaryInk,
            ),
        )
    }
}

@Composable
private fun HowToUseCozyCornerCard() {
    val palette = LocalCozyPalette.current
    var expanded by remember { mutableStateOf(false) }

    Surface(
        color = palette.background.copy(alpha = 0.72f),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_how_to_use_card"),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { expanded = !expanded }
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    color = palette.accentPrimary.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.size(38.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.HelpOutline,
                            contentDescription = null,
                            tint = palette.primaryInk,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "How to Use Cozy Corner",
                        fontFamily = CozyDisplayFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.5.sp,
                        color = palette.primaryInk,
                    )
                    Text(
                        text = "Step-by-step guide to shelves, music & syncing",
                        fontFamily = CozyEditorialFont,
                        fontStyle = FontStyle.Italic,
                        fontSize = 13.5.sp,
                        color = palette.secondaryAccent,
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Collapse guide" else "Expand guide",
                    tint = palette.primaryInk,
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    HorizontalDivider(color = palette.borderSubtle)
                    GuideStepRow(
                        icon = Icons.Rounded.AutoStories,
                        title = "1. Bookshelves & Custom 3D Spines",
                        body = "Sort books into Want to Read, Currently Reading, Read, Favorites, Wishlist, or DNF. Tap any book to write a review, rate it, or customize its 3D spine color. Tap 'Edit shelf' to place tulips, cactus, candles, and flowers on your wooden plank.",
                    )
                    GuideStepRow(
                        icon = Icons.Rounded.Sync,
                        title = "2. Automatic Hardcover & CSV Sync",
                        body = "Paste your Hardcover Personal Access Token below and tap 'Sync Now' to pull your library automatically (plus daily 00:00 sync). You can also back up or restore everything anytime with one-click CSV Export / Import.",
                    )
                    GuideStepRow(
                        icon = Icons.Rounded.LibraryMusic,
                        title = "3. Vinyls, Jewel-Case CDs & Karaoke",
                        body = "Add albums from iTunes search or paste a Spotify link directly. Switch between the Analog Turntable, Retro Y2K CD Player, and Karaoke Machine with live rhythm-synced lyrics via LRCLIB.",
                    )
                    GuideStepRow(
                        icon = Icons.Rounded.Favorite,
                        title = "4. Wall of Thoughts & Explore",
                        body = "Open Explore to discover public Cozy Corners or pin a sticky note (publicly or anonymously) on the community Wall of Thoughts. Tap the heart on notes that resonate with you.",
                    )
                }
            }
        }
    }
}

@Composable
private fun GuideStepRow(
    icon: ImageVector,
    title: String,
    body: String,
) {
    val palette = LocalCozyPalette.current
    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = palette.secondaryAccent,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(18.dp),
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                fontFamily = CozySansFont,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = palette.primaryInk,
            )
            Text(
                text = body,
                fontFamily = CozySansFont,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                color = palette.mutedInk,
            )
        }
    }
}

@Composable
fun TermsAndSafeSpaceCard(
    initiallyExpanded: Boolean = false,
) {
    val palette = LocalCozyPalette.current
    var expanded by remember { mutableStateOf(initiallyExpanded) }

    Surface(
        color = palette.notePaper,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_terms_safety_card"),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { expanded = !expanded }
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    color = palette.accentSecondary.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.size(38.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = palette.primaryInk,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Terms & Safe Space Policy",
                        fontFamily = CozyDisplayFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.5.sp,
                        color = palette.primaryInk,
                    )
                    Text(
                        text = "Kindness, inclusion & community safety rules",
                        fontFamily = CozyEditorialFont,
                        fontStyle = FontStyle.Italic,
                        fontSize = 13.5.sp,
                        color = palette.secondaryAccent,
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Collapse policy" else "Expand policy",
                    tint = palette.primaryInk,
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    HorizontalDivider(color = palette.borderSubtle)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                        Icon(
                            imageVector = Icons.Rounded.Gavel,
                            contentDescription = null,
                            tint = palette.secondaryAccent,
                            modifier = Modifier.padding(top = 2.dp).size(16.dp),
                        )
                        Text(
                            text = "Cozy Corner is an inclusive, welcoming creative sanctuary for readers and music lovers. By using Cozy Corner, you agree to treat every member with kindness and respect.",
                            fontFamily = CozySansFont,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            color = palette.primaryInk,
                        )
                    }
                    Text(
                        text = "• Zero Harassment or Bullying: Never use profiles, book/music reviews, or the Wall of Thoughts to insult, mock, harass, intimidate, or target anyone.",
                        fontFamily = CozySansFont,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = palette.mutedInk,
                    )
                    Text(
                        text = "• No Hate Speech or Harmful Content: Hate speech, discrimination, slurs, spam, or unsafe content are strictly prohibited anywhere in the app.",
                        fontFamily = CozySansFont,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = palette.mutedInk,
                    )
                    Text(
                        text = "• Privacy & Reporting: You control whether your Cozy Corner is Public or Private at any time. Report any concern anonymously to sthar.reid@protonmail.com via the Support form below.",
                        fontFamily = CozySansFont,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = palette.mutedInk,
                    )
                }
            }
        }
    }
}



@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditShelfDecorBottomSheet(
    settings: CozySettingsState,
    books: List<BookEntity>,
    onDismiss: () -> Unit,
    onSaveDecor: (Boolean, Boolean, Boolean, Boolean) -> Unit,
    onApplyBulkSpineStyle: (Set<String>, Long, Long, Boolean) -> Unit,
    onAutoMatchBulkSpineCovers: (Set<String>) -> Unit,
) {
    val palette = LocalCozyPalette.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var tulips by remember(settings.showTulipsDecor) { mutableStateOf(settings.showTulipsDecor) }
    var cactus by remember(settings.showCactusDecor) { mutableStateOf(settings.showCactusDecor) }
    var candle by remember(settings.showCandleDecor) { mutableStateOf(settings.showCandleDecor) }
    var flower by remember(settings.showFlowerDecor) { mutableStateOf(settings.showFlowerDecor) }

    val firstBook = books.firstOrNull()
    var selectedBookIds by remember(books.size) {
        mutableStateOf(firstBook?.id?.let { setOf(it) } ?: emptySet())
    }
    var bulkSpineColorArgb by remember(firstBook?.id) {
        mutableLongStateOf(firstBook?.spineColorArgb ?: 0xFFB7CEB2L)
    }
    var bulkTextColorArgb by remember(firstBook?.id) {
        mutableLongStateOf(firstBook?.spineTextColorArgb ?: 0L)
    }
    var isAutoMatching by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val primarySelectedBook = books.firstOrNull { it.id in selectedBookIds } ?: firstBook

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.surfaceCard,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "EDIT SHELF STUDIO",
                        fontFamily = CozySansFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        letterSpacing = 1.4.sp,
                        color = palette.secondaryAccent,
                    )
                    Text(
                        text = "Spines & Shelf Decor",
                        fontFamily = CozyDisplayFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                        color = palette.primaryInk,
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = palette.primaryInk)
                }
            }

            if (books.isNotEmpty()) {
                // 1. Single & Multi-Book 3D Spine Color Customizer
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Customize 3D Book Spine Colors",
                                fontFamily = CozyDisplayFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.5.sp,
                                color = palette.primaryInk,
                            )
                            Text(
                                text = "Tap one or multiple books to restyle together (${selectedBookIds.size} selected)",
                                fontFamily = CozyEditorialFont,
                                fontStyle = FontStyle.Italic,
                                fontSize = 13.sp,
                                color = palette.secondaryAccent,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            QuickFilterPill(
                                label = "All",
                                selected = selectedBookIds.size == books.size,
                                testTag = "edit_shelf_select_all_books",
                                onClick = { selectedBookIds = books.map { it.id }.toSet() },
                            )
                            QuickFilterPill(
                                label = "Clear",
                                selected = false,
                                testTag = "edit_shelf_clear_books",
                                onClick = { selectedBookIds = emptySet() },
                            )
                        }
                    }

                    // Selectable 3D Book Spines Strip with Live Preview on Selected Books
                    Surface(
                        color = palette.background.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Bottom,
                        ) {
                            books.forEachIndexed { idx, book ->
                                val isSelected = book.id in selectedBookIds
                                val previewBook = if (isSelected) {
                                    book.copy(
                                        spineColorArgb = bulkSpineColorArgb,
                                        spineTextColorArgb = bulkTextColorArgb,
                                    )
                                } else {
                                    book
                                }
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            selectedBookIds = if (isSelected) {
                                                selectedBookIds - book.id
                                            } else {
                                                val next = selectedBookIds + book.id
                                                if (selectedBookIds.isEmpty()) {
                                                    bulkSpineColorArgb = book.spineColorArgb
                                                    bulkTextColorArgb = book.spineTextColorArgb
                                                }
                                                next
                                            }
                                        }
                                        .padding(horizontal = 2.dp, vertical = 2.dp)
                                        .testTag("edit_shelf_pick_book_${book.id}"),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(if (isSelected) palette.primaryInk else palette.surfaceCard)
                                            .border(
                                                width = 1.dp,
                                                color = if (isSelected) palette.primaryInk else palette.borderSubtle,
                                                shape = CircleShape,
                                            ),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (isSelected) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = "Selected ${book.title}",
                                                tint = palette.surfaceCard,
                                                modifier = Modifier.size(13.dp),
                                            )
                                        }
                                    }
                                    BookSpine3DItem(
                                        book = previewBook,
                                        height = (96 + (idx % 3) * 10).dp,
                                        width = 30.dp,
                                        onClick = {
                                            selectedBookIds = if (isSelected) {
                                                selectedBookIds - book.id
                                            } else {
                                                if (selectedBookIds.isEmpty()) {
                                                    bulkSpineColorArgb = book.spineColorArgb
                                                    bulkTextColorArgb = book.spineTextColorArgb
                                                }
                                                selectedBookIds + book.id
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }

                    FullSpectrumSpineColorEditor(
                        spineColorArgb = bulkSpineColorArgb,
                        spineTextColorArgb = bulkTextColorArgb,
                        isAutoMatchingCover = isAutoMatching,
                        showAutoMatchButton = selectedBookIds.isNotEmpty(),
                        autoMatchLabel = if (selectedBookIds.size > 1) "Auto-Match Covers" else "Auto-Match Cover",
                        onSpineColorChange = { bulkSpineColorArgb = it },
                        onSpineTextColorChange = { bulkTextColorArgb = it },
                        onAutoMatchCover = {
                            if (selectedBookIds.size == 1 && primarySelectedBook != null) {
                                scope.launch {
                                    isAutoMatching = true
                                    bulkSpineColorArgb = extractDominantCoverColor(
                                        context = context,
                                        coverUrl = primarySelectedBook.coverUrl,
                                        fallbackTitle = primarySelectedBook.title,
                                    )
                                    bulkTextColorArgb = 0L
                                    isAutoMatching = false
                                }
                            } else if (selectedBookIds.size > 1) {
                                onAutoMatchBulkSpineCovers(selectedBookIds)
                            }
                        },
                    )

                    Button(
                        onClick = {
                            onApplyBulkSpineStyle(selectedBookIds, bulkSpineColorArgb, bulkTextColorArgb, true)
                        },
                        enabled = selectedBookIds.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.primaryInk,
                            contentColor = palette.surfaceCard,
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("edit_shelf_apply_spine_colors_button"),
                    ) {
                        val label = when (selectedBookIds.size) {
                            0 -> "Select a Book Above to Apply"
                            1 -> "Apply Spine Style to 1 Book"
                            else -> "Apply Spine Style to ${selectedBookIds.size} Books"
                        }
                        Text(label, fontFamily = CozyDisplayFont, fontWeight = FontWeight.Bold)
                    }
                }

                HorizontalDivider(color = palette.borderSubtle)
            }

            // 2. Botanical Shelf Decor Toggles
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Botanical Shelf Decor",
                    fontFamily = CozyDisplayFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    color = palette.primaryInk,
                )
                Text(
                    text = "Every piece sits grounded directly on the 3D wooden shelf plank",
                    fontFamily = CozyEditorialFont,
                    fontStyle = FontStyle.Italic,
                    fontSize = 13.5.sp,
                    color = palette.secondaryAccent,
                )
                SettingsToggleRow("Pink Tulips in White Ripple Vase (Home)", tulips) { tulips = it }
                SettingsToggleRow("Blooming Pink-Pot Cactus (Home)", cactus) { cactus = it }
                SettingsToggleRow("Cozy Warm Candle (Library)", candle) { candle = it }
                SettingsToggleRow("Pastel Bud Vase Flower (Library)", flower) { flower = it }
            }

            OutlinedButton(
                onClick = {
                    onSaveDecor(tulips, cactus, candle, flower)
                    onDismiss()
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("edit_shelf_save_decor_button"),
            ) {
                Text("Save Shelf Decor & Done", fontFamily = CozyDisplayFont, fontWeight = FontWeight.Bold, color = palette.primaryInk)
            }
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddBookBottomSheet(
    results: List<SearchBookResult>,
    isSearching: Boolean,
    strings: CozyStrings,
    onDismiss: () -> Unit,
    onSearch: (String) -> Unit,
    onAddFromSearch: (SearchBookResult, ShelfDivision) -> Unit,
    onAddManual: (String, String, ShelfDivision) -> Unit,
) {
    val palette = LocalCozyPalette.current
    var query by remember { mutableStateOf("") }
    var manualAuthor by remember { mutableStateOf("") }
    var division by remember { mutableStateOf(ShelfDivision.WANT_TO_READ) }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = palette.surfaceCard) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Add Book to Shelf",
                fontFamily = CozyDisplayFont,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                color = palette.primaryInk,
            )
            Text(
                text = "Powered by Google Books API & Open Library for real covers",
                fontFamily = CozyEditorialFont,
                fontStyle = FontStyle.Italic,
                fontSize = 14.sp,
                color = palette.secondaryAccent,
            )

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ShelfDivision.entries.forEach { div ->
                    QuickFilterPill(
                        label = divisionLabel(div, strings),
                        selected = division == div,
                        testTag = "add_book_div_${div.key}",
                        onClick = { division = div },
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search title or author...") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = { if (query.isNotBlank()) onSearch(query) },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primaryInk, contentColor = palette.surfaceCard),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.height(52.dp),
                ) {
                    if (isSearching) {
                        CircularProgressIndicator(color = palette.surfaceCard, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                    } else {
                        Icon(Icons.Rounded.Search, contentDescription = "Search")
                    }
                }
            }

            results.take(6).forEach { hit ->
                Surface(
                    color = palette.background.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 44.dp, height = 64.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(palette.accentPrimary),
                        ) {
                            if (hit.coverUrl.isNotBlank()) {
                                AsyncImage(
                                    model = hit.coverUrl,
                                    contentDescription = hit.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(hit.title, fontFamily = CozyDisplayFont, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = palette.primaryInk, maxLines = 2)
                            Text(hit.author, fontFamily = CozyEditorialFont, fontStyle = FontStyle.Italic, fontSize = 13.sp, color = palette.secondaryAccent)
                        }
                        Button(
                            onClick = {
                                onAddFromSearch(hit, division)
                                onDismiss()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = palette.primaryInk, contentColor = palette.surfaceCard),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Text("Add", fontFamily = CozySansFont, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }
            }

            HorizontalDivider(color = palette.borderSubtle)
            Text("Or shelve manually (auto-fetches cover):", fontFamily = CozySansFont, fontSize = 12.sp, color = palette.mutedInk)
            OutlinedTextField(
                value = manualAuthor,
                onValueChange = { manualAuthor = it },
                placeholder = { Text("Author (uses title above)") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedButton(
                onClick = {
                    if (query.isNotBlank()) {
                        onAddManual(query, manualAuthor, division)
                        onDismiss()
                    }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().padding(bottom = 20.dp),
            ) {
                Text("Shelve Manually", fontFamily = CozyDisplayFont, fontWeight = FontWeight.Bold, color = palette.primaryInk)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddMusicBottomSheet(
    results: List<SearchMusicResult>,
    isSearching: Boolean,
    onDismiss: () -> Unit,
    onSearch: (String) -> Unit,
    onAddFromSearch: (SearchMusicResult, MusicFormat, StreamingPlatform) -> Unit,
    onImportMusicLink: (String, MusicFormat) -> Unit,
    onPickLocalAudioFile: () -> Unit,
    onOpenSpotifySettings: () -> Unit,
) {
    val palette = LocalCozyPalette.current
    var query by remember { mutableStateOf("") }
    var musicLink by remember { mutableStateOf("") }
    var format by remember { mutableStateOf(MusicFormat.VINYL) }
    var platform by remember { mutableStateOf(StreamingPlatform.SPOTIFY) }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = palette.surfaceCard) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Import Full Songs, Albums & Playlists",
                fontFamily = CozyDisplayFont,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                color = palette.primaryInk,
            )
            Text(
                text = "Paste any Spotify, YouTube / YouTube Music, or Apple Music link — or pick a full local audio file.",
                fontFamily = CozyEditorialFont,
                fontStyle = FontStyle.Italic,
                fontSize = 13.5.sp,
                color = palette.secondaryAccent,
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                QuickFilterPill("Vinyl / Album", format == MusicFormat.VINYL, "add_fmt_vinyl") { format = MusicFormat.VINYL }
                QuickFilterPill("CD / Playlist", format == MusicFormat.CD, "add_fmt_cd") { format = MusicFormat.CD }
                QuickFilterPill("Liked Track", format == MusicFormat.TRACK, "add_fmt_track") { format = MusicFormat.TRACK }
            }

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                StreamingPlatform.entries.forEach { plat ->
                    QuickFilterPill(plat.label, platform == plat, "add_plat_${plat.key}") { platform = plat }
                }
            }

            // Universal Multi-Platform URL & Playlist Importer (Spotify / YouTube Music / Apple Music)
            OutlinedTextField(
                value = musicLink,
                onValueChange = { musicLink = it },
                placeholder = { Text("Paste Spotify, YouTube Music, or Apple Music URL...") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("add_music_universal_link_input"),
            )
            Button(
                onClick = {
                    if (musicLink.isNotBlank()) {
                        onImportMusicLink(musicLink, format)
                        onDismiss()
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = palette.spotifyGreen, contentColor = Color.White),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("add_music_import_link_button"),
            ) {
                Text("Import Full Track / Playlist URL", fontFamily = CozyDisplayFont, fontWeight = FontWeight.Bold)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onPickLocalAudioFile()
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("add_music_local_audio_button"),
                ) {
                    Text("Local MP3/M4A", fontFamily = CozySansFont, fontWeight = FontWeight.Bold, fontSize = 11.5.sp, color = palette.primaryInk)
                }
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onOpenSpotifySettings()
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Sync Spotify Likes", fontFamily = CozySansFont, fontWeight = FontWeight.Bold, fontSize = 11.5.sp, color = palette.primaryInk)
                }
            }

            HorizontalDivider(color = palette.borderSubtle)

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Or search artist, song, album...") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = { if (query.isNotBlank()) onSearch(query) },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primaryInk, contentColor = palette.surfaceCard),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.height(52.dp),
                ) {
                    if (isSearching) {
                        CircularProgressIndicator(color = palette.surfaceCard, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                    } else {
                        Icon(Icons.Rounded.Search, contentDescription = "Search Music")
                    }
                }
            }

            results.take(6).forEach { hit ->
                Surface(
                    color = palette.background.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(palette.accentSecondary),
                        ) {
                            if (hit.coverUrl.isNotBlank()) {
                                AsyncImage(
                                    model = hit.coverUrl,
                                    contentDescription = hit.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(hit.title, fontFamily = CozyDisplayFont, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = palette.primaryInk, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(hit.artist, fontFamily = CozyEditorialFont, fontStyle = FontStyle.Italic, fontSize = 13.sp, color = palette.secondaryAccent, maxLines = 1)
                        }
                        Button(
                            onClick = {
                                onAddFromSearch(hit, format, platform)
                                onDismiss()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = palette.primaryInk, contentColor = palette.surfaceCard),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Text("Add", fontFamily = CozySansFont, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookDetailBottomSheet(
    book: BookEntity,
    strings: CozyStrings,
    onDismiss: () -> Unit,
    onSave: (ShelfDivision, Float, String, Boolean, Boolean, Long, Long, Boolean) -> Unit,
    onDelete: () -> Unit,
) {
    val palette = LocalCozyPalette.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var division by remember(book.id) { mutableStateOf(book.division) }
    var rating by remember(book.id) { mutableFloatStateOf(book.rating) }
    var review by remember(book.id) { mutableStateOf(book.review) }
    var isFavorite by remember(book.id) { mutableStateOf(book.isFavorite) }
    var isWishlist by remember(book.id) { mutableStateOf(book.isWishlist) }
    var spineColorArgb by remember(book.id) { mutableLongStateOf(book.spineColorArgb) }
    var spineTextColorArgb by remember(book.id) { mutableLongStateOf(book.spineTextColorArgb) }
    var hasCustomSpineStyle by remember(book.id) { mutableStateOf(book.hasCustomSpineStyle) }
    var isAutoMatchingCover by remember(book.id) { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.surfaceCard,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(width = 70.dp, height = 106.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(spineColorArgb)),
                ) {
                    if (book.coverUrl.isNotBlank()) {
                        AsyncImage(
                            model = book.coverUrl,
                            contentDescription = book.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
                // Live 3D Book Spine Preview reflecting chosen full-spectrum spine & title text color
                BookSpine3DItem(
                    book = book.copy(
                        spineColorArgb = spineColorArgb,
                        spineTextColorArgb = spineTextColorArgb,
                    ),
                    height = 106.dp,
                    width = 32.dp,
                    onClick = {},
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(book.title, fontFamily = CozyDisplayFont, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = palette.primaryInk)
                    Text("${book.author} · ${book.releaseYear}", fontFamily = CozyEditorialFont, fontStyle = FontStyle.Italic, fontSize = 14.5.sp, color = palette.secondaryAccent)
                    Text("${book.pages} pages${if (book.tags.isNotBlank()) " · ${book.tags}" else ""}", fontFamily = CozySansFont, fontSize = 11.sp, color = palette.mutedInk)
                }
            }

            // Full-Spectrum 3D Book Spine Color Wheel/Gradient, Direct #HEX, Auto-Match Cover & Title Text Color
            FullSpectrumSpineColorEditor(
                spineColorArgb = spineColorArgb,
                spineTextColorArgb = spineTextColorArgb,
                isAutoMatchingCover = isAutoMatchingCover,
                showAutoMatchButton = true,
                autoMatchLabel = "Auto-Match Cover",
                onSpineColorChange = { argb ->
                    spineColorArgb = argb
                    hasCustomSpineStyle = true
                },
                onSpineTextColorChange = { textArgb ->
                    spineTextColorArgb = textArgb
                    hasCustomSpineStyle = true
                },
                onAutoMatchCover = {
                    scope.launch {
                        isAutoMatchingCover = true
                        spineColorArgb = extractDominantCoverColor(context, book.coverUrl, book.title)
                        spineTextColorArgb = 0L
                        hasCustomSpineStyle = true
                        isAutoMatchingCover = false
                    }
                },
            )

            // Star rating bar
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Rating:", fontFamily = CozySansFont, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = palette.primaryInk)
                for (i in 1..5) {
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = "$i stars",
                        tint = if (i <= rating.toInt()) Color(0xFFE6A532) else palette.borderSubtle,
                        modifier = Modifier
                            .size(30.dp)
                            .clickable { rating = i.toFloat() },
                    )
                }
            }

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf(
                    ShelfDivision.WANT_TO_READ,
                    ShelfDivision.CURRENTLY_READING,
                    ShelfDivision.READ,
                    ShelfDivision.DID_NOT_FINISH,
                ).forEach { div ->
                    QuickFilterPill(divisionLabel(div, strings), division == div, "detail_div_${div.key}") { division = div }
                }
            }

            SettingsToggleRow("Include in Favorites", isFavorite) { isFavorite = it }
            SettingsToggleRow("Include in Wishlist", isWishlist) { isWishlist = it }

            OutlinedTextField(
                value = review,
                onValueChange = { review = it },
                label = { Text("Your Review & Reading Notes") },
                minLines = 3,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 20.dp)) {
                OutlinedButton(
                    onClick = onDelete,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.height(48.dp),
                ) {
                    Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = palette.secondaryAccent)
                }
                Button(
                    onClick = {
                        onSave(
                            division,
                            rating,
                            review,
                            isFavorite,
                            isWishlist,
                            spineColorArgb,
                            spineTextColorArgb,
                            hasCustomSpineStyle,
                        )
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primaryInk, contentColor = palette.surfaceCard),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("book_detail_save_button"),
                ) {
                    Text("Save Changes", fontFamily = CozyDisplayFont, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MusicDetailBottomSheet(
    item: MusicItemEntity,
    onDismiss: () -> Unit,
    onSave: (MusicFormat, Float, String, Boolean, String, Boolean) -> Unit,
    onPickLocalAudioOverride: () -> Unit,
    onDelete: () -> Unit,
) {
    val palette = LocalCozyPalette.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var format by remember(item.id) { mutableStateOf(item.format) }
    var rating by remember(item.id) { mutableFloatStateOf(item.rating) }
    var review by remember(item.id) { mutableStateOf(item.review) }
    var pinned by remember(item.id) { mutableStateOf(item.isPinnedToHome) }

    val initialYoutubeOverride = remember(item.id, item.externalUrl) {
        if (com.example.data.network.CozyNetworkClient.extractYouTubeVideoId(item.externalUrl) != null) {
            item.externalUrl
        } else {
            ""
        }
    }
    var youtubeOverrideUrl by remember(item.id, item.externalUrl) { mutableStateOf(initialYoutubeOverride) }
    var clearLocalAudioOverride by remember(item.id, item.previewUrl) { mutableStateOf(false) }

    val hasLocalAudio = item.previewUrl.startsWith("content://") && !clearLocalAudioOverride
    val hasCustomYoutube = com.example.data.network.CozyNetworkClient.extractYouTubeVideoId(youtubeOverrideUrl) != null

    val currentAudioModeLabel = when {
        hasLocalAudio -> "Local Full Audio (.mp3 / .m4a / .wav)"
        hasCustomYoutube -> "Custom YouTube / YouTube Music Stream"
        else -> "Auto YouTube Official-Audio Bridge (100% Free Full Song)"
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.surfaceCard,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(item.title, fontFamily = CozyDisplayFont, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = palette.primaryInk)
            Text("${item.artist} · ${item.album}", fontFamily = CozyEditorialFont, fontStyle = FontStyle.Italic, fontSize = 15.sp, color = palette.secondaryAccent)

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                QuickFilterPill("Vinyl", format == MusicFormat.VINYL, "md_vinyl") { format = MusicFormat.VINYL }
                QuickFilterPill("Jewel-Case CD", format == MusicFormat.CD, "md_cd") { format = MusicFormat.CD }
                QuickFilterPill("Track", format == MusicFormat.TRACK, "md_track") { format = MusicFormat.TRACK }
            }

            // Optional Full-Song Audio Override (Custom YouTube URL or Local Audio File)
            Surface(
                color = palette.innerShelfBg,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, palette.borderSubtle),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "FULL-SONG AUDIO BRIDGE & OVERRIDE",
                        fontFamily = CozySansFont,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 10.sp,
                        letterSpacing = 1.1.sp,
                        color = palette.secondaryAccent,
                    )
                    Text(
                        text = "Active stream: $currentAudioModeLabel",
                        fontFamily = CozyEditorialFont,
                        fontStyle = FontStyle.Italic,
                        fontSize = 13.5.sp,
                        color = palette.primaryInk,
                    )
                    OutlinedTextField(
                        value = youtubeOverrideUrl,
                        onValueChange = { youtubeOverrideUrl = it },
                        label = { Text("Custom YouTube / YouTube Music URL (optional)") },
                        placeholder = { Text("https://www.youtube.com/watch?v=...") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("music_detail_youtube_override_input"),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = onPickLocalAudioOverride,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("music_detail_pick_local_audio_button"),
                        ) {
                            Text(
                                text = if (hasLocalAudio) "Replace Local Audio" else "Upload MP3/M4A/WAV",
                                fontFamily = CozySansFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = palette.primaryInk,
                            )
                        }
                        if (hasLocalAudio || youtubeOverrideUrl.isNotBlank()) {
                            OutlinedButton(
                                onClick = {
                                    youtubeOverrideUrl = ""
                                    clearLocalAudioOverride = true
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("music_detail_reset_auto_bridge"),
                            ) {
                                Text(
                                    text = "Auto Bridge",
                                    fontFamily = CozySansFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = palette.secondaryAccent,
                                )
                            }
                        }
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Rating:", fontFamily = CozySansFont, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = palette.primaryInk)
                for (i in 1..5) {
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = "$i stars",
                        tint = if (i <= rating.toInt()) Color(0xFFE6A532) else palette.borderSubtle,
                        modifier = Modifier
                            .size(30.dp)
                            .clickable { rating = i.toFloat() },
                    )
                }
            }

            SettingsToggleRow("Display on Home Mixed-Media Shelf", pinned) { pinned = it }

            OutlinedTextField(
                value = review,
                onValueChange = { review = it },
                label = { Text("Listening Notes & Review") },
                minLines = 3,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 20.dp)) {
                OutlinedButton(
                    onClick = onDelete,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.height(48.dp),
                ) {
                    Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = palette.secondaryAccent)
                }
                Button(
                    onClick = {
                        onSave(format, rating, review, pinned, youtubeOverrideUrl, clearLocalAudioOverride)
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primaryInk, contentColor = palette.surfaceCard),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("music_detail_save_button"),
                ) {
                    Text("Save Changes", fontFamily = CozyDisplayFont, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
