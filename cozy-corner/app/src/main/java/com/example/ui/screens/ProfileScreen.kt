package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.StickyNote2
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CozyStrings
import com.example.data.local.CozySettingsState
import com.example.data.model.BookEntity
import com.example.data.model.CommunityCorner
import com.example.data.model.HomeFilter
import com.example.data.model.MusicItemEntity
import com.example.ui.components.HomeMixedMediaShelfWindow
import com.example.ui.components.VerifiedFounderBadge
import com.example.ui.theme.CozyDisplayFont
import com.example.ui.theme.CozyEditorialFont
import com.example.ui.theme.CozySansFont
import com.example.ui.theme.CozyTextStyles
import com.example.ui.theme.LocalCozyPalette

@Composable
fun ProfileScreen(
    settings: CozySettingsState,
    books: List<BookEntity>,
    musicItems: List<MusicItemEntity>,
    viewingCorner: CommunityCorner?,
    strings: CozyStrings,
    onCloseViewingCorner: () -> Unit,
    onOpenSettings: () -> Unit,
    onSwitchGoogleAccount: () -> Unit,
    onOpenWelcomeNote: () -> Unit,
    onBookClick: (BookEntity) -> Unit,
    onMusicClick: (MusicItemEntity) -> Unit,
) {
    val palette = LocalCozyPalette.current
    val context = LocalContext.current
    val profile = settings.userProfile

    // Is this the logged-in owner viewing their own Profile?
    val isOwnerProfile = viewingCorner == null && profile.isSignedIn

    if (viewingCorner != null) {
        BackHandler { onCloseViewingCorner() }
    }

    val displayName = viewingCorner?.displayName ?: profile.displayName
    val handle = viewingCorner?.handle ?: profile.handle
    val isVerified = viewingCorner?.isVerifiedFounder ?: (profile.isVerified && profile.isFounder)
    val bio = if (viewingCorner != null) {
        "${viewingCorner.mood} · currently reading ${viewingCorner.favoriteBook} & spinning ${viewingCorner.spinningAlbum}"
    } else {
        profile.bio
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Profile Top Showcase Card (Settings Gear visible ONLY to logged-in owner!)
        item {
            Surface(
                color = palette.surfaceCard,
                shape = RoundedCornerShape(28.dp),
                border = BorderStroke(1.2.dp, palette.borderSubtle),
                shadowElevation = 4.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(modifier = Modifier.fillMaxWidth().padding(20.dp)) {
                    if (viewingCorner != null) {
                        Surface(
                            color = palette.innerShelfBg,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .clip(RoundedCornerShape(50))
                                .clickable(onClick = onCloseViewingCorner),
                        ) {
                            Text(
                                text = "← My Profile",
                                fontFamily = CozySansFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = palette.primaryInk,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                    }

                    // Private Settings gear icon button — STRICTLY visible ONLY to the logged-in owner!
                    if (isOwnerProfile) {
                        Surface(
                            color = palette.innerShelfBg,
                            shape = CircleShape,
                            border = BorderStroke(1.dp, palette.borderSubtle),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .size(48.dp)
                                .testTag("profile_owner_settings_gear"),
                        ) {
                            IconButton(onClick = onOpenSettings) {
                                Icon(
                                    imageVector = Icons.Rounded.Settings,
                                    contentDescription = strings.settingsTitle,
                                    tint = palette.primaryInk,
                                )
                            }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        // Avatar framed with active extracted 3D star emblem
                        Box(
                            modifier = Modifier
                                .size(92.dp)
                                .shadow(6.dp, RoundedCornerShape(26.dp))
                                .clip(RoundedCornerShape(26.dp))
                                .border(2.5.dp, palette.primaryInk.copy(alpha = 0.2f), RoundedCornerShape(26.dp)),
                        ) {
                            Image(
                                painter = painterResource(palette.brandIconRes),
                                contentDescription = "$displayName avatar",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = displayName,
                                fontFamily = CozyDisplayFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 24.sp,
                                color = palette.primaryInk,
                            )
                            if (isVerified) {
                                Spacer(modifier = Modifier.width(6.dp))
                                VerifiedFounderBadge(
                                    size = 20.dp,
                                    modifier = Modifier.testTag("founder_verified_badge"),
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = handle,
                                fontFamily = CozyEditorialFont,
                                fontStyle = FontStyle.Italic,
                                fontSize = 16.sp,
                                color = palette.secondaryAccent,
                            )
                            if (isVerified) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Surface(
                                    color = palette.verifiedBlue.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(50),
                                ) {
                                    Text(
                                        text = "Verified Founder",
                                        fontFamily = CozySansFont,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                        color = palette.verifiedBlue,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = bio,
                            fontFamily = CozySansFont,
                            fontSize = 13.sp,
                            color = palette.mutedInk,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 8.dp),
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        // Direct Spotify & Hardcover Badges
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            val spotifyLink = if (isVerified) {
                                "https://open.spotify.com/user/31frdprknc6biouo6hkvwlbjsu3u"
                            } else {
                                profile.spotifyUrl
                            }
                            if (spotifyLink.isNotBlank()) {
                                Surface(
                                    color = palette.spotifyGreen.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, palette.spotifyGreen.copy(alpha = 0.4f)),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable {
                                            runCatching {
                                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(spotifyLink)))
                                            }
                                        }
                                        .testTag("profile_spotify_badge"),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center,
                                    ) {
                                        Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = palette.spotifyGreen, modifier = Modifier.size(15.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "Spotify",
                                            fontFamily = CozySansFont,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                            color = palette.primaryInk,
                                        )
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, tint = palette.mutedInk, modifier = Modifier.size(12.dp))
                                    }
                                }
                            }

                            Surface(
                                color = palette.accentPrimary.copy(alpha = 0.45f),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, palette.borderSubtle),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        val hcHandle = handle.removePrefix("@")
                                        runCatching {
                                            context.startActivity(
                                                Intent(Intent.ACTION_VIEW, Uri.parse("https://hardcover.app/@$hcHandle")),
                                            )
                                        }
                                    }
                                    .testTag("profile_hardcover_badge"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                ) {
                                    Icon(Icons.Rounded.AutoStories, contentDescription = null, tint = palette.primaryInk, modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Hardcover",
                                        fontFamily = CozySansFont,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = palette.primaryInk,
                                    )
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, tint = palette.mutedInk, modifier = Modifier.size(12.dp))
                                }
                            }
                        }

                        if (isOwnerProfile) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Signed in as $handle · Switch account →",
                                fontFamily = CozyEditorialFont,
                                fontStyle = FontStyle.Italic,
                                fontSize = 14.sp,
                                color = palette.secondaryAccent,
                                modifier = Modifier
                                    .clickable(onClick = onSwitchGoogleAccount)
                                    .padding(4.dp)
                                    .testTag("profile_switch_account_link"),
                            )
                        }
                    }
                }
            }
        }

        // Stats Bento Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ProfileStatChip("Books", "${books.size}", Modifier.weight(1f))
                ProfileStatChip("Vinyls & CDs", "${musicItems.size}", Modifier.weight(1f))
                ProfileStatChip(
                    "Reviews",
                    "${books.count { it.review.isNotBlank() } + musicItems.count { it.review.isNotBlank() }}",
                    Modifier.weight(1f),
                )
                ProfileStatChip("Streak", "${settings.streakDays}d", Modifier.weight(1f))
            }
        }

        // Public Shelf Preview Card
        item {
            Surface(
                color = palette.surfaceCard,
                shape = RoundedCornerShape(26.dp),
                border = BorderStroke(1.dp, palette.borderSubtle),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Public Shelf Showcase",
                            fontFamily = CozyDisplayFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = palette.primaryInk,
                        )
                        Text(
                            text = if (profile.isPublicProfile) "Public" else "Private",
                            fontFamily = CozyEditorialFont,
                            fontStyle = FontStyle.Italic,
                            fontSize = 14.sp,
                            color = palette.secondaryAccent,
                        )
                    }
                    HomeMixedMediaShelfWindow(
                        books = books.take(4),
                        musicItems = musicItems.take(2),
                        filter = HomeFilter.ALL_SHELF,
                        showTulips = settings.showTulipsDecor,
                        showCactus = settings.showCactusDecor,
                        onBookClick = onBookClick,
                        onMusicClick = onMusicClick,
                    )
                }
            }
        }

        // Re-openable 'About Cozy Corner' Founder's Mission Post-it Note Card
        item {
            Surface(
                color = palette.notePaper,
                shape = RoundedCornerShape(22.dp),
                shadowElevation = 4.dp,
                border = BorderStroke(1.2.dp, palette.borderSubtle),
                modifier = Modifier
                    .fillMaxWidth()
                    .rotate(-0.8f)
                    .clip(RoundedCornerShape(22.dp))
                    .clickable(onClick = onOpenWelcomeNote)
                    .testTag("profile_reopen_welcome_note"),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        color = palette.accentSecondary.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.size(46.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.StickyNote2,
                                contentDescription = null,
                                tint = palette.primaryInk,
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "About Cozy Corner",
                            fontFamily = CozyDisplayFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = palette.primaryInk,
                        )
                        Text(
                            text = "Tap to re-read ${strings.welcomeTitle} by sthar reid →",
                            fontFamily = CozyEditorialFont,
                            fontStyle = FontStyle.Italic,
                            fontSize = 14.sp,
                            color = palette.secondaryAccent,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileStatChip(label: String, value: String, modifier: Modifier = Modifier) {
    val palette = LocalCozyPalette.current
    Surface(
        color = palette.surfaceCard,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = value,
                style = CozyTextStyles.statNumber.copy(fontSize = 20.sp),
                color = palette.primaryInk,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                fontFamily = CozySansFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.sp,
                color = palette.secondaryAccent,
            )
        }
    }
}
