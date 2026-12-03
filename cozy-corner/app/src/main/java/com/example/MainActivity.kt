package com.example

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.CozyRepository
import com.example.data.firebase.CozyFirestoreRepository
import com.example.data.local.CozyDatabase
import com.example.data.local.CozyLocalAccount
import com.example.data.local.CozyPreferences
import com.example.data.local.LocalSessionLoadState
import com.example.data.model.CozyLanguage
import com.example.data.network.CozyNetworkClient
import com.example.data.stringsFor
import com.example.ui.auth.CozyAuthScreen
import com.example.ui.auth.authStateFlow
import com.example.ui.auth.signOutWithCleanup
import com.example.ui.components.CozyBottomNavBar
import com.example.ui.components.CozyTopHeaderBar
import com.example.ui.components.FounderWelcomePostItDialog
import com.example.ui.screens.AddBookBottomSheet
import com.example.ui.screens.AddMusicBottomSheet
import com.example.ui.screens.BookDetailBottomSheet
import com.example.ui.screens.EditShelfDecorBottomSheet
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.MusicDetailBottomSheet
import com.example.ui.screens.MusicScreen
import com.example.ui.screens.PrivateSettingsBottomSheet
import com.example.ui.screens.ProfileScreen
import com.example.ui.theme.CozyCornerTheme
import com.example.ui.theme.CozySansFont
import com.example.ui.theme.LocalCozyPalette
import com.example.ui.theme.PantoneThemeId
import com.example.viewmodel.CozyTab
import com.example.viewmodel.CozyViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private val _spotifyCallbackUri = MutableStateFlow<Uri?>(null)
    private val spotifyCallbackUri: StateFlow<Uri?> = _spotifyCallbackUri.asStateFlow()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleIncomingSpotifyIntent(intent)
        enableEdgeToEdge()
        setContent {
            CozyCornerAppGate(
                spotifyCallbackUri = spotifyCallbackUri,
                onConsumeSpotifyCallback = { _spotifyCallbackUri.value = null },
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingSpotifyIntent(intent)
    }

    private fun handleIncomingSpotifyIntent(intent: Intent?) {
        val data = intent?.data ?: return
        if (data.scheme == "cozycorner" && data.host == "spotify-callback") {
            _spotifyCallbackUri.value = data
        }
    }
}

private val CozyMoods = listOf("Rainy Tea", "Matcha Hour", "Golden Glow", "Midnight Lo-Fi", "Sunday Pages")

private sealed interface CozyActiveSession {
    val sessionKey: String

    data class CloudGoogle(val user: FirebaseUser) : CozyActiveSession {
        override val sessionKey: String get() = "cloud_${user.uid}"
    }

    data class LocalAccount(val account: CozyLocalAccount) : CozyActiveSession {
        override val sessionKey: String get() = "local_${account.id}"
    }
}

