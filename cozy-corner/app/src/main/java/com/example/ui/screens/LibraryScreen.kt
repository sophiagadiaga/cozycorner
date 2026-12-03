package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewCarousel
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
import androidx.compose.ui.graphics.Color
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
import com.example.data.model.ShelfDivision
import com.example.ui.components.LibrarySteppedBookshelfWindow
import com.example.ui.theme.CozyDisplayFont
import com.example.ui.theme.CozyEditorialFont
import com.example.ui.theme.CozySansFont
import com.example.ui.theme.CozyTextStyles
import com.example.ui.theme.LocalCozyPalette

@Composable
fun LibraryScreen(
    books: List<BookEntity>,
    settings: CozySettingsState,
    selectedDivision: ShelfDivision?,
    showCovers: Boolean,
    strings: CozyStrings,
    onSelectDivision: (ShelfDivision?) -> Unit,
    onToggleCovers: () -> Unit,
    onEditShelf: () -> Unit,
    onAddBook: () -> Unit,
    onBookClick: (BookEntity) -> Unit,
) {
    if (selectedDivision != null) {
        BackHandler { onSelectDivision(null) }
        DedicatedShelfDivisionView(
            division = selectedDivision,
            allBooks = books,
            settings = settings,
            showCovers = showCovers,
            strings = strings,
            onBack = { onSelectDivision(null) },
            onToggleCovers = onToggleCovers,
            onAddBook = onAddBook,
            onBookClick = onBookClick,
        )
    } else {
        GeneralLibraryOverview(
            books = books,
            settings = settings,
            showCovers = showCovers,
            strings = strings,
            onSelectDivision = onSelectDivision,
            onToggleCovers = onToggleCovers,
            onEditShelf = onEditShelf,
            onAddBook = onAddBook,
            onBookClick = onBookClick,
        )
    }
}

