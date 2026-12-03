package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class ShelfDivision(val key: String, val hardcoverStatusId: Int?) {
    WANT_TO_READ("want_to_read", 1),
    CURRENTLY_READING("currently_reading", 2),
    READ("read", 3),
    FAVORITES("favorites", null),
    WISHLIST("wishlist", null),
    DID_NOT_FINISH("did_not_finish", 5);

    companion object {
        fun fromKey(key: String?): ShelfDivision =
            entries.firstOrNull { it.key == key } ?: WANT_TO_READ

        fun fromHardcoverStatus(statusId: Int?): ShelfDivision = when (statusId) {
            1 -> WANT_TO_READ
            2 -> CURRENTLY_READING
            3 -> READ
            5 -> DID_NOT_FINISH
            else -> WANT_TO_READ
        }
    }
}

enum class MusicFormat(val key: String) {
    VINYL("vinyl"),
    CD("cd"),
    TRACK("track");

    companion object {
        fun fromKey(key: String?): MusicFormat =
            entries.firstOrNull { it.key == key } ?: VINYL
    }
}

enum class StreamingPlatform(val key: String, val label: String) {
    SPOTIFY("spotify", "Spotify"),
    APPLE_MUSIC("apple_music", "Apple Music"),
    YOUTUBE_MUSIC("youtube_music", "YouTube Music"),
    MANUAL("manual", "Manual Collection");

    companion object {
        fun fromKey(key: String?): StreamingPlatform =
            entries.firstOrNull { it.key == key } ?: SPOTIFY
    }
}

enum class PlayerMode(val key: String) {
    VINYL_TURNTABLE("vinyl"),
    Y2K_CD_PLAYER("cd"),
    KARAOKE_MACHINE("karaoke"),
}

enum class HomeFilter(val key: String) {
    ALL_SHELF("all"),
    CURRENTLY_READING("reading"),
    NOW_SPINNING("spinning"),
}

enum class CozyLanguage(val code: String, val label: String) {
    EN("EN", "English"),
    IT("IT", "Italiano"),
    FR("FR", "Français"),
    ES("ES", "Español");

    companion object {
        fun fromCode(code: String?): CozyLanguage =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: EN
    }
}

@Entity(tableName = "books")
data class BookEntity(
    @PrimaryKey val id: String,
    val title: String,
    val author: String,
    val coverUrl: String = "",
    val divisionKey: String = ShelfDivision.WANT_TO_READ.key,
    val isFavorite: Boolean = false,
    val isWishlist: Boolean = false,
    val rating: Float = 0f,
    val review: String = "",
    val pages: Int = 280,
    val releaseYear: Int = 2023,
    val tags: String = "",
    val spineColorArgb: Long = 0xFFB7CEB2,
    val spineTextColorArgb: Long = 0L,
    val hasCustomSpineStyle: Boolean = false,
    val hardcoverId: String? = null,
    val updatedAt: Long = System.currentTimeMillis(),
) {
    val division: ShelfDivision get() = ShelfDivision.fromKey(divisionKey)
}

@Entity(tableName = "music_items")
data class MusicItemEntity(
    @PrimaryKey val id: String,
    val title: String,
    val artist: String,
    val album: String = "",
    val coverUrl: String = "",
    val previewUrl: String = "",
    val formatKey: String = MusicFormat.VINYL.key,
    val platformKey: String = StreamingPlatform.SPOTIFY.key,
    val externalUrl: String = "",
    val durationMs: Long = 210_000L,
    val rating: Float = 0f,
    val review: String = "",
    val accentColorArgb: Long = 0xFFEFC8D2,
    val isPinnedToHome: Boolean = true,
    val updatedAt: Long = System.currentTimeMillis(),
) {
    val format: MusicFormat get() = MusicFormat.fromKey(formatKey)
    val platform: StreamingPlatform get() = StreamingPlatform.fromKey(platformKey)
}

@Entity(tableName = "thought_notes")
data class ThoughtNoteEntity(
    @PrimaryKey val id: String,
    val authorName: String,
    val authorHandle: String,
    val isAnonymous: Boolean = false,
    val isVerifiedFounder: Boolean = false,
    val message: String,
    val colorIndex: Int = 0,
    val likes: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
)

data class LyricLine(
    val timeMs: Long,
    val text: String,
)

data class UserProfile(
    val email: String = "gadiagasophia8@gmail.com",
    val displayName: String = "sthar reid",
    val realName: String = "Sophia Gadiaga",
    val handle: String = "@soooophhhhhhhh",
    val bio: String = "founder of cozy corner · vinyl collector, midnight reader & matcha devotee",
    val isFounder: Boolean = true,
    val isVerified: Boolean = true,
    val isSignedIn: Boolean = true,
    val isPublicProfile: Boolean = true,
    val spotifyUrl: String = "https://open.spotify.com/user/31frdprknc6biouo6hkvwlbjsu3u",
    val spotifyConnected: Boolean = true,
    val appleMusicConnected: Boolean = false,
    val youtubeMusicConnected: Boolean = false,
    val hardcoverUsername: String = "soooophhhhhhhh",
)

data class CommunityCorner(
    val id: String,
    val displayName: String,
    val handle: String,
    val isVerifiedFounder: Boolean,
    val mood: String,
    val favoriteBook: String,
    val spinningAlbum: String,
    val bookCoverUrl: String,
    val albumCoverUrl: String,
    val themePreviewIndex: Int,
)

data class SearchBookResult(
    val id: String,
    val title: String,
    val author: String,
    val coverUrl: String,
    val pages: Int,
    val releaseYear: Int,
    val categories: String,
)

data class SearchMusicResult(
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val coverUrl: String,
    val previewUrl: String,
    val durationMs: Long,
    val externalUrl: String,
)