@Composable
private fun CozyCornerAppGate(
    spotifyCallbackUri: StateFlow<Uri?>,
    onConsumeSpotifyCallback: () -> Unit,
) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val prefs = remember(appContext) { CozyPreferences(appContext) }
    val gateScope = rememberCoroutineScope()
    var hasExplicitlySignedOut by remember { mutableStateOf(false) }

    val currentUser by remember { Firebase.auth.authStateFlow() }
        .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)
    val localSessionState by remember(prefs) { prefs.localSessionFlow }
        .collectAsStateWithLifecycle(initialValue = LocalSessionLoadState.Loading)
    val activeThemeId by remember(prefs) { prefs.settingsFlow.map { it.themeId } }
        .collectAsStateWithLifecycle(initialValue = PantoneThemeId.PEONY_MATCHA)

    val activeSession: CozyActiveSession? = when {
        currentUser != null -> CozyActiveSession.CloudGoogle(currentUser!!)
        localSessionState is LocalSessionLoadState.SignedIn ->
            CozyActiveSession.LocalAccount((localSessionState as LocalSessionLoadState.SignedIn).account)
        else -> null
    }

    when {
        activeSession != null -> {
            // Scope the authenticated app & ViewModel strictly to the active session key.
            // Signing out runs in CozyCornerAppGate's scope with NonCancellable so both
            // local DataStore session clearing and Firebase/CredentialManager cleanup finish cleanly.
            key(activeSession.sessionKey) {
                CozyCornerAuthenticatedHost(
                    session = activeSession,
                    prefs = prefs,
                    spotifyCallbackUri = spotifyCallbackUri,
                    onConsumeSpotifyCallback = onConsumeSpotifyCallback,
                    onSignOutRequested = {
                        hasExplicitlySignedOut = true
                        gateScope.launch {
                            withContext(NonCancellable) {
                                prefs.clearActiveLocalSession()
                                signOutWithCleanup(context)
                            }
                        }
                    },
                )
            }
        }
        localSessionState is LocalSessionLoadState.Loading -> {
            CozyCornerTheme(themeId = activeThemeId) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(LocalCozyPalette.current.background),
                )
            }
        }
        else -> {
            CozyAuthScreen(
                prefs = prefs,
                themeId = activeThemeId,
                allowSilentGoogleSignIn = !hasExplicitlySignedOut,
            )
        }
    }
}

@Composable
private fun CozyCornerAuthenticatedHost(
    session: CozyActiveSession,
    prefs: CozyPreferences,
    spotifyCallbackUri: StateFlow<Uri?>,
    onConsumeSpotifyCallback: () -> Unit,
    onSignOutRequested: () -> Unit,
) {
    val appContext = LocalContext.current.applicationContext

    val vm: CozyViewModel = viewModel(
        key = session.sessionKey,
        factory = remember(session.sessionKey) {
            viewModelFactory {
                initializer {
                    val databaseId = appContext.getString(R.string.firestore_database_id)
                    val firestore = FirebaseFirestore.getInstance(databaseId)
                    val firestoreRepo = CozyFirestoreRepository(firestore, Firebase.auth)
                    val localDb = CozyDatabase.getInstance(appContext)
                    val network = CozyNetworkClient()
                    val localRepo = CozyRepository(localDb, prefs, network)
                    when (session) {
                        is CozyActiveSession.CloudGoogle -> CozyViewModel(
                            appContext = appContext,
                            firestoreRepo = firestoreRepo,
                            localRepo = localRepo,
                            prefs = prefs,
                            network = network,
                            currentUserId = session.user.uid,
                            currentUserEmail = session.user.email,
                            isEmailVerified = session.user.isEmailVerified,
                            currentDisplayName = session.user.displayName,
                            currentPhotoUrl = session.user.photoUrl?.toString(),
                            isCloudBacked = true,
                        )
                        is CozyActiveSession.LocalAccount -> CozyViewModel(
                            appContext = appContext,
                            firestoreRepo = firestoreRepo,
                            localRepo = localRepo,
                            prefs = prefs,
                            network = network,
                            currentUserId = session.account.id,
                            currentUserEmail = session.account.email,
                            isEmailVerified = session.account.isVerified,
                            currentDisplayName = session.account.displayName,
                            currentPhotoUrl = null,
                            isCloudBacked = false,
                            currentUserHandle = session.account.handle,
                            isFounderSession = session.account.isFounder,
                        )
                    }
                }
            }
        },
    )

    val pendingCallback by spotifyCallbackUri.collectAsStateWithLifecycle()
    LaunchedEffect(pendingCallback) {
        pendingCallback?.let { uri ->
            onConsumeSpotifyCallback()
            vm.handleSpotifyOAuthCallback(uri)
        }
    }

    CozyCornerRoot(
        vm = vm,
        onSignOut = {
            vm.setSettingsVisible(false)
            onSignOutRequested()
        },
    )
}

