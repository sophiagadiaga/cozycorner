package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.CozyStrings
import com.example.data.local.CozySettingsState
import com.example.data.model.BookEntity
import com.example.data.model.HomeFilter
import com.example.data.model.MusicItemEntity
import com.example.data.model.PlayerMode
import com.example.data.model.ShelfDivision
import com.example.ui.components.CozyMultiModePlayerCard
import com.example.ui.components.HomeMixedMediaShelfWindow
import com.example.ui.theme.CozyDisplayFont
import com.example.ui.theme.CozyEditorialFont
import com.example.ui.theme.CozySansFont
import com.example.ui.theme.CozyTextStyles
import com.example.ui.theme.LocalCozyPalette
import com.example.viewmodel.PlayerUiState

@Composable
fun HomeScreen(
    books: List<BookEntity>,
    musicItems: List<MusicItemEntity>,
    settings: CozySettingsState,
    homeFilter: HomeFilter,
    playerState: PlayerUiState,
    strings: CozyStrings,
    onSelectFilter: (HomeFilter) -> Unit,
    onSeeLibrary: () -> Unit,
    onEditShelf: () -> Unit,
    onSpinRandom: () -> Unit,
    onBookClick: (BookEntity) -> Unit,
    onMusicClick: (MusicItemEntity) -> Unit,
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
    var carouselPage by remember { mutableIntStateOf(0) }
    val readingBooks = books.filter { it.division == ShelfDivision.CURRENTLY_READING }
    val readCount = books.count { it.division == ShelfDivision.READ }
    val goalTarget = settings.weeklyBookGoal.coerceAtLeast(1)
    val progressFraction = (readCount.coerceAtMost(goalTarget).toFloat() / goalTarget.toFloat()).coerceIn(0.15f, 1f)
    val filteredBooks = when (homeFilter) {
        HomeFilter.CURRENTLY_READING -> readingBooks.ifEmpty { books }
        else -> books
    }
    val pagedBooks = filteredBooks.drop(carouselPage * 2).ifEmpty { filteredBooks }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Editorial Mixed-Heading Hero ("✦ A SOFT PLACE TO LAND" + "Make room for the things" / "that make you feel.")
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.heroEyebrow,
                        style = CozyTextStyles.eyebrow,
                        color = palette.secondaryAccent,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = strings.heroLine1,
                        style = CozyTextStyles.heroDisplay,
                        color = palette.primaryInk,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = strings.heroLine2,
                        style = CozyTextStyles.heroEditorialAccent,
                        color = palette.secondaryAccent,
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                // Bold Streak Number Stat Pill ("14" + "day streak")
                Surface(
                    color = palette.surfaceCard,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.2.dp, palette.borderSubtle),
                    shadowElevation = 2.dp,
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = "${settings.streakDays}",
                            style = CozyTextStyles.statNumber,
                            color = palette.primaryInk,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = strings.dayStreakLabel,
                            fontFamily = CozySansFont,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 10.5.sp,
                            color = palette.secondaryAccent,
                        )
                    }
                }
            }
        }

        // Quick-switch pill tabs sub-header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                QuickFilterPill(
                    label = strings.filterAllShelf,
                    selected = homeFilter == HomeFilter.ALL_SHELF,
                    testTag = "home_filter_all",
                    onClick = { onSelectFilter(HomeFilter.ALL_SHELF) },
                )
                QuickFilterPill(
                    label = strings.filterCurrentlyReading,
                    selected = homeFilter == HomeFilter.CURRENTLY_READING,
                    testTag = "home_filter_reading",
                    onClick = { onSelectFilter(HomeFilter.CURRENTLY_READING) },
                )
                QuickFilterPill(
                    label = strings.filterNowSpinning,
                    selected = homeFilter == HomeFilter.NOW_SPINNING,
                    testTag = "home_filter_spinning",
                    onClick = { onSelectFilter(HomeFilter.NOW_SPINNING) },
                )
            }
        }

        // Main Featured Mixed-Media 3D Shelf Card (Books + Vinyls + Jewel-Case CDs + Tulips & Cactus)
        item {
            Surface(
                color = palette.surfaceCard,
                shape = RoundedCornerShape(28.dp),
                border = BorderStroke(1.2.dp, palette.borderSubtle),
                shadowElevation = 4.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    // Top eyebrow + See library link (UI Sans wide-tracked eyebrow + bold action link)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = strings.yourMainShelf,
                            style = CozyTextStyles.eyebrow,
                            color = palette.secondaryAccent,
                        )
                        Text(
                            text = strings.seeLibrary,
                            style = CozyTextStyles.actionLink,
                            color = palette.secondaryAccent,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = onSeeLibrary)
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                                .testTag("home_see_library_link"),
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // Shelf title (Primary Display Sans -0.04em, 0.95lh) + pill counter badge
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = strings.sundayShelf,
                            style = CozyTextStyles.shelfTitle,
                            color = palette.primaryInk,
                        )
                        Surface(
                            color = palette.accentPrimary.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(50),
                        ) {
                            Text(
                                text = "${readCount.coerceAtMost(goalTarget)} / $goalTarget",
                                fontFamily = CozySansFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = palette.primaryInk,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Progress row + slim rounded progress bar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = strings.readingGoalPrefix,
                            fontFamily = CozyEditorialFont,
                            fontStyle = FontStyle.Italic,
                            fontSize = 14.sp,
                            color = palette.secondaryAccent,
                        )
                        Text(
                            text = "${(progressFraction * 100).toInt()}%",
                            fontFamily = CozySansFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = palette.secondaryAccent,
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { progressFraction },
                        color = palette.secondaryAccent,
                        trackColor = palette.innerShelfBg,
                        strokeCap = StrokeCap.Round,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(50)),
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    // Grounded Mixed-Media 3D Shelf Window
                    HomeMixedMediaShelfWindow(
                        books = pagedBooks,
                        musicItems = musicItems,
                        filter = homeFilter,
                        showTulips = settings.showTulipsDecor,
                        showCactus = settings.showCactusDecor,
                        onBookClick = onBookClick,
                        onMusicClick = onMusicClick,
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // Carousel indicator (01 [active pill + dots] 05)
                    ShelfCarouselIndicator(
                        activePage = carouselPage,
                        totalPages = 5,
                        onSelectPage = { carouselPage = it },
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // Side-by-side Edit shelf & Spin something action buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = onEditShelf,
                            border = BorderStroke(1.2.dp, palette.primaryInk.copy(alpha = 0.35f)),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("home_edit_shelf_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = null,
                                tint = palette.primaryInk,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = strings.editShelf,
                                fontFamily = CozyDisplayFont,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                                color = palette.primaryInk,
                            )
                        }
                        Button(
                            onClick = onSpinRandom,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.primaryInk,
                                contentColor = palette.surfaceCard,
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .weight(1.15f)
                                .height(48.dp)
                                .testTag("home_spin_something_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = strings.spinSomething,
                                fontFamily = CozyDisplayFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                            )
                        }
                    }
                }
            }
        }

        // 2-Column Bento Grid: Picked For You + Reading & Listening Goal
        item {
            val pickedBook = books.firstOrNull { it.isFavorite } ?: books.firstOrNull()
            val pickedAlbum = musicItems.firstOrNull()
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Left Bento: Picked For You
                Surface(
                    color = palette.accentSecondary.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    modifier = Modifier
                        .weight(1f)
                        .height(172.dp)
                        .clickable {
                            pickedBook?.let(onBookClick)
                        },
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = palette.secondaryAccent,
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = strings.pickedForYou.uppercase(),
                                fontFamily = CozySansFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                letterSpacing = 1.sp,
                                color = palette.secondaryAccent,
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 46.dp, height = 68.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(palette.accentPrimary),
                            ) {
                                if (!pickedBook?.coverUrl.isNullOrBlank()) {
                                    AsyncImage(
                                        model = pickedBook.coverUrl,
                                        contentDescription = pickedBook.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = pickedBook?.title ?: "The Secret History",
                                    fontFamily = CozyDisplayFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = palette.primaryInk,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = pickedBook?.author ?: "Donna Tartt",
                                    fontFamily = CozyEditorialFont,
                                    fontStyle = FontStyle.Italic,
                                    fontSize = 12.sp,
                                    color = palette.secondaryAccent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        Text(
                            text = "Pair with ${pickedAlbum?.artist ?: "Laufey"} ♪",
                            fontFamily = CozySansFont,
                            fontWeight = FontWeight.Medium,
                            fontSize = 11.sp,
                            color = palette.primaryInk.copy(alpha = 0.8f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                // Right Bento: Reading & Listening Goal
                Surface(
                    color = palette.accentPrimary.copy(alpha = 0.52f),
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    modifier = Modifier
                        .weight(1f)
                        .height(172.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = strings.readingListeningGoal.uppercase(),
                            style = CozyTextStyles.eyebrow,
                            color = palette.secondaryAccent,
                        )
                        Column {
                            Text(
                                text = "${books.size} books",
                                style = CozyTextStyles.statNumber,
                                color = palette.primaryInk,
                            )
                            Text(
                                text = "${musicItems.size} vinyls & CDs",
                                style = CozyTextStyles.editorialSubtitle,
                                color = palette.secondaryAccent,
                            )
                        }
                        Surface(
                            color = palette.surfaceCard.copy(alpha = 0.85f),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Text(
                                text = if (settings.hardcoverSyncedCount > 0) {
                                    "Hardcover · ${settings.hardcoverSyncedCount} synced"
                                } else {
                                    "Streak · ${settings.streakDays} cozy days"
                                },
                                fontFamily = CozySansFont,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 10.5.sp,
                                color = palette.primaryInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            )
                        }
                    }
                }
            }
        }

        // Theme-Adaptive 3-Mode Music Player (Turntable / Y2K CD / Karaoke Machine)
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
    }
}

@Composable
fun QuickFilterPill(
    label: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit,
) {
    val palette = LocalCozyPalette.current
    Surface(
        color = if (selected) palette.primaryInk else palette.surfaceCard,
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, if (selected) palette.primaryInk else palette.borderSubtle),
        modifier = Modifier
            .height(38.dp)
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .testTag(testTag),
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 16.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                fontFamily = CozySansFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.5.sp,
                color = if (selected) palette.surfaceCard else palette.primaryInk,
            )
        }
    }
}

@Composable
fun ShelfCarouselIndicator(
    activePage: Int,
    totalPages: Int,
    onSelectPage: (Int) -> Unit,
) {
    val palette = LocalCozyPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "0${activePage + 1}",
            fontFamily = CozySansFont,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            color = palette.primaryInk,
        )
        Spacer(modifier = Modifier.width(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            for (i in 0 until totalPages) {
                val isCurrent = i == activePage
                Box(
                    modifier = Modifier
                        .height(7.dp)
                        .width(if (isCurrent) 22.dp else 7.dp)
                        .clip(CircleShape)
                        .background(
                            if (isCurrent) palette.primaryInk else palette.primaryInk.copy(alpha = 0.22f),
                        )
                        .clickable { onSelectPage(i) },
                )
            }
        }
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = "0$totalPages",
            fontFamily = CozyEditorialFont,
            fontStyle = FontStyle.Italic,
            fontSize = 12.sp,
            color = palette.secondaryAccent,
        )
    }
}
