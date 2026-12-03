package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.CozyStrings
import com.example.data.model.CommunityCorner
import com.example.data.model.MusicFormat
import com.example.data.model.SearchBookResult
import com.example.data.model.SearchMusicResult
import com.example.data.model.ShelfDivision
import com.example.data.model.StreamingPlatform
import com.example.data.model.ThoughtNoteEntity
import com.example.ui.components.VerifiedFounderBadge
import com.example.ui.theme.CozyDisplayFont
import com.example.ui.theme.CozyEditorialFont
import com.example.ui.theme.CozySansFont
import com.example.ui.theme.LocalCozyPalette
import com.example.ui.theme.StickyNoteColors

@Composable
fun ExploreScreen(
    communityCorners: List<CommunityCorner>,
    exploreBooks: List<SearchBookResult>,
    exploreMusic: List<SearchMusicResult>,
    bookSearchResults: List<SearchBookResult>,
    musicSearchResults: List<SearchMusicResult>,
    isSearching: Boolean,
    thoughts: List<ThoughtNoteEntity>,
    strings: CozyStrings,
    onSearchBooks: (String) -> Unit,
    onSearchMusic: (String) -> Unit,
    onAddBook: (SearchBookResult, ShelfDivision) -> Unit,
    onAddMusic: (SearchMusicResult, MusicFormat, StreamingPlatform) -> Unit,
    onOpenCorner: (CommunityCorner) -> Unit,
    onPinThought: (String, Boolean, Int) -> Unit,
    onLikeThought: (String) -> Unit,
) {
    val palette = LocalCozyPalette.current
    var searchQuery by remember { mutableStateOf("") }
    var searchBooksMode by remember { mutableStateOf(true) }

    // Wall of Thoughts composer state
    var thoughtDraft by remember { mutableStateOf("") }
    var selectedNoteColor by remember { mutableIntStateOf(0) }
    var postAnonymously by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Community Discovery Search Bar
        item {
            Surface(
                color = palette.surfaceCard,
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.2.dp, palette.borderSubtle),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "DISCOVER REAL BOOKS, VINYLS & CDS",
                        fontFamily = CozySansFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        letterSpacing = 1.4.sp,
                        color = palette.secondaryAccent,
                    )
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = {
                            Text(
                                text = if (searchBooksMode) "Search Google Books by title or author..." else "Search iTunes Vinyls & CDs...",
                                fontFamily = CozySansFont,
                                fontSize = 13.sp,
                            )
                        },
                        leadingIcon = {
                            Icon(Icons.Rounded.Search, contentDescription = null, tint = palette.primaryInk)
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = palette.primaryInk,
                            unfocusedBorderColor = palette.borderSubtle,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("explore_search_input"),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        QuickFilterPill(
                            label = "Books",
                            selected = searchBooksMode,
                            testTag = "explore_mode_books",
                            onClick = { searchBooksMode = true },
                        )
                        QuickFilterPill(
                            label = "Vinyls & CDs",
                            selected = !searchBooksMode,
                            testTag = "explore_mode_music",
                            onClick = { searchBooksMode = false },
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        Button(
                            onClick = {
                                if (searchQuery.isNotBlank()) {
                                    if (searchBooksMode) onSearchBooks(searchQuery) else onSearchMusic(searchQuery)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.primaryInk,
                                contentColor = palette.surfaceCard,
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .height(40.dp)
                                .testTag("explore_search_submit"),
                        ) {
                            if (isSearching) {
                                CircularProgressIndicator(
                                    color = palette.surfaceCard,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp),
                                )
                            } else {
                                Text("Search", fontFamily = CozySansFont, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }

        // Live Search Results (if any)
        if (searchBooksMode && bookSearchResults.isNotEmpty()) {
            items(bookSearchResults.take(6), key = { it.id }) { item ->
                DiscoveryBookCard(
                    book = item,
                    onAdd = { onAddBook(item, ShelfDivision.WANT_TO_READ) },
                )
            }
        } else if (!searchBooksMode && musicSearchResults.isNotEmpty()) {
            items(musicSearchResults.take(6), key = { it.id }) { item ->
                DiscoveryMusicCard(
                    music = item,
                    onAddVinyl = { onAddMusic(item, MusicFormat.VINYL, StreamingPlatform.SPOTIFY) },
                    onAddCd = { onAddMusic(item, MusicFormat.CD, StreamingPlatform.SPOTIFY) },
                )
            }
        }

        // Public Cozy Corners Horizontal Feed
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Text(
                        text = "Public Cozy Corners",
                        fontFamily = CozyDisplayFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                        color = palette.primaryInk,
                    )
                    Text(
                        text = "tap to visit →",
                        fontFamily = CozyEditorialFont,
                        fontStyle = FontStyle.Italic,
                        fontSize = 14.sp,
                        color = palette.secondaryAccent,
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    communityCorners.forEach { corner ->
                        Surface(
                            color = palette.surfaceCard,
                            shape = RoundedCornerShape(22.dp),
                            border = BorderStroke(1.1.dp, palette.borderSubtle),
                            shadowElevation = 3.dp,
                            modifier = Modifier
                                .width(228.dp)
                                .clip(RoundedCornerShape(22.dp))
                                .clickable { onOpenCorner(corner) }
                                .testTag("community_corner_${corner.id}"),
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = corner.displayName,
                                        fontFamily = CozyDisplayFont,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        color = palette.primaryInk,
                                    )
                                    if (corner.isVerifiedFounder) {
                                        Spacer(modifier = Modifier.width(5.dp))
                                        VerifiedFounderBadge(size = 16.dp)
                                    }
                                }
                                Text(
                                    text = "${corner.handle} · ${corner.mood}",
                                    fontFamily = CozyEditorialFont,
                                    fontStyle = FontStyle.Italic,
                                    fontSize = 13.sp,
                                    color = palette.secondaryAccent,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .size(width = 44.dp, height = 60.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(palette.accentPrimary),
                                    ) {
                                        if (corner.bookCoverUrl.isNotBlank()) {
                                            AsyncImage(
                                                model = corner.bookCoverUrl,
                                                contentDescription = corner.favoriteBook,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(60.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(palette.accentSecondary),
                                    ) {
                                        if (corner.albumCoverUrl.isNotBlank()) {
                                            AsyncImage(
                                                model = corner.albumCoverUrl,
                                                contentDescription = corner.spinningAlbum,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = "Reading ${corner.favoriteBook}",
                                    fontFamily = CozySansFont,
                                    fontSize = 11.5.sp,
                                    color = palette.primaryInk,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Featured Books Discovery Strip (real covers from Google Books)
        if (exploreBooks.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Cozy Book Picks",
                        fontFamily = CozyDisplayFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 19.sp,
                        color = palette.primaryInk,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        exploreBooks.forEach { book ->
                            Surface(
                                color = palette.surfaceCard,
                                shape = RoundedCornerShape(18.dp),
                                border = BorderStroke(1.dp, palette.borderSubtle),
                                modifier = Modifier.width(126.dp),
                            ) {
                                Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(140.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(palette.accentPrimary),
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
                                    Text(
                                        text = book.title,
                                        fontFamily = CozyDisplayFont,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = palette.primaryInk,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Surface(
                                        color = palette.primaryInk,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { onAddBook(book, ShelfDivision.WANT_TO_READ) },
                                    ) {
                                        Text(
                                            text = "+ Shelf",
                                            fontFamily = CozySansFont,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp,
                                            color = palette.surfaceCard,
                                            modifier = Modifier.padding(vertical = 6.dp, horizontal = 10.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Featured Albums Discovery Strip (real covers from iTunes)
        if (exploreMusic.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Vinyls & CDs To Spin",
                        fontFamily = CozyDisplayFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 19.sp,
                        color = palette.primaryInk,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        exploreMusic.forEach { album ->
                            Surface(
                                color = palette.surfaceCard,
                                shape = RoundedCornerShape(18.dp),
                                border = BorderStroke(1.dp, palette.borderSubtle),
                                modifier = Modifier.width(130.dp),
                            ) {
                                Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(112.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(palette.accentSecondary),
                                    ) {
                                        if (album.coverUrl.isNotBlank()) {
                                            AsyncImage(
                                                model = album.coverUrl,
                                                contentDescription = album.title,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                        }
                                    }
                                    Text(
                                        text = album.title,
                                        fontFamily = CozyDisplayFont,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = palette.primaryInk,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = album.artist,
                                        fontFamily = CozyEditorialFont,
                                        fontStyle = FontStyle.Italic,
                                        fontSize = 12.sp,
                                        color = palette.secondaryAccent,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Surface(
                                            color = palette.primaryInk,
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable { onAddMusic(album, MusicFormat.VINYL, StreamingPlatform.SPOTIFY) },
                                        ) {
                                            Text(
                                                text = "+ Vinyl",
                                                fontFamily = CozySansFont,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 10.sp,
                                                color = palette.surfaceCard,
                                                modifier = Modifier.padding(vertical = 5.dp, horizontal = 6.dp),
                                            )
                                        }
                                        Surface(
                                            color = palette.accentPrimary,
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable { onAddMusic(album, MusicFormat.CD, StreamingPlatform.SPOTIFY) },
                                        ) {
                                            Text(
                                                text = "+ CD",
                                                fontFamily = CozySansFont,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 10.sp,
                                                color = palette.primaryInk,
                                                modifier = Modifier.padding(vertical = 5.dp, horizontal = 6.dp),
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

        // Community 'Wall of Thoughts' Sticky-Note Pinboard at the bottom of Explore
        item {
            Surface(
                color = palette.surfaceCard,
                shape = RoundedCornerShape(28.dp),
                border = BorderStroke(1.2.dp, palette.borderSubtle),
                shadowElevation = 4.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.PushPin,
                            contentDescription = null,
                            tint = palette.secondaryAccent,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = strings.wallOfThoughtsTitle,
                            fontFamily = CozyDisplayFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 22.sp,
                            color = palette.primaryInk,
                        )
                    }
                    Text(
                        text = strings.wallOfThoughtsSubtitle,
                        fontFamily = CozyEditorialFont,
                        fontStyle = FontStyle.Italic,
                        fontSize = 15.sp,
                        color = palette.secondaryAccent,
                    )

                    // Composer for pinning a new Pantone sticky note
                    OutlinedTextField(
                        value = thoughtDraft,
                        onValueChange = { thoughtDraft = it },
                        placeholder = {
                            Text("Write a warm thought, book rec, or app idea...", fontFamily = CozySansFont, fontSize = 13.sp)
                        },
                        minLines = 2,
                        maxLines = 4,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = palette.primaryInk,
                            unfocusedBorderColor = palette.borderSubtle,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("wall_thought_input"),
                    )

                    // Sticky-note color palette picker
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StickyNoteColors.forEachIndexed { idx, color ->
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(color)
                                        .border(
                                            width = if (selectedNoteColor == idx) 2.5.dp else 1.dp,
                                            color = if (selectedNoteColor == idx) palette.primaryInk else palette.borderSubtle,
                                            shape = CircleShape,
                                        )
                                        .clickable { selectedNoteColor = idx },
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = postAnonymously,
                                onCheckedChange = { postAnonymously = it },
                                colors = CheckboxDefaults.colors(checkedColor = palette.primaryInk),
                            )
                            Text(
                                text = "Anonymous",
                                fontFamily = CozySansFont,
                                fontSize = 12.sp,
                                color = palette.primaryInk,
                            )
                        }
                    }

                    Button(
                        onClick = {
                            if (thoughtDraft.isNotBlank()) {
                                onPinThought(thoughtDraft, postAnonymously, selectedNoteColor)
                                thoughtDraft = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.primaryInk,
                            contentColor = palette.surfaceCard,
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("wall_pin_note_button"),
                    ) {
                        Text(
                            text = strings.pinNote,
                            fontFamily = CozyDisplayFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                        )
                    }
                }
            }
        }

        // Pinned Sticky Notes Grid
        items(thoughts, key = { it.id }) { note ->
            val noteColor = StickyNoteColors[note.colorIndex.mod(StickyNoteColors.size)]
            val tilt = if (note.id.hashCode() % 2 == 0) -1.2f else 1.1f
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp)
                    .rotate(tilt),
                contentAlignment = Alignment.TopCenter,
            ) {
                Surface(
                    color = noteColor,
                    shape = RoundedCornerShape(18.dp),
                    shadowElevation = 5.dp,
                    border = BorderStroke(1.dp, palette.primaryInk.copy(alpha = 0.14f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = note.message,
                            fontFamily = CozySansFont,
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                            color = palette.primaryInk,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = if (note.isAnonymous) "Anonymous" else "${note.authorName} (${note.authorHandle})",
                                    fontFamily = CozyEditorialFont,
                                    fontStyle = FontStyle.Italic,
                                    fontSize = 14.sp,
                                    color = palette.secondaryAccent,
                                )
                                if (note.isVerifiedFounder) {
                                    Spacer(modifier = Modifier.width(5.dp))
                                    VerifiedFounderBadge(size = 15.dp)
                                }
                            }
                            Surface(
                                color = palette.surfaceCard.copy(alpha = 0.72f),
                                shape = RoundedCornerShape(50),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable { onLikeThought(note.id) },
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Favorite,
                                        contentDescription = "Like note",
                                        tint = palette.secondaryAccent,
                                        modifier = Modifier.size(13.dp),
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "${note.likes}",
                                        fontFamily = CozySansFont,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = palette.primaryInk,
                                    )
                                }
                            }
                        }
                    }
                }
                // Washi tape strip
                Box(
                    modifier = Modifier
                        .width(64.dp)
                        .height(16.dp)
                        .offset(y = 0.dp)
                        .background(palette.washiTape, RoundedCornerShape(3.dp)),
                )
            }
        }
    }
}

@Composable
private fun DiscoveryBookCard(
    book: SearchBookResult,
    onAdd: () -> Unit,
) {
    val palette = LocalCozyPalette.current
    Surface(
        color = palette.surfaceCard,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(width = 48.dp, height = 68.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(palette.accentPrimary),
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
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = book.title,
                    fontFamily = CozyDisplayFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = palette.primaryInk,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${book.author} · ${book.releaseYear}",
                    fontFamily = CozyEditorialFont,
                    fontStyle = FontStyle.Italic,
                    fontSize = 13.sp,
                    color = palette.secondaryAccent,
                )
            }
            Surface(
                color = palette.primaryInk,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onAdd),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, tint = palette.surfaceCard, modifier = Modifier.size(16.dp))
                    Text("Shelf", fontFamily = CozySansFont, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = palette.surfaceCard)
                }
            }
        }
    }
}

@Composable
private fun DiscoveryMusicCard(
    music: SearchMusicResult,
    onAddVinyl: () -> Unit,
    onAddCd: () -> Unit,
) {
    val palette = LocalCozyPalette.current
    Surface(
        color = palette.surfaceCard,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.accentSecondary),
            ) {
                if (music.coverUrl.isNotBlank()) {
                    AsyncImage(
                        model = music.coverUrl,
                        contentDescription = music.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = music.title,
                    fontFamily = CozyDisplayFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = palette.primaryInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = music.artist,
                    fontFamily = CozyEditorialFont,
                    fontStyle = FontStyle.Italic,
                    fontSize = 13.sp,
                    color = palette.secondaryAccent,
                    maxLines = 1,
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Surface(
                    color = palette.primaryInk,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onAddVinyl),
                ) {
                    Text(
                        "+ Vinyl",
                        fontFamily = CozySansFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = palette.surfaceCard,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                    )
                }
                Surface(
                    color = palette.accentPrimary,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onAddCd),
                ) {
                    Text(
                        "+ CD",
                        fontFamily = CozySansFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = palette.primaryInk,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }
        }
    }
}