@Composable
private fun CozyCornerRoot(
    vm: CozyViewModel,
    onSignOut: () -> Unit,
) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val cloudSyncStatus by vm.cloudSyncStatus.collectAsStateWithLifecycle()
    val books by vm.books.collectAsStateWithLifecycle()
    val musicItems by vm.musicItems.collectAsStateWithLifecycle()
    val thoughts by vm.thoughts.collectAsStateWithLifecycle()
    val selectedTab by vm.selectedTab.collectAsStateWithLifecycle()
    val homeFilter by vm.homeFilter.collectAsStateWithLifecycle()
    val selectedDivision by vm.selectedDivision.collectAsStateWithLifecycle()
    val libraryShowCovers by vm.libraryShowCovers.collectAsStateWithLifecycle()
    val viewingCorner by vm.viewingCorner.collectAsStateWithLifecycle()
    val playerState by vm.playerState.collectAsStateWithLifecycle()
    val showWelcomeOverlay by vm.showWelcomeOverlay.collectAsStateWithLifecycle()
    val showSettingsSheet by vm.showSettingsSheet.collectAsStateWithLifecycle()
    val showEditShelfSheet by vm.showEditShelfSheet.collectAsStateWithLifecycle()
    val showAddBookSheet by vm.showAddBookSheet.collectAsStateWithLifecycle()
    val showAddMusicSheet by vm.showAddMusicSheet.collectAsStateWithLifecycle()
    val selectedBookDetail by vm.selectedBookDetail.collectAsStateWithLifecycle()
    val selectedMusicDetail by vm.selectedMusicDetail.collectAsStateWithLifecycle()
    val hardcoverSyncStatus by vm.hardcoverSyncStatus.collectAsStateWithLifecycle()
    val isSyncingHardcover by vm.isSyncingHardcover.collectAsStateWithLifecycle()
    val spotifySyncStatus by vm.spotifySyncStatus.collectAsStateWithLifecycle()
    val isSyncingSpotify by vm.isSyncingSpotify.collectAsStateWithLifecycle()
    val statusBanner by vm.statusBanner.collectAsStateWithLifecycle()
    val bookSearchResults by vm.bookSearchResults.collectAsStateWithLifecycle()
    val musicSearchResults by vm.musicSearchResults.collectAsStateWithLifecycle()
    val isSearching by vm.isSearching.collectAsStateWithLifecycle()
    val exploreBooks by vm.exploreBooks.collectAsStateWithLifecycle()
    val exploreMusic by vm.exploreMusic.collectAsStateWithLifecycle()
    val communityCorners by vm.communityCorners.collectAsStateWithLifecycle()

    val strings = stringsFor(settings.language)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // Storage Access Framework zero-permission CSV Export / Import
    val exportCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val csv = vm.generateCsvExport()
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(csv.toByteArray(Charsets.UTF_8))
                    }
                }
            }
        }
    }

    val importCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                }.getOrNull()?.let { text ->
                    vm.importCsvContent(text)
                }
            }
        }
    }

    // Zero-permission SAF local full-length audio file picker (MP3 / M4A / FLAC / WAV)
    val importLocalAudioLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            vm.importLocalAudioFile(uri)
        }
    }

    // Zero-permission SAF local audio override picker attached to an existing track card
    val overrideTrackAudioLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        val target = selectedMusicDetail
        if (uri != null && target != null) {
            vm.attachLocalAudioOverrideToTrack(target, uri)
        }
    }

    // Zero-permission SAF full-track audio picker directly from the active player drawer
    val attachActiveTrackAudioLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            vm.attachLocalAudioToActiveTrack(uri)
        }
    }

    // Auto-dismiss status banner
    LaunchedEffect(statusBanner) {
        if (statusBanner != null) {
            delay(3600L)
            vm.clearStatusBanner()
        }
    }

    // System back button returns to Cozy Corner Home tab from other tabs
    if (selectedTab != CozyTab.HOME && selectedDivision == null && viewingCorner == null) {
        BackHandler { vm.selectTab(CozyTab.HOME) }
    }

    CozyCornerTheme(themeId = settings.themeId) {
        val palette = LocalCozyPalette.current
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.background),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                CozyTopHeaderBar(
                    streakDays = settings.streakDays,
                    moodLabel = settings.moodLabel,
                    collectionCount = books.size + musicItems.size,
                    language = settings.language,
                    onLogoClick = { vm.openWelcomeNote() },
                    onMoodClick = {
                        val idx = CozyMoods.indexOf(settings.moodLabel)
                        val next = CozyMoods[(idx + 1).mod(CozyMoods.size)]
                        vm.setMood(next)
                    },
                    onLanguageCycle = {
                        val langs = CozyLanguage.entries
                        val next = langs[(langs.indexOf(settings.language) + 1).mod(langs.size)]
                        vm.setLanguage(next)
                    },
                )

                Box(modifier = Modifier.weight(1f)) {
                    when (selectedTab) {
                        CozyTab.HOME -> HomeScreen(
                            books = books,
                            musicItems = musicItems,
                            settings = settings,
                            homeFilter = homeFilter,
                            playerState = playerState,
                            strings = strings,
                            onSelectFilter = vm::setHomeFilter,
                            onSeeLibrary = { vm.selectTab(CozyTab.LIBRARY) },
                            onEditShelf = { vm.setEditShelfVisible(true) },
                            onSpinRandom = vm::spinSomethingRandom,
                            onBookClick = vm::openBookDetail,
                            onMusicClick = { track -> vm.spinTrack(track) },
                            onPlayerModeChange = vm::setPlayerMode,
                            onTogglePlay = vm::togglePlayPause,
                            onNextTrack = vm::skipNextTrack,
                            onPreviousTrack = vm::skipPreviousTrack,
                            onEjectTrack = vm::ejectTrack,
                            onSeek = vm::seekTo,
                            onVolumeChange = vm::setVolume,
                            onEchoChange = vm::setEcho,
                            onAdjustLyricOffset = vm::adjustLyricOffset,
                            onSeekToLyricLine = vm::seekToLyricLine,
                            onRetryAlternateMatch = vm::retryNextYouTubeMatch,
                            onQuickPasteYouTubeLink = vm::attachQuickYouTubeLinkToActiveTrack,
                            onOpenAudioOverride = { playerState.activeTrack?.let(vm::openMusicDetail) },
                            onUnmuteAndBoost = vm::unmuteAndBoostVolume,
                            onAttachLocalAudioToActiveTrack = {
                                attachActiveTrackAudioLauncher.launch(arrayOf("audio/*"))
                            },
                        )

                        CozyTab.LIBRARY -> LibraryScreen(
                            books = books,
                            settings = settings,
                            selectedDivision = selectedDivision,
                            showCovers = libraryShowCovers,
                            strings = strings,
                            onSelectDivision = vm::openShelfDivision,
                            onToggleCovers = vm::toggleLibraryCoverMode,
                            onEditShelf = { vm.setEditShelfVisible(true) },
                            onAddBook = { vm.setAddBookVisible(true) },
                            onBookClick = vm::openBookDetail,
                        )

                        CozyTab.EXPLORE -> ExploreScreen(
                            communityCorners = communityCorners,
                            exploreBooks = exploreBooks,
                            exploreMusic = exploreMusic,
                            bookSearchResults = bookSearchResults,
                            musicSearchResults = musicSearchResults,
                            isSearching = isSearching,
                            thoughts = thoughts,
                            strings = strings,
                            onSearchBooks = vm::searchBooksOnline,
                            onSearchMusic = vm::searchMusicOnline,
                            onAddBook = vm::addBookFromSearch,
                            onAddMusic = vm::addMusicFromSearch,
                            onOpenCorner = vm::openCommunityCorner,
                            onPinThought = vm::pinThought,
                            onLikeThought = vm::likeThought,
                        )

                        CozyTab.MUSIC -> MusicScreen(
                            musicItems = musicItems,
                            settings = settings,
                            playerState = playerState,
                            strings = strings,
                            isSyncingSpotify = isSyncingSpotify,
                            onAddMusic = { vm.setAddMusicVisible(true) },
                            onSyncSpotifyFavorites = vm::syncSpotifyFavoritesNow,
                            onOpenSettingsForSpotify = { vm.setSettingsVisible(true) },
                            onSpinTrack = vm::spinTrack,
                            onEditMusic = vm::openMusicDetail,
                            onPlayerModeChange = vm::setPlayerMode,
                            onTogglePlay = vm::togglePlayPause,
                            onNextTrack = vm::skipNextTrack,
                            onPreviousTrack = vm::skipPreviousTrack,
                            onEjectTrack = vm::ejectTrack,
                            onSeek = vm::seekTo,
                            onVolumeChange = vm::setVolume,
                            onEchoChange = vm::setEcho,
                            onAdjustLyricOffset = vm::adjustLyricOffset,
                            onSeekToLyricLine = vm::seekToLyricLine,
                            onRetryAlternateMatch = vm::retryNextYouTubeMatch,
                            onQuickPasteYouTubeLink = vm::attachQuickYouTubeLinkToActiveTrack,
                            onOpenAudioOverride = { playerState.activeTrack?.let(vm::openMusicDetail) },
                            onUnmuteAndBoost = vm::unmuteAndBoostVolume,
                            onAttachLocalAudioToActiveTrack = {
                                attachActiveTrackAudioLauncher.launch(arrayOf("audio/*"))
                            },
                        )

                        CozyTab.PROFILE -> ProfileScreen(
                            settings = settings,
                            books = books,
                            musicItems = musicItems,
                            viewingCorner = viewingCorner,
                            strings = strings,
                            onCloseViewingCorner = vm::closeCommunityCorner,
                            onOpenSettings = { vm.setSettingsVisible(true) },
                            onSwitchGoogleAccount = onSignOut,
                            onOpenWelcomeNote = vm::openWelcomeNote,
                            onBookClick = vm::openBookDetail,
                            onMusicClick = { track ->
                                vm.spinTrack(track)
                                vm.selectTab(CozyTab.MUSIC)
                            },
                        )
                    }
                }
            }

            // Floating 5-Tab Bottom Navigation Bar
            Box(modifier = Modifier.align(Alignment.BottomCenter)) {
                CozyBottomNavBar(
                    selectedTab = selectedTab,
                    strings = strings,
                    onSelectTab = vm::selectTab,
                )
            }

            // Transient Cozy Status Banner
            AnimatedVisibility(
                visible = statusBanner != null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 86.dp, start = 20.dp, end = 20.dp),
            ) {
                statusBanner?.let { msg ->
                    Surface(
                        color = palette.primaryInk,
                        shape = RoundedCornerShape(18.dp),
                        shadowElevation = 8.dp,
                        border = BorderStroke(1.dp, palette.accentSecondary.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { vm.clearStatusBanner() },
                    ) {
                        Text(
                            text = msg,
                            fontFamily = CozySansFont,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.5.sp,
                            color = palette.surfaceCard,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        )
                    }
                }
            }

            // First-Launch & Re-openable Founder's Welcome Post-it Note Overlay
            AnimatedVisibility(
                visible = showWelcomeOverlay,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                FounderWelcomePostItDialog(
                    strings = strings,
                    onDismiss = vm::dismissWelcomeNote,
                )
            }
        }

        // Modal Sheets
        if (showSettingsSheet) {
            PrivateSettingsBottomSheet(
                settings = settings,
                cloudSyncStatus = cloudSyncStatus,
                hardcoverSyncStatus = hardcoverSyncStatus,
                isSyncingHardcover = isSyncingHardcover,
                spotifySyncStatus = spotifySyncStatus,
                isSyncingSpotify = isSyncingSpotify,
                strings = strings,
                onDismiss = { vm.setSettingsVisible(false) },
                onSelectTheme = vm::setTheme,
                onSyncHardcover = { token -> vm.syncHardcoverNow(customToken = token, silent = false) },
                onConnectSpotifyPkce = { clientId ->
                    scope.launch {
                        val url = vm.buildSpotifyPkceLaunchUrl(clientId)
                        if (url != null) {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                            }
                        }
                    }
                },
                onSyncSpotifyFavorites = vm::syncSpotifyFavoritesNow,
                onDisconnectSpotify = vm::disconnectSpotifyOAuth,
                onUpdateProfilePrefs = vm::updateProfileSettings,
                onExportCsv = { exportCsvLauncher.launch("cozy_corner_library.csv") },
                onImportCsv = { importCsvLauncher.launch(arrayOf("text/*", "application/csv")) },
                onSubmitSupport = vm::submitSupportMessage,
                onSignOut = onSignOut,
            )
        }

        if (showEditShelfSheet) {
            EditShelfDecorBottomSheet(
                settings = settings,
                books = books,
                onDismiss = { vm.setEditShelfVisible(false) },
                onSaveDecor = vm::updateShelfDecor,
                onApplyBulkSpineStyle = vm::applyBulkSpineStyle,
                onAutoMatchBulkSpineCovers = vm::autoMatchBulkSpineCovers,
            )
        }

        if (showAddBookSheet) {
            AddBookBottomSheet(
                results = bookSearchResults,
                isSearching = isSearching,
                strings = strings,
                onDismiss = { vm.setAddBookVisible(false) },
                onSearch = vm::searchBooksOnline,
                onAddFromSearch = vm::addBookFromSearch,
                onAddManual = vm::addBookManually,
            )
        }

        if (showAddMusicSheet) {
            AddMusicBottomSheet(
                results = musicSearchResults,
                isSearching = isSearching,
                onDismiss = { vm.setAddMusicVisible(false) },
                onSearch = vm::searchMusicOnline,
                onAddFromSearch = vm::addMusicFromSearch,
                onImportMusicLink = vm::importMusicLink,
                onPickLocalAudioFile = { importLocalAudioLauncher.launch(arrayOf("audio/*")) },
                onOpenSpotifySettings = { vm.setSettingsVisible(true) },
            )
        }

        selectedBookDetail?.let { book ->
            BookDetailBottomSheet(
                book = book,
                strings = strings,
                onDismiss = { vm.openBookDetail(null) },
                onSave = { div, rating, review, fav, wish, spineColorArgb, spineTextColorArgb, hasCustomSpineStyle ->
                    vm.updateBookRatingAndReview(
                        book = book,
                        division = div,
                        rating = rating,
                        review = review,
                        isFavorite = fav,
                        isWishlist = wish,
                        spineColorArgb = spineColorArgb,
                        spineTextColorArgb = spineTextColorArgb,
                        hasCustomSpineStyle = hasCustomSpineStyle,
                    )
                },
                onDelete = { vm.deleteBook(book.id) },
            )
        }

        selectedMusicDetail?.let { item ->
            MusicDetailBottomSheet(
                item = item,
                onDismiss = { vm.openMusicDetail(null) },
                onSave = { format, rating, review, pinned, overrideYouTubeUrl, clearLocalAudioOverride ->
                    vm.updateMusicReview(
                        item = item,
                        format = format,
                        rating = rating,
                        review = review,
                        pinned = pinned,
                        overrideYouTubeUrl = overrideYouTubeUrl,
                        clearLocalAudioOverride = clearLocalAudioOverride,
                    )
                },
                onPickLocalAudioOverride = {
                    overrideTrackAudioLauncher.launch(arrayOf("audio/*"))
                },
                onDelete = { vm.deleteMusic(item.id) },
            )
        }
    }
}
