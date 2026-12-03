package com.example.data.firebase

import androidx.annotation.Keep
import com.example.data.model.BookEntity
import com.example.data.model.CommunityCorner
import com.example.data.model.CozyLanguage
import com.example.data.model.MusicFormat
import com.example.data.model.MusicItemEntity
import com.example.data.model.ShelfDivision
import com.example.data.model.StreamingPlatform
import com.example.data.model.ThoughtNoteEntity
import com.example.data.model.UserProfile
import com.example.ui.theme.PantoneThemeId
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

const val FOUNDER_EMAIL = "gadiagasophia8@gmail.com"
const val FOUNDER_HANDLE = "@soooophhhhhhhh"
const val FOUNDER_DISPLAY_NAME = "sthar reid"
const val FOUNDER_SPOTIFY_URL = "https://open.spotify.com/user/31frdprknc6biouo6hkvwlbjsu3u"
const val FOUNDER_HARDCOVER_USERNAME = "soooophhhhhhhh"

/**
 * Sanitizes any identifier into a valid Firestore document ID matching `^[a-zA-Z0-9_\-]+$` (1..128 chars).
 */
fun sanitizeFirestoreDocId(raw: String, fallbackPrefix: String = "doc"): String {
    val cleaned = raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120)
    return cleaned.ifBlank { "${fallbackPrefix}_${System.currentTimeMillis()}" }
}

@Keep
@IgnoreExtraProperties
data class FsUserProfile(
    @DocumentId val id: String = "",
    val uid: String = "",
    val handle: String = "@cozyreader",
    val displayName: String = "Cozy Reader",
    val email: String = "",
    val photoUrl: String = "",
    val bio: String = "cozy reader & vinyl collector",
    val verifiedFounder: Boolean = false,
    val activePalette: String = PantoneThemeId.PEONY_MATCHA.key,
    val language: String = CozyLanguage.EN.code,
    val moodLabel: String = "Rainy Tea",
    val publicProfile: Boolean = true,
    val spotifyUrl: String = "",
    val spotifyConnected: Boolean = false,
    val appleMusicConnected: Boolean = false,
    val youtubeMusicConnected: Boolean = false,
    val hardcoverUsername: String = "",
    val streakDays: Int = 14,
    val weeklyBookGoal: Int = 7,
    val showTulipsDecor: Boolean = true,
    val showCactusDecor: Boolean = true,
    val showCandleDecor: Boolean = true,
    val showFlowerDecor: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toUserProfile(): UserProfile = UserProfile(
        email = email,
        displayName = displayName,
        realName = if (verifiedFounder) "Sophia Gadiaga" else displayName,
        handle = handle,
        bio = bio,
        isFounder = verifiedFounder,
        isVerified = verifiedFounder,
        isSignedIn = true,
        isPublicProfile = publicProfile,
        spotifyUrl = spotifyUrl,
        spotifyConnected = spotifyConnected,
        appleMusicConnected = appleMusicConnected,
        youtubeMusicConnected = youtubeMusicConnected,
        hardcoverUsername = hardcoverUsername.ifBlank { handle.removePrefix("@") },
    )
}

@Keep
@IgnoreExtraProperties
data class FsBook(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val author: String = "",
    val coverUrl: String = "",
    val divisionKey: String = ShelfDivision.WANT_TO_READ.key,
    val favorite: Boolean = false,
    val wishlist: Boolean = false,
    val rating: Double = 0.0,
    val review: String = "",
    val pages: Int = 280,
    val releaseYear: Int = 2023,
    val tags: String = "",
    val spineColorArgb: Long = 0xFFB7CEB2L,
    val spineTextColorArgb: Long = 0L,
    val hasCustomSpineStyle: Boolean = false,
    val source: String = "manual",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toBookEntity(): BookEntity = BookEntity(
        id = id,
        title = title,
        author = author,
        coverUrl = coverUrl,
        divisionKey = ShelfDivision.fromKey(divisionKey).key,
        isFavorite = favorite,
        isWishlist = wishlist,
        rating = rating.toFloat().coerceIn(0f, 5f),
        review = review,
        pages = pages,
        releaseYear = releaseYear,
        tags = tags,
        spineColorArgb = spineColorArgb,
        spineTextColorArgb = spineTextColorArgb,
        hasCustomSpineStyle = hasCustomSpineStyle,
        hardcoverId = if (source == "hardcover") id.removePrefix("hc_") else null,
        updatedAt = updatedAt?.toDate()?.time ?: System.currentTimeMillis(),
    )
}

@Keep
@IgnoreExtraProperties
data class FsMusicItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val coverUrl: String = "",
    val previewUrl: String = "",
    val formatKey: String = MusicFormat.VINYL.key,
    val platformKey: String = StreamingPlatform.SPOTIFY.key,
    val externalUrl: String = "",
    val durationMs: Long = 210_000L,
    val rating: Double = 0.0,
    val review: String = "",
    val accentColorArgb: Long = 0xFFEFC8D2L,
    val pinnedToHome: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toMusicItemEntity(): MusicItemEntity = MusicItemEntity(
        id = id,
        title = title,
        artist = artist,
        album = album,
        coverUrl = coverUrl,
        previewUrl = previewUrl,
        formatKey = MusicFormat.fromKey(formatKey).key,
        platformKey = StreamingPlatform.fromKey(platformKey).key,
        externalUrl = externalUrl,
        durationMs = durationMs,
        rating = rating.toFloat().coerceIn(0f, 5f),
        review = review,
        accentColorArgb = accentColorArgb,
        isPinnedToHome = pinnedToHome,
        updatedAt = updatedAt?.toDate()?.time ?: System.currentTimeMillis(),
    )
}

@Keep
@IgnoreExtraProperties
data class FsThoughtNote(
    @DocumentId val id: String = "",
    val authorUid: String = "",
    val authorName: String = "Anonymous Reader",
    val authorHandle: String = "@cozyguest",
    val anonymous: Boolean = false,
    val verifiedFounder: Boolean = false,
    val message: String = "",
    val colorIndex: Int = 0,
    val likes: Int = 1,
    val visible: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toThoughtNoteEntity(): ThoughtNoteEntity = ThoughtNoteEntity(
        id = id,
        authorName = authorName,
        authorHandle = authorHandle,
        isAnonymous = anonymous,
        isVerifiedFounder = verifiedFounder,
        message = message,
        colorIndex = colorIndex,
        likes = likes,
        createdAt = createdAt?.toDate()?.time ?: System.currentTimeMillis(),
    )
}

@Keep
@IgnoreExtraProperties
data class FsPublicCorner(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val displayName: String = "",
    val handle: String = "",
    val verifiedFounder: Boolean = false,
    val mood: String = "Rainy Tea",
    val favoriteBook: String = "",
    val spinningAlbum: String = "",
    val bookCoverUrl: String = "",
    val albumCoverUrl: String = "",
    val themePreviewIndex: Int = 0,
    val publicProfile: Boolean = true,
    val bookCount: Int = 0,
    val musicCount: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toCommunityCorner(): CommunityCorner = CommunityCorner(
        id = id,
        displayName = displayName,
        handle = handle,
        isVerifiedFounder = verifiedFounder,
        mood = mood,
        favoriteBook = favoriteBook.ifBlank { "Curating shelf..." },
        spinningAlbum = spinningAlbum.ifBlank { "Vinyl spinning..." },
        bookCoverUrl = bookCoverUrl,
        albumCoverUrl = albumCoverUrl,
        themePreviewIndex = themePreviewIndex.coerceIn(0, 3),
    )
}
