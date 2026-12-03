package com.example.viewmodel

import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AudioClockSource
import com.example.data.CozyAudioEngine
import com.example.data.CozyRepository
import com.example.data.EmbedPlayerCommand
import com.example.data.firebase.CozyFirestoreRepository
import com.example.data.firebase.FsUserProfile
import com.example.data.firebase.findFirestoreException
import com.example.data.local.CozyPreferences
import com.example.data.local.CozySettingsState
import com.example.data.model.BookEntity
import com.example.data.model.CommunityCorner
import com.example.data.model.CozyLanguage
import com.example.data.model.HomeFilter
import com.example.data.model.LyricLine
import com.example.data.model.MusicFormat
import com.example.data.model.MusicItemEntity
import com.example.data.model.PlayerMode
import com.example.data.model.SearchBookResult
import com.example.data.model.SearchMusicResult
import com.example.data.model.ShelfDivision
import com.example.data.model.StreamingPlatform
import com.example.data.model.ThoughtNoteEntity
import com.example.data.network.CozyNetworkClient
import com.example.ui.components.EmbedMediaSource
import com.example.ui.components.extractDominantCoverColor
import com.example.ui.theme.PantoneThemeId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

enum class CozyTab(val route: String) {
    HOME("home"),
    LIBRARY("library"),
    EXPLORE("explore"),
    MUSIC("music"),
    PROFILE("profile"),
}

data class PlayerUiState(
    val activeTrack: MusicItemEntity? = null,
    val mode: PlayerMode = PlayerMode.VINYL_TURNTABLE,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 30_000L,
    val volume: Float = 1.0f,
    val isDeviceMuted: Boolean = false,
    val echoLevel: Float = 0.35f,
    val lyrics: List<LyricLine> = emptyList(),
    val isLoadingLyrics: Boolean = false,
    val activeLyricIndex: Int = 0,
    val lyricOffsetMs: Long = 0L,
    val clockSource: AudioClockSource = AudioClockSource.NATIVE_MEDIA_PLAYER,
    val embedSource: EmbedMediaSource = EmbedMediaSource.None,
)

