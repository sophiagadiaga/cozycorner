package com.example.data.local

import android.content.Context
import android.util.Base64
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.BuildConfig
import com.example.data.model.CozyLanguage
import com.example.data.model.UserProfile
import com.example.ui.theme.PantoneThemeId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.UUID
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

private val Context.cozyDataStore by preferencesDataStore(name = "cozy_corner_prefs")

data class CozyLocalAccount(
    val id: String,
    val username: String,
    val email: String,
    val displayName: String,
    val isFounder: Boolean = false,
    val isVerified: Boolean = false,
) {
    val handle: String get() = "@${username.removePrefix("@")}"
}

sealed interface LocalSessionLoadState {
    data object Loading : LocalSessionLoadState
    data object SignedOut : LocalSessionLoadState
    data class SignedIn(val account: CozyLocalAccount) : LocalSessionLoadState
}

data class CozySettingsState(
    val themeId: PantoneThemeId = PantoneThemeId.PEONY_MATCHA,
    val language: CozyLanguage = CozyLanguage.EN,
    val hasSeenWelcomeNote: Boolean = false,
    val moodLabel: String = "Rainy Tea",
    val streakDays: Int = 14,
    val weeklyBookGoal: Int = 7,
    val hardcoverToken: String = BuildConfig.HARDCOVER_TOKEN,
    val hardcoverLastSyncMillis: Long = 0L,
    val hardcoverSyncedCount: Int = 0,
    val spotifyClientId: String = BuildConfig.SPOTIFY_CLIENT_ID.takeUnless { it == "YOUR_SPOTIFY_CLIENT_ID" }.orEmpty(),
    val spotifyAccessToken: String = "",
    val spotifyRefreshToken: String = "",
    val spotifyTokenExpiresAt: Long = 0L,
    val spotifyPkceVerifier: String = "",
    val spotifyFavoritesSyncedCount: Int = 0,
    val showTulipsDecor: Boolean = true,
    val showCactusDecor: Boolean = true,
    val showCandleDecor: Boolean = true,
    val showFlowerDecor: Boolean = true,
    val userProfile: UserProfile = UserProfile(),
) {
    val isSpotifyOAuthConnected: Boolean
        get() = spotifyAccessToken.isNotBlank() || spotifyRefreshToken.isNotBlank()
}

class CozyPreferences(private val context: Context) {
    private object Keys {
        val THEME_ID = stringPreferencesKey("theme_id")
        val LANGUAGE = stringPreferencesKey("language")
        val HAS_SEEN_WELCOME = booleanPreferencesKey("has_seen_welcome")
        val MOOD = stringPreferencesKey("mood_label")
        val STREAK_DAYS = intPreferencesKey("streak_days")
        val WEEKLY_GOAL = intPreferencesKey("weekly_goal")
        val HARDCOVER_TOKEN = stringPreferencesKey("hardcover_token")
        val HARDCOVER_LAST_SYNC = longPreferencesKey("hardcover_last_sync")
        val HARDCOVER_SYNC_COUNT = intPreferencesKey("hardcover_sync_count")

        val SPOTIFY_CLIENT_ID = stringPreferencesKey("spotify_client_id")
        val SPOTIFY_ACCESS_TOKEN = stringPreferencesKey("spotify_access_token")
        val SPOTIFY_REFRESH_TOKEN = stringPreferencesKey("spotify_refresh_token")
        val SPOTIFY_TOKEN_EXPIRES_AT = longPreferencesKey("spotify_token_expires_at")
        val SPOTIFY_PKCE_VERIFIER = stringPreferencesKey("spotify_pkce_verifier")
        val SPOTIFY_FAVORITES_SYNC_COUNT = intPreferencesKey("spotify_favorites_sync_count")

        val SHOW_TULIPS = booleanPreferencesKey("show_tulips")
        val SHOW_CACTUS = booleanPreferencesKey("show_cactus")
        val SHOW_CANDLE = booleanPreferencesKey("show_candle")
        val SHOW_FLOWER = booleanPreferencesKey("show_flower")

