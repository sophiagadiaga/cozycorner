package com.example.data.network

import android.util.Base64
import android.util.Log
import com.example.data.model.BookEntity
import com.example.data.model.LyricLine
import com.example.data.model.MusicFormat
import com.example.data.model.MusicItemEntity
import com.example.data.model.SearchBookResult
import com.example.data.model.SearchMusicResult
import com.example.data.model.ShelfDivision
import com.example.data.model.StreamingPlatform
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.math.abs

data class SpotifyTokenResponse(
    val accessToken: String,
    val refreshToken: String,
    val expiresInSeconds: Long,
)

data class SpotifyLibrarySyncResult(
    val items: List<MusicItemEntity>,
    val likedSongsCount: Int,
    val savedAlbumsCount: Int,
    val playlistsCount: Int,
)

data class DirectYouTubeAudioStream(
    val streamUrl: String,
    val durationMs: Long,
    val userAgent: String,
)

class CozyNetworkClient {
    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(18, TimeUnit.SECONDS)
            .build()
    }

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val youtubeBridgeCache = ConcurrentHashMap<String, List<String>>()
    private val directStreamCache = ConcurrentHashMap<String, Pair<DirectYouTubeAudioStream, Long>>()

    /**
     * Live Hardcover GraphQL Sync for @soooophhhhhhhh (or custom username).
     * Automatically strips duplicate "Bearer " prefixes if pasted manually.
     */
    suspend fun fetchHardcoverBooks(
        rawToken: String,
        username: String = "soooophhhhhhhh",
    ): Result<List<BookEntity>> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanToken = rawToken.trim().removePrefix("Bearer ").removePrefix("bearer ").trim()
            if (cleanToken.isBlank()) error("Missing Hardcover API token")

            val query = """
                query GetFounderBooks {
                  users(where: { username: { _eq: "${username.replace("\"", "")}" } }) {
                    id
                    username
                    user_books(order_by: { updated_at: desc }) {
                      id
                      status_id
                      rating
                      review
                      book {
                        id
                        title
                        pages
                        release_year
                        image { url }
                        contributions { author { name } }
                        taggings(limit: 3) { tag { tag } }
                      }
                    }
                  }
                }
            """.trimIndent()

            val bodyJson = JSONObject().put("query", query).toString()
            val request = Request.Builder()
                .url("https://api.hardcover.app/v1/graphql")
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer $cleanToken")
                .header("User-Agent", "CozyCornerAndroid/1.0")
                .post(bodyJson.toRequestBody(jsonMediaType))
                .build()

            client.newCall(request).execute().use { response ->
                val text = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    error("Hardcover HTTP ${response.code}")
                }
                val root = JSONObject(text)
                if (root.has("errors") && !root.isNull("errors")) {
                    val errArr = root.optJSONArray("errors")
                    val msg = errArr?.optJSONObject(0)?.optString("message") ?: "GraphQL error"
                    error(msg)
                }
                val users = root.optJSONObject("data")?.optJSONArray("users") ?: JSONArray()
                val books = mutableListOf<BookEntity>()
                if (users.length() > 0) {
                    val userBooks = users.getJSONObject(0).optJSONArray("user_books") ?: JSONArray()
                    for (i in 0 until userBooks.length()) {
                        val ub = userBooks.getJSONObject(i)
                        val bookObj = ub.optJSONObject("book") ?: continue
                        val bookId = bookObj.optString("id", ub.optString("id", "hc_$i"))
                        val title = bookObj.optString("title", "Untitled")
                        val pages = bookObj.optInt("pages", 280).coerceAtLeast(80)
                        val releaseYear = bookObj.optInt("release_year", 2023)
                        val coverUrl = bookObj.optJSONObject("image")?.optString("url", "")?.let {
                            if (it.startsWith("http://")) it.replaceFirst("http://", "https://") else it
                        }.orEmpty()
                        val contributions = bookObj.optJSONArray("contributions")
                        val author = buildString {
                            if (contributions != null) {
                                for (c in 0 until contributions.length()) {
                                    val name = contributions.optJSONObject(c)
                                        ?.optJSONObject("author")
                                        ?.optString("name", "")
                                        .orEmpty()
                                    if (name.isNotBlank()) {
                                        if (isNotEmpty()) append(", ")
                                        append(name)
                                    }
                                }
                            }
                        }.ifBlank { "Unknown Author" }

                        val taggings = bookObj.optJSONArray("taggings")
                        val tags = buildList {
                            if (taggings != null) {
                                for (t in 0 until taggings.length()) {
                                    val tag = taggings.optJSONObject(t)
                                        ?.optJSONObject("tag")
                                        ?.optString("tag", "")
                                        .orEmpty()
                                    if (tag.isNotBlank()) add(tag)
                                }
                            }
                        }.joinToString(", ")

                        val statusId = ub.optInt("status_id", 1)
                        val rating = if (ub.isNull("rating")) 0f else ub.optDouble("rating", 0.0).toFloat()
                        val review = if (ub.isNull("review")) "" else ub.optString("review", "")
                        val division = ShelfDivision.fromHardcoverStatus(statusId)
                        books.add(
                            BookEntity(
                                id = "hc_$bookId",
                                title = title,
                                author = author,
                                coverUrl = coverUrl,
                                divisionKey = division.key,
                                isFavorite = rating >= 4.5f,
                                isWishlist = division == ShelfDivision.WANT_TO_READ && i % 3 == 0,
                                rating = rating,
                                review = review,
                                pages = pages,
                                releaseYear = releaseYear,
                                tags = tags,
                                spineColorArgb = deterministicSpineColor(title),
                                hardcoverId = bookId,
                                updatedAt = System.currentTimeMillis() - i * 1000L,
                            ),
                        )
                    }
                }
                books
            }
        }.onFailure {
            Log.w("CozyNetwork", "Hardcover sync failed: ${it.message}")
        }
    }

    /**
     * Real Book Search & Official Cover Fetching via Google Books API with Open Library fallback.
     */
    suspend fun searchBooks(query: String): List<SearchBookResult> = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext emptyList()
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        val results = mutableListOf<SearchBookResult>()

        runCatching {
            val url = "https://www.googleapis.com/books/v1/volumes?q=$encoded&maxResults=12"
            val req = Request.Builder().url(url).header("User-Agent", "CozyCornerAndroid/1.0").build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use
                val items = JSONObject(resp.body?.string().orEmpty()).optJSONArray("items") ?: return@use
                for (i in 0 until items.length()) {
                    val item = items.getJSONObject(i)
                    val id = item.optString("id", "gb_$i")
                    val info = item.optJSONObject("volumeInfo") ?: continue
                    val title = info.optString("title", "Untitled")
                    val authorsArr = info.optJSONArray("authors")
                    val author = if (authorsArr != null && authorsArr.length() > 0) {
                        authorsArr.optString(0, "Unknown Author")
                    } else {
                        "Unknown Author"
                    }
                    val imageLinks = info.optJSONObject("imageLinks")
                    var cover = imageLinks?.optString("thumbnail")
                        ?.ifBlank { imageLinks.optString("smallThumbnail") }
                        .orEmpty()
                    if (cover.startsWith("http://")) {
                        cover = cover.replaceFirst("http://", "https://")
                    }
                    val pages = info.optInt("pageCount", 260).coerceAtLeast(80)
                    val published = info.optString("publishedDate", "2023").take(4).toIntOrNull() ?: 2023
                    val catsArr = info.optJSONArray("categories")
                    val cats = if (catsArr != null && catsArr.length() > 0) catsArr.optString(0) else "Fiction"
                    results.add(
                        SearchBookResult(
                            id = "gb_$id",
                            title = title,
                            author = author,
                            coverUrl = cover,
                            pages = pages,
                            releaseYear = published,
                            categories = cats,
                        ),
                    )
                }
            }
        }

        if (results.isEmpty()) {
            runCatching {
                val url = "https://openlibrary.org/search.json?q=$encoded&limit=10"
                val req = Request.Builder().url(url).header("User-Agent", "CozyCornerAndroid/1.0").build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use
                    val docs = JSONObject(resp.body?.string().orEmpty()).optJSONArray("docs") ?: return@use
                    for (i in 0 until docs.length()) {
                        val doc = docs.getJSONObject(i)
                        val title = doc.optString("title", "Untitled")
                        val author = doc.optJSONArray("author_name")?.optString(0) ?: "Unknown Author"
                        val coverId = doc.optInt("cover_i", 0)
                        val coverUrl = if (coverId > 0) "https://covers.openlibrary.org/b/id/$coverId-L.jpg" else ""
                        val year = doc.optInt("first_publish_year", 2022)
                        results.add(
                            SearchBookResult(
                                id = "ol_${doc.optString("key", "$i").replace("/", "_")}",
                                title = title,
                                author = author,
                                coverUrl = coverUrl,
                                pages = 300,
                                releaseYear = year,
                                categories = "Literature",
                            ),
                        )
                    }
                }
            }
        }
        results
    }

    suspend fun fetchBestBookCover(title: String, author: String): String = withContext(Dispatchers.IO) {
        val hits = searchBooks("$title $author")
        hits.firstOrNull { it.coverUrl.isNotBlank() }?.coverUrl ?: ""
    }

    /**
     * Real Music Artwork, Duration & Apple Music URL Fetching via iTunes Search API.
     */
    suspend fun searchMusic(query: String, limit: Int = 12): List<SearchMusicResult> = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext emptyList()
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        val results = mutableListOf<SearchMusicResult>()
        runCatching {
            val url = "https://itunes.apple.com/search?term=$encoded&media=music&entity=song&limit=$limit"
            val req = Request.Builder().url(url).header("User-Agent", "CozyCornerAndroid/1.0").build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use
                val arr = JSONObject(resp.body?.string().orEmpty()).optJSONArray("results") ?: return@use
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val trackId = obj.optLong("trackId", i.toLong())
                    val title = obj.optString("trackName", obj.optString("collectionName", "Untitled"))
                    val artist = obj.optString("artistName", "Unknown Artist")
                    val album = obj.optString("collectionName", title)
                    val art = obj.optString("artworkUrl100", "")
                        .replace("100x100bb", "600x600bb")
                        .replaceFirst("http://", "https://")
                    val preview = obj.optString("previewUrl", "")
                        .replaceFirst("http://", "https://")
                    val duration = obj.optLong("trackTimeMillis", 210_000L).coerceAtLeast(30_000L)
                    val extUrl = obj.optString("trackViewUrl", "")
                    results.add(
                        SearchMusicResult(
                            id = "it_$trackId",
                            title = title,
                            artist = artist,
                            album = album,
                            coverUrl = art,
                            previewUrl = preview,
                            durationMs = duration,
                            externalUrl = extUrl,
                        ),
                    )
                }
            }
        }
        results
    }

    // -------------------------------------------------------------------------
    // SPOTIFY PKCE OAUTH 2.0 + FULL LIBRARY SYNC (LIKED SONGS, ALBUMS, PLAYLISTS)
    // -------------------------------------------------------------------------

    fun generatePkceVerifier(): String {
        val bytes = ByteArray(64)
        SecureRandom().nextBytes(bytes)
        return Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
    }

    fun computePkceChallenge(verifier: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII))
        return Base64.encodeToString(digest, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
    }

    fun buildSpotifyAuthorizeUrl(clientId: String, verifier: String): String {
        val challenge = computePkceChallenge(verifier)
        val redirect = URLEncoder.encode(SPOTIFY_REDIRECT_URI, "UTF-8")
        val scope = URLEncoder.encode(
            "user-library-read playlist-read-private playlist-read-collaborative",
            "UTF-8",
        )
        return "https://accounts.spotify.com/authorize" +
            "?client_id=${URLEncoder.encode(clientId.trim(), "UTF-8")}" +
            "&response_type=code" +
            "&redirect_uri=$redirect" +
            "&code_challenge_method=S256" +
            "&code_challenge=$challenge" +
            "&scope=$scope"
    }

    suspend fun exchangeSpotifyAuthCode(
        clientId: String,
        code: String,
        verifier: String,
    ): Result<SpotifyTokenResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val form = FormBody.Builder()
                .add("client_id", clientId.trim())
                .add("grant_type", "authorization_code")
                .add("code", code)
                .add("redirect_uri", SPOTIFY_REDIRECT_URI)
                .add("code_verifier", verifier)
                .build()
            val req = Request.Builder()
                .url("https://accounts.spotify.com/api/token")
                .post(form)
                .build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val errDesc = runCatching { JSONObject(body).optString("error_description") }.getOrDefault("")
                    error(errDesc.ifBlank { "Spotify token exchange failed (HTTP ${resp.code})" })
                }
                val json = JSONObject(body)
                SpotifyTokenResponse(
                    accessToken = json.optString("access_token"),
                    refreshToken = json.optString("refresh_token"),
                    expiresInSeconds = json.optLong("expires_in", 3600L),
                )
            }
        }
    }

    suspend fun refreshSpotifyAccessToken(
        clientId: String,
        refreshToken: String,
    ): Result<SpotifyTokenResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val form = FormBody.Builder()
                .add("client_id", clientId.trim())
                .add("grant_type", "refresh_token")
                .add("refresh_token", refreshToken)
                .build()
            val req = Request.Builder()
                .url("https://accounts.spotify.com/api/token")
                .post(form)
                .build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error("Spotify refresh failed (HTTP ${resp.code})")
                val json = JSONObject(body)
                SpotifyTokenResponse(
                    accessToken = json.optString("access_token"),
                    refreshToken = json.optString("refresh_token", refreshToken),
                    expiresInSeconds = json.optLong("expires_in", 3600L),
                )
            }
        }
    }

    /**
     * Fetches the user's complete Spotify library:
     * 1. All Liked Songs / Favorites (`GET /v1/me/tracks`, paginated)
     * 2. Saved Albums (`GET /v1/me/albums`)
     * 3. User Playlists (`GET /v1/me/playlists`)
     */
    suspend fun fetchFullSpotifyLibrary(
        accessToken: String,
        maxLikedTracks: Int = 150,
    ): Result<SpotifyLibrarySyncResult> = withContext(Dispatchers.IO) {
        runCatching {
            val allItems = LinkedHashMap<String, MusicItemEntity>()
            var likedCount = 0
            var albumsCount = 0
            var playlistsCount = 0

            // 1. Paginated Liked Songs (/v1/me/tracks)
            var offset = 0
            var hasMore = true
            while (hasMore && likedCount < maxLikedTracks) {
                val req = Request.Builder()
                    .url("https://api.spotify.com/v1/me/tracks?limit=50&offset=$offset")
                    .header("Authorization", "Bearer $accessToken")
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        if (offset == 0) error("Spotify Liked Songs HTTP ${resp.code}")
                        hasMore = false
                        return@use
                    }
                    val root = JSONObject(resp.body?.string().orEmpty())
                    val items = root.optJSONArray("items") ?: JSONArray()
                    for (i in 0 until items.length()) {
                        val trackObj = items.optJSONObject(i)?.optJSONObject("track") ?: continue
                        val entity = parseSpotifyTrackObject(trackObj, MusicFormat.TRACK) ?: continue
                        if (!allItems.containsKey(entity.id)) {
                            allItems[entity.id] = entity
                            likedCount++
                        }
                    }
                    hasMore = !root.isNull("next") && items.length() > 0
                    offset += items.length()
                }
            }

            // 2. Saved Albums (/v1/me/albums) -> Vinyl Collection
            runCatching {
                val req = Request.Builder()
                    .url("https://api.spotify.com/v1/me/albums?limit=30")
                    .header("Authorization", "Bearer $accessToken")
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use
                    val items = JSONObject(resp.body?.string().orEmpty()).optJSONArray("items") ?: return@use
                    for (i in 0 until items.length()) {
                        val album = items.optJSONObject(i)?.optJSONObject("album") ?: continue
                        val id = album.optString("id").ifBlank { continue }
                        val title = album.optString("name", "Untitled Album")
                        val artist = joinSpotifyArtists(album.optJSONArray("artists"))
                        val cover = firstSpotifyImage(album.optJSONArray("images"))
                        val extUrl = album.optJSONObject("external_urls")?.optString("spotify")
                            ?.ifBlank { "https://open.spotify.com/album/$id" }
                            ?: "https://open.spotify.com/album/$id"
                        val entity = MusicItemEntity(
                            id = "sp_alb_$id",
                            title = title.take(140),
                            artist = artist.take(140),
                            album = title.take(140),
                            coverUrl = cover.take(600),
                            previewUrl = "",
                            formatKey = MusicFormat.VINYL.key,
                            platformKey = StreamingPlatform.SPOTIFY.key,
                            externalUrl = extUrl.take(600),
                            durationMs = 210_000L,
                            accentColorArgb = deterministicSpineColor(title),
                            updatedAt = System.currentTimeMillis() - i * 500L,
                        )
                        allItems[entity.id] = entity
                        albumsCount++
                    }
                }
            }

            // 3. User Playlists (/v1/me/playlists) -> CD Collection
            runCatching {
                val req = Request.Builder()
                    .url("https://api.spotify.com/v1/me/playlists?limit=20")
                    .header("Authorization", "Bearer $accessToken")
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use
                    val items = JSONObject(resp.body?.string().orEmpty()).optJSONArray("items") ?: return@use
                    for (i in 0 until items.length()) {
                        val pl = items.optJSONObject(i) ?: continue
                        val id = pl.optString("id").ifBlank { continue }
                        val title = pl.optString("name", "Spotify Playlist")
                        val owner = pl.optJSONObject("owner")?.optString("display_name").orEmpty().ifBlank { "Spotify Playlist" }
                        val cover = firstSpotifyImage(pl.optJSONArray("images"))
                        val extUrl = pl.optJSONObject("external_urls")?.optString("spotify")
                            ?.ifBlank { "https://open.spotify.com/playlist/$id" }
                            ?: "https://open.spotify.com/playlist/$id"
                        val entity = MusicItemEntity(
                            id = "sp_pl_$id",
                            title = title.take(140),
                            artist = owner.take(140),
                            album = "Playlist",
                            coverUrl = cover.take(600),
                            previewUrl = "",
                            formatKey = MusicFormat.CD.key,
                            platformKey = StreamingPlatform.SPOTIFY.key,
                            externalUrl = extUrl.take(600),
                            durationMs = 240_000L,
                            accentColorArgb = deterministicSpineColor(title),
                            updatedAt = System.currentTimeMillis() - i * 500L,
                        )
                        allItems[entity.id] = entity
                        playlistsCount++
                    }
                }
            }

            SpotifyLibrarySyncResult(
                items = allItems.values.toList(),
                likedSongsCount = likedCount,
                savedAlbumsCount = albumsCount,
                playlistsCount = playlistsCount,
            )
        }
    }

    private fun parseSpotifyTrackObject(trackObj: JSONObject, format: MusicFormat): MusicItemEntity? {
        val id = trackObj.optString("id").ifBlank { return null }
        val title = trackObj.optString("name", "Untitled")
        val artist = joinSpotifyArtists(trackObj.optJSONArray("artists"))
        val albumObj = trackObj.optJSONObject("album")
        val albumName = albumObj?.optString("name", title).orEmpty().ifBlank { title }
        val cover = firstSpotifyImage(albumObj?.optJSONArray("images"))
        val duration = trackObj.optLong("duration_ms", 200_000L).coerceIn(30_000L, 3_600_000L)
        val preview = trackObj.optString("preview_url", "").takeIf { it != "null" }.orEmpty()
        val extUrl = trackObj.optJSONObject("external_urls")?.optString("spotify")
            ?.ifBlank { "https://open.spotify.com/track/$id" }
            ?: "https://open.spotify.com/track/$id"
        return MusicItemEntity(
            id = "sp_trk_$id",
            title = title.take(140),
            artist = artist.take(140),
            album = albumName.take(140),
            coverUrl = cover.take(600),
            previewUrl = preview.take(600),
            formatKey = format.key,
            platformKey = StreamingPlatform.SPOTIFY.key,
            externalUrl = extUrl.take(600),
            durationMs = duration,
            accentColorArgb = deterministicSpineColor(title),
        )
    }

    private fun joinSpotifyArtists(arr: JSONArray?): String {
        if (arr == null || arr.length() == 0) return "Spotify Artist"
        return buildList {
            for (i in 0 until arr.length()) {
                val n = arr.optJSONObject(i)?.optString("name").orEmpty()
                if (n.isNotBlank()) add(n)
            }
        }.joinToString(", ").ifBlank { "Spotify Artist" }
    }

    private fun firstSpotifyImage(arr: JSONArray?): String {
        if (arr == null || arr.length() == 0) return ""
        return arr.optJSONObject(0)?.optString("url").orEmpty()
    }

    // -------------------------------------------------------------------------
    // UNIVERSAL MULTI-PLATFORM LINK & PLAYLIST IMPORTER (SPOTIFY / YOUTUBE / APPLE)
    // -------------------------------------------------------------------------

    /**
     * Imports a single track OR an entire album/playlist from Spotify, YouTube / YouTube Music,
     * or Apple Music URLs into full-track playable MusicItemEntity records.
     */
    suspend fun importFromMusicLink(
        rawUrl: String,
        format: MusicFormat,
        spotifyAccessToken: String = "",
    ): Result<List<MusicItemEntity>> = withContext(Dispatchers.IO) {
        runCatching {
            val url = rawUrl.trim()
            if (url.isBlank()) error("Paste a Spotify, YouTube Music, or Apple Music URL")

            when {
                url.contains("spotify.com", ignoreCase = true) || url.startsWith("spotify:", ignoreCase = true) -> {
                    importSpotifyUrlInternal(url, format, spotifyAccessToken)
                }

                url.contains("youtube.com", ignoreCase = true) || url.contains("youtu.be", ignoreCase = true) -> {
                    importYouTubeUrlInternal(url, format)
                }

                url.contains("music.apple.com", ignoreCase = true) -> {
                    importAppleMusicUrlInternal(url, format)
                }

                else -> error("Unsupported URL. Paste a Spotify, YouTube Music, or Apple Music link.")
            }
        }
    }

    private suspend fun importSpotifyUrlInternal(
        url: String,
        format: MusicFormat,
        spotifyAccessToken: String,
    ): List<MusicItemEntity> {
        // If Spotify OAuth token is connected and link is a playlist or album, fetch full tracklist
        val regex = Regex("""open\.spotify\.com/(?:intl-[a-z]{2}/)?(track|album|playlist)/([a-zA-Z0-9]+)""")
        val match = regex.find(url)
        if (match != null && spotifyAccessToken.isNotBlank()) {
            val type = match.groupValues[1]
            val id = match.groupValues[2]
            if (type == "playlist") {
                val tracks = fetchSpotifyPlaylistTracks(spotifyAccessToken, id, format)
                if (tracks.isNotEmpty()) return tracks
            } else if (type == "album") {
                val tracks = fetchSpotifyAlbumTracks(spotifyAccessToken, id, format)
                if (tracks.isNotEmpty()) return tracks
            }
        }

        // Standard Spotify oEmbed import (works for any public track/album/playlist without OAuth)
        val encoded = URLEncoder.encode(url, "UTF-8")
        val req = Request.Builder()
            .url("https://open.spotify.com/oembed?url=$encoded")
            .header("User-Agent", "CozyCornerAndroid/1.0")
            .build()
        return client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("Could not read Spotify link (HTTP ${resp.code})")
            val json = JSONObject(resp.body?.string().orEmpty())
            val title = json.optString("title", "Spotify Selection")
            val thumb = json.optString("thumbnail_url", "")
            val enrichment = searchMusic(title, limit = 1).firstOrNull()
            listOf(
                MusicItemEntity(
                    id = "sp_${abs(url.hashCode())}",
                    title = title.take(140),
                    artist = (enrichment?.artist ?: "Spotify").take(140),
                    album = (enrichment?.album ?: title).take(140),
                    coverUrl = thumb.ifBlank { enrichment?.coverUrl.orEmpty() }.take(600),
                    previewUrl = enrichment?.previewUrl.orEmpty().take(600),
                    formatKey = format.key,
                    platformKey = StreamingPlatform.SPOTIFY.key,
                    externalUrl = url.take(600),
                    durationMs = (enrichment?.durationMs ?: 210_000L).coerceIn(30_000L, 3_600_000L),
                    accentColorArgb = deterministicSpineColor(title),
                ),
            )
        }
    }

    private fun fetchSpotifyPlaylistTracks(
        accessToken: String,
        playlistId: String,
        format: MusicFormat,
    ): List<MusicItemEntity> {
        val list = mutableListOf<MusicItemEntity>()
        runCatching {
            val req = Request.Builder()
                .url("https://api.spotify.com/v1/playlists/$playlistId/tracks?limit=50")
                .header("Authorization", "Bearer $accessToken")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use
                val items = JSONObject(resp.body?.string().orEmpty()).optJSONArray("items") ?: return@use
                for (i in 0 until items.length()) {
                    val tr = items.optJSONObject(i)?.optJSONObject("track") ?: continue
                    parseSpotifyTrackObject(tr, format)?.let(list::add)
                }
            }
        }
        return list
    }

    private fun fetchSpotifyAlbumTracks(
        accessToken: String,
        albumId: String,
        format: MusicFormat,
    ): List<MusicItemEntity> {
        val list = mutableListOf<MusicItemEntity>()
        runCatching {
            val req = Request.Builder()
                .url("https://api.spotify.com/v1/albums/$albumId")
                .header("Authorization", "Bearer $accessToken")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use
                val albumJson = JSONObject(resp.body?.string().orEmpty())
                val albumName = albumJson.optString("name", "Spotify Album")
                val cover = firstSpotifyImage(albumJson.optJSONArray("images"))
                val items = albumJson.optJSONObject("tracks")?.optJSONArray("items") ?: return@use
                for (i in 0 until items.length()) {
                    val tr = items.optJSONObject(i) ?: continue
                    val id = tr.optString("id").ifBlank { continue }
                    val title = tr.optString("name", "Untitled")
                    val artist = joinSpotifyArtists(tr.optJSONArray("artists"))
                    val dur = tr.optLong("duration_ms", 200_000L).coerceIn(30_000L, 3_600_000L)
                    list.add(
                        MusicItemEntity(
                            id = "sp_trk_$id",
                            title = title.take(140),
                            artist = artist.take(140),
                            album = albumName.take(140),
                            coverUrl = cover.take(600),
                            previewUrl = tr.optString("preview_url", "").takeIf { it != "null" }.orEmpty().take(600),
                            formatKey = format.key,
                            platformKey = StreamingPlatform.SPOTIFY.key,
                            externalUrl = "https://open.spotify.com/track/$id",
                            durationMs = dur,
                            accentColorArgb = deterministicSpineColor(title),
                        ),
                    )
                }
            }
        }
        return list
    }

    private suspend fun importYouTubeUrlInternal(
        url: String,
        format: MusicFormat,
    ): List<MusicItemEntity> {
        // 1. Check for YouTube / YouTube Music Playlist (?list=...) via official public Atom feed
        val listIdMatch = Regex("""[?&]list=([a-zA-Z0-9_-]+)""").find(url)
        val hasVideoId = Regex("""(?:watch\?v=|youtu\.be/|shorts/)([a-zA-Z0-9_-]{11})""").containsMatchIn(url)
        if (listIdMatch != null && !hasVideoId) {
            val playlistId = listIdMatch.groupValues[1]
            val feedReq = Request.Builder()
                .url("https://www.youtube.com/feeds/videos.xml?playlist_id=$playlistId")
                .header("User-Agent", "CozyCornerAndroid/1.0")
                .build()
            val playlistTracks = runCatching {
                client.newCall(feedReq).execute().use { resp ->
                    if (!resp.isSuccessful) return@use emptyList()
                    val xml = resp.body?.string().orEmpty()
                    val entryRegex = Regex("""<entry>(.*?)</entry>""", RegexOption.DOT_MATCHES_ALL)
                    val videoIdRegex = Regex("""<yt:videoId>([^<]+)</yt:videoId>""")
                    val titleRegex = Regex("""<title>([^<]+)</title>""")
                    val authorRegex = Regex("""<author>\s*<name>([^<]+)</name>""", RegexOption.DOT_MATCHES_ALL)
                    entryRegex.findAll(xml).take(40).mapNotNull { entry ->
                        val body = entry.groupValues[1]
                        val vid = videoIdRegex.find(body)?.groupValues?.get(1)?.trim() ?: return@mapNotNull null
                        val rawTitle = decodeXmlEntities(titleRegex.find(body)?.groupValues?.get(1)?.trim().orEmpty())
                        val rawAuthor = decodeXmlEntities(authorRegex.find(body)?.groupValues?.get(1)?.trim().orEmpty())
                        val (parsedArtist, parsedTitle) = splitYouTubeArtistTitle(rawTitle, rawAuthor)
                        MusicItemEntity(
                            id = "yt_$vid",
                            title = parsedTitle.take(140),
                            artist = parsedArtist.take(140),
                            album = "YouTube Music",
                            coverUrl = "https://i.ytimg.com/vi/$vid/hqdefault.jpg",
                            previewUrl = "",
                            formatKey = format.key,
                            platformKey = StreamingPlatform.YOUTUBE_MUSIC.key,
                            externalUrl = "https://www.youtube.com/watch?v=$vid",
                            durationMs = 210_000L,
                            accentColorArgb = deterministicSpineColor(parsedTitle),
                        )
                    }.toList()
                }
            }.getOrDefault(emptyList())
            if (playlistTracks.isNotEmpty()) return playlistTracks
        }

        // 2. Single YouTube / YouTube Music Track via YouTube oEmbed
        val normalized = url.replace("music.youtube.com", "www.youtube.com", ignoreCase = true)
        val encoded = URLEncoder.encode(normalized, "UTF-8")
        val req = Request.Builder()
            .url("https://www.youtube.com/oembed?url=$encoded&format=json")
            .header("User-Agent", "CozyCornerAndroid/1.0")
            .build()
        return client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("Could not read YouTube link (HTTP ${resp.code})")
            val json = JSONObject(resp.body?.string().orEmpty())
            val rawTitle = json.optString("title", "YouTube Track")
            val rawAuthor = json.optString("author_name", "YouTube Music")
            val thumb = json.optString("thumbnail_url", "")
            val (artist, title) = splitYouTubeArtistTitle(rawTitle, rawAuthor)
            val enrichment = searchMusic("$title $artist", limit = 1).firstOrNull()
            val vidMatch = Regex("""(?:watch\?v=|youtu\.be/|shorts/)([a-zA-Z0-9_-]{11})""").find(normalized)
            val id = vidMatch?.groupValues?.get(1)?.let { "yt_$it" } ?: "yt_${abs(url.hashCode())}"
            listOf(
                MusicItemEntity(
                    id = id,
                    title = title.take(140),
                    artist = artist.take(140),
                    album = (enrichment?.album ?: "YouTube Music").take(140),
                    coverUrl = (enrichment?.coverUrl?.ifBlank { thumb } ?: thumb).take(600),
                    previewUrl = enrichment?.previewUrl.orEmpty().take(600),
                    formatKey = format.key,
                    platformKey = StreamingPlatform.YOUTUBE_MUSIC.key,
                    externalUrl = normalized.take(600),
                    durationMs = (enrichment?.durationMs ?: 210_000L).coerceIn(30_000L, 3_600_000L),
                    accentColorArgb = deterministicSpineColor(title),
                ),
            )
        }
    }

    private suspend fun importAppleMusicUrlInternal(
        url: String,
        format: MusicFormat,
    ): List<MusicItemEntity> {
        val songIdMatch = Regex("""[?&]i=(\d+)""").find(url)
        val albumIdMatch = Regex("""/(\d+)(?:\?|$)""").find(url)
        val lookupId = songIdMatch?.groupValues?.get(1) ?: albumIdMatch?.groupValues?.get(1)
            ?: error("Could not find track or album ID in Apple Music link")

        val lookupUrl = if (songIdMatch != null) {
            "https://itunes.apple.com/lookup?id=$lookupId"
        } else {
            "https://itunes.apple.com/lookup?id=$lookupId&entity=song"
        }

        val req = Request.Builder()
            .url(lookupUrl)
            .header("User-Agent", "CozyCornerAndroid/1.0")
            .build()
        return client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("Apple Music lookup failed (HTTP ${resp.code})")
            val arr = JSONObject(resp.body?.string().orEmpty()).optJSONArray("results") ?: JSONArray()
            val imported = mutableListOf<MusicItemEntity>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                if (obj.optString("wrapperType") != "track") continue
                val trackId = obj.optLong("trackId", i.toLong())
                val title = obj.optString("trackName", "Apple Music Track")
                val artist = obj.optString("artistName", "Unknown Artist")
                val album = obj.optString("collectionName", title)
                val art = obj.optString("artworkUrl100", "")
                    .replace("100x100bb", "600x600bb")
                    .replaceFirst("http://", "https://")
                val preview = obj.optString("previewUrl", "")
                    .replaceFirst("http://", "https://")
                val duration = obj.optLong("trackTimeMillis", 210_000L).coerceIn(30_000L, 3_600_000L)
                val trackUrl = obj.optString("trackViewUrl", url).ifBlank { url }
                imported.add(
                    MusicItemEntity(
                        id = "am_$trackId",
                        title = title.take(140),
                        artist = artist.take(140),
                        album = album.take(140),
                        coverUrl = art.take(600),
                        previewUrl = preview.take(600),
                        formatKey = format.key,
                        platformKey = StreamingPlatform.APPLE_MUSIC.key,
                        externalUrl = trackUrl.take(600),
                        durationMs = duration,
                        accentColorArgb = deterministicSpineColor(title),
                    ),
                )
            }
            if (imported.isEmpty()) error("No songs found at that Apple Music link")
            imported.take(30)
        }
    }

    private fun splitYouTubeArtistTitle(rawTitle: String, rawAuthor: String): Pair<String, String> {
        val cleaned = cleanTrackTitle(rawTitle)
        val cleanAuthor = rawAuthor.removeSuffix(" - Topic").trim().ifBlank { "YouTube Music" }
        val dashIdx = cleaned.indexOf(" - ")
        return if (dashIdx in 2..(cleaned.length - 4)) {
            val a = cleaned.substring(0, dashIdx).trim()
            val t = cleaned.substring(dashIdx + 3).trim()
            a to t
        } else {
            cleanAuthor to cleaned
        }
    }

    private fun cleanTrackTitle(raw: String): String = raw
        .replace(Regex("""\s*[\(\[](?:Official\s*(?:Music\s*)?Video|Official\s*Audio|Official\s*Lyric\s*Video|Lyric\s*Video|Lyrics|HD|4K|Audio|Visualizer|Remastered(?:\s*\d{4})?)[\)\]]""", RegexOption.IGNORE_CASE), "")
        .replace(Regex("""\s+"""), " ")
        .trim()

    private fun decodeXmlEntities(input: String): String = input
        .replace("&amp;", "&")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&lt;", "<")
        .replace("&gt;", ">")

    /**
     * Real-Time Rhythm-Synced Lyrics via free LRCLIB API (https://lrclib.net/api/get & /api/search).
     * Passes album & exact duration (seconds) so timestamps match the exact full-length song recording.
     */
    suspend fun fetchSyncedLyrics(
        artist: String,
        track: String,
        album: String = "",
        durationMs: Long = 0L,
    ): List<LyricLine> = withContext(Dispatchers.IO) {
        val cleanTrack = cleanTrackTitle(track).replace(Regex("""\s*\(feat\..*?\)""", RegexOption.IGNORE_CASE), "").trim()
        val cleanArtist = artist.substringBefore(",").substringBefore("·").trim()
        val encArtist = URLEncoder.encode(cleanArtist, "UTF-8")
        val encTrack = URLEncoder.encode(cleanTrack, "UTF-8")
        val durationSec = if (durationMs > 35_000L) (durationMs / 1000L) else 0L

        // 1. Direct precision match via /api/get (with album & duration when known)
        val directUrl = buildString {
            append("https://lrclib.net/api/get?artist_name=$encArtist&track_name=$encTrack")
            if (album.isNotBlank() && !album.equals("YouTube Music", ignoreCase = true) && !album.equals("Playlist", ignoreCase = true)) {
                append("&album_name=${URLEncoder.encode(album.trim(), "UTF-8")}")
            }
            if (durationSec > 0L) {
                append("&duration=$durationSec")
            }
        }
        val direct = runCatching {
            val req = Request.Builder()
                .url(directUrl)
                .header("User-Agent", "CozyCornerAndroid/1.0 (https://cozycorner.app)")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val json = JSONObject(resp.body?.string().orEmpty())
                val synced = json.optString("syncedLyrics", "")
                if (synced.isNotBlank() && synced != "null") parseLrc(synced) else emptyList()
            }
        }.getOrDefault(emptyList())
        if (direct.isNotEmpty()) return@withContext direct

        // 2. Fallback search via /api/search — pick the synced .lrc whose duration is closest to full song
        val searched = runCatching {
            val q = URLEncoder.encode("$cleanTrack $cleanArtist".trim(), "UTF-8")
            val req = Request.Builder()
                .url("https://lrclib.net/api/search?q=$q")
                .header("User-Agent", "CozyCornerAndroid/1.0 (https://cozycorner.app)")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val arr = JSONArray(resp.body?.string().orEmpty())
                var bestSynced: String? = null
                var bestDiff = Long.MAX_VALUE
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val synced = obj.optString("syncedLyrics", "")
                    if (synced.isNotBlank() && synced != "null") {
                        val candDur = obj.optDouble("duration", 0.0).toLong()
                        val diff = if (durationSec > 0L && candDur > 0L) abs(candDur - durationSec) else i.toLong()
                        if (diff < bestDiff) {
                            bestDiff = diff
                            bestSynced = synced
                        }
                    }
                }
                if (bestSynced != null) {
                    parseLrc(bestSynced)
                } else if (arr.length() > 0) {
                    parsePlainLyrics(arr.getJSONObject(0).optString("plainLyrics", ""))
                } else {
                    emptyList()
                }
            }
        }.getOrDefault(emptyList())
        searched
    }

    private fun parseLrc(lrc: String): List<LyricLine> {
        val regex = Regex("""\[(\d{1,2}):(\d{2})(?:\.(\d{1,3}))?](.*)""")
        val lines = mutableListOf<LyricLine>()
        lrc.lineSequence().forEach { raw ->
            val match = regex.find(raw.trim()) ?: return@forEach
            val min = match.groupValues[1].toLongOrNull() ?: 0L
            val sec = match.groupValues[2].toLongOrNull() ?: 0L
            val fracStr = match.groupValues[3]
            val ms = when (fracStr.length) {
                1 -> (fracStr.toLongOrNull() ?: 0L) * 100L
                2 -> (fracStr.toLongOrNull() ?: 0L) * 10L
                3 -> fracStr.toLongOrNull() ?: 0L
                else -> 0L
            }
            val text = match.groupValues[4].trim()
            if (text.isNotBlank()) {
                lines.add(LyricLine(timeMs = min * 60_000L + sec * 1000L + ms, text = text))
            }
        }
        return lines.sortedBy { it.timeMs }
    }

    private fun parsePlainLyrics(plain: String): List<LyricLine> {
        if (plain.isBlank() || plain == "null") return emptyList()
        return plain.lineSequence()
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .mapIndexed { idx, line -> LyricLine(timeMs = idx * 3500L, text = line) }
            .toList()
    }

    /**
     * Keyless Automatic Track Matcher (Spotify / Apple / Manual Track -> Full YouTube Official Audio).
     * Resolves ranked 11-char YouTube videoIds for "{track} {artist} official audio" using:
     *   1. Direct YouTube search HTML (`ytInitialData` videoRenderer extraction)
     *   2. Piped public music JSON API fallback
     *   3. Invidious public JSON API fallback
     * Results are cached in memory per track so mode switching & replays are instantaneous.
     */
    suspend fun searchYouTubeAudioCandidates(
        title: String,
        artist: String,
        maxResults: Int = 5,
    ): List<String> = withContext(Dispatchers.IO) {
        val cleanTitle = cleanTrackTitle(title)
            .replace(Regex("""\s*\(feat\..*?\)""", RegexOption.IGNORE_CASE), "")
            .trim()
        val cleanArtist = artist
            .substringBefore(",")
            .substringBefore("·")
            .removeSuffix(" - Topic")
            .trim()
        if (cleanTitle.isBlank()) return@withContext emptyList()

        val cacheKey = "${cleanTitle.lowercase()}|${cleanArtist.lowercase()}"
        youtubeBridgeCache[cacheKey]?.let { cached ->
            if (cached.isNotEmpty()) return@withContext cached
        }

        val query = "$cleanTitle $cleanArtist official audio".trim()
        val encodedQuery = URLEncoder.encode(query, "UTF-8")

        // Tier 1: Direct YouTube search HTML extraction (100% keyless, zero CORS on native OkHttp)
        val ytHtmlCandidates = runCatching {
            val req = Request.Builder()
                .url("https://www.youtube.com/results?search_query=$encodedQuery&hl=en")
                .header(
                    "User-Agent",
                    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36",
                )
                .header("Accept-Language", "en-US,en;q=0.9")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val html = resp.body?.string().orEmpty()
                parseRankedYouTubeVideoIds(html, cleanTitle, cleanArtist, maxResults)
            }
        }.getOrDefault(emptyList())

        if (ytHtmlCandidates.isNotEmpty()) {
            youtubeBridgeCache[cacheKey] = ytHtmlCandidates
            return@withContext ytHtmlCandidates
        }

        // Tier 2: Multi-instance Invidious public JSON API fallback
        val invidiousEndpoints = listOf(
            "https://invidious.nerdvpn.de/api/v1/search?q=$encodedQuery&type=video",
            "https://vid.puffyan.us/api/v1/search?q=$encodedQuery&type=video",
            "https://inv.nadeko.net/api/v1/search?q=$encodedQuery&type=video",
            "https://yewtu.be/api/v1/search?q=$encodedQuery&type=video",
        )
        for (endpoint in invidiousEndpoints) {
            val invIds = runCatching {
                val req = Request.Builder()
                    .url(endpoint)
                    .header("User-Agent", "CozyCornerAndroid/1.0")
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use emptyList()
                    val arr = JSONArray(resp.body?.string().orEmpty())
                    val found = LinkedHashSet<String>()
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val vid = obj.optString("videoId", "").trim()
                        if (vid.matches(Regex("[a-zA-Z0-9_-]{11}"))) {
                            found.add(vid)
                        }
                        if (found.size >= maxResults) break
                    }
                    found.toList()
                }
            }.getOrDefault(emptyList())
            if (invIds.isNotEmpty()) {
                youtubeBridgeCache[cacheKey] = invIds
                return@withContext invIds
            }
        }

        // Tier 3: Multi-instance Piped public music search API fallback
        val pipedEndpoints = listOf(
            "https://pipedapi.kavin.rocks/search?q=$encodedQuery&filter=music_songs",
            "https://pipedapi.adminforge.de/search?q=$encodedQuery&filter=music_songs",
        )
        for (endpoint in pipedEndpoints) {
            val pipedIds = runCatching {
                val req = Request.Builder()
                    .url(endpoint)
                    .header("User-Agent", "CozyCornerAndroid/1.0")
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use emptyList()
                    val items = JSONObject(resp.body?.string().orEmpty()).optJSONArray("items")
                        ?: return@use emptyList()
                    val found = LinkedHashSet<String>()
                    for (i in 0 until items.length()) {
                        val obj = items.optJSONObject(i) ?: continue
                        val url = obj.optString("url", "")
                        val vid = extractYouTubeVideoId("https://www.youtube.com$url")
                            ?: extractYouTubeVideoId(url)
                        if (vid != null) found.add(vid)
                        if (found.size >= maxResults) break
                    }
                    found.toList()
                }
            }.getOrDefault(emptyList())
            if (pipedIds.isNotEmpty()) {
                youtubeBridgeCache[cacheKey] = pipedIds
                return@withContext pipedIds
            }
        }

        emptyList()
    }

    private fun parseRankedYouTubeVideoIds(
        html: String,
        title: String,
        artist: String,
        maxResults: Int,
    ): List<String> {
        if (html.isBlank()) return emptyList()
        val videoRendererRegex = Regex(""""videoRenderer":\{"videoId":"([a-zA-Z0-9_-]{11})"""")
        val seen = LinkedHashSet<String>()
        val scored = mutableListOf<Pair<String, Int>>()
        val titleLower = title.lowercase()
        val artistLower = artist.lowercase()

        for (match in videoRendererRegex.findAll(html)) {
            val vid = match.groupValues[1]
            if (!seen.add(vid)) continue
            val start = match.range.first
            val end = (start + 1200).coerceAtMost(html.length)
            val snippet = html.substring(start, end).lowercase()

            var score = 0
            if (snippet.contains("official audio")) score += 45
            if (snippet.contains(" - topic") || snippet.contains("provided to youtube")) score += 40
            if (snippet.contains("official lyric") || snippet.contains("lyric video")) score += 25
            if (snippet.contains("official music video") || snippet.contains("official video")) score += 20
            if (titleLower.length >= 3 && snippet.contains(titleLower)) score += 20
            if (artistLower.length >= 2 && snippet.contains(artistLower)) score += 15
            if (snippet.contains("\"lengthtext\"")) score += 10
            if (snippet.contains("shorts") || snippet.contains("#shorts")) score -= 45
            if (snippet.contains("sped up") || snippet.contains("slowed") || snippet.contains("nightcore")) score -= 35
            if (snippet.contains("reaction") || snippet.contains("karaoke") || snippet.contains("instrumental")) score -= 30
            if (snippet.contains("1 hour") || snippet.contains("loop")) score -= 30
            if (snippet.contains("cover")) score -= 20
            if (snippet.contains("live")) score -= 12

            scored.add(vid to score)
            if (scored.size >= 18) break
        }

        if (scored.isNotEmpty()) {
            return scored
                .sortedByDescending { it.second }
                .map { it.first }
                .take(maxResults)
        }

        // Fallback generic videoId regex in case YouTube changes outer renderer key names
        val fallbackRegex = Regex(""""videoId":"([a-zA-Z0-9_-]{11})"""")
        val fallbackIds = LinkedHashSet<String>()
        for (m in fallbackRegex.findAll(html)) {
            fallbackIds.add(m.groupValues[1])
            if (fallbackIds.size >= maxResults) break
        }
        return fallbackIds.toList()
    }

    /**
     * Resolves a direct native-playable full-length audio stream URL (`audio/mp4` AAC/M4A or `audio/webm`)
     * for any YouTube `videoId`, eliminating Chromium WebView & GPU rendernode usage entirely.
     * Uses keyless Innertube mobile clients (ANDROID_VR -> IOS -> ANDROID), with Piped & Invidious fallbacks.
     */
    suspend fun resolveDirectYouTubeAudioStream(videoId: String): DirectYouTubeAudioStream? = withContext(Dispatchers.IO) {
        val cleanId = videoId.replace(Regex("[^a-zA-Z0-9_-]"), "")
        if (cleanId.length != 11) return@withContext null

        val now = System.currentTimeMillis()
        directStreamCache[cleanId]?.let { (cached, expiresAt) ->
            if (now < expiresAt) return@withContext cached
        }

        // Tier 1: Direct YouTube Innertube mobile player APIs (no API key, direct audio/mp4 stream URLs)
        val clients = listOf(
            InnertubeClientSpec(
                clientName = "ANDROID_VR",
                clientVersion = "1.60.19",
                clientIdHeader = "28",
                userAgent = "com.google.android.apps.youtube.vr.oculus/1.60.19 (Linux; U; Android 12L; en_US; Quest 3; Build/SQ3A.220605.009.A1) gzip",
                extraFields = mapOf(
                    "deviceMake" to "Oculus",
                    "deviceModel" to "Quest 3",
                    "osName" to "Android",
                    "osVersion" to "12L",
                    "androidSdkVersion" to 32,
                ),
            ),
            InnertubeClientSpec(
                clientName = "IOS",
                clientVersion = "20.10.4",
                clientIdHeader = "5",
                userAgent = "com.google.ios.youtube/20.10.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)",
                extraFields = mapOf(
                    "deviceMake" to "Apple",
                    "deviceModel" to "iPhone16,2",
                    "osName" to "iPhone",
                    "osVersion" to "18.3.2.22D82",
                ),
            ),
            InnertubeClientSpec(
                clientName = "ANDROID",
                clientVersion = "20.10.38",
                clientIdHeader = "3",
                userAgent = "com.google.android.youtube/20.10.38 (Linux; U; Android 14) gzip",
                extraFields = mapOf(
                    "osName" to "Android",
                    "osVersion" to "14",
                    "androidSdkVersion" to 34,
                ),
            ),
        )

        for (spec in clients) {
            val resolved = runCatching {
                val clientObj = JSONObject().apply {
                    put("clientName", spec.clientName)
                    put("clientVersion", spec.clientVersion)
                    put("hl", "en")
                    put("gl", "US")
                    spec.extraFields.forEach { (k, v) -> put(k, v) }
                }
                val bodyJson = JSONObject().apply {
                    put("videoId", cleanId)
                    put("contentCheckOk", true)
                    put("racyCheckOk", true)
                    put("context", JSONObject().put("client", clientObj))
                }
                val req = Request.Builder()
                    .url("https://www.youtube.com/youtubei/v1/player?prettyPrint=false")
                    .header("User-Agent", spec.userAgent)
                    .header("X-YouTube-Client-Name", spec.clientIdHeader)
                    .header("X-YouTube-Client-Version", spec.clientVersion)
                    .post(bodyJson.toString().toRequestBody(jsonMediaType))
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use null
                    val json = JSONObject(resp.body?.string().orEmpty())
                    val videoDetails = json.optJSONObject("videoDetails")
                    val durationSec = videoDetails?.optString("lengthSeconds", "0")?.toLongOrNull() ?: 0L
                    val streamingData = json.optJSONObject("streamingData") ?: return@use null
                    extractBestDirectAudioStream(streamingData, durationSec * 1000L, spec.userAgent)
                }
            }.getOrNull()
            if (resolved != null) {
                directStreamCache[cleanId] = resolved to (now + 25 * 60_000L)
                return@withContext resolved
            }
        }

        // Tier 2: Piped public audio stream API fallback
        val pipedEndpoints = listOf(
            "https://pipedapi.kavin.rocks/streams/$cleanId",
            "https://pipedapi.adminforge.de/streams/$cleanId",
        )
        for (endpoint in pipedEndpoints) {
            val piped = runCatching {
                val req = Request.Builder()
                    .url(endpoint)
                    .header("User-Agent", "CozyCornerAndroid/1.0")
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use null
                    val json = JSONObject(resp.body?.string().orEmpty())
                    val durMs = json.optLong("duration", 0L) * 1000L
                    val audioStreams = json.optJSONArray("audioStreams") ?: return@use null
                    var bestUrl = ""
                    var bestScore = -1
                    for (i in 0 until audioStreams.length()) {
                        val s = audioStreams.optJSONObject(i) ?: continue
                        val url = s.optString("url", "")
                        if (!url.startsWith("http")) continue
                        val mime = s.optString("mimeType", "").lowercase()
                        val bitrate = s.optInt("bitrate", 0)
                        val score = when {
                            mime.contains("audio/mp4") -> 10_000_000 + bitrate
                            mime.contains("audio/webm") -> 5_000_000 + bitrate
                            else -> bitrate
                        }
                        if (score > bestScore) {
                            bestScore = score
                            bestUrl = url
                        }
                    }
                    if (bestUrl.isNotBlank()) {
                        DirectYouTubeAudioStream(
                            streamUrl = bestUrl,
                            durationMs = durMs.coerceAtLeast(30_000L),
                            userAgent = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36",
                        )
                    } else null
                }
            }.getOrNull()
            if (piped != null) {
                directStreamCache[cleanId] = piped to (now + 25 * 60_000L)
                return@withContext piped
            }
        }

        // Tier 3: Invidious public video API fallback
        val invEndpoints = listOf(
            "https://invidious.nerdvpn.de/api/v1/videos/$cleanId",
            "https://vid.puffyan.us/api/v1/videos/$cleanId",
            "https://inv.nadeko.net/api/v1/videos/$cleanId",
            "https://yewtu.be/api/v1/videos/$cleanId",
        )
        for (endpoint in invEndpoints) {
            val inv = runCatching {
                val req = Request.Builder()
                    .url(endpoint)
                    .header("User-Agent", "CozyCornerAndroid/1.0")
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use null
                    val json = JSONObject(resp.body?.string().orEmpty())
                    val durMs = json.optLong("lengthSeconds", 0L) * 1000L
                    val formats = json.optJSONArray("adaptiveFormats") ?: return@use null
                    var bestUrl = ""
                    var bestScore = -1
                    for (i in 0 until formats.length()) {
                        val f = formats.optJSONObject(i) ?: continue
                        val url = f.optString("url", "")
                        if (!url.startsWith("http")) continue
                        val type = f.optString("type", "").lowercase()
                        if (!type.startsWith("audio/")) continue
                        val bitrate = f.optString("bitrate", "0").toIntOrNull() ?: 0
                        val score = if (type.contains("audio/mp4")) 10_000_000 + bitrate else 5_000_000 + bitrate
                        if (score > bestScore) {
                            bestScore = score
                            bestUrl = url
                        }
                    }
                    if (bestUrl.isNotBlank()) {
                        DirectYouTubeAudioStream(
                            streamUrl = bestUrl,
                            durationMs = durMs.coerceAtLeast(30_000L),
                            userAgent = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36",
                        )
                    } else null
                }
            }.getOrNull()
            if (inv != null) {
                directStreamCache[cleanId] = inv to (now + 25 * 60_000L)
                return@withContext inv
            }
        }

        null
    }

    private data class InnertubeClientSpec(
        val clientName: String,
        val clientVersion: String,
        val clientIdHeader: String,
        val userAgent: String,
        val extraFields: Map<String, Any>,
    )

    private fun extractBestDirectAudioStream(
        streamingData: JSONObject,
        fallbackDurationMs: Long,
        userAgent: String,
    ): DirectYouTubeAudioStream? {
        var bestUrl = ""
        var bestDur = fallbackDurationMs
        var bestScore = -1

        fun scanArray(arr: JSONArray?, isAudioOnlyPreferred: Boolean) {
            if (arr == null) return
            for (i in 0 until arr.length()) {
                val f = arr.optJSONObject(i) ?: continue
                val url = f.optString("url", "")
                if (!url.startsWith("http")) continue
                val mime = f.optString("mimeType", "").lowercase()
                val itag = f.optInt("itag", 0)
                val bitrate = f.optInt("bitrate", 0)
                val approxDur = f.optString("approxDurationMs", "0").toLongOrNull() ?: 0L
                val isMp4Audio = mime.startsWith("audio/mp4")
                val isWebmAudio = mime.startsWith("audio/webm")
                val isMuxedMp4 = !isAudioOnlyPreferred && mime.startsWith("video/mp4") && f.has("audioQuality")
                if (!isMp4Audio && !isWebmAudio && !isMuxedMp4) continue

                val score = when {
                    itag == 140 -> 30_000_000 + bitrate // Standard 128kbps AAC M4A (universal Android MediaPlayer)
                    isMp4Audio -> 20_000_000 + bitrate
                    isWebmAudio -> 10_000_000 + bitrate
                    else -> 2_000_000 + bitrate
                }
                if (score > bestScore) {
                    bestScore = score
                    bestUrl = url
                    if (approxDur > 1_000L) bestDur = approxDur
                }
            }
        }

        scanArray(streamingData.optJSONArray("adaptiveFormats"), isAudioOnlyPreferred = true)
        if (bestUrl.isBlank()) {
            scanArray(streamingData.optJSONArray("formats"), isAudioOnlyPreferred = false)
        }
        if (bestUrl.isBlank()) return null
        return DirectYouTubeAudioStream(
            streamUrl = bestUrl,
            durationMs = bestDur.coerceAtLeast(30_000L),
            userAgent = userAgent,
        )
    }

    /**
     * High-reliability iTunes Search API audio fallback when a specific track cannot be streamed via YouTube.
     */
    suspend fun fetchBestItunesAudioPreview(title: String, artist: String): SearchMusicResult? {
        val cleanTitle = cleanTrackTitle(title).trim()
        val cleanArtist = artist.substringBefore(",").substringBefore("·").trim()
        val results = searchMusic("$cleanTitle $cleanArtist".trim(), limit = 4)
        return results.firstOrNull { it.previewUrl.startsWith("http") }
    }

    companion object {
        const val SPOTIFY_REDIRECT_URI = "cozycorner://spotify-callback"

        // Pre-mapped verified official YouTube videoIds for all starter tracks (instant playback, zero search delay)
        private val StarterVideoIdsByTrackId = mapOf(
            "seed_music_1" to "lSD_L-xic9o", // Laufey - From The Start
            "seed_music_2" to "wQ7OIpVgN8s", // Clairo - Sexy to Someone
            "seed_music_3" to "9cHbvRUALrc", // Frank Ocean - Pink + White
            "seed_music_4" to "LDY_XyxBu8A", // SZA - Snooze (Audio)
            "seed_music_5" to "y1cBhJLNNXU", // beabadoobee - Glue Song
            "seed_music_6" to "J5ViwWrM054", // Mitski - Washing Machine Heart
        )

        private val StarterVideoIdsByTitleArtist = mapOf(
            "from the start|laufey" to "lSD_L-xic9o",
            "sexy to someone|clairo" to "wQ7OIpVgN8s",
            "pink + white|frank ocean" to "9cHbvRUALrc",
            "snooze|sza" to "LDY_XyxBu8A",
            "glue song|beabadoobee" to "y1cBhJLNNXU",
            "washing machine heart|mitski" to "J5ViwWrM054",
        )

        fun normalizedTrackCacheKey(title: String, artist: String): String =
            "${title.trim().lowercase()}|${artist.substringBefore(",").substringBefore("·").trim().lowercase()}"

        fun preMappedStarterYouTubeVideoId(trackId: String, title: String, artist: String): String? =
            StarterVideoIdsByTrackId[trackId]
                ?: StarterVideoIdsByTitleArtist[normalizedTrackCacheKey(title, artist)]

        private val YouTubeVideoIdRegex = Regex(
            """(?:youtube\.com/(?:watch\?(?:.*&)?v=|shorts/|embed/)|music\.youtube\.com/watch\?(?:.*&)?v=|youtu\.be/)([a-zA-Z0-9_-]{11})""",
            RegexOption.IGNORE_CASE,
        )

        fun extractYouTubeVideoId(url: String): String? {
            val trimmed = url.trim()
            if (trimmed.isBlank()) return null
            if (trimmed.matches(Regex("[a-zA-Z0-9_-]{11}"))) return trimmed
            return YouTubeVideoIdRegex.find(trimmed)?.groupValues?.get(1)
        }

        private val BookSpinePalette = listOf(
            0xFFB7CEB2L, // Pastel Green
            0xFFEFC8D2L, // Pink-a-boo
            0xFFB7A7C5L, // Lilac Breeze
            0xFFEE7B51L, // Coral Rose
            0xFFE8C677L, // Cornsilk
            0xFFD06431L, // Harvest Pumpkin
            0xFF8E3D23L, // Rooibos Tea
            0xFFD69B84L, // Coral Almond
            0xFF6B8A7AL, // Sage Matcha
            0xFF7D5A50L, // Cocoa Bark
            0xFFC98A9EL, // Dusty Peony
            0xFF566B7AL, // Evening Slate
        )

        fun deterministicSpineColor(seed: String): Long =
            BookSpinePalette[abs(seed.hashCode()) % BookSpinePalette.size]
    }
}
