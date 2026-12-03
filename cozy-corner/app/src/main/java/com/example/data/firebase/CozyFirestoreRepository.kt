package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.data.model.BookEntity
import com.example.data.model.CozyLanguage
import com.example.data.model.MusicFormat
import com.example.data.model.MusicItemEntity
import com.example.data.model.ShelfDivision
import com.example.data.model.StreamingPlatform
import com.example.ui.theme.PantoneThemeId
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

/**
 * Cloud Firestore repository for Cozy Corner.
 * Always targets the provisioned named Firestore database via `R.string.firestore_database_id`
 * and enforces strict schema parity with `firestore.rules`.
 */
class CozyFirestoreRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        db = FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id)),
        auth = Firebase.auth,
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("User must be signed in with Google")

    private fun userDoc(uid: String) = db.collection("users").document(uid)
    private fun booksCol(uid: String) = userDoc(uid).collection("books")
    private fun musicCol(uid: String) = userDoc(uid).collection("music")
    private fun thoughtsCol() = db.collection("wall_of_thoughts")
    private fun publicCornersCol() = db.collection("public_corners")

    fun observeUserProfile(uid: String): Flow<FsUserProfile?> =
        userDoc(uid)
            .snapshots()
            .map { snap ->
                if (!snap.exists()) null
                else snap.toObject(FsUserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                if (error is CancellationException) throw error
                if (auth.currentUser?.uid == uid) {
                    logFirestoreError(error, OperationType.GET, "users/$uid")
                }
                throw error
            }

    fun observeBooks(uid: String): Flow<List<FsBook>> =
        booksCol(uid)
            .snapshots()
            .map { snap ->
                snap.documents
                    .mapNotNull { doc ->
                        doc.toObject(FsBook::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    }
                    .sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
            }
            .catch { error ->
                if (error is CancellationException) throw error
                if (auth.currentUser?.uid == uid) {
                    logFirestoreError(error, OperationType.LIST, "users/$uid/books")
                }
                throw error
            }

    fun observeMusic(uid: String): Flow<List<FsMusicItem>> =
        musicCol(uid)
            .snapshots()
            .map { snap ->
                snap.documents
                    .mapNotNull { doc ->
                        doc.toObject(FsMusicItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    }
                    .sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
            }
            .catch { error ->
                if (error is CancellationException) throw error
                if (auth.currentUser?.uid == uid) {
                    logFirestoreError(error, OperationType.LIST, "users/$uid/music")
                }
                throw error
            }

    fun observeWallOfThoughts(): Flow<List<FsThoughtNote>> =
        thoughtsCol()
            .whereEqualTo("visible", true)
            .snapshots()
            .map { snap ->
                snap.documents
                    .mapNotNull { doc ->
                        doc.toObject(FsThoughtNote::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    }
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            }
            .catch { error ->
                if (error is CancellationException) throw error
                if (auth.currentUser != null) {
                    logFirestoreError(error, OperationType.LIST, "wall_of_thoughts")
                }
                throw error
            }

    fun observePublicCorners(): Flow<List<FsPublicCorner>> =
        publicCornersCol()
            .whereEqualTo("publicProfile", true)
            .snapshots()
            .map { snap ->
                snap.documents
                    .mapNotNull { doc ->
                        doc.toObject(FsPublicCorner::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    }
                    .sortedByDescending { it.verifiedFounder }
            }
            .catch { error ->
                if (error is CancellationException) throw error
                if (auth.currentUser != null) {
                    logFirestoreError(error, OperationType.LIST, "public_corners")
                }
                throw error
            }

    /**
     * Provisions the user's Firestore profile on first Google Sign-In.
     * Automatically binds verified founder identity when email is verified gadiagasophia8@gmail.com.
     */
    suspend fun ensureUserProfile(
        uid: String,
        email: String?,
        isEmailVerified: Boolean,
        googleDisplayName: String?,
        googlePhotoUrl: String?,
    ): Result<FsUserProfile> = runCatching {
        val currentUid = requireUserId()
        require(currentUid == uid) { "UID mismatch" }

        val docRef = userDoc(uid)
        val existingSnap = docRef.get().await()
        val isFounder = email.equals(FOUNDER_EMAIL, ignoreCase = true) && isEmailVerified

        if (existingSnap.exists()) {
            val existing = existingSnap.toObject(
                FsUserProfile::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            )
            if (existing != null) {
                // Ensure verified founder flag stays synced if founder signed in
                if (isFounder && !existing.verifiedFounder) {
                    docRef.update(
                        mapOf(
                            "verifiedFounder" to true,
                            "handle" to FOUNDER_HANDLE,
                            "displayName" to FOUNDER_DISPLAY_NAME,
                            "spotifyUrl" to FOUNDER_SPOTIFY_URL,
                            "spotifyConnected" to true,
                            "hardcoverUsername" to FOUNDER_HARDCOVER_USERNAME,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    ).await()
                    return@runCatching existing.copy(
                        verifiedFounder = true,
                        handle = FOUNDER_HANDLE,
                        displayName = FOUNDER_DISPLAY_NAME,
                        spotifyUrl = FOUNDER_SPOTIFY_URL,
                        spotifyConnected = true,
                        hardcoverUsername = FOUNDER_HARDCOVER_USERNAME,
                    )
                }
                return@runCatching existing
            }
        }

        val cleanEmail = email.orEmpty().trim().take(120)
        val rawHandle = cleanEmail.substringBefore("@").replace(Regex("[^a-zA-Z0-9_]"), "").take(24)
        val handle = if (isFounder) {
            FOUNDER_HANDLE
        } else {
            "@" + rawHandle.ifBlank { "cozy_${uid.take(6)}" }
        }.take(40)

        val displayName = if (isFounder) {
            FOUNDER_DISPLAY_NAME
        } else {
            googleDisplayName?.trim().orEmpty().ifBlank { handle.removePrefix("@") }
        }.take(60)

        val bio = if (isFounder) {
            "founder of cozy corner · vinyl collector, midnight reader & matcha devotee"
        } else {
            "cozy reader & vinyl collector · curating my soft place to land"
        }.take(280)

        val payload = mapOf(
            "uid" to uid,
            "handle" to handle,
            "displayName" to displayName,
            "email" to cleanEmail,
            "photoUrl" to googlePhotoUrl.orEmpty().take(500),
            "bio" to bio,
            "verifiedFounder" to isFounder,
            "activePalette" to PantoneThemeId.PEONY_MATCHA.key,
            "language" to CozyLanguage.EN.code,
            "moodLabel" to "Rainy Tea",
            "publicProfile" to true,
            "spotifyUrl" to if (isFounder) FOUNDER_SPOTIFY_URL else "",
            "spotifyConnected" to isFounder,
            "appleMusicConnected" to false,
            "youtubeMusicConnected" to false,
            "hardcoverUsername" to if (isFounder) FOUNDER_HARDCOVER_USERNAME else handle.removePrefix("@"),
            "streakDays" to 14,
            "weeklyBookGoal" to 7,
            "showTulipsDecor" to true,
            "showCactusDecor" to true,
            "showCandleDecor" to true,
            "showFlowerDecor" to true,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        docRef.set(payload).await()

        FsUserProfile(
            id = uid,
            uid = uid,
            handle = handle,
            displayName = displayName,
            email = cleanEmail,
            photoUrl = googlePhotoUrl.orEmpty().take(500),
            bio = bio,
            verifiedFounder = isFounder,
            activePalette = PantoneThemeId.PEONY_MATCHA.key,
            language = CozyLanguage.EN.code,
            moodLabel = "Rainy Tea",
            publicProfile = true,
            spotifyUrl = if (isFounder) FOUNDER_SPOTIFY_URL else "",
            spotifyConnected = isFounder,
            hardcoverUsername = if (isFounder) FOUNDER_HARDCOVER_USERNAME else handle.removePrefix("@"),
        )
    }.onFailure { err ->
        if (err is CancellationException) throw err
        logFirestoreError(err, OperationType.WRITE, "users/$uid")
    }

    suspend fun updateUserProfileFields(uid: String, fields: Map<String, Any>): Result<Unit> = runCatching {
        val currentUid = requireUserId()
        require(currentUid == uid)
        val merged = fields.toMutableMap().apply {
            put("updatedAt", FieldValue.serverTimestamp())
        }
        userDoc(uid).update(merged).await()
        Unit
    }.onFailure { err ->
        if (err is CancellationException) throw err
        logFirestoreError(err, OperationType.UPDATE, "users/$uid")
    }

    suspend fun upsertBook(uid: String, book: BookEntity, source: String = "manual"): Result<Unit> = runCatching {
        val currentUid = requireUserId()
        require(currentUid == uid)
        val docId = sanitizeFirestoreDocId(book.id, "book")
        val docRef = booksCol(uid).document(docId)
        val safeSource = if (source in setOf("hardcover", "google-books", "manual", "csv")) source else "manual"
        val safeDivision = ShelfDivision.fromKey(book.divisionKey).key

        val commonFields = mutableMapOf<String, Any>(
            "title" to book.title.trim().ifBlank { "Untitled Book" }.take(200),
            "author" to book.author.trim().ifBlank { "Unknown Author" }.take(140),
            "coverUrl" to book.coverUrl.trim().take(600),
            "divisionKey" to safeDivision,
            "favorite" to book.isFavorite,
            "wishlist" to book.isWishlist,
            "rating" to book.rating.toDouble().coerceIn(0.0, 5.0),
            "review" to book.review.trim().take(1500),
            "pages" to book.pages.coerceIn(0, 10000),
            "releaseYear" to book.releaseYear.coerceIn(0, 2100),
            "tags" to book.tags.trim().take(200),
            "spineColorArgb" to book.spineColorArgb,
            "spineTextColorArgb" to book.spineTextColorArgb,
            "hasCustomSpineStyle" to book.hasCustomSpineStyle,
            "source" to safeSource,
            "updatedAt" to FieldValue.serverTimestamp(),
        )

        val exists = docRef.get().await().exists()
        if (exists) {
            docRef.update(commonFields).await()
        } else {
            commonFields["userId"] = uid
            commonFields["createdAt"] = FieldValue.serverTimestamp()
            docRef.set(commonFields).await()
        }
        Unit
    }.onFailure { err ->
        if (err is CancellationException) throw err
        logFirestoreError(err, OperationType.WRITE, "users/$uid/books/${book.id}")
    }

    suspend fun updateBookSpineStyle(
        uid: String,
        bookId: String,
        spineColorArgb: Long,
        spineTextColorArgb: Long,
        hasCustomSpineStyle: Boolean,
    ): Result<Unit> = runCatching {
        val currentUid = requireUserId()
        require(currentUid == uid)
        val docId = sanitizeFirestoreDocId(bookId, "book")
        booksCol(uid).document(docId).update(
            mapOf(
                "spineColorArgb" to spineColorArgb,
                "spineTextColorArgb" to spineTextColorArgb,
                "hasCustomSpineStyle" to hasCustomSpineStyle,
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
        ).await()
        Unit
    }.onFailure { err ->
        if (err is CancellationException) throw err
        logFirestoreError(err, OperationType.UPDATE, "users/$uid/books/$bookId")
    }

    suspend fun deleteBook(uid: String, bookId: String): Result<Unit> = runCatching {
        val currentUid = requireUserId()
        require(currentUid == uid)
        val docId = sanitizeFirestoreDocId(bookId, "book")
        booksCol(uid).document(docId).delete().await()
        Unit
    }.onFailure { err ->
        if (err is CancellationException) throw err
        logFirestoreError(err, OperationType.DELETE, "users/$uid/books/$bookId")
    }

    suspend fun upsertMusic(uid: String, item: MusicItemEntity): Result<Unit> = runCatching {
        val currentUid = requireUserId()
        require(currentUid == uid)
        val docId = sanitizeFirestoreDocId(item.id, "music")
        val docRef = musicCol(uid).document(docId)

        val commonFields = mutableMapOf<String, Any>(
            "title" to item.title.trim().ifBlank { "Untitled Track" }.take(200),
            "artist" to item.artist.trim().ifBlank { "Unknown Artist" }.take(140),
            "album" to item.album.trim().take(200),
            "coverUrl" to item.coverUrl.trim().take(600),
            "previewUrl" to item.previewUrl.trim().take(600),
            "formatKey" to MusicFormat.fromKey(item.formatKey).key,
            "platformKey" to StreamingPlatform.fromKey(item.platformKey).key,
            "externalUrl" to item.externalUrl.trim().take(600),
            "durationMs" to item.durationMs.coerceIn(0L, 3_600_000L),
            "rating" to item.rating.toDouble().coerceIn(0.0, 5.0),
            "review" to item.review.trim().take(1500),
            "accentColorArgb" to item.accentColorArgb,
            "pinnedToHome" to item.isPinnedToHome,
            "updatedAt" to FieldValue.serverTimestamp(),
        )

        val exists = docRef.get().await().exists()
        if (exists) {
            docRef.update(commonFields).await()
        } else {
            commonFields["userId"] = uid
            commonFields["createdAt"] = FieldValue.serverTimestamp()
            docRef.set(commonFields).await()
        }
        Unit
    }.onFailure { err ->
        if (err is CancellationException) throw err
        logFirestoreError(err, OperationType.WRITE, "users/$uid/music/${item.id}")
    }

    suspend fun deleteMusic(uid: String, itemId: String): Result<Unit> = runCatching {
        val currentUid = requireUserId()
        require(currentUid == uid)
        val docId = sanitizeFirestoreDocId(itemId, "music")
        musicCol(uid).document(docId).delete().await()
        Unit
    }.onFailure { err ->
        if (err is CancellationException) throw err
        logFirestoreError(err, OperationType.DELETE, "users/$uid/music/$itemId")
    }

    suspend fun pinThoughtNote(
        uid: String,
        authorName: String,
        authorHandle: String,
        isAnonymous: Boolean,
        isVerifiedFounder: Boolean,
        message: String,
        colorIndex: Int,
    ): Result<Unit> = runCatching {
        val currentUid = requireUserId()
        require(currentUid == uid)
        val cleanMsg = message.trim().take(280)
        require(cleanMsg.isNotBlank()) { "Message cannot be empty" }

        val noteId = sanitizeFirestoreDocId("thought_${UUID.randomUUID().toString().replace("-", "")}")
        val canVerify = !isAnonymous && isVerifiedFounder &&
            auth.currentUser?.email.equals(FOUNDER_EMAIL, ignoreCase = true) &&
            auth.currentUser?.isEmailVerified == true

        val payload = mapOf(
            "authorUid" to uid,
            "authorName" to (if (isAnonymous) "Anonymous Reader" else authorName.trim().ifBlank { "Cozy Reader" }).take(60),
            "authorHandle" to (if (isAnonymous) "@cozyguest" else authorHandle.trim().ifBlank { "@cozyreader" }).take(40),
            "anonymous" to isAnonymous,
            "verifiedFounder" to canVerify,
            "message" to cleanMsg,
            "colorIndex" to colorIndex.coerceIn(0, 10),
            "likes" to 1,
            "visible" to true,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        thoughtsCol().document(noteId).set(payload).await()
        Unit
    }.onFailure { err ->
        if (err is CancellationException) throw err
        logFirestoreError(err, OperationType.CREATE, "wall_of_thoughts")
    }

    suspend fun likeThoughtNote(noteId: String): Result<Unit> = runCatching {
        requireUserId()
        val docId = sanitizeFirestoreDocId(noteId, "thought")
        val docRef = thoughtsCol().document(docId)
        db.runTransaction { tx ->
            val snap = tx.get(docRef)
            val currentLikes = (snap.getLong("likes") ?: 1L).toInt().coerceAtMost(999_999)
            tx.update(
                docRef,
                mapOf(
                    "likes" to currentLikes + 1,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            Unit
        }.await()
        Unit
    }.onFailure { err ->
        if (err is CancellationException) throw err
        logFirestoreError(err, OperationType.UPDATE, "wall_of_thoughts/$noteId")
    }

    suspend fun syncPublicCorner(
        uid: String,
        profile: FsUserProfile,
        books: List<BookEntity>,
        music: List<MusicItemEntity>,
    ): Result<Unit> = runCatching {
        val currentUid = requireUserId()
        require(currentUid == uid)

        val docRef = publicCornersCol().document(uid)
        val topBook = books.firstOrNull { it.isFavorite } ?: books.firstOrNull()
        val topMusic = music.firstOrNull { it.isPinnedToHome } ?: music.firstOrNull()
        val paletteIndex = PantoneThemeId.entries.indexOf(PantoneThemeId.fromKey(profile.activePalette)).coerceIn(0, 3)

        val commonFields = mutableMapOf<String, Any>(
            "displayName" to profile.displayName.trim().ifBlank { "Cozy Reader" }.take(60),
            "handle" to profile.handle.trim().ifBlank { "@cozyreader" }.take(40),
            "verifiedFounder" to profile.verifiedFounder,
            "mood" to profile.moodLabel.trim().take(40),
            "favoriteBook" to (topBook?.title ?: "").take(200),
            "spinningAlbum" to (topMusic?.let { "${it.album.ifBlank { it.title }} · ${it.artist}" } ?: "").take(200),
            "bookCoverUrl" to (topBook?.coverUrl ?: "").take(600),
            "albumCoverUrl" to (topMusic?.coverUrl ?: "").take(600),
            "themePreviewIndex" to paletteIndex,
            "publicProfile" to profile.publicProfile,
            "bookCount" to books.size.coerceIn(0, 50_000),
            "musicCount" to music.size.coerceIn(0, 50_000),
            "updatedAt" to FieldValue.serverTimestamp(),
        )

        val exists = docRef.get().await().exists()
        if (exists) {
            docRef.update(commonFields).await()
        } else {
            commonFields["ownerUid"] = uid
            commonFields["createdAt"] = FieldValue.serverTimestamp()
            docRef.set(commonFields).await()
        }
        Unit
    }.onFailure { err ->
        if (err is CancellationException) throw err
        logFirestoreError(err, OperationType.WRITE, "public_corners/$uid")
    }

    suspend fun seedStarterCollectionIfEmpty(
        uid: String,
        starterBooks: List<BookEntity>,
        starterMusic: List<MusicItemEntity>,
    ): Result<Unit> = runCatching {
        val currentUid = requireUserId()
        require(currentUid == uid)

        val existingBooks = booksCol(uid).limit(1).get().await()
        if (existingBooks.isEmpty) {
            starterBooks.forEach { book ->
                upsertBook(uid, book, source = "manual")
            }
        }
        val existingMusic = musicCol(uid).limit(1).get().await()
        if (existingMusic.isEmpty) {
            starterMusic.forEach { item ->
                upsertMusic(uid, item)
            }
        }
        Unit
    }.onFailure { err ->
        if (err is CancellationException) throw err
        logFirestoreError(err, OperationType.WRITE, "users/$uid")
    }
}