        val USER_EMAIL = stringPreferencesKey("user_email")
        val USER_DISPLAY_NAME = stringPreferencesKey("user_display_name")
        val USER_REAL_NAME = stringPreferencesKey("user_real_name")
        val USER_HANDLE = stringPreferencesKey("user_handle")
        val USER_BIO = stringPreferencesKey("user_bio")
        val USER_IS_FOUNDER = booleanPreferencesKey("user_is_founder")
        val USER_IS_VERIFIED = booleanPreferencesKey("user_is_verified")
        val USER_IS_SIGNED_IN = booleanPreferencesKey("user_is_signed_in")
        val USER_IS_PUBLIC = booleanPreferencesKey("user_is_public")
        val SPOTIFY_URL = stringPreferencesKey("spotify_url")
        val SPOTIFY_CONNECTED = booleanPreferencesKey("spotify_connected")
        val APPLE_MUSIC_CONNECTED = booleanPreferencesKey("apple_music_connected")
        val YOUTUBE_MUSIC_CONNECTED = booleanPreferencesKey("youtube_music_connected")
        val HARDCOVER_USERNAME = stringPreferencesKey("hardcover_username")
        val YT_VIDEO_CACHE_JSON = stringPreferencesKey("yt_video_cache_json")

        val LOCAL_ACCOUNTS_JSON = stringPreferencesKey("local_accounts_json")
        val ACTIVE_LOCAL_SESSION_JSON = stringPreferencesKey("active_local_session_json")
    }

    val settingsFlow: Flow<CozySettingsState> = context.cozyDataStore.data.map { prefs ->
        val defaultToken = BuildConfig.HARDCOVER_TOKEN
        val storedToken = prefs[Keys.HARDCOVER_TOKEN]
        val defaultSpotifyClientId = BuildConfig.SPOTIFY_CLIENT_ID.takeUnless { it == "YOUR_SPOTIFY_CLIENT_ID" }.orEmpty()
        val storedSpotifyClientId = prefs[Keys.SPOTIFY_CLIENT_ID]
        CozySettingsState(
            themeId = PantoneThemeId.fromKey(prefs[Keys.THEME_ID]),
            language = CozyLanguage.fromCode(prefs[Keys.LANGUAGE]),
            hasSeenWelcomeNote = prefs[Keys.HAS_SEEN_WELCOME] ?: false,
            moodLabel = prefs[Keys.MOOD] ?: "Rainy Tea",
            streakDays = prefs[Keys.STREAK_DAYS] ?: 14,
            weeklyBookGoal = prefs[Keys.WEEKLY_GOAL] ?: 7,
            hardcoverToken = if (storedToken.isNullOrBlank()) defaultToken else storedToken,
            hardcoverLastSyncMillis = prefs[Keys.HARDCOVER_LAST_SYNC] ?: 0L,
            hardcoverSyncedCount = prefs[Keys.HARDCOVER_SYNC_COUNT] ?: 0,
            spotifyClientId = if (storedSpotifyClientId.isNullOrBlank()) defaultSpotifyClientId else storedSpotifyClientId,
            spotifyAccessToken = prefs[Keys.SPOTIFY_ACCESS_TOKEN].orEmpty(),
            spotifyRefreshToken = prefs[Keys.SPOTIFY_REFRESH_TOKEN].orEmpty(),
            spotifyTokenExpiresAt = prefs[Keys.SPOTIFY_TOKEN_EXPIRES_AT] ?: 0L,
            spotifyPkceVerifier = prefs[Keys.SPOTIFY_PKCE_VERIFIER].orEmpty(),
            spotifyFavoritesSyncedCount = prefs[Keys.SPOTIFY_FAVORITES_SYNC_COUNT] ?: 0,
            showTulipsDecor = prefs[Keys.SHOW_TULIPS] ?: true,
            showCactusDecor = prefs[Keys.SHOW_CACTUS] ?: true,
            showCandleDecor = prefs[Keys.SHOW_CANDLE] ?: true,
            showFlowerDecor = prefs[Keys.SHOW_FLOWER] ?: true,
            userProfile = UserProfile(
                email = prefs[Keys.USER_EMAIL] ?: "gadiagasophia8@gmail.com",
                displayName = prefs[Keys.USER_DISPLAY_NAME] ?: "sthar reid",
                realName = prefs[Keys.USER_REAL_NAME] ?: "Sophia Gadiaga",
                handle = prefs[Keys.USER_HANDLE] ?: "@soooophhhhhhhh",
                bio = prefs[Keys.USER_BIO]
                    ?: "founder of cozy corner · vinyl collector, midnight reader & matcha devotee",
                isFounder = prefs[Keys.USER_IS_FOUNDER] ?: true,
                isVerified = prefs[Keys.USER_IS_VERIFIED] ?: true,
                isSignedIn = prefs[Keys.USER_IS_SIGNED_IN] ?: true,
                isPublicProfile = prefs[Keys.USER_IS_PUBLIC] ?: true,
                spotifyUrl = prefs[Keys.SPOTIFY_URL]
                    ?: "https://open.spotify.com/user/31frdprknc6biouo6hkvwlbjsu3u",
                spotifyConnected = prefs[Keys.SPOTIFY_CONNECTED] ?: true,
                appleMusicConnected = prefs[Keys.APPLE_MUSIC_CONNECTED] ?: false,
                youtubeMusicConnected = prefs[Keys.YOUTUBE_MUSIC_CONNECTED] ?: false,
                hardcoverUsername = prefs[Keys.HARDCOVER_USERNAME] ?: "soooophhhhhhhh",
            ),
        )
    }