@Composable
private fun GeneralLibraryOverview(
    books: List<BookEntity>,
    settings: CozySettingsState,
    showCovers: Boolean,
    strings: CozyStrings,
    onSelectDivision: (ShelfDivision) -> Unit,
    onToggleCovers: () -> Unit,
    onEditShelf: () -> Unit,
    onAddBook: () -> Unit,
    onBookClick: (BookEntity) -> Unit,
) {
    val palette = LocalCozyPalette.current
    var carouselPage by remember { mutableIntStateOf(0) }
    val goalTarget = settings.weeklyBookGoal.coerceAtLeast(1)
    val readCount = books.count { it.division == ShelfDivision.READ }
    val progress = (readCount.coerceAtMost(goalTarget).toFloat() / goalTarget.toFloat()).coerceIn(0.15f, 1f)
    val batchBooks = books.drop(carouselPage * 3).ifEmpty { books }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Top Featured 3D Stepped Bookshelf Card
        item {
            Surface(
                color = palette.surfaceCard,
                shape = RoundedCornerShape(28.dp),
                border = BorderStroke(1.2.dp, palette.borderSubtle),
                shadowElevation = 4.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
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
                            text = strings.seeAllBooks,
                            style = CozyTextStyles.actionLink,
                            color = palette.secondaryAccent,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onSelectDivision(ShelfDivision.READ) }
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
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
                                color = palette.accentSecondary.copy(alpha = 0.7f),
                                shape = RoundedCornerShape(50),
                            ) {
                                Text(
                                    text = "${readCount.coerceAtMost(goalTarget)} / $goalTarget",
                                    fontFamily = CozySansFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = palette.primaryInk,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                                )
                            }
                        }

                        // Toggle 3D Spines vs 3D Front Covers
                        Surface(
                            color = palette.innerShelfBg,
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, palette.borderSubtle),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable(onClick = onToggleCovers)
                                .testTag("library_toggle_cover_mode"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ViewCarousel,
                                    contentDescription = "Toggle spine or cover view",
                                    tint = palette.primaryInk,
                                    modifier = Modifier.size(14.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (showCovers) "Covers" else "Spines",
                                    fontFamily = CozySansFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = palette.primaryInk,
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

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
                            text = "${(progress * 100).toInt()}%",
                            fontFamily = CozySansFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = palette.secondaryAccent,
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { progress },
                        color = palette.secondaryAccent,
                        trackColor = palette.innerShelfBg,
                        strokeCap = StrokeCap.Round,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(50)),
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    // Ascending 3D Stepped Bookshelf Window
                    LibrarySteppedBookshelfWindow(
                        books = batchBooks,
                        showCovers = showCovers,
                        showCandle = settings.showCandleDecor,
                        showFlower = settings.showFlowerDecor,
                        onBookClick = onBookClick,
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    ShelfCarouselIndicator(
                        activePage = carouselPage,
                        totalPages = 5,
                        onSelectPage = { carouselPage = it },
                    )

                    Spacer(modifier = Modifier.height(12.dp))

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
                                .testTag("library_edit_shelf_button"),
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
                            onClick = onAddBook,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.primaryInk,
                                contentColor = palette.surfaceCard,
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .weight(1.15f)
                                .height(48.dp)
                                .testTag("library_add_book_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = strings.addBook,
                                fontFamily = CozyDisplayFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                            )
                        }
                    }
                }
            }
        }

        // Clickable Shelf Divisions / Folders Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, start = 4.dp, end = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Text(
                    text = "Shelf Divisions",
                    fontFamily = CozyDisplayFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    color = palette.primaryInk,
                )
                Text(
                    text = "${books.size} total books",
                    fontFamily = CozyEditorialFont,
                    fontStyle = FontStyle.Italic,
                    fontSize = 14.sp,
                    color = palette.secondaryAccent,
                )
            }
        }

        // 2-Column Tactile Shelf Division Cards (Want to Read, Currently Reading, Read, Favorites, Wishlist, DNF)
        val divisionPairs = ShelfDivision.entries.chunked(2)
        items(divisionPairs) { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                pair.forEach { division ->
                    val divBooks = booksForDivision(books, division)
                    ShelfDivisionCard(
                        division = division,
                        title = divisionLabel(division, strings),
                        books = divBooks,
                        onClick = { onSelectDivision(division) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun ShelfDivisionCard(
    division: ShelfDivision,
    title: String,
    books: List<BookEntity>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalCozyPalette.current
    Surface(
        color = palette.surfaceCard,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.1.dp, palette.borderSubtle),
        shadowElevation = 2.dp,
        modifier = modifier
            .height(126.dp)
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .testTag("shelf_division_${division.key}"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text(
                    text = title,
                    fontFamily = CozyDisplayFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = palette.primaryInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${books.size} ${if (books.size == 1) "book" else "books"} · open shelf →",
                    fontFamily = CozyEditorialFont,
                    fontStyle = FontStyle.Italic,
                    fontSize = 13.sp,
                    color = palette.secondaryAccent,
                )
            }

            // Mini spine color preview row
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.height(32.dp),
            ) {
                val previewColors = if (books.isNotEmpty()) {
                    books.take(6).map { Color(it.spineColorArgb) }
                } else {
                    listOf(palette.accentPrimary, palette.accentSecondary, palette.borderSubtle)
                }
                previewColors.forEachIndexed { idx, color ->
                    Box(
                        modifier = Modifier
                            .width(12.dp)
                            .height((20 + (idx % 3) * 5).dp)
                            .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                            .background(color),
                    )
                }
            }
        }
    }
}

@Composable
private fun DedicatedShelfDivisionView(
    division: ShelfDivision,
    allBooks: List<BookEntity>,
    settings: CozySettingsState,
    showCovers: Boolean,
    strings: CozyStrings,
    onBack: () -> Unit,
    onToggleCovers: () -> Unit,
    onAddBook: () -> Unit,
    onBookClick: (BookEntity) -> Unit,
) {
    val palette = LocalCozyPalette.current
    val divBooks = booksForDivision(allBooks, division)
    val title = divisionLabel(division, strings)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    color = palette.surfaceCard,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable(onClick = onBack)
                        .testTag("division_back_button"),
                ) {
                    Text(
                        text = strings.backToLibrary,
                        fontFamily = CozySansFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = palette.primaryInk,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                    )
                }
                Surface(
                    color = palette.primaryInk,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable(onClick = onAddBook),
                ) {
                    Text(
                        text = "+ ${strings.addBook}",
                        fontFamily = CozySansFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = palette.surfaceCard,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                    )
                }
            }
        }

        // Dedicated 3D Stepped Bookshelf for this exact division
        item {
            Surface(
                color = palette.surfaceCard,
                shape = RoundedCornerShape(28.dp),
                border = BorderStroke(1.2.dp, palette.borderSubtle),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                text = "DEDICATED SHELF",
                                fontFamily = CozySansFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                letterSpacing = 1.4.sp,
                                color = palette.secondaryAccent,
                            )
                            Text(
                                text = title,
                                fontFamily = CozyDisplayFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 24.sp,
                                color = palette.primaryInk,
                            )
                        }
                        Surface(
                            color = palette.innerShelfBg,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable(onClick = onToggleCovers),
                        ) {
                            Text(
                                text = if (showCovers) "3D Covers" else "3D Spines",
                                fontFamily = CozySansFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = palette.primaryInk,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    LibrarySteppedBookshelfWindow(
                        books = divBooks,
                        showCovers = showCovers,
                        showCandle = settings.showCandleDecor,
                        showFlower = settings.showFlowerDecor,
                        onBookClick = onBookClick,
                    )
                }
            }
        }

        if (divBooks.isEmpty()) {
            item {
                Surface(
                    color = palette.surfaceCard,
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = "This shelf is waiting for its first story",
                            fontFamily = CozyDisplayFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = palette.primaryInk,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Tap '+ Add book' to search Google Books with real official covers.",
                            fontFamily = CozyEditorialFont,
                            fontStyle = FontStyle.Italic,
                            fontSize = 14.sp,
                            color = palette.secondaryAccent,
                        )
                    }
                }
            }
        } else {
            items(divBooks, key = { it.id }) { book ->
                BookRowDetailCard(book = book, onClick = { onBookClick(book) })
            }
        }
    }
}