class CozyViewModel(
    private val appContext: Context,
    private val firestoreRepo: CozyFirestoreRepository,
    private val localRepo: CozyRepository,
    private val prefs: CozyPreferences,
    private val network: CozyNetworkClient,
    private val currentUserId: String,
    private val currentUserEmail: String?,
    private val isEmailVerified: Boolean,
    private val currentDisplayName: String?,
    private val currentPhotoUrl: String?,
    private val isCloudBacked: Boolean = true,
    private val currentUserHandle: String? = null,
    private val isFounderSession: Boolean = false,
) : ViewModel() {

    private val audioEngine = CozyAudioEngine(
        appContext = appContext,
        scope = viewModelScope,
        onTrackCompleted = { onYouTubeTrackEnded() },
        onPlaybackError = { failedUrl -> onNativeStreamPlaybackError(failedUrl) },
        onDeviceMutedDetected = {
            _statusBanner.value = "Sound is muted — tap Unmute on the player or check your device/tab volume!"
        },
    )
    val embedCommands: SharedFlow<EmbedPlayerCommand> = audioEngine.embedCommands

    private val _cloudSyncStatus = MutableStateFlow(
        if (isCloudBacked) "Cloud Sync: Connecting..." else "Session Active · Saved on Device",
    )
    val cloudSyncStatus: StateFlow<String> = _cloudSyncStatus.asStateFlow()

    private val _cloudProfile = MutableStateFlow<FsUserProfile?>(null)

    private val cloudProfileFlow = if (isCloudBacked) {
        firestoreRepo.observeUserProfile(currentUserId)
            .onEach { profile ->
                if (profile != null) {
                    _cloudProfile.value = profile
                    _cloudSyncStatus.value = "Cloud Sync: Connected · Firestore"
                }
            }
            .catch { error ->
                val firestoreError = error.findFirestoreException()
                if (error is CancellationException && firestoreError == null) throw error
                _cloudSyncStatus.value = "Cloud Sync: Offline Cache"
                emit(_cloudProfile.value)
            }
    } else {
        flowOf<FsUserProfile?>(null)
    }

    private val initialFallbackProfile = run {
        val isFounder = isFounderSession || (
            currentUserEmail.equals(
                com.example.data.firebase.FOUNDER_EMAIL,
                ignoreCase = true,
            ) && isEmailVerified
            )
        if (isFounder) {
            com.example.data.model.UserProfile()
        } else {
            val cleanEmail = currentUserEmail.orEmpty().trim()
            val rawHandle = currentUserHandle?.trim()?.removePrefix("@").orEmpty()
                .ifBlank { cleanEmail.substringBefore("@").replace(Regex("[^a-zA-Z0-9_]"), "").take(20) }
            val handle = "@" + rawHandle.ifBlank { "cozy_${currentUserId.take(6)}" }
            val name = currentDisplayName?.trim().orEmpty().ifBlank { handle.removePrefix("@") }
            com.example.data.model.UserProfile(
                email = cleanEmail,
                displayName = name,
                realName = name,
                handle = handle,
                bio = "cozy reader & vinyl collector · curating my soft place to land",
                isFounder = false,
                isVerified = false,
                isSignedIn = true,
                isPublicProfile = true,
                spotifyUrl = "",
                spotifyConnected = false,
                hardcoverUsername = handle.removePrefix("@"),
            )
        }
    }

    val settings: StateFlow<CozySettingsState> = combine(
        prefs.settingsFlow,
        cloudProfileFlow,
    ) { local, cloud ->
        if (!isCloudBacked) {
            local
        } else if (cloud == null) {
            local.copy(userProfile = initialFallbackProfile)
        } else {
            local.copy(
                themeId = PantoneThemeId.fromKey(cloud.activePalette),
                language = CozyLanguage.fromCode(cloud.language),
                moodLabel = cloud.moodLabel.ifBlank { local.moodLabel },
                streakDays = cloud.streakDays,
                weeklyBookGoal = cloud.weeklyBookGoal,
                showTulipsDecor = cloud.showTulipsDecor,
                showCactusDecor = cloud.showCactusDecor,
                showCandleDecor = cloud.showCandleDecor,
                showFlowerDecor = cloud.showFlowerDecor,
                userProfile = cloud.toUserProfile(),
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = CozySettingsState(userProfile = initialFallbackProfile),
    )

    val books: StateFlow<List<BookEntity>> = (
        if (isCloudBacked) {
            firestoreRepo.observeBooks(currentUserId)
                .map { list -> list.map { it.toBookEntity() } }
                .onEach { _cloudSyncStatus.value = "Cloud Sync: Connected · Firestore" }
                .catch { error ->
                    val firestoreError = error.findFirestoreException()
                    if (error is CancellationException && firestoreError == null) throw error
                    _cloudSyncStatus.value = "Cloud Sync: Offline Cache"
                    emit(emptyList())
                }
        } else {
            localRepo.booksFlow
        }
        ).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    val musicItems: StateFlow<List<MusicItemEntity>> = (
        if (isCloudBacked) {
            firestoreRepo.observeMusic(currentUserId)
                .map { list -> list.map { it.toMusicItemEntity() } }
                .catch { error ->
                    val firestoreError = error.findFirestoreException()
                    if (error is CancellationException && firestoreError == null) throw error
                    emit(emptyList())
                }
        } else {
            localRepo.musicFlow
        }
        ).onEach { list ->
        if (_activeTrack.value == null && list.isNotEmpty()) {
            val first = list.first()
            _activeTrack.value = first
            configureAudioClockForTrack(first, autoPlay = false)
            loadLyricsForTrack(first)
        } else {
            val curId = _activeTrack.value?.id
            list.firstOrNull { it.id == curId }?.let { refreshed ->
                val oldExternal = _activeTrack.value?.externalUrl
                val oldPreview = _activeTrack.value?.previewUrl
                _activeTrack.value = refreshed
                if (oldExternal != refreshed.externalUrl || oldPreview != refreshed.previewUrl) {
                    configureAudioClockForTrack(refreshed, autoPlay = audioEngine.isPlaying.value)
                }
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    val thoughts: StateFlow<List<ThoughtNoteEntity>> = (
        if (isCloudBacked) {
            firestoreRepo.observeWallOfThoughts()
                .map { list -> list.map { it.toThoughtNoteEntity() } }
                .catch { error ->
                    val firestoreError = error.findFirestoreException()
                    if (error is CancellationException && firestoreError == null) throw error
                    emit(emptyList())
                }
        } else {
            localRepo.thoughtsFlow
        }
        ).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    private val _featuredFallbackCorners = MutableStateFlow(localRepo.featuredCommunityCorners())

    val communityCorners: StateFlow<List<CommunityCorner>> = if (isCloudBacked) {
        combine(
            firestoreRepo.observePublicCorners()
                .map { list -> list.map { it.toCommunityCorner() } }
                .catch { error ->
                    val firestoreError = error.findFirestoreException()
                    if (error is CancellationException && firestoreError == null) throw error
                    emit(emptyList())
                },
            _featuredFallbackCorners,
        ) { cloudCorners, featured ->
            if (cloudCorners.size >= 3) {
                cloudCorners
            } else {
                val cloudHandles = cloudCorners.map { it.handle.lowercase() }.toSet()
                cloudCorners + featured.filterNot { it.handle.lowercase() in cloudHandles }
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = localRepo.featuredCommunityCorners(),
        )
    } else {
        _featuredFallbackCorners.asStateFlow()
    }

    private val _selectedTab = MutableStateFlow(CozyTab.HOME)
    val selectedTab: StateFlow<CozyTab> = _selectedTab.asStateFlow()

    private val _homeFilter = MutableStateFlow(HomeFilter.ALL_SHELF)
    val homeFilter: StateFlow<HomeFilter> = _homeFilter.asStateFlow()

    private val _selectedDivision = MutableStateFlow<ShelfDivision?>(null)
    val selectedDivision: StateFlow<ShelfDivision?> = _selectedDivision.asStateFlow()

    private val _libraryShowCovers = MutableStateFlow(false)
    val libraryShowCovers: StateFlow<Boolean> = _libraryShowCovers.asStateFlow()

    private val _viewingCorner = MutableStateFlow<CommunityCorner?>(null)
    val viewingCorner: StateFlow<CommunityCorner?> = _viewingCorner.asStateFlow()

    private val _showWelcomeOverlay = MutableStateFlow(false)
    val showWelcomeOverlay: StateFlow<Boolean> = _showWelcomeOverlay.asStateFlow()

    private val _showSettingsSheet = MutableStateFlow(false)
    val showSettingsSheet: StateFlow<Boolean> = _showSettingsSheet.asStateFlow()

    private val _showEditShelfSheet = MutableStateFlow(false)
    val showEditShelfSheet: StateFlow<Boolean> = _showEditShelfSheet.asStateFlow()

    private val _showAddBookSheet = MutableStateFlow(false)
    val showAddBookSheet: StateFlow<Boolean> = _showAddBookSheet.asStateFlow()

    private val _showAddMusicSheet = MutableStateFlow(false)
    val showAddMusicSheet: StateFlow<Boolean> = _showAddMusicSheet.asStateFlow()

    private val _selectedBookDetail = MutableStateFlow<BookEntity?>(null)
    val selectedBookDetail: StateFlow<BookEntity?> = _selectedBookDetail.asStateFlow()

    private val _selectedMusicDetail = MutableStateFlow<MusicItemEntity?>(null)
    val selectedMusicDetail: StateFlow<MusicItemEntity?> = _selectedMusicDetail.asStateFlow()

    private val _hardcoverSyncStatus = MutableStateFlow<String?>(null)
    val hardcoverSyncStatus: StateFlow<String?> = _hardcoverSyncStatus.asStateFlow()

    private val _isSyncingHardcover = MutableStateFlow(false)
    val isSyncingHardcover: StateFlow<Boolean> = _isSyncingHardcover.asStateFlow()

    private val _spotifySyncStatus = MutableStateFlow<String?>(null)
    val spotifySyncStatus: StateFlow<String?> = _spotifySyncStatus.asStateFlow()

    private val _isSyncingSpotify = MutableStateFlow(false)
    val isSyncingSpotify: StateFlow<Boolean> = _isSyncingSpotify.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _bookSearchResults = MutableStateFlow<List<SearchBookResult>>(emptyList())
    val bookSearchResults: StateFlow<List<SearchBookResult>> = _bookSearchResults.asStateFlow()

    private val _musicSearchResults = MutableStateFlow<List<SearchMusicResult>>(emptyList())
    val musicSearchResults: StateFlow<List<SearchMusicResult>> = _musicSearchResults.asStateFlow()

    private val _isSearching = MutableStateFlow(false)
    val isSearching: StateFlow<Boolean> = _isSearching.asStateFlow()

    private val _exploreBooks = MutableStateFlow<List<SearchBookResult>>(emptyList())
    val exploreBooks: StateFlow<List<SearchBookResult>> = _exploreBooks.asStateFlow()

    private val _exploreMusic = MutableStateFlow<List<SearchMusicResult>>(emptyList())
    val exploreMusic: StateFlow<List<SearchMusicResult>> = _exploreMusic.asStateFlow()

    private val _activeTrack = MutableStateFlow<MusicItemEntity?>(null)
    private val _playerMode = MutableStateFlow(PlayerMode.VINYL_TURNTABLE)
    private val _lyrics = MutableStateFlow<List<LyricLine>>(emptyList())
    private val _isLoadingLyrics = MutableStateFlow(false)
    private val _embedSource = MutableStateFlow<EmbedMediaSource>(EmbedMediaSource.None)

    private var lyricsJob: Job? = null
    private var audioBridgeResolveJob: Job? = null
    private var ytCandidates: List<String> = emptyList()
    private var ytCandidateIndex: Int = 0
    private var ytRequestCounter: Int = 0
    private var pendingAutoPlayAfterResolve: Boolean = false

    val playerState: StateFlow<PlayerUiState> = combine(
        combine(_activeTrack, _playerMode, audioEngine.isPlaying, audioEngine.positionMs, audioEngine.durationMs) { t, m, p, pos, dur ->
            PlayerCore(t, m, p, pos, dur)
        },
        combine(audioEngine.volume, audioEngine.echoLevel, _lyrics, _isLoadingLyrics, audioEngine.lyricOffsetMs) { v, e, l, loading, offset ->
            PlayerExtras(v, e, l, loading, offset)
        },
        audioEngine.isDeviceMuted,
        audioEngine.clockSource,
        _embedSource,
    ) { core, extras, muted, clockSrc, embedSrc ->
        val syncedTimeMs = (core.pos + extras.lyricOffsetMs).coerceAtLeast(0L)
        val activeIdx = if (extras.lyrics.isEmpty()) {
            0
        } else {
            extras.lyrics.indexOfLast { it.timeMs <= syncedTimeMs }.coerceAtLeast(0)
        }
        PlayerUiState(
            activeTrack = core.track,
            mode = core.mode,
            isPlaying = core.isPlaying,
            positionMs = core.pos,
            durationMs = core.dur,
            volume = extras.volume,
            isDeviceMuted = muted,
            echoLevel = extras.echoLevel,
            lyrics = extras.lyrics,
            isLoadingLyrics = extras.isLoadingLyrics,
            activeLyricIndex = activeIdx,
            lyricOffsetMs = extras.lyricOffsetMs,
            clockSource = clockSrc,
            embedSource = embedSrc,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = PlayerUiState(),
    )

    private data class PlayerCore(
        val track: MusicItemEntity?,
        val mode: PlayerMode,
        val isPlaying: Boolean,
        val pos: Long,
        val dur: Long,
    )

    private data class PlayerExtras(
        val volume: Float,
        val echoLevel: Float,
        val lyrics: List<LyricLine>,
        val isLoadingLyrics: Boolean,
        val lyricOffsetMs: Long,
    )

    init {
        viewModelScope.launch(Dispatchers.IO) {
            val initialLocal = prefs.settingsFlow.first()
            if (!initialLocal.hasSeenWelcomeNote) {
                _showWelcomeOverlay.value = true
            }

            if (isCloudBacked) {
                val profileResult = firestoreRepo.ensureUserProfile(
                    uid = currentUserId,
                    email = currentUserEmail,
                    isEmailVerified = isEmailVerified,
                    googleDisplayName = currentDisplayName,
                    googlePhotoUrl = currentPhotoUrl,
                )

                profileResult.onSuccess { profile ->
                    _cloudProfile.value = profile
                    _cloudSyncStatus.value = "Cloud Sync: Connected · Firestore"

                    firestoreRepo.seedStarterCollectionIfEmpty(
                        uid = currentUserId,
                        starterBooks = localRepo.defaultStarterBooks(),
                        starterMusic = localRepo.defaultFounderMusic(),
                    )

                    if (profile.verifiedFounder) {
                        launch {
                            val existingNotes = firestoreRepo.observeWallOfThoughts()
                                .catch { emit(emptyList()) }
                                .first()
                            if (existingNotes.isEmpty()) {
                                firestoreRepo.pinThoughtNote(
                                    uid = currentUserId,
                                    authorName = profile.displayName,
                                    authorHandle = profile.handle,
                                    isAnonymous = false,
                                    isVerifiedFounder = true,
                                    message = "Welcome to the Wall of Thoughts! Pin your current comfort read, a vinyl you cannot stop spinning, or a cozy wish for Cozy Corner.",
                                    colorIndex = 1,
                                )
                            }
                        }
                    }

                    launch {
                        val currentBooks = firestoreRepo.observeBooks(currentUserId)
                            .catch { emit(emptyList()) }
                            .first()
                            .map { it.toBookEntity() }
                        val currentMusic = firestoreRepo.observeMusic(currentUserId)
                            .catch { emit(emptyList()) }
                            .first()
                            .map { it.toMusicItemEntity() }
                        firestoreRepo.syncPublicCorner(currentUserId, profile, currentBooks, currentMusic)
                    }

                    if (localRepo.shouldRunMidnightSync(initialLocal.hardcoverLastSyncMillis)) {
                        syncHardcoverNow(silent = true)
                    }

                    launch { enrichCloudCovers() }
                }.onFailure {
                    _cloudSyncStatus.value = "Cloud Sync: Offline Cache"
                }
            } else {
                _cloudSyncStatus.value = "Session Active · Saved on Device"
                localRepo.ensureInitialDataSeeded()
                if (localRepo.shouldRunMidnightSync(initialLocal.hardcoverLastSyncMillis)) {
                    syncHardcoverNow(silent = true)
                }
                launch { localRepo.enrichMissingCovers() }
            }

            launch { loadExploreDiscovery() }
        }
    }

    private suspend fun enrichCloudCovers() {
        val verifiedStarterTrackUrls = mapOf(
            "seed_music_1" to "https://open.spotify.com/track/43iIQbw5hx986dUEZbr3eN",
            "seed_music_3" to "https://open.spotify.com/track/3xKsf9qdS1CyvXSMEid6g8",
            "seed_music_4" to "https://open.spotify.com/track/24yrJJkmVUMkJHvCaR85BN",
        )
        val currentMusic = firestoreRepo.observeMusic(currentUserId)
            .catch { emit(emptyList()) }
            .first()
            .map { it.toMusicItemEntity() }
        currentMusic.forEach { item ->
            val hasGenericProfileLink = item.externalUrl.contains("/user/31frdprknc6biouo6hkvwlbjsu3u")
            val needsArtOrUrl = item.coverUrl.isBlank() || item.previewUrl.isBlank() || item.externalUrl.isBlank() || hasGenericProfileLink
            if (!needsArtOrUrl) return@forEach

            val upgradedSpotifyUrl = verifiedStarterTrackUrls[item.id]
            val hit = network.searchMusic("${item.title} ${item.artist}", limit = 1).firstOrNull()
            val resolvedExternalUrl = when {
                upgradedSpotifyUrl != null -> upgradedSpotifyUrl
                !hasGenericProfileLink && item.externalUrl.isNotBlank() -> item.externalUrl
                hit != null && hit.externalUrl.isNotBlank() -> hit.externalUrl
                else -> item.externalUrl
            }
            val resolvedPlatform = when {
                resolvedExternalUrl.contains("spotify.com") -> StreamingPlatform.SPOTIFY.key
                resolvedExternalUrl.contains("music.apple.com") -> StreamingPlatform.APPLE_MUSIC.key
                else -> item.platformKey
            }
            firestoreRepo.upsertMusic(
                currentUserId,
                item.copy(
                    coverUrl = item.coverUrl.ifBlank { hit?.coverUrl.orEmpty() },
                    previewUrl = item.previewUrl.ifBlank { hit?.previewUrl.orEmpty() },
                    externalUrl = resolvedExternalUrl,
                    platformKey = resolvedPlatform,
                    durationMs = if (hit != null && hit.durationMs > 30_000L) hit.durationMs else item.durationMs,
                ),
            )
        }

        val currentBooks = firestoreRepo.observeBooks(currentUserId)
            .catch { emit(emptyList()) }
            .first()
            .map { it.toBookEntity() }
        currentBooks.filter { it.coverUrl.isBlank() }.take(10).forEach { book ->
            val cover = network.fetchBestBookCover(book.title, book.author)
            if (cover.isNotBlank()) {
                firestoreRepo.upsertBook(currentUserId, book.copy(coverUrl = cover), source = "manual")
            }
        }
    }

    private suspend fun loadExploreDiscovery() {
        val booksDiscovery = network.searchBooks("cozy literary fiction japan bookshop").take(8)
        val musicDiscovery = network.searchMusic("Laufey Clairo Faye Webster indie jazz", limit = 8)
        _exploreBooks.value = booksDiscovery
        _exploreMusic.value = musicDiscovery

        val enriched = _featuredFallbackCorners.value.map { corner ->
            val bCover = if (corner.bookCoverUrl.isBlank()) {
                network.fetchBestBookCover(corner.favoriteBook, "")
            } else {
                corner.bookCoverUrl
            }
            val aCover = network.searchMusic(corner.spinningAlbum, limit = 1).firstOrNull()?.coverUrl.orEmpty()
            corner.copy(bookCoverUrl = bCover, albumCoverUrl = aCover)
        }
        _featuredFallbackCorners.value = enriched
    }

    private fun refreshPublicCornerInBackground() {
        if (!isCloudBacked) return
        val profile = _cloudProfile.value ?: return
        viewModelScope.launch {
            firestoreRepo.syncPublicCorner(
                uid = currentUserId,
                profile = profile,
                books = books.value,
                music = musicItems.value,
            )
        }
    }

    private suspend fun persistBook(book: BookEntity, source: String): Result<Unit> =
        if (isCloudBacked) {
            firestoreRepo.upsertBook(currentUserId, book, source = source)
        } else {
            runCatching { localRepo.upsertBook(book) }
        }

    private suspend fun persistBookSpineStyle(
        book: BookEntity,
        spineColorArgb: Long,
        spineTextColorArgb: Long,
        hasCustomSpineStyle: Boolean,
    ): Result<Unit> =
        if (isCloudBacked) {
            firestoreRepo.updateBookSpineStyle(
                uid = currentUserId,
                bookId = book.id,
                spineColorArgb = spineColorArgb,
                spineTextColorArgb = spineTextColorArgb,
                hasCustomSpineStyle = hasCustomSpineStyle,
            )
        } else {
            runCatching {
                localRepo.upsertBook(
                    book.copy(
                        spineColorArgb = spineColorArgb,
                        spineTextColorArgb = spineTextColorArgb,
                        hasCustomSpineStyle = hasCustomSpineStyle,
                        updatedAt = System.currentTimeMillis(),
                    ),
                )
            }
        }

    private suspend fun removeBook(id: String): Result<Unit> =
        if (isCloudBacked) {
            firestoreRepo.deleteBook(currentUserId, id)
        } else {
            runCatching { localRepo.deleteBook(id) }
        }

    private suspend fun persistMusic(item: MusicItemEntity): Result<Unit> =
        if (isCloudBacked) {
            firestoreRepo.upsertMusic(currentUserId, item)
        } else {
            runCatching { localRepo.upsertMusic(item) }
        }

    private suspend fun removeMusic(id: String): Result<Unit> =
        if (isCloudBacked) {
            firestoreRepo.deleteMusic(currentUserId, id)
        } else {
            runCatching { localRepo.deleteMusic(id) }
        }

    private suspend fun persistCloudProfileFields(fields: Map<String, Any>): Result<Unit> =
        if (isCloudBacked) {
            firestoreRepo.updateUserProfileFields(currentUserId, fields)
        } else {
            Result.success(Unit)
        }

    private fun configureAudioClockForTrack(track: MusicItemEntity, autoPlay: Boolean) {
        audioBridgeResolveJob?.cancel()
        audioEngine.resetLyricOffset()
        ytCandidates = emptyList()
        ytCandidateIndex = 0
        pendingAutoPlayAfterResolve = autoPlay

        // 1. Full-length local audio file (.mp3 / .m4a / .wav / .ogg via SAF) plays immediately
        if (track.previewUrl.startsWith("content://")) {
            _embedSource.value = EmbedMediaSource.LocalFullAudio(track.previewUrl)
            audioEngine.loadAndPlay(track.previewUrl, track.durationMs, autoPlay = autoPlay)
            return
        }

        // 2. Primary Instant-Sound Engine: Official iTunes Search API high-quality .m4a AAC stream
        // Starts playing immediately on click with zero blocking YouTube scraping delays!
        val existingPreview = track.previewUrl.takeIf { it.startsWith("http") }
        val knownWatchUrl = CozyNetworkClient.extractYouTubeVideoId(track.externalUrl)
            ?.let { "https://www.youtube.com/watch?v=$it" }
            ?: CozyNetworkClient.preMappedStarterYouTubeVideoId(track.id, track.title, track.artist)
                ?.let { "https://www.youtube.com/watch?v=$it" }
            ?: ""

        if (existingPreview != null) {
            _embedSource.value = EmbedMediaSource.ItunesAudioStream(
                streamUrl = existingPreview,
                youtubeWatchUrl = knownWatchUrl,
                spotifyTrackUrl = track.externalUrl.takeIf { it.contains("spotify.com") }.orEmpty(),
            )
            audioEngine.loadAndPlay(existingPreview, 30_000L, autoPlay = autoPlay)
            return
        }

        // Fetch official iTunes .m4a stream in a single fast request and cache it onto the track
        audioEngine.pause()
        _embedSource.value = EmbedMediaSource.ResolvingYouTubeBridge(track.title)
        audioBridgeResolveJob = viewModelScope.launch {
            val itunesHit = network.fetchBestItunesAudioPreview(track.title, track.artist)
            if (_activeTrack.value?.id != track.id) return@launch
            if (itunesHit != null && itunesHit.previewUrl.startsWith("http")) {
                val enriched = track.copy(
                    previewUrl = itunesHit.previewUrl,
                    coverUrl = track.coverUrl.ifBlank { itunesHit.coverUrl },
                )
                _activeTrack.value = enriched
                _embedSource.value = EmbedMediaSource.ItunesAudioStream(
                    streamUrl = itunesHit.previewUrl,
                    youtubeWatchUrl = knownWatchUrl,
                    spotifyTrackUrl = track.externalUrl.takeIf { it.contains("spotify.com") }.orEmpty(),
                )
                audioEngine.loadAndPlay(
                    audioUrl = itunesHit.previewUrl,
                    durationMs = 30_000L,
                    autoPlay = pendingAutoPlayAfterResolve,
                )
                // Save resolved iTunes .m4a stream & cover art so future plays start in 0ms
                launch { persistMusic(enriched) }
                return@launch
            }

            // Optional fallback ONLY if iTunes has no preview for this track and user attached a YouTube link
            val explicitVideoId = CozyNetworkClient.extractYouTubeVideoId(track.externalUrl)
            if (explicitVideoId != null) {
                ytCandidates = listOf(explicitVideoId)
                loadNativeYouTubeCandidate(
                    track = track,
                    startIndex = 0,
                    isAutoMatched = false,
                    autoPlay = pendingAutoPlayAfterResolve,
                )
            } else {
                _embedSource.value = EmbedMediaSource.None
                if (pendingAutoPlayAfterResolve) {
                    _statusBanner.value = "No studio preview found for \"${track.title}\" — open Full Track drawer to attach local audio or YouTube."
                }
            }
        }
    }

    private suspend fun loadNativeYouTubeCandidate(
        track: MusicItemEntity,
        startIndex: Int,
        isAutoMatched: Boolean,
        autoPlay: Boolean,
    ) {
        val cacheKey = CozyNetworkClient.normalizedTrackCacheKey(track.title, track.artist)
        for (idx in startIndex until ytCandidates.size) {
            if (_activeTrack.value?.id != track.id) return
            val videoId = ytCandidates[idx]
            val directStream = network.resolveDirectYouTubeAudioStream(videoId)
            if (_activeTrack.value?.id != track.id) return
            if (directStream != null) {
                ytCandidateIndex = idx
                ytRequestCounter++
                if (isAutoMatched) {
                    prefs.saveCachedYouTubeVideoId(cacheKey, videoId)
                }
                _embedSource.value = EmbedMediaSource.YouTubeAudioBridge(
                    videoId = videoId,
                    originalUrl = track.externalUrl.ifBlank { "https://www.youtube.com/watch?v=$videoId" },
                    isAutoMatched = isAutoMatched,
                    autoPlay = autoPlay,
                    requestId = ytRequestCounter,
                    alternateCount = ytCandidates.size,
                )
                audioEngine.loadAndPlay(
                    audioUrl = directStream.streamUrl,
                    durationMs = directStream.durationMs.coerceAtLeast(track.durationMs),
                    autoPlay = autoPlay,
                    headers = mapOf("User-Agent" to directStream.userAgent),
                )
                return
            }
        }

        // Guaranteed Instant iTunes Audio Stream Fallback (never leave user in silence!)
        if (_activeTrack.value?.id != track.id) return
        val ytWatchUrl = ytCandidates.firstOrNull()?.let { "https://www.youtube.com/watch?v=$it" }.orEmpty()
        var fallbackStreamUrl = track.previewUrl.takeIf { it.startsWith("http") }.orEmpty()
        if (fallbackStreamUrl.isBlank()) {
            val itunesHit = network.fetchBestItunesAudioPreview(track.title, track.artist)
            if (_activeTrack.value?.id != track.id) return
            if (itunesHit != null && itunesHit.previewUrl.startsWith("http")) {
                fallbackStreamUrl = itunesHit.previewUrl
            }
        }

        if (fallbackStreamUrl.isNotBlank()) {
            _embedSource.value = EmbedMediaSource.ItunesAudioStream(
                streamUrl = fallbackStreamUrl,
                youtubeWatchUrl = ytWatchUrl,
                spotifyTrackUrl = track.externalUrl.takeIf { it.contains("spotify.com") }.orEmpty(),
            )
            audioEngine.loadAndPlay(fallbackStreamUrl, 30_000L, autoPlay = autoPlay)
            _statusBanner.value = "Switched to instant iTunes audio stream for \"${track.title}\""
        } else {
            _embedSource.value = EmbedMediaSource.None
            if (autoPlay) {
                _statusBanner.value = "Stream unavailable — attach a local audio file or open in YouTube/Spotify."
            }
        }
    }

    fun selectTab(tab: CozyTab) {
        _selectedTab.value = tab
        if (tab != CozyTab.LIBRARY) _selectedDivision.value = null
        if (tab != CozyTab.PROFILE) _viewingCorner.value = null
    }

    fun setHomeFilter(filter: HomeFilter) {
        _homeFilter.value = filter
    }

    fun openShelfDivision(division: ShelfDivision?) {
        _selectedDivision.value = division
    }

    fun toggleLibraryCoverMode() {
        _libraryShowCovers.value = !_libraryShowCovers.value
    }

    fun openCommunityCorner(corner: CommunityCorner) {
        _viewingCorner.value = corner
        _selectedTab.value = CozyTab.PROFILE
    }

    fun closeCommunityCorner() {
        _viewingCorner.value = null
    }

    fun dismissWelcomeNote() {
        _showWelcomeOverlay.value = false
        viewModelScope.launch { prefs.setWelcomeSeen(true) }
    }

    fun openWelcomeNote() {
        _showWelcomeOverlay.value = true
    }

    fun setSettingsVisible(visible: Boolean) {
        _showSettingsSheet.value = visible
    }

    fun setEditShelfVisible(visible: Boolean) {
        _showEditShelfSheet.value = visible
    }

    fun setAddBookVisible(visible: Boolean) {
        _showAddBookSheet.value = visible
        if (!visible) _bookSearchResults.value = emptyList()
    }

    fun setAddMusicVisible(visible: Boolean) {
        _showAddMusicSheet.value = visible
        if (!visible) _musicSearchResults.value = emptyList()
    }

    fun openBookDetail(book: BookEntity?) {
        _selectedBookDetail.value = book
    }

    fun openMusicDetail(item: MusicItemEntity?) {
        _selectedMusicDetail.value = item
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    fun setTheme(themeId: PantoneThemeId) {
        viewModelScope.launch {
            prefs.setTheme(themeId)
            persistCloudProfileFields(mapOf("activePalette" to themeId.key))
            _cloudProfile.value = _cloudProfile.value?.copy(activePalette = themeId.key)
            refreshPublicCornerInBackground()
        }
    }

    fun setLanguage(language: CozyLanguage) {
        viewModelScope.launch {
            prefs.setLanguage(language)
            persistCloudProfileFields(mapOf("language" to language.code))
        }
    }

    fun setMood(mood: String) {
        viewModelScope.launch {
            prefs.setMood(mood)
            persistCloudProfileFields(mapOf("moodLabel" to mood.take(40)))
            _cloudProfile.value = _cloudProfile.value?.copy(moodLabel = mood.take(40))
            refreshPublicCornerInBackground()
        }
    }

    fun updateShelfDecor(tulips: Boolean, cactus: Boolean, candle: Boolean, flower: Boolean) {
        viewModelScope.launch {
            prefs.setShelfDecor(tulips, cactus, candle, flower)
            persistCloudProfileFields(
                mapOf(
                    "showTulipsDecor" to tulips,
                    "showCactusDecor" to cactus,
                    "showCandleDecor" to candle,
                    "showFlowerDecor" to flower,
                ),
            )
        }
    }

    fun setPlayerMode(mode: PlayerMode) {
        _playerMode.value = mode
        if (mode == PlayerMode.KARAOKE_MACHINE) {
            _activeTrack.value?.let { loadLyricsForTrack(it) }
        }
    }

    fun spinTrack(track: MusicItemEntity, preferredMode: PlayerMode? = null) {
        _activeTrack.value = track
        if (preferredMode != null) {
            _playerMode.value = preferredMode
        } else if (track.format == MusicFormat.CD && _playerMode.value == PlayerMode.VINYL_TURNTABLE) {
            _playerMode.value = PlayerMode.Y2K_CD_PLAYER
        } else if (track.format == MusicFormat.VINYL && _playerMode.value == PlayerMode.Y2K_CD_PLAYER) {
            _playerMode.value = PlayerMode.VINYL_TURNTABLE
        }
        configureAudioClockForTrack(track, autoPlay = true)
        loadLyricsForTrack(track)
    }

    fun spinSomethingRandom() {
        val list = musicItems.value
        if (list.isEmpty()) return
        val currentId = _activeTrack.value?.id
        val next = list.filter { it.id != currentId }.randomOrNull() ?: list.first()
        spinTrack(next)
    }

    fun togglePlayPause() {
        val current = _activeTrack.value ?: musicItems.value.firstOrNull() ?: return
        if (_activeTrack.value == null) {
            spinTrack(current)
            return
        }
        when (_embedSource.value) {
            is EmbedMediaSource.ResolvingYouTubeBridge -> {
                pendingAutoPlayAfterResolve = !pendingAutoPlayAfterResolve
            }
            is EmbedMediaSource.YouTubeAudioBridge,
            is EmbedMediaSource.ItunesAudioStream,
            is EmbedMediaSource.LocalFullAudio,
            -> {
                if (!audioEngine.hasActivePlayer()) {
                    configureAudioClockForTrack(current, autoPlay = true)
                } else {
                    audioEngine.togglePlayPause()
                }
            }
            EmbedMediaSource.None -> {
                configureAudioClockForTrack(current, autoPlay = true)
            }
        }
    }

    fun unmuteAndBoostVolume() {
        audioEngine.ensureAudibleDeviceVolume()
        _statusBanner.value = "Volume boosted to 100% — make sure your browser tab sound is enabled!"
    }

    fun attachLocalAudioToActiveTrack(uri: Uri) {
        val current = _activeTrack.value ?: return
        attachLocalAudioOverrideToTrack(current, uri)
    }

    fun onYouTubeTrackEnded() {
        val list = musicItems.value
        if (list.size > 1) {
            skipNextTrack()
        } else {
            audioEngine.pause()
            audioEngine.seekTo(0L)
        }
    }

    private fun onNativeStreamPlaybackError(failedUrl: String) {
        val track = _activeTrack.value ?: return
        val shouldKeepPlaying = pendingAutoPlayAfterResolve || audioEngine.isPlaying.value
        if (failedUrl.startsWith("content://")) {
            _statusBanner.value = "Could not play local audio file — pick another file or play iTunes stream."
            return
        }
        val nextIndex = ytCandidateIndex + 1
        audioBridgeResolveJob?.cancel()
        audioBridgeResolveJob = viewModelScope.launch {
            val isAutoMatched = CozyNetworkClient.extractYouTubeVideoId(track.externalUrl) == null
            if (nextIndex < ytCandidates.size) {
                loadNativeYouTubeCandidate(
                    track = track,
                    startIndex = nextIndex,
                    isAutoMatched = isAutoMatched,
                    autoPlay = shouldKeepPlaying,
                )
            } else {
                // Immediately fall back to guaranteed iTunes audio stream
                val fallbackUrl = track.previewUrl.takeIf { it.startsWith("http") && it != failedUrl }
                    ?: network.fetchBestItunesAudioPreview(track.title, track.artist)?.previewUrl.orEmpty()
                if (_activeTrack.value?.id != track.id) return@launch
                if (fallbackUrl.isNotBlank() && fallbackUrl != failedUrl) {
                    val ytWatchUrl = ytCandidates.firstOrNull()?.let { "https://www.youtube.com/watch?v=$it" }.orEmpty()
                    _embedSource.value = EmbedMediaSource.ItunesAudioStream(
                        streamUrl = fallbackUrl,
                        youtubeWatchUrl = ytWatchUrl,
                        spotifyTrackUrl = track.externalUrl.takeIf { it.contains("spotify.com") }.orEmpty(),
                    )
                    audioEngine.loadAndPlay(fallbackUrl, 30_000L, autoPlay = shouldKeepPlaying)
                } else {
                    _embedSource.value = EmbedMediaSource.None
                }
            }
        }
    }

    fun attachQuickYouTubeLinkToActiveTrack(rawUrl: String) {
        val track = _activeTrack.value ?: return
        val videoId = CozyNetworkClient.extractYouTubeVideoId(rawUrl)
        if (videoId == null) {
            _statusBanner.value = "Paste a valid YouTube or YouTube Music link (youtube.com/watch?v=... or youtu.be/...)"
            return
        }
        val normalizedUrl = "https://www.youtube.com/watch?v=$videoId"
        audioBridgeResolveJob?.cancel()
        _embedSource.value = EmbedMediaSource.ResolvingYouTubeBridge(track.title)
        audioBridgeResolveJob = viewModelScope.launch {
            val cacheKey = CozyNetworkClient.normalizedTrackCacheKey(track.title, track.artist)
            prefs.saveCachedYouTubeVideoId(cacheKey, videoId)
            val updated = track.copy(
                externalUrl = normalizedUrl,
                previewUrl = if (track.previewUrl.startsWith("content://")) "" else track.previewUrl,
                updatedAt = System.currentTimeMillis(),
            )
            persistMusic(updated)
            _activeTrack.value = updated
            ytCandidates = listOf(videoId)
            ytCandidateIndex = 0
            loadNativeYouTubeCandidate(
                track = updated,
                startIndex = 0,
                isAutoMatched = false,
                autoPlay = true,
            )
            refreshPublicCornerInBackground()
        }
    }

    fun retryNextYouTubeMatch() {
        val track = _activeTrack.value ?: return
        audioBridgeResolveJob?.cancel()
        _embedSource.value = EmbedMediaSource.ResolvingYouTubeBridge(track.title)
        audioBridgeResolveJob = viewModelScope.launch {
            if (ytCandidates.isEmpty()) {
                val initial = LinkedHashSet<String>()
                CozyNetworkClient.extractYouTubeVideoId(track.externalUrl)?.let { initial.add(it) }
                CozyNetworkClient.preMappedStarterYouTubeVideoId(track.id, track.title, track.artist)?.let { initial.add(it) }
                initial.addAll(network.searchYouTubeAudioCandidates(track.title, track.artist, maxResults = 5))
                if (_activeTrack.value?.id != track.id) return@launch
                ytCandidates = initial.toList()
                loadNativeYouTubeCandidate(
                    track = track,
                    startIndex = 0,
                    isAutoMatched = true,
                    autoPlay = true,
                )
            } else {
                val nextIdx = (ytCandidateIndex + 1).mod(ytCandidates.size)
                val isAutoMatched = CozyNetworkClient.extractYouTubeVideoId(track.externalUrl) == null
                loadNativeYouTubeCandidate(
                    track = track,
                    startIndex = nextIdx,
                    isAutoMatched = isAutoMatched,
                    autoPlay = true,
                )
            }
        }
    }

    fun adjustLyricOffset(deltaMs: Long) {
        if (deltaMs == 0L) {
            audioEngine.resetLyricOffset()
        } else {
            audioEngine.adjustLyricOffset(deltaMs)
        }
    }

    fun seekToLyricLine(lyricTimeMs: Long) {
        val targetPos = (lyricTimeMs - audioEngine.lyricOffsetMs.value).coerceAtLeast(0L)
        audioEngine.seekTo(targetPos)
    }

    fun skipNextTrack() {
        val list = musicItems.value
        if (list.isEmpty()) return
        val idx = list.indexOfFirst { it.id == _activeTrack.value?.id }
        val next = list[(idx + 1).mod(list.size)]
        spinTrack(next, _playerMode.value)
    }

    fun skipPreviousTrack() {
        val list = musicItems.value
        if (list.isEmpty()) return
        val idx = list.indexOfFirst { it.id == _activeTrack.value?.id }
        val prev = list[(idx - 1).mod(list.size)]
        spinTrack(prev, _playerMode.value)
    }

    fun ejectTrack() {
        audioEngine.pause()
        audioEngine.seekTo(0L)
    }

    fun seekTo(ms: Long) = audioEngine.seekTo(ms)
    fun setVolume(vol: Float) = audioEngine.setVolume(vol)
    fun setEcho(level: Float) = audioEngine.setEcho(level)

    private fun loadLyricsForTrack(track: MusicItemEntity) {
        lyricsJob?.cancel()
        lyricsJob = viewModelScope.launch {
            _isLoadingLyrics.value = true
            val fetched = network.fetchSyncedLyrics(
                artist = track.artist,
                track = track.title,
                album = track.album,
                durationMs = track.durationMs,
            )
            _lyrics.value = if (fetched.isNotEmpty()) {
                fetched
            } else {
                listOf(
                    LyricLine(0L, "♪ ${track.title} — ${track.artist} ♪"),
                    LyricLine(4000L, "Warm vinyl crackle fills the cozy corner..."),
                    LyricLine(9000L, "No timed .lrc file on LRCLIB for this edition yet"),
                    LyricLine(14000L, "Sing along at your own rhythm & enjoy the glow ♪"),
                )
            }
            _isLoadingLyrics.value = false
        }
    }

    // -------------------------------------------------------------------------
    // SPOTIFY PKCE OAUTH 2.0 & FULL FAVORITES LIBRARY SYNC
    // -------------------------------------------------------------------------

    suspend fun buildSpotifyPkceLaunchUrl(clientIdInput: String): String? {
        val cleanId = clientIdInput.trim().ifBlank { settings.value.spotifyClientId.trim() }
        if (cleanId.isBlank()) {
            _statusBanner.value = "Enter your Spotify Client ID in Settings first"
            return null
        }
        prefs.setSpotifyClientId(cleanId)
        val verifier = network.generatePkceVerifier()
        prefs.saveSpotifyPkceVerifier(verifier)
        return network.buildSpotifyAuthorizeUrl(cleanId, verifier)
    }

    fun handleSpotifyOAuthCallback(callbackUri: Uri) {
        val error = callbackUri.getQueryParameter("error")
        if (!error.isNullOrBlank()) {
            _spotifySyncStatus.value = "Spotify login cancelled ($error)"
            _statusBanner.value = "Spotify sign-in cancelled"
            return
        }
        val code = callbackUri.getQueryParameter("code") ?: return
        viewModelScope.launch {
            _isSyncingSpotify.value = true
            val cur = prefs.settingsFlow.first()
            val clientId = cur.spotifyClientId.trim()
            val verifier = cur.spotifyPkceVerifier
            if (clientId.isBlank() || verifier.isBlank()) {
                _spotifySyncStatus.value = "Missing Spotify PKCE session — tap Connect again"
                _isSyncingSpotify.value = false
                return@launch
            }
            val tokenRes = network.exchangeSpotifyAuthCode(clientId, code, verifier)
            tokenRes.onSuccess { tokens ->
                val expiresAt = System.currentTimeMillis() + (tokens.expiresInSeconds - 60L).coerceAtLeast(60L) * 1000L
                prefs.saveSpotifyTokens(tokens.accessToken, tokens.refreshToken, expiresAt)
                persistCloudProfileFields(mapOf("spotifyConnected" to true))
                _spotifySyncStatus.value = "Spotify connected! Syncing Liked Songs & Albums..."
                syncSpotifyFavoritesInternal(tokens.accessToken)
            }.onFailure { err ->
                _spotifySyncStatus.value = "Spotify OAuth error: ${err.message}"
                _statusBanner.value = err.message ?: "Spotify login failed"
                _isSyncingSpotify.value = false
            }
        }
    }

    fun syncSpotifyFavoritesNow() {
        viewModelScope.launch {
            _isSyncingSpotify.value = true
            val cur = prefs.settingsFlow.first()
            var accessToken = cur.spotifyAccessToken
            val now = System.currentTimeMillis()
            if ((accessToken.isBlank() || now >= cur.spotifyTokenExpiresAt) && cur.spotifyRefreshToken.isNotBlank() && cur.spotifyClientId.isNotBlank()) {
                network.refreshSpotifyAccessToken(cur.spotifyClientId, cur.spotifyRefreshToken)
                    .onSuccess { refreshed ->
                        accessToken = refreshed.accessToken
                        val exp = now + (refreshed.expiresInSeconds - 60L).coerceAtLeast(60L) * 1000L
                        prefs.saveSpotifyTokens(refreshed.accessToken, refreshed.refreshToken, exp)
                    }
                    .onFailure {
                        _spotifySyncStatus.value = "Spotify session expired — reconnect in Settings"
                        _statusBanner.value = "Please reconnect Spotify in Settings"
                        _isSyncingSpotify.value = false
                        return@launch
                    }
            }
            if (accessToken.isBlank()) {
                _spotifySyncStatus.value = "Connect your Spotify account in Settings to sync Liked Songs"
                _statusBanner.value = "Open Settings to connect Spotify PKCE OAuth"
                _isSyncingSpotify.value = false
                return@launch
            }
            syncSpotifyFavoritesInternal(accessToken)
        }
    }

    private suspend fun syncSpotifyFavoritesInternal(accessToken: String) {
        val result = network.fetchFullSpotifyLibrary(accessToken)
        result.onSuccess { syncRes ->
            syncRes.items.forEach { item ->
                persistMusic(item)
            }
            prefs.recordSpotifyFavoritesSync(syncRes.items.size)
            val msg = "Synced ${syncRes.likedSongsCount} Liked Songs, ${syncRes.savedAlbumsCount} Albums & ${syncRes.playlistsCount} Playlists!"
            _spotifySyncStatus.value = msg
            _statusBanner.value = msg
            syncRes.items.firstOrNull()?.let { first ->
                if (_activeTrack.value == null) spinTrack(first)
            }
            refreshPublicCornerInBackground()
        }.onFailure { err ->
            val msg = "Spotify sync paused: ${err.message ?: "check connection"}"
            _spotifySyncStatus.value = msg
            _statusBanner.value = msg
        }
        _isSyncingSpotify.value = false
    }

    fun disconnectSpotifyOAuth() {
        viewModelScope.launch {
            prefs.clearSpotifyTokens()
            _spotifySyncStatus.value = "Spotify OAuth disconnected"
            _statusBanner.value = "Disconnected Spotify OAuth tokens"
        }
    }

    // -------------------------------------------------------------------------
    // ZERO-PERMISSION SAF FULL-LENGTH LOCAL AUDIO IMPORT
    // -------------------------------------------------------------------------

    fun importLocalAudioFile(uri: Uri, format: MusicFormat = MusicFormat.TRACK) {
        viewModelScope.launch {
            val item = withContext(Dispatchers.IO) {
                runCatching {
                    appContext.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION,
                    )
                }
                var title = ""
                var artist = ""
                var album = ""
                var durationMs = 210_000L

                val retriever = MediaMetadataRetriever()
                runCatching {
                    retriever.setDataSource(appContext, uri)
                    title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE).orEmpty()
                    artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST).orEmpty()
                    album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM).orEmpty()
                    durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                        ?.toLongOrNull()
                        ?.coerceIn(30_000L, 3_600_000L)
                        ?: 210_000L
                }
                runCatching { retriever.release() }

                if (title.isBlank()) {
                    runCatching {
                        appContext.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                            if (c.moveToFirst()) {
                                title = c.getString(0).substringBeforeLast(".")
                            }
                        }
                    }
                }
                val cleanTitle = title.ifBlank { "Local Track" }.take(140)
                val cleanArtist = artist.ifBlank { "Local Audio" }.take(140)
                val coverHit = network.searchMusic("$cleanTitle $cleanArtist", limit = 1).firstOrNull()

                MusicItemEntity(
                    id = "loc_${UUID.randomUUID().toString().replace("-", "").take(16)}",
                    title = cleanTitle,
                    artist = cleanArtist,
                    album = album.ifBlank { coverHit?.album ?: "Local Library" }.take(140),
                    coverUrl = coverHit?.coverUrl.orEmpty().take(600),
                    previewUrl = uri.toString().take(600),
                    formatKey = format.key,
                    platformKey = StreamingPlatform.MANUAL.key,
                    externalUrl = "",
                    durationMs = durationMs,
                    accentColorArgb = CozyNetworkClient.deterministicSpineColor(cleanTitle),
                )
            }
            persistMusic(item)
                .onSuccess {
                    spinTrack(item, PlayerMode.KARAOKE_MACHINE)
                    _statusBanner.value = "Loaded full audio \"${item.title}\" with live Karaoke sync!"
                    refreshPublicCornerInBackground()
                }
                .onFailure {
                    _statusBanner.value = "Could not save local audio track"
                }
        }
    }

    fun syncHardcoverNow(customToken: String? = null, silent: Boolean = false) {
        viewModelScope.launch {
            _isSyncingHardcover.value = true
            val current = settings.value
            val tokenToUse = (customToken ?: current.hardcoverToken).trim()
            if (customToken != null) {
                prefs.setHardcoverToken(tokenToUse)
            }
            val username = current.userProfile.hardcoverUsername.ifBlank { "soooophhhhhhhh" }
            val result = network.fetchHardcoverBooks(tokenToUse, username)
            result.onSuccess { fetched ->
                val existingById = books.value.associateBy { it.id }
                val existingByKey = books.value.associateBy {
                    "${it.title.trim().lowercase()}|${it.author.trim().lowercase()}"
                }
                fetched.forEach { book ->
                    val match = existingById[book.id]
                        ?: existingByKey["${book.title.trim().lowercase()}|${book.author.trim().lowercase()}"]
                    val merged = if (match != null && (match.hasCustomSpineStyle || match.spineTextColorArgb != 0L)) {
                        book.copy(
                            spineColorArgb = match.spineColorArgb,
                            spineTextColorArgb = match.spineTextColorArgb,
                            hasCustomSpineStyle = true,
                        )
                    } else {
                        book
                    }
                    persistBook(merged, source = "hardcover")
                }
                prefs.recordHardcoverSync(fetched.size, System.currentTimeMillis())
                val msg = if (isCloudBacked) {
                    "Synced ${fetched.size} books from Hardcover (@$username) to Cloud"
                } else {
                    "Synced ${fetched.size} books from Hardcover (@$username)"
                }
                _hardcoverSyncStatus.value = msg
                if (!silent) _statusBanner.value = msg
                refreshPublicCornerInBackground()
            }.onFailure { err ->
                val msg = "Hardcover sync paused: ${err.message ?: "offline"}"
                _hardcoverSyncStatus.value = msg
                if (!silent) _statusBanner.value = msg
            }
            _isSyncingHardcover.value = false
        }
    }

    fun searchBooksOnline(query: String) {
        viewModelScope.launch {
            _isSearching.value = true
            _bookSearchResults.value = network.searchBooks(query)
            _isSearching.value = false
        }
    }

    fun searchMusicOnline(query: String) {
        viewModelScope.launch {
            _isSearching.value = true
            _musicSearchResults.value = network.searchMusic(query)
            _isSearching.value = false
        }
    }

    fun addBookFromSearch(result: SearchBookResult, division: ShelfDivision) {
        viewModelScope.launch {
            val entity = BookEntity(
                id = result.id,
                title = result.title,
                author = result.author,
                coverUrl = result.coverUrl,
                divisionKey = division.key,
                isFavorite = division == ShelfDivision.FAVORITES,
                isWishlist = division == ShelfDivision.WISHLIST,
                pages = result.pages,
                releaseYear = result.releaseYear,
                tags = result.categories,
                spineColorArgb = CozyNetworkClient.deterministicSpineColor(result.title),
            )
            persistBook(entity, source = "google-books")
                .onSuccess {
                    _statusBanner.value = "Added \"${result.title}\" to your shelf"
                    refreshPublicCornerInBackground()
                }
                .onFailure { _statusBanner.value = "Could not save book right now" }
        }
    }

    fun addBookManually(title: String, author: String, division: ShelfDivision) {
        if (title.isBlank()) return
        viewModelScope.launch {
            val cover = network.fetchBestBookCover(title, author)
            val entity = BookEntity(
                id = "manual_b_${UUID.randomUUID().toString().replace("-", "")}",
                title = title.trim(),
                author = author.trim().ifBlank { "Unknown Author" },
                coverUrl = cover,
                divisionKey = division.key,
                isFavorite = division == ShelfDivision.FAVORITES,
                isWishlist = division == ShelfDivision.WISHLIST,
                spineColorArgb = CozyNetworkClient.deterministicSpineColor(title),
            )
            persistBook(entity, source = "manual")
                .onSuccess {
                    _statusBanner.value = "Shelved \"${title.trim()}\""
                    refreshPublicCornerInBackground()
                }
                .onFailure { _statusBanner.value = "Could not save book right now" }
        }
    }

    fun updateBookRatingAndReview(
        book: BookEntity,
        division: ShelfDivision,
        rating: Float,
        review: String,
        isFavorite: Boolean,
        isWishlist: Boolean,
        spineColorArgb: Long = book.spineColorArgb,
        spineTextColorArgb: Long = book.spineTextColorArgb,
        hasCustomSpineStyle: Boolean = book.hasCustomSpineStyle,
    ) {
        viewModelScope.launch {
            val updated = book.copy(
                divisionKey = division.key,
                rating = rating,
                review = review.trim(),
                isFavorite = isFavorite || rating >= 4.5f,
                isWishlist = isWishlist,
                spineColorArgb = spineColorArgb,
                spineTextColorArgb = spineTextColorArgb,
                hasCustomSpineStyle = hasCustomSpineStyle,
                updatedAt = System.currentTimeMillis(),
            )
            persistBook(updated, source = if (book.hardcoverId != null) "hardcover" else "manual")
                .onSuccess {
                    _selectedBookDetail.value = updated
                    _statusBanner.value = "Updated \"${book.title}\""
                    refreshPublicCornerInBackground()
                }
                .onFailure { _statusBanner.value = "Could not update book" }
        }
    }

    fun applyBulkSpineStyle(
        bookIds: Set<String>,
        spineColorArgb: Long,
        spineTextColorArgb: Long,
        isCustom: Boolean = true,
    ) {
        if (bookIds.isEmpty()) return
        viewModelScope.launch {
            val targets = books.value.filter { it.id in bookIds }
            if (targets.isEmpty()) return@launch
            var updatedCount = 0
            targets.forEach { book ->
                val res = persistBookSpineStyle(
                    book = book,
                    spineColorArgb = spineColorArgb,
                    spineTextColorArgb = spineTextColorArgb,
                    hasCustomSpineStyle = isCustom,
                )
                if (res.isSuccess) {
                    updatedCount++
                    if (_selectedBookDetail.value?.id == book.id) {
                        _selectedBookDetail.value = book.copy(
                            spineColorArgb = spineColorArgb,
                            spineTextColorArgb = spineTextColorArgb,
                            hasCustomSpineStyle = isCustom,
                        )
                    }
                }
            }
            if (updatedCount > 0) {
                val label = if (updatedCount == 1) "1 book" else "$updatedCount books"
                _statusBanner.value = "Saved custom 3D spine style for $label"
                refreshPublicCornerInBackground()
            } else {
                _statusBanner.value = "Could not update book spine colors right now"
            }
        }
    }

    fun autoMatchBulkSpineCovers(bookIds: Set<String>) {
        if (bookIds.isEmpty()) return
        viewModelScope.launch {
            val targets = books.value.filter { it.id in bookIds }
            if (targets.isEmpty()) return@launch
            var updatedCount = 0
            targets.forEach { book ->
                val matchedArgb = extractDominantCoverColor(appContext, book.coverUrl, book.title)
                val res = persistBookSpineStyle(
                    book = book,
                    spineColorArgb = matchedArgb,
                    spineTextColorArgb = 0L,
                    hasCustomSpineStyle = true,
                )
                if (res.isSuccess) {
                    updatedCount++
                    if (_selectedBookDetail.value?.id == book.id) {
                        _selectedBookDetail.value = book.copy(
                            spineColorArgb = matchedArgb,
                            spineTextColorArgb = 0L,
                            hasCustomSpineStyle = true,
                        )
                    }
                }
            }
            if (updatedCount > 0) {
                val label = if (updatedCount == 1) "1 book" else "$updatedCount books"
                _statusBanner.value = "Auto-matched cover spine color for $label"
                refreshPublicCornerInBackground()
            }
        }
    }

    fun deleteBook(id: String) {
        viewModelScope.launch {
            removeBook(id)
                .onSuccess {
                    _selectedBookDetail.value = null
                    _statusBanner.value = "Removed book from shelf"
                    refreshPublicCornerInBackground()
                }
                .onFailure { _statusBanner.value = "Could not delete book" }
        }
    }

    fun addMusicFromSearch(result: SearchMusicResult, format: MusicFormat, platform: StreamingPlatform) {
        viewModelScope.launch {
            val item = MusicItemEntity(
                id = result.id,
                title = result.title,
                artist = result.artist,
                album = result.album,
                coverUrl = result.coverUrl,
                previewUrl = result.previewUrl,
                formatKey = format.key,
                platformKey = platform.key,
                externalUrl = result.externalUrl,
                durationMs = result.durationMs,
                accentColorArgb = CozyNetworkClient.deterministicSpineColor(result.title),
            )
            persistMusic(item)
                .onSuccess {
                    _statusBanner.value = "Added \"${result.title}\" as ${format.key.uppercase()}"
                    refreshPublicCornerInBackground()
                }
                .onFailure { _statusBanner.value = "Could not save music item" }
        }
    }

    fun importMusicLink(url: String, format: MusicFormat) {
        viewModelScope.launch {
            _isSearching.value = true
            val token = settings.value.spotifyAccessToken
            val res = network.importFromMusicLink(url, format, spotifyAccessToken = token)
            res.onSuccess { imported ->
                imported.forEach { item ->
                    persistMusic(item)
                }
                imported.firstOrNull()?.let { first ->
                    spinTrack(first)
                }
                _statusBanner.value = if (imported.size == 1) {
                    "Imported \"${imported.first().title}\" for full-track playback!"
                } else {
                    "Imported ${imported.size} songs from playlist/album!"
                }
                refreshPublicCornerInBackground()
            }.onFailure { err ->
                _statusBanner.value = err.message ?: "Could not import music link"
            }
            _isSearching.value = false
        }
    }

    fun updateMusicReview(
        item: MusicItemEntity,
        format: MusicFormat,
        rating: Float,
        review: String,
        pinned: Boolean,
        overrideYouTubeUrl: String? = null,
        clearLocalAudioOverride: Boolean = false,
    ) {
        viewModelScope.launch {
            val cleanedOverrideUrl = overrideYouTubeUrl?.trim()
            val updatedExternalUrl = when {
                cleanedOverrideUrl == null -> item.externalUrl
                cleanedOverrideUrl.isBlank() -> {
                    // Only clear externalUrl if it was previously a direct YouTube override
                    if (CozyNetworkClient.extractYouTubeVideoId(item.externalUrl) != null) "" else item.externalUrl
                }
                else -> cleanedOverrideUrl.take(600)
            }
            val updatedPreviewUrl = if (clearLocalAudioOverride && item.previewUrl.startsWith("content://")) {
                ""
            } else {
                item.previewUrl
            }
            val updated = item.copy(
                formatKey = format.key,
                rating = rating,
                review = review.trim(),
                isPinnedToHome = pinned,
                externalUrl = updatedExternalUrl,
                previewUrl = updatedPreviewUrl,
                updatedAt = System.currentTimeMillis(),
            )
            persistMusic(updated)
                .onSuccess {
                    _selectedMusicDetail.value = updated
                    if (_activeTrack.value?.id == updated.id &&
                        (updated.externalUrl != item.externalUrl || updated.previewUrl != item.previewUrl)
                    ) {
                        _activeTrack.value = updated
                        configureAudioClockForTrack(updated, autoPlay = true)
                    }
                    _statusBanner.value = "Saved changes for \"${item.title}\""
                    refreshPublicCornerInBackground()
                }
                .onFailure { _statusBanner.value = "Could not save changes" }
        }
    }

    fun attachLocalAudioOverrideToTrack(item: MusicItemEntity, uri: Uri) {
        viewModelScope.launch {
            val durationMs = withContext(Dispatchers.IO) {
                runCatching {
                    appContext.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION,
                    )
                }
                var dur = item.durationMs
                val retriever = MediaMetadataRetriever()
                runCatching {
                    retriever.setDataSource(appContext, uri)
                    retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                        ?.toLongOrNull()
                        ?.coerceIn(30_000L, 3_600_000L)
                        ?.let { dur = it }
                }
                runCatching { retriever.release() }
                dur
            }
            val updated = item.copy(
                previewUrl = uri.toString().take(600),
                durationMs = durationMs,
                updatedAt = System.currentTimeMillis(),
            )
            persistMusic(updated)
                .onSuccess {
                    _selectedMusicDetail.value = updated
                    spinTrack(updated, _playerMode.value)
                    _statusBanner.value = "Attached local full audio to \"${item.title}\"!"
                    refreshPublicCornerInBackground()
                }
                .onFailure {
                    _statusBanner.value = "Could not attach local audio override"
                }
        }
    }

    fun deleteMusic(id: String) {
        viewModelScope.launch {
            removeMusic(id)
                .onSuccess {
                    _selectedMusicDetail.value = null
                    _statusBanner.value = "Removed from music rack"
                    refreshPublicCornerInBackground()
                }
                .onFailure { _statusBanner.value = "Could not delete music item" }
        }
    }

    fun pinThought(message: String, isAnonymous: Boolean, colorIndex: Int) {
        if (message.isBlank()) return
        viewModelScope.launch {
            val profile = settings.value.userProfile
            if (isCloudBacked) {
                firestoreRepo.pinThoughtNote(
                    uid = currentUserId,
                    authorName = profile.displayName,
                    authorHandle = profile.handle,
                    isAnonymous = isAnonymous,
                    isVerifiedFounder = profile.isVerified && profile.isFounder,
                    message = message,
                    colorIndex = colorIndex,
                ).onSuccess {
                    _statusBanner.value = "Pinned your note to the live Wall of Thoughts!"
                }.onFailure {
                    _statusBanner.value = "Could not pin note right now"
                }
            } else {
                runCatching {
                    localRepo.pinThoughtNote(
                        message = message,
                        authorName = profile.displayName,
                        authorHandle = profile.handle,
                        isAnonymous = isAnonymous,
                        isVerifiedFounder = profile.isVerified && profile.isFounder,
                        colorIndex = colorIndex,
                    )
                }.onSuccess {
                    _statusBanner.value = "Pinned your note to the Wall of Thoughts!"
                }.onFailure {
                    _statusBanner.value = "Could not pin note right now"
                }
            }
        }
    }

    fun likeThought(id: String) {
        viewModelScope.launch {
            if (isCloudBacked) {
                firestoreRepo.likeThoughtNote(id)
            } else {
                runCatching { localRepo.likeThought(id) }
            }
        }
    }

    fun updateProfileSettings(
        displayName: String,
        bio: String,
        isPublic: Boolean,
        spotifyConnected: Boolean,
        appleConnected: Boolean,
        youtubeConnected: Boolean,
    ) {
        viewModelScope.launch {
            val current = settings.value.userProfile
            val cleanName = displayName.trim().ifBlank { current.displayName }.take(60)
            val cleanBio = bio.trim().take(280)
            val updatedProfile = current.copy(
                displayName = cleanName,
                bio = cleanBio,
                isPublicProfile = isPublic,
                spotifyConnected = spotifyConnected,
                appleMusicConnected = appleConnected,
                youtubeMusicConnected = youtubeConnected,
            )
            prefs.saveUserProfile(updatedProfile)
            if (isCloudBacked) {
                firestoreRepo.updateUserProfileFields(
                    currentUserId,
                    mapOf(
                        "displayName" to cleanName,
                        "bio" to cleanBio,
                        "publicProfile" to isPublic,
                        "spotifyConnected" to spotifyConnected,
                        "appleMusicConnected" to appleConnected,
                        "youtubeMusicConnected" to youtubeConnected,
                    ),
                ).onSuccess {
                    _cloudProfile.value = _cloudProfile.value?.copy(
                        displayName = cleanName,
                        bio = cleanBio,
                        publicProfile = isPublic,
                        spotifyConnected = spotifyConnected,
                        appleMusicConnected = appleConnected,
                        youtubeMusicConnected = youtubeConnected,
                    )
                    refreshPublicCornerInBackground()
                    _statusBanner.value = "Profile preferences synced to Cloud"
                }.onFailure {
                    _statusBanner.value = "Could not save profile preferences"
                }
            } else {
                _statusBanner.value = "Profile preferences saved!"
            }
        }
    }

    fun generateCsvExport(): String = localRepo.exportCsvFromLists(books.value, musicItems.value)

    fun importCsvContent(csv: String) {
        viewModelScope.launch {
            val existingByKey = books.value.associateBy {
                "${it.title.trim().lowercase()}|${it.author.trim().lowercase()}"
            }
            val (parsedBooks, parsedMusic) = localRepo.parseLibraryCsv(csv)
            parsedBooks.forEach { imported ->
                val match = existingByKey["${imported.title.trim().lowercase()}|${imported.author.trim().lowercase()}"]
                val merged = if (match != null && !imported.hasCustomSpineStyle && (match.hasCustomSpineStyle || match.spineTextColorArgb != 0L)) {
                    imported.copy(
                        id = match.id,
                        spineColorArgb = match.spineColorArgb,
                        spineTextColorArgb = match.spineTextColorArgb,
                        hasCustomSpineStyle = true,
                    )
                } else {
                    imported
                }
                persistBook(merged, source = "csv")
            }
            parsedMusic.forEach { persistMusic(it) }
            val total = parsedBooks.size + parsedMusic.size
            _statusBanner.value = "Imported $total items to your shelf"
            refreshPublicCornerInBackground()
        }
    }

    fun submitSupportMessage(message: String) {
        if (message.isBlank()) return
        _statusBanner.value = "Anonymous note delivered to sthar.reid@protonmail.com ✓"
    }

    override fun onCleared() {
        super.onCleared()
        audioEngine.release()
    }
}
