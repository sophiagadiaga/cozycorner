package com.example.data

import com.example.data.local.CozyDatabase
import com.example.data.local.CozyPreferences
import com.example.data.model.BookEntity
import com.example.data.model.CommunityCorner
import com.example.data.model.MusicFormat
import com.example.data.model.MusicItemEntity
import com.example.data.model.ShelfDivision
import com.example.data.model.StreamingPlatform
import com.example.data.model.ThoughtNoteEntity
import com.example.data.network.CozyNetworkClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.UUID

class CozyRepository(
    private val db: CozyDatabase,
    val preferences: CozyPreferences,
    val network: CozyNetworkClient,
) {
    val booksFlow: Flow<List<BookEntity>> = db.bookDao().observeAllBooks()
    val musicFlow: Flow<List<MusicItemEntity>> = db.musicDao().observeAllMusic()
    val thoughtsFlow: Flow<List<ThoughtNoteEntity>> = db.thoughtDao().observeAllThoughts()

    suspend fun ensureInitialDataSeeded() = withContext(Dispatchers.IO) {
        if (db.thoughtDao().countThoughts() == 0) {
            db.thoughtDao().upsertThoughts(defaultFounderThoughts())
        }
        if (db.musicDao().countMusic() == 0) {
            db.musicDao().upsertMusicList(defaultFounderMusic())
        }
        if (db.bookDao().countBooks() == 0) {
            db.bookDao().upsertBooks(defaultStarterBooks())
        }
    }

    /**
     * Live Hardcover GraphQL Sync for @soooophhhhhhhh (or custom handle).
     * Persists all synced books into Room and updates last sync metadata in DataStore.
     */
    suspend fun syncHardcoverLibrary(token: String, username: String): Result<Int> {
        val result = network.fetchHardcoverBooks(token, username)
        return result.map { fetched ->
            if (fetched.isNotEmpty()) {
                db.bookDao().upsertBooks(fetched)
            }
            preferences.recordHardcoverSync(fetched.size, System.currentTimeMillis())
            fetched.size
        }
    }

    fun shouldRunMidnightSync(lastSyncMillis: Long): Boolean {
        if (lastSyncMillis == 0L) return true
        val last = Calendar.getInstance().apply { timeInMillis = lastSyncMillis }
        val now = Calendar.getInstance()
        return last.get(Calendar.YEAR) != now.get(Calendar.YEAR) ||
            last.get(Calendar.DAY_OF_YEAR) != now.get(Calendar.DAY_OF_YEAR)
    }

    /**
     * Automatically fetches real official album artwork & audio previews for any music item
     * missing cover art or preview stream, and real book covers for any book missing cover art.
     */
    suspend fun enrichMissingCovers() = withContext(Dispatchers.IO) {
        coroutineScope {
            val musicNeedingArt = db.musicDao().getAllMusicOnce()
                .filter { it.coverUrl.isBlank() || it.previewUrl.isBlank() }
            musicNeedingArt.map { item ->
                async {
                    val hit = network.searchMusic("${item.title} ${item.artist}", limit = 1).firstOrNull()
                    if (hit != null) {
                        db.musicDao().upsertMusic(
                            item.copy(
                                coverUrl = item.coverUrl.ifBlank { hit.coverUrl },
                                previewUrl = item.previewUrl.ifBlank { hit.previewUrl },
                                durationMs = if (hit.durationMs > 0) hit.durationMs else item.durationMs,
                            ),
                        )
                    }
                }
            }.awaitAll()

            val booksNeedingArt = db.bookDao().getAllBooksOnce()
                .filter { it.coverUrl.isBlank() }
                .take(10)
            booksNeedingArt.map { book ->
                async {
                    val cover = network.fetchBestBookCover(book.title, book.author)
                    if (cover.isNotBlank()) {
                        db.bookDao().upsertBook(book.copy(coverUrl = cover))
                    }
                }
            }.awaitAll()
        }
    }

    suspend fun upsertBook(book: BookEntity) = db.bookDao().upsertBook(book)
    suspend fun deleteBook(id: String) = db.bookDao().deleteBook(id)
    suspend fun upsertMusic(item: MusicItemEntity) = db.musicDao().upsertMusic(item)
    suspend fun deleteMusic(id: String) = db.musicDao().deleteMusic(id)

    suspend fun pinThoughtNote(
        message: String,
        authorName: String,
        authorHandle: String,
        isAnonymous: Boolean,
        isVerifiedFounder: Boolean,
        colorIndex: Int,
    ) {
        val note = ThoughtNoteEntity(
            id = "thought_${UUID.randomUUID()}",
            authorName = if (isAnonymous) "Anonymous Reader" else authorName,
            authorHandle = if (isAnonymous) "@cozyguest" else authorHandle,
            isAnonymous = isAnonymous,
            isVerifiedFounder = !isAnonymous && isVerifiedFounder,
            message = message.trim(),
            colorIndex = colorIndex,
            likes = 1,
            createdAt = System.currentTimeMillis(),
        )
        db.thoughtDao().upsertThought(note)
    }

    suspend fun likeThought(id: String) = db.thoughtDao().likeThought(id)

    suspend fun exportLibraryCsv(): String = withContext(Dispatchers.IO) {
        val books = db.bookDao().getAllBooksOnce()
        val music = db.musicDao().getAllMusicOnce()
        buildString {
            appendLine("type,title,creator,division_or_format,rating,review,cover_url")
            books.forEach { b ->
                appendLine(
                    listOf(
                        "BOOK",
                        b.title,
                        b.author,
                        b.divisionKey,
                        b.rating.toString(),
                        b.review,
                        b.coverUrl,
                    ).joinToString(",") { escapeCsv(it) },
                )
            }
            music.forEach { m ->
                appendLine(
                    listOf(
                        "MUSIC",
                        m.title,
                        m.artist,
                        m.formatKey,
                        m.rating.toString(),
                        m.review,
                        m.coverUrl,
                    ).joinToString(",") { escapeCsv(it) },
                )
            }
        }
    }

    fun parseLibraryCsv(csvText: String): Pair<List<BookEntity>, List<MusicItemEntity>> {
        val books = mutableListOf<BookEntity>()
        val music = mutableListOf<MusicItemEntity>()
        val lines = csvText.lineSequence().drop(1).filter { it.isNotBlank() }
        for (line in lines) {
            val cols = parseCsvLine(line)
            if (cols.size < 4) continue
            val type = cols[0].uppercase()
            val title = cols[1].trim()
            val creator = cols[2].trim()
            val sub = cols[3].trim()
            val rating = cols.getOrNull(4)?.toFloatOrNull() ?: 0f
            val review = cols.getOrNull(5).orEmpty()
            val cover = cols.getOrNull(6).orEmpty()
            val csvSpineHex = cols.getOrNull(7)?.trim().orEmpty()
            val csvTextHex = cols.getOrNull(8)?.trim().orEmpty()
            if (title.isBlank()) continue
            if (type == "BOOK") {
                val parsedSpine = parseCsvHexArgb(csvSpineHex)
                val parsedText = parseCsvHexArgb(csvTextHex)
                books.add(
                    BookEntity(
                        id = "csv_b_${UUID.randomUUID().toString().replace("-", "")}",
                        title = title,
                        author = creator.ifBlank { "Unknown Author" },
                        coverUrl = cover,
                        divisionKey = ShelfDivision.fromKey(sub).key,
                        isFavorite = rating >= 4.5f,
                        rating = rating,
                        review = review,
                        spineColorArgb = parsedSpine ?: CozyNetworkClient.deterministicSpineColor(title),
                        spineTextColorArgb = parsedText ?: 0L,
                        hasCustomSpineStyle = parsedSpine != null || parsedText != null,
                    ),
                )
            } else if (type == "MUSIC") {
                music.add(
                    MusicItemEntity(
                        id = "csv_m_${UUID.randomUUID().toString().replace("-", "")}",
                        title = title,
                        artist = creator.ifBlank { "Unknown Artist" },
                        coverUrl = cover,
                        formatKey = MusicFormat.fromKey(sub).key,
                        rating = rating,
                        review = review,
                        accentColorArgb = CozyNetworkClient.deterministicSpineColor(title),
                    ),
                )
            }
        }
        return books to music
    }

    private fun parseCsvHexArgb(hex: String): Long? {
        val clean = hex.removePrefix("#").trim()
        if (clean.length != 6) return null
        val rgb = clean.toLongOrNull(16) ?: return null
        return 0xFF000000L or rgb
    }

    private fun formatCsvHex(argb: Long): String =
        if (argb == 0L) "" else String.format("#%06X", argb and 0xFFFFFFL)

    fun exportCsvFromLists(books: List<BookEntity>, music: List<MusicItemEntity>): String = buildString {
        appendLine("type,title,creator,division_or_format,rating,review,cover_url,spine_color_hex,spine_text_color_hex")
        books.forEach { b ->
            appendLine(
                listOf(
                    "BOOK",
                    b.title,
                    b.author,
                    b.divisionKey,
                    b.rating.toString(),
                    b.review,
                    b.coverUrl,
                    if (b.hasCustomSpineStyle) formatCsvHex(b.spineColorArgb) else "",
                    formatCsvHex(b.spineTextColorArgb),
                ).joinToString(",") { escapeCsv(it) },
            )
        }
        music.forEach { m ->
            appendLine(
                listOf(
                    "MUSIC",
                    m.title,
                    m.artist,
                    m.formatKey,
                    m.rating.toString(),
                    m.review,
                    m.coverUrl,
                    "",
                    "",
                ).joinToString(",") { escapeCsv(it) },
            )
        }
    }

    suspend fun importLibraryCsv(csvText: String): Int = withContext(Dispatchers.IO) {
        val (books, music) = parseLibraryCsv(csvText)
        books.forEach { db.bookDao().upsertBook(it) }
        music.forEach { db.musicDao().upsertMusic(it) }
        books.size + music.size
    }

    private fun escapeCsv(value: String): String {
        val clean = value.replace("\n", " ").replace("\r", " ")
        return if (clean.contains(",") || clean.contains("\"")) {
            "\"${clean.replace("\"", "\"\"")}\""
        } else {
            clean
        }
    }

    private fun parseCsvLine(line: String): List<String> {
        val result = mutableListOf<String>()
        val sb = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val c = line[i]
            if (c == '"') {
                if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                    sb.append('"')
                    i++
                } else {
                    inQuotes = !inQuotes
                }
            } else if (c == ',' && !inQuotes) {
                result.add(sb.toString())
                sb.clear()
            } else {
                sb.append(c)
            }
            i++
        }
        result.add(sb.toString())
        return result
    }

    fun featuredCommunityCorners(): List<CommunityCorner> = listOf(
        CommunityCorner(
            id = "corner_founder",
            displayName = "sthar reid",
            handle = "@soooophhhhhhhh",
            isVerifiedFounder = true,
            mood = "Matcha & Vinyl",
            favoriteBook = "The Secret History",
            spinningAlbum = "Bewitched · Laufey",
            bookCoverUrl = "https://books.google.com/books/content?id=7yJ6DwAAQBAJ&printsec=frontcover&img=1&zoom=1",
            albumCoverUrl = "",
            themePreviewIndex = 0,
        ),
        CommunityCorner(
            id = "corner_clara",
            displayName = "clara moons",
            handle = "@claramoonlit",
            isVerifiedFounder = false,
            mood = "Sunday Reading",
            favoriteBook = "Piranesi",
            spinningAlbum = "Charm · Clairo",
            bookCoverUrl = "",
            albumCoverUrl = "",
            themePreviewIndex = 1,
        ),
        CommunityCorner(
            id = "corner_mateo",
            displayName = "mateo & tapes",
            handle = "@mateovinyls",
            isVerifiedFounder = false,
            mood = "Rooibos Hour",
            favoriteBook = "Norwegian Wood",
            spinningAlbum = "Blonde · Frank Ocean",
            bookCoverUrl = "",
            albumCoverUrl = "",
            themePreviewIndex = 2,
        ),
    )

    fun defaultStarterBooks(): List<BookEntity> = listOf(
        BookEntity(
            id = "seed_book_1",
            title = "The Secret History",
            author = "Donna Tartt",
            divisionKey = ShelfDivision.CURRENTLY_READING.key,
            isFavorite = true,
            rating = 5.0f,
            review = "Atmospheric autumn academia perfection — pairs best with rainy afternoons and warm chai.",
            pages = 559,
            releaseYear = 1992,
            tags = "Dark Academia, Classic",
            spineColorArgb = 0xFF6B8A7AL,
        ),
        BookEntity(
            id = "seed_book_2",
            title = "Before the Coffee Gets Cold",
            author = "Toshikazu Kawaguchi",
            divisionKey = ShelfDivision.CURRENTLY_READING.key,
            isFavorite = true,
            rating = 4.5f,
            review = "Tender, cozy time travel inside a tiny Tokyo café.",
            pages = 213,
            releaseYear = 2015,
            tags = "Cozy Fiction, Japanese Lit",
            spineColorArgb = 0xFFD69B84L,
        ),
        BookEntity(
            id = "seed_book_3",
            title = "Piranesi",
            author = "Susanna Clarke",
            divisionKey = ShelfDivision.READ.key,
            isFavorite = true,
            rating = 5.0f,
            review = "Dreamlike labyrinths and statues filled with ocean tides.",
            pages = 272,
            releaseYear = 2020,
            tags = "Fantasy, Mystery",
            spineColorArgb = 0xFFB7A7C5L,
        ),
        BookEntity(
            id = "seed_book_4",
            title = "Crying in H Mart",
            author = "Michelle Zauner",
            divisionKey = ShelfDivision.READ.key,
            isFavorite = true,
            rating = 4.8f,
            review = "Heart-wrenching love letter to food, indie music, and memory.",
            pages = 256,
            releaseYear = 2021,
            tags = "Memoir, Music",
            spineColorArgb = 0xFFEFC8D2L,
        ),
        BookEntity(
            id = "seed_book_5",
            title = "Days at the Morisaki Bookshop",
            author = "Satoshi Yagisawa",
            divisionKey = ShelfDivision.WANT_TO_READ.key,
            isWishlist = true,
            rating = 0f,
            pages = 160,
            releaseYear = 2023,
            tags = "Cozy, Bookshops",
            spineColorArgb = 0xFFE8C677L,
        ),
        BookEntity(
            id = "seed_book_6",
            title = "Normal People",
            author = "Sally Rooney",
            divisionKey = ShelfDivision.WANT_TO_READ.key,
            isWishlist = true,
            rating = 0f,
            pages = 273,
            releaseYear = 2018,
            tags = "Contemporary, Literary",
            spineColorArgb = 0xFFB7CEB2L,
        ),
        BookEntity(
            id = "seed_book_7",
            title = "The Bell Jar",
            author = "Sylvia Plath",
            divisionKey = ShelfDivision.DID_NOT_FINISH.key,
            rating = 3.0f,
            review = "Saving for a brighter spring week.",
            pages = 244,
            releaseYear = 1963,
            tags = "Classic",
            spineColorArgb = 0xFFD06431L,
        ),
    )

    fun defaultFounderMusic(): List<MusicItemEntity> = listOf(
        MusicItemEntity(
            id = "seed_music_1",
            title = "From The Start",
            artist = "Laufey",
            album = "Bewitched",
            formatKey = MusicFormat.VINYL.key,
            platformKey = StreamingPlatform.SPOTIFY.key,
            externalUrl = "https://open.spotify.com/track/43iIQbw5hx986dUEZbr3eN",
            durationMs = 169_000L,
            rating = 5.0f,
            review = "Bossa nova daydreaming while turning pages on Sunday.",
            accentColorArgb = 0xFFB7CEB2L,
            isPinnedToHome = true,
        ),
        MusicItemEntity(
            id = "seed_music_2",
            title = "Sexy to Someone",
            artist = "Clairo",
            album = "Charm",
            formatKey = MusicFormat.CD.key,
            platformKey = StreamingPlatform.APPLE_MUSIC.key,
            externalUrl = "",
            durationMs = 207_000L,
            rating = 4.9f,
            review = "Warm analog keys that feel like a sunlit bedroom.",
            accentColorArgb = 0xFFEFC8D2L,
            isPinnedToHome = true,
        ),
        MusicItemEntity(
            id = "seed_music_3",
            title = "Pink + White",
            artist = "Frank Ocean",
            album = "Blonde",
            formatKey = MusicFormat.VINYL.key,
            platformKey = StreamingPlatform.SPOTIFY.key,
            externalUrl = "https://open.spotify.com/track/3xKsf9qdS1CyvXSMEid6g8",
            durationMs = 184_000L,
            rating = 5.0f,
            review = "Essential vinyl spin for golden hour journaling.",
            accentColorArgb = 0xFFE8C677L,
            isPinnedToHome = true,
        ),
        MusicItemEntity(
            id = "seed_music_4",
            title = "Snooze",
            artist = "SZA",
            album = "SOS",
            formatKey = MusicFormat.CD.key,
            platformKey = StreamingPlatform.SPOTIFY.key,
            externalUrl = "https://open.spotify.com/track/24yrJJkmVUMkJHvCaR85BN",
            durationMs = 201_000L,
            rating = 4.8f,
            review = "Best late-night karaoke singalong with headphones on.",
            accentColorArgb = 0xFFB7A7C5L,
            isPinnedToHome = true,
        ),
        MusicItemEntity(
            id = "seed_music_5",
            title = "Glue Song",
            artist = "beabadoobee",
            album = "Glue Song",
            formatKey = MusicFormat.CD.key,
            platformKey = StreamingPlatform.APPLE_MUSIC.key,
            externalUrl = "",
            durationMs = 135_000L,
            rating = 4.7f,
            review = "Sweetest acoustic track on my jewel-case CD rack.",
            accentColorArgb = 0xFFD69B84L,
            isPinnedToHome = false,
        ),
        MusicItemEntity(
            id = "seed_music_6",
            title = "Washing Machine Heart",
            artist = "Mitski",
            album = "Be the Cowboy",
            formatKey = MusicFormat.TRACK.key,
            platformKey = StreamingPlatform.APPLE_MUSIC.key,
            externalUrl = "",
            durationMs = 128_000L,
            rating = 4.9f,
            review = "Always hits in Karaoke mode.",
            accentColorArgb = 0xFFEE7B51L,
            isPinnedToHome = false,
        ),
    )

    private fun defaultFounderThoughts(): List<ThoughtNoteEntity> = listOf(
        ThoughtNoteEntity(
            id = "thought_founder_1",
            authorName = "sthar reid",
            authorHandle = "@soooophhhhhhhh",
            isAnonymous = false,
            isVerifiedFounder = true,
            message = "Welcome to the Wall of Thoughts! Pin your current comfort read, a vinyl you cannot stop spinning, or a feature wish for Cozy Corner.",
            colorIndex = 1,
            likes = 24,
            createdAt = System.currentTimeMillis() - 3600_000L * 5,
        ),
        ThoughtNoteEntity(
            id = "thought_community_2",
            authorName = "clara moons",
            authorHandle = "@claramoonlit",
            isAnonymous = false,
            isVerifiedFounder = false,
            message = "Spinning Laufey on the Peony & Matcha turntable while reading Piranesi has healed my entire week.",
            colorIndex = 2,
            likes = 12,
            createdAt = System.currentTimeMillis() - 3600_000L * 3,
        ),
        ThoughtNoteEntity(
            id = "thought_community_3",
            authorName = "Anonymous Reader",
            authorHandle = "@cozyguest",
            isAnonymous = true,
            isVerifiedFounder = false,
            message = "Finally a place where my books AND my Y2K CDs live on the same shelf! Sending warm tea to everyone here.",
            colorIndex = 0,
            likes = 17,
            createdAt = System.currentTimeMillis() - 3600_000L,
        ),
    )
}