@Composable
fun BookRowDetailCard(
    book: BookEntity,
    onClick: () -> Unit,
) {
    val palette = LocalCozyPalette.current
    Surface(
        color = palette.surfaceCard,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(width = 58.dp, height = 86.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(book.spineColorArgb)),
                contentAlignment = Alignment.Center,
            ) {
                if (book.coverUrl.isNotBlank()) {
                    AsyncImage(
                        model = book.coverUrl,
                        contentDescription = book.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Text(
                        text = book.title.take(2).uppercase(),
                        fontFamily = CozyDisplayFont,
                        fontWeight = FontWeight.Bold,
                        color = palette.primaryInk,
                    )
                }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = book.title,
                    fontFamily = CozyDisplayFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = palette.primaryInk,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${book.author} · ${book.releaseYear}",
                    fontFamily = CozyEditorialFont,
                    fontStyle = FontStyle.Italic,
                    fontSize = 14.sp,
                    color = palette.secondaryAccent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (book.rating > 0f) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        repeat(5) { idx ->
                            Icon(
                                imageVector = Icons.Rounded.Star,
                                contentDescription = null,
                                tint = if (idx < book.rating.toInt()) Color(0xFFE6A532) else palette.borderSubtle,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "${book.rating}",
                            fontFamily = CozySansFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = palette.primaryInk,
                        )
                    }
                }
                if (book.review.isNotBlank()) {
                    Text(
                        text = "\"${book.review}\"",
                        fontFamily = CozySansFont,
                        fontSize = 12.sp,
                        color = palette.mutedInk,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

fun booksForDivision(books: List<BookEntity>, division: ShelfDivision): List<BookEntity> = when (division) {
    ShelfDivision.FAVORITES -> books.filter { it.isFavorite || it.rating >= 4.5f }
    ShelfDivision.WISHLIST -> books.filter { it.isWishlist || it.division == ShelfDivision.WISHLIST }
    else -> books.filter { it.division == division }
}

fun divisionLabel(division: ShelfDivision, strings: CozyStrings): String = when (division) {
    ShelfDivision.WANT_TO_READ -> strings.wantToRead
    ShelfDivision.CURRENTLY_READING -> strings.currentlyReading
    ShelfDivision.READ -> strings.readShelf
    ShelfDivision.FAVORITES -> strings.favorites
    ShelfDivision.WISHLIST -> strings.wishlist
    ShelfDivision.DID_NOT_FINISH -> strings.didNotFinish
}