    /**
     * Persistent active session flow ("Remember Me" by default) so signed-in users remain logged in
     * across app restarts until they explicitly tap Sign Out in Settings.
     */
    val localSessionFlow: Flow<LocalSessionLoadState> = context.cozyDataStore.data.map { prefs ->
        val raw = prefs[Keys.ACTIVE_LOCAL_SESSION_JSON].orEmpty()
        val parsed = parseAccountJson(raw)
        if (parsed != null) LocalSessionLoadState.SignedIn(parsed) else LocalSessionLoadState.SignedOut
    }

    private data class StoredLocalAccount(
        val account: CozyLocalAccount,
        val saltBase64: String,
        val passwordHashBase64: String,
    )

    private val cachedFounderRecord: StoredLocalAccount by lazy {
        val founderSalt = "cozy_corner_founder_v1_salt".toByteArray(Charsets.UTF_8)
        val saltB64 = Base64.encodeToString(founderSalt, Base64.NO_WRAP)
        val hashB64 = derivePasswordHashBase64("found3r", founderSalt)
        StoredLocalAccount(
            account = CozyLocalAccount(
                id = "local_founder_soooophhhhhhhh",
                username = "soooophhhhhhhh",
                email = "gadiagasophia8@gmail.com",
                displayName = "sthar reid",
                isFounder = true,
                isVerified = true,
            ),
            saltBase64 = saltB64,
            passwordHashBase64 = hashB64,
        )
    }

    private fun readRegisteredAccounts(rawJson: String): MutableList<StoredLocalAccount> {
        val list = mutableListOf<StoredLocalAccount>()
        if (rawJson.isNotBlank()) {
            runCatching {
                val arr = JSONArray(rawJson)
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id", "").trim()
                    val username = obj.optString("username", "").trim().lowercase()
                    val email = obj.optString("email", "").trim().lowercase()
                    val displayName = obj.optString("displayName", username).trim()
                    val salt = obj.optString("salt", "")
                    val hash = obj.optString("hash", "")
                    if (id.isNotBlank() && username.isNotBlank() && email.isNotBlank() && salt.isNotBlank() && hash.isNotBlank()) {
                        list.add(
                            StoredLocalAccount(
                                account = CozyLocalAccount(
                                    id = id,
                                    username = username,
                                    email = email,
                                    displayName = displayName.ifBlank { username },
                                    isFounder = obj.optBoolean("isFounder", false),
                                    isVerified = obj.optBoolean("isVerified", false),
                                ),
                                saltBase64 = salt,
                                passwordHashBase64 = hash,
                            ),
                        )
                    }
                }
            }
        }
        if (list.none { it.account.username.equals("soooophhhhhhhh", ignoreCase = true) }) {
            list.add(0, cachedFounderRecord)
        }
        return list
    }

    private fun serializeRegisteredAccounts(records: List<StoredLocalAccount>): String {
        val arr = JSONArray()
        records.forEach { rec ->
            arr.put(
                JSONObject().apply {
                    put("id", rec.account.id)
                    put("username", rec.account.username)
                    put("email", rec.account.email)
                    put("displayName", rec.account.displayName)
                    put("isFounder", rec.account.isFounder)
                    put("isVerified", rec.account.isVerified)
                    put("salt", rec.saltBase64)
                    put("hash", rec.passwordHashBase64)
                },
            )
        }
        return arr.toString()
    }

    private fun serializeAccountJson(account: CozyLocalAccount): String = JSONObject().apply {
        put("id", account.id)
        put("username", account.username)
        put("email", account.email)
        put("displayName", account.displayName)
        put("isFounder", account.isFounder)
        put("isVerified", account.isVerified)
    }.toString()

    private fun parseAccountJson(raw: String): CozyLocalAccount? {
        if (raw.isBlank()) return null
        return runCatching {
            val obj = JSONObject(raw)
            val id = obj.optString("id", "").trim()
            val username = obj.optString("username", "").trim()
            val email = obj.optString("email", "").trim()
            if (id.isBlank() || username.isBlank()) return@runCatching null
            CozyLocalAccount(
                id = id,
                username = username,
                email = email,
                displayName = obj.optString("displayName", username).ifBlank { username },
                isFounder = obj.optBoolean("isFounder", false),
                isVerified = obj.optBoolean("isVerified", false),
            )
        }.getOrNull()
    }

    /**
     * Authenticates a user by either Username (with or without leading '@') OR Email + Password
     * off the main thread, and persists the active session automatically ("Remember Me" by default).
     */
    suspend fun signInWithIdentifierAndPassword(
        identifier: String,
        password: String,
    ): Result<CozyLocalAccount> = withContext(Dispatchers.Default) {
        val cleanInput = identifier.trim().lowercase()
        val cleanUsername = cleanInput.removePrefix("@").trim()
        if (cleanInput.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Enter your username or email address."))
        }
        if (password.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Enter your password."))
        }

        val currentPrefs = context.cozyDataStore.data.first()
        val accounts = readRegisteredAccounts(currentPrefs[Keys.LOCAL_ACCOUNTS_JSON].orEmpty())
        val matched = accounts.firstOrNull { rec ->
            rec.account.username.equals(cleanUsername, ignoreCase = true) ||
                rec.account.email.equals(cleanInput, ignoreCase = true)
        } ?: return@withContext Result.failure(
            IllegalArgumentException("No Cozy Corner account found for \"$identifier\". Check your username/email or create an account."),
        )

        val saltBytes = runCatching { Base64.decode(matched.saltBase64, Base64.NO_WRAP) }.getOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Account record is invalid."))
        val expectedHash = runCatching { Base64.decode(matched.passwordHashBase64, Base64.NO_WRAP) }.getOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Account record is invalid."))
        val candidateHash = derivePasswordHashBytes(password, saltBytes)

        if (!MessageDigest.isEqual(expectedHash, candidateHash)) {
            return@withContext Result.failure(IllegalArgumentException("Incorrect password. Please try again."))
        }

        persistActiveLocalAccount(accounts, matched.account)
        Result.success(matched.account)
    }

    /**
     * Registers a new Cozy Corner account with a unique @username, email, and salted PBKDF2 password hash
     * off the main thread, then immediately persists the active session.
     */
    suspend fun registerLocalAccount(
        usernameInput: String,
        emailInput: String,
        password: String,
    ): Result<CozyLocalAccount> = withContext(Dispatchers.Default) {
        val cleanUsername = usernameInput.trim().removePrefix("@").trim().lowercase()
        val cleanEmail = emailInput.trim().lowercase()

        if (!cleanUsername.matches(Regex("^[a-z0-9._]{3,24}$"))) {
            return@withContext Result.failure(
                IllegalArgumentException("Username must be 3–24 characters using letters, numbers, dots, or underscores."),
            )
        }
        if (!cleanEmail.matches(Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$"))) {
            return@withContext Result.failure(IllegalArgumentException("Please enter a valid email address."))
        }
        if (password.length < 6) {
            return@withContext Result.failure(IllegalArgumentException("Password must be at least 6 characters."))
        }

        val currentPrefs = context.cozyDataStore.data.first()
        val accounts = readRegisteredAccounts(currentPrefs[Keys.LOCAL_ACCOUNTS_JSON].orEmpty())
        if (accounts.any { it.account.username.equals(cleanUsername, ignoreCase = true) }) {
            return@withContext Result.failure(IllegalArgumentException("Username @$cleanUsername is already taken."))
        }
        if (accounts.any { it.account.email.equals(cleanEmail, ignoreCase = true) }) {
            return@withContext Result.failure(IllegalArgumentException("An account with $cleanEmail already exists. Try signing in instead."))
        }

        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val newAccount = CozyLocalAccount(
            id = "local_${UUID.randomUUID().toString().replace("-", "").take(16)}",
            username = cleanUsername,
            email = cleanEmail,
            displayName = cleanUsername,
            isFounder = false,
            isVerified = false,
        )
        accounts.add(
            StoredLocalAccount(
                account = newAccount,
                saltBase64 = Base64.encodeToString(salt, Base64.NO_WRAP),
                passwordHashBase64 = derivePasswordHashBase64(password, salt),
            ),
        )

        persistActiveLocalAccount(accounts, newAccount)
        Result.success(newAccount)
    }

    private suspend fun persistActiveLocalAccount(
        accounts: List<StoredLocalAccount>,
        account: CozyLocalAccount,
    ) {
        context.cozyDataStore.edit { prefs ->
            prefs[Keys.LOCAL_ACCOUNTS_JSON] = serializeRegisteredAccounts(accounts)
            prefs[Keys.ACTIVE_LOCAL_SESSION_JSON] = serializeAccountJson(account)
            prefs[Keys.USER_EMAIL] = account.email
            prefs[Keys.USER_DISPLAY_NAME] = account.displayName
            prefs[Keys.USER_REAL_NAME] = if (account.isFounder) "Sophia Gadiaga" else account.displayName
            prefs[Keys.USER_HANDLE] = account.handle
            prefs[Keys.USER_IS_FOUNDER] = account.isFounder
            prefs[Keys.USER_IS_VERIFIED] = account.isVerified
            prefs[Keys.USER_IS_SIGNED_IN] = true
            if (account.isFounder) {
                prefs[Keys.USER_BIO] =
                    "founder of cozy corner · vinyl collector, midnight reader & matcha devotee"
                prefs[Keys.SPOTIFY_URL] = "https://open.spotify.com/user/31frdprknc6biouo6hkvwlbjsu3u"
                prefs[Keys.SPOTIFY_CONNECTED] = true
                prefs[Keys.HARDCOVER_USERNAME] = "soooophhhhhhhh"
            } else {
                prefs[Keys.USER_BIO] = "cozy reader & vinyl collector · curating my soft place to land"
                prefs[Keys.SPOTIFY_URL] = ""
                prefs[Keys.SPOTIFY_CONNECTED] = false
                prefs[Keys.APPLE_MUSIC_CONNECTED] = false
                prefs[Keys.YOUTUBE_MUSIC_CONNECTED] = false
                prefs[Keys.HARDCOVER_USERNAME] = account.username
            }
        }
    }

    suspend fun clearActiveLocalSession() {
        context.cozyDataStore.edit { prefs ->
            prefs.remove(Keys.ACTIVE_LOCAL_SESSION_JSON)
            prefs[Keys.USER_IS_SIGNED_IN] = false
        }
    }

    private fun derivePasswordHashBase64(password: String, salt: ByteArray): String =
        Base64.encodeToString(derivePasswordHashBytes(password, salt), Base64.NO_WRAP)

    private fun derivePasswordHashBytes(password: String, salt: ByteArray): ByteArray {
        return runCatching {
            val spec = PBEKeySpec(password.toCharArray(), salt, 12_000, 256)
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        }.getOrElse {
            val md = MessageDigest.getInstance("SHA-256")
            md.update(salt)
            md.digest(password.toByteArray(Charsets.UTF_8))
        }
    }

    suspend fun setTheme(themeId: PantoneThemeId) {
        context.cozyDataStore.edit { it[Keys.THEME_ID] = themeId.key }
    }

    suspend fun setLanguage(language: CozyLanguage) {
        context.cozyDataStore.edit { it[Keys.LANGUAGE] = language.code }
    }

    suspend fun setWelcomeSeen(seen: Boolean) {
        context.cozyDataStore.edit { it[Keys.HAS_SEEN_WELCOME] = seen }
    }

    suspend fun setMood(mood: String) {
        context.cozyDataStore.edit { it[Keys.MOOD] = mood }
    }

    suspend fun setHardcoverToken(token: String) {
        context.cozyDataStore.edit {
            it[Keys.HARDCOVER_TOKEN] = token.trim().removePrefix("Bearer ").trim()
        }
    }

    suspend fun recordHardcoverSync(count: Int, timestampMillis: Long) {
        context.cozyDataStore.edit {
            it[Keys.HARDCOVER_SYNC_COUNT] = count
            it[Keys.HARDCOVER_LAST_SYNC] = timestampMillis
        }
    }

    suspend fun setSpotifyClientId(clientId: String) {
        context.cozyDataStore.edit { it[Keys.SPOTIFY_CLIENT_ID] = clientId.trim() }
    }

    suspend fun saveSpotifyPkceVerifier(verifier: String) {
        context.cozyDataStore.edit { it[Keys.SPOTIFY_PKCE_VERIFIER] = verifier }
    }

    suspend fun saveSpotifyTokens(accessToken: String, refreshToken: String, expiresAtMillis: Long) {
        context.cozyDataStore.edit {
            it[Keys.SPOTIFY_ACCESS_TOKEN] = accessToken
            if (refreshToken.isNotBlank()) {
                it[Keys.SPOTIFY_REFRESH_TOKEN] = refreshToken
            }
            it[Keys.SPOTIFY_TOKEN_EXPIRES_AT] = expiresAtMillis
            it[Keys.SPOTIFY_CONNECTED] = true
        }
    }

    suspend fun recordSpotifyFavoritesSync(count: Int) {
        context.cozyDataStore.edit {
            it[Keys.SPOTIFY_FAVORITES_SYNC_COUNT] = count
        }
    }

    suspend fun clearSpotifyTokens() {
        context.cozyDataStore.edit {
            it[Keys.SPOTIFY_ACCESS_TOKEN] = ""
            it[Keys.SPOTIFY_REFRESH_TOKEN] = ""
            it[Keys.SPOTIFY_TOKEN_EXPIRES_AT] = 0L
            it[Keys.SPOTIFY_PKCE_VERIFIER] = ""
        }
    }

    suspend fun setShelfDecor(
        tulips: Boolean,
        cactus: Boolean,
        candle: Boolean,
        flower: Boolean,
    ) {
        context.cozyDataStore.edit {
            it[Keys.SHOW_TULIPS] = tulips
            it[Keys.SHOW_CACTUS] = cactus
            it[Keys.SHOW_CANDLE] = candle
            it[Keys.SHOW_FLOWER] = flower
        }
    }

    suspend fun saveUserProfile(profile: UserProfile) {
        context.cozyDataStore.edit {
            it[Keys.USER_EMAIL] = profile.email
            it[Keys.USER_DISPLAY_NAME] = profile.displayName
            it[Keys.USER_REAL_NAME] = profile.realName
            it[Keys.USER_HANDLE] = profile.handle
            it[Keys.USER_BIO] = profile.bio
            it[Keys.USER_IS_FOUNDER] = profile.isFounder
            it[Keys.USER_IS_VERIFIED] = profile.isVerified
            it[Keys.USER_IS_SIGNED_IN] = profile.isSignedIn
            it[Keys.USER_IS_PUBLIC] = profile.isPublicProfile
            it[Keys.SPOTIFY_URL] = profile.spotifyUrl
            it[Keys.SPOTIFY_CONNECTED] = profile.spotifyConnected
            it[Keys.APPLE_MUSIC_CONNECTED] = profile.appleMusicConnected
            it[Keys.YOUTUBE_MUSIC_CONNECTED] = profile.youtubeMusicConnected
            it[Keys.HARDCOVER_USERNAME] = profile.hardcoverUsername
        }
    }

    suspend fun getCachedYouTubeVideoId(trackKey: String): String? {
        if (trackKey.isBlank()) return null
        val raw = context.cozyDataStore.data.first()[Keys.YT_VIDEO_CACHE_JSON].orEmpty()
        if (raw.isBlank()) return null
        return runCatching {
            val json = JSONObject(raw)
            json.optString(trackKey, "").takeIf { it.matches(Regex("[a-zA-Z0-9_-]{11}")) }
        }.getOrNull()
    }

    suspend fun saveCachedYouTubeVideoId(trackKey: String, videoId: String) {
        if (trackKey.isBlank() || !videoId.matches(Regex("[a-zA-Z0-9_-]{11}"))) return
        context.cozyDataStore.edit { prefs ->
            val current = prefs[Keys.YT_VIDEO_CACHE_JSON].orEmpty()
            val json = runCatching {
                if (current.isBlank()) JSONObject() else JSONObject(current)
            }.getOrDefault(JSONObject())
            json.put(trackKey, videoId)
            // Keep cache compact (max ~400 entries)
            if (json.length() > 400) {
                val firstKey = json.keys().next()
                json.remove(firstKey)
            }
            prefs[Keys.YT_VIDEO_CACHE_JSON] = json.toString()
        }
    }
}
