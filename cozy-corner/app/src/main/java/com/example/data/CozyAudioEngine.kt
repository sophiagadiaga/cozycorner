package com.example.data

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

enum class AudioClockSource {
    NATIVE_MEDIA_PLAYER,
    EMBEDDED_FULL_PLAYER,
}

sealed interface EmbedPlayerCommand {
    data object Play : EmbedPlayerCommand
    data object TogglePlay : EmbedPlayerCommand
    data object Pause : EmbedPlayerCommand
    data class SeekTo(val positionMs: Long) : EmbedPlayerCommand
    data class SetVolume(val volume: Float) : EmbedPlayerCommand
}

/**
 * Persistent singleton-style native Android MediaPlayer engine for Cozy Corner.
 *
 * - Fetches and validates remote HTTPS audio streams (iTunes `.m4a` AAC previews and optional
 *   direct audio streams) via OkHttp into an app-private disk cache, then plays the verified
 *   local `FileDescriptor` inside Android `MediaPlayer`. This completely bypasses Stagefright's
 *   fragile `MediaHTTPConnection` stack and eliminates `MediaPlayerNative: error (1, -2147483648)`.
 * - Also plays full-length local audio files (`content://` via SAF `.mp3` / `.m4a` / `.wav` / `.ogg`)
 *   using validated `AssetFileDescriptor`s with AudioFocus, unmuted 1.0f volume enforcement, and
 *   device-mute detection.
 * - Strictly guards all `MediaPlayer` calls behind `isPrepared` to prevent Error (-38).
 */
class CozyAudioEngine(
    private val appContext: Context,
    private val scope: CoroutineScope,
    private val onTrackCompleted: () -> Unit = {},
    private val onPlaybackError: (String) -> Unit = {},
    private val onDeviceMutedDetected: () -> Unit = {},
) {
    private val audioManager: AudioManager? =
        appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .followRedirects(true)
            .followSslRedirects(true)
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    private val cacheDir: File by lazy {
        File(appContext.cacheDir, "cozy_audio_cache").apply { mkdirs() }
    }

    private var audioFocusRequest: AudioFocusRequest? = null
    private var mediaPlayer: MediaPlayer? = null
    private var isPrepared: Boolean = false
    private var tickerJob: Job? = null
    private var prepareJob: Job? = null
    private var currentUrl: String = ""
    private var loadGeneration: Long = 0L

    private val _clockSource = MutableStateFlow(AudioClockSource.NATIVE_MEDIA_PLAYER)
    val clockSource: StateFlow<AudioClockSource> = _clockSource.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _positionMs = MutableStateFlow(0L)
    val positionMs: StateFlow<Long> = _positionMs.asStateFlow()

    private val _durationMs = MutableStateFlow(30_000L)
    val durationMs: StateFlow<Long> = _durationMs.asStateFlow()

    private val _volume = MutableStateFlow(1.0f)
    val volume: StateFlow<Float> = _volume.asStateFlow()

    private val _isDeviceMuted = MutableStateFlow(false)
    val isDeviceMuted: StateFlow<Boolean> = _isDeviceMuted.asStateFlow()

    private val _echoLevel = MutableStateFlow(0.35f)
    val echoLevel: StateFlow<Float> = _echoLevel.asStateFlow()

    private val _lyricOffsetMs = MutableStateFlow(0L)
    val lyricOffsetMs: StateFlow<Long> = _lyricOffsetMs.asStateFlow()

    private val _embedCommands = MutableSharedFlow<EmbedPlayerCommand>(extraBufferCapacity = 12)
    val embedCommands: SharedFlow<EmbedPlayerCommand> = _embedCommands.asSharedFlow()

    private fun musicAudioAttributes(): AudioAttributes =
        AudioAttributes.Builder()
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .build()

    private fun requestAudioFocus() {
        val am = audioManager ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val req = audioFocusRequest ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                    .setAudioAttributes(musicAudioAttributes())
                    .setAcceptsDelayedFocusGain(true)
                    .build()
                    .also { audioFocusRequest = it }
                am.requestAudioFocus(req)
            } else {
                @Suppress("DEPRECATION")
                am.requestAudioFocus(null, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN)
            }
        }
    }

    private fun checkDeviceMuteState(notifyIfMuted: Boolean) {
        val am = audioManager ?: return
        val streamVol = runCatching { am.getStreamVolume(AudioManager.STREAM_MUSIC) }.getOrDefault(1)
        val muted = streamVol <= 0 || _volume.value <= 0.01f
        _isDeviceMuted.value = muted
        if (muted && notifyIfMuted) {
            onDeviceMutedDetected()
        }
    }

    /**
     * Raises device STREAM_MUSIC volume if muted and restores player volume to 1.0f.
     */
    fun ensureAudibleDeviceVolume() {
        _volume.value = 1.0f
        if (isPrepared) {
            runCatching { mediaPlayer?.setVolume(1.0f, 1.0f) }
        }
        val am = audioManager
        if (am != null) {
            runCatching {
                val maxVol = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                val curVol = am.getStreamVolume(AudioManager.STREAM_MUSIC)
                if (curVol <= 0) {
                    val target = (maxVol * 0.75f).toInt().coerceAtLeast(1)
                    am.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
                }
            }
        }
        checkDeviceMuteState(notifyIfMuted = false)
    }

    /**
     * Loads and immediately plays a native audio URL (iTunes `.m4a` AAC stream, local `content://`
     * audio file, or direct audio stream) using verified local file descriptors in `MediaPlayer`.
     */
    fun loadAndPlay(
        audioUrl: String,
        durationMs: Long,
        autoPlay: Boolean = true,
        headers: Map<String, String> = emptyMap(),
    ) {
        _clockSource.value = AudioClockSource.NATIVE_MEDIA_PLAYER
        _durationMs.value = durationMs.coerceAtLeast(15_000L)
        _positionMs.value = 0L

        if (autoPlay && _volume.value <= 0.01f) {
            _volume.value = 1.0f
        }

        val normalizedUrl = normalizeAudioUrl(audioUrl)
        if (normalizedUrl.isBlank()) {
            prepareJob?.cancel()
            releasePlayer()
            currentUrl = ""
            _isPlaying.value = false
            return
        }

        if (normalizedUrl == currentUrl && (mediaPlayer != null || prepareJob?.isActive == true)) {
            if (autoPlay) play() else pause()
            return
        }

        prepareJob?.cancel()
        releasePlayer()
        currentUrl = normalizedUrl
        val gen = ++loadGeneration

        if (autoPlay) {
            _isPlaying.value = true
            requestAudioFocus()
            checkDeviceMuteState(notifyIfMuted = true)
            startTicker()
        } else {
            _isPlaying.value = false
            tickerJob?.cancel()
        }

        prepareJob = scope.launch {
            try {
                if (normalizedUrl.startsWith("content://")) {
                    prepareLocalContentUri(
                        uriString = normalizedUrl,
                        originalUrl = audioUrl,
                        generation = gen,
                    )
                } else {
                    val cachedFile = withContext(Dispatchers.IO) {
                        fetchAndCacheAudioFile(normalizedUrl, headers)
                    }
                    if (gen != loadGeneration || !isActive) return@launch
                    if (cachedFile == null) {
                        Log.w(TAG, "Audio stream unavailable or invalid format for $normalizedUrl")
                        currentUrl = ""
                        _isPlaying.value = false
                        tickerJob?.cancel()
                        withContext(Dispatchers.Main) {
                            onPlaybackError(audioUrl)
                        }
                        return@launch
                    }
                    prepareLocalCachedFile(
                        file = cachedFile,
                        originalUrl = audioUrl,
                        generation = gen,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                if (gen != loadGeneration) return@launch
                Log.w(TAG, "Audio preparation failed for $normalizedUrl: ${e.message}")
                releasePlayer()
                currentUrl = ""
                _isPlaying.value = false
                tickerJob?.cancel()
                withContext(Dispatchers.Main) {
                    onPlaybackError(audioUrl)
                }
            }
        }
    }

    private suspend fun prepareLocalContentUri(
        uriString: String,
        originalUrl: String,
        generation: Long,
    ) {
        val player = withContext(Dispatchers.IO) {
            val uri = Uri.parse(uriString)
            val mp = MediaPlayer().apply {
                setAudioAttributes(musicAudioAttributes())
                isLooping = false
            }
            try {
                val afd = appContext.contentResolver.openAssetFileDescriptor(uri, "r")
                    ?: error("Unable to open local audio URI")
                afd.use { descriptor ->
                    if (descriptor.length == 0L) error("Empty local audio file")
                    if (descriptor.declaredLength < 0L) {
                        mp.setDataSource(descriptor.fileDescriptor)
                    } else {
                        mp.setDataSource(
                            descriptor.fileDescriptor,
                            descriptor.startOffset,
                            descriptor.declaredLength,
                        )
                    }
                }
                mp
            } catch (t: Throwable) {
                runCatching { mp.release() }
                throw t
            }
        }
        if (generation != loadGeneration) {
            runCatching { player.release() }
            return
        }
        attachAndPrepareMediaPlayer(
            mp = player,
            originalUrl = originalUrl,
            cachedFile = null,
            generation = generation,
        )
    }

    private suspend fun prepareLocalCachedFile(
        file: File,
        originalUrl: String,
        generation: Long,
    ) {
        val player = withContext(Dispatchers.IO) {
            val mp = MediaPlayer().apply {
                setAudioAttributes(musicAudioAttributes())
                isLooping = false
            }
            try {
                FileInputStream(file).use { fis ->
                    mp.setDataSource(fis.fd)
                }
                mp
            } catch (t: Throwable) {
                runCatching { mp.release() }
                runCatching { file.delete() }
                throw t
            }
        }
        if (generation != loadGeneration) {
            runCatching { player.release() }
            return
        }
        attachAndPrepareMediaPlayer(
            mp = player,
            originalUrl = originalUrl,
            cachedFile = file,
            generation = generation,
        )
    }

    private suspend fun attachAndPrepareMediaPlayer(
        mp: MediaPlayer,
        originalUrl: String,
        cachedFile: File?,
        generation: Long,
    ) = withContext(Dispatchers.Main) {
        if (generation != loadGeneration) {
            runCatching { mp.release() }
            return@withContext
        }
        mp.setOnPreparedListener { player ->
            if (mediaPlayer === player && generation == loadGeneration) {
                isPrepared = true
                runCatching {
                    val realDur = player.duration.toLong()
                    if (realDur > 1_000L) {
                        _durationMs.value = realDur
                    }
                    val audibleVol = _volume.value.coerceIn(0.05f, 1.0f)
                    player.setVolume(audibleVol, audibleVol)
                    if (_isPlaying.value) {
                        requestAudioFocus()
                        player.start()
                        startTicker()
                    }
                }
            }
        }
        mp.setOnCompletionListener { player ->
            if (mediaPlayer === player && generation == loadGeneration) {
                _isPlaying.value = false
                _positionMs.value = 0L
                tickerJob?.cancel()
                onTrackCompleted()
            }
        }
        mp.setOnErrorListener { player, what, extra ->
            Log.w(TAG, "Local MediaPlayer error ($what, $extra) for $originalUrl")
            cachedFile?.let { runCatching { it.delete() } }
            if (mediaPlayer === player && generation == loadGeneration) {
                isPrepared = false
                runCatching { player.release() }
                mediaPlayer = null
                currentUrl = ""
                _isPlaying.value = false
                tickerJob?.cancel()
                onPlaybackError(originalUrl)
            }
            true
        }
        mediaPlayer = mp
        runCatching {
            mp.prepareAsync()
        }.onFailure { err ->
            Log.w(TAG, "prepareAsync failed: ${err.message}")
            cachedFile?.let { runCatching { it.delete() } }
            if (mediaPlayer === mp) {
                isPrepared = false
                runCatching { mp.release() }
                mediaPlayer = null
                currentUrl = ""
                _isPlaying.value = false
                tickerJob?.cancel()
                onPlaybackError(originalUrl)
            }
        }
    }

    private fun fetchAndCacheAudioFile(
        url: String,
        headers: Map<String, String>,
    ): File? {
        val targetFile = File(cacheDir, "${sha256Hex(url)}.audio")
        if (targetFile.exists() && targetFile.length() >= MIN_AUDIO_BYTES && isValidAudioHeader(targetFile)) {
            targetFile.setLastModified(System.currentTimeMillis())
            return targetFile
        }
        if (targetFile.exists()) {
            runCatching { targetFile.delete() }
        }

        val reqBuilder = Request.Builder()
            .url(url)
            .header("Accept", "audio/*, */*;q=0.8")
        val hasCustomUserAgent = headers.keys.any { it.equals("User-Agent", ignoreCase = true) }
        if (!hasCustomUserAgent) {
            reqBuilder.header("User-Agent", DEFAULT_AUDIO_USER_AGENT)
        }
        headers.forEach { (k, v) ->
            if (k.isNotBlank() && v.isNotBlank()) {
                reqBuilder.header(k, v)
            }
        }

        val tempFile = File(cacheDir, "${targetFile.name}.${System.nanoTime()}.tmp")
        return try {
            httpClient.newCall(reqBuilder.build()).execute().use { resp ->
                if (!resp.isSuccessful) {
                    Log.w(TAG, "Audio fetch HTTP ${resp.code} for $url")
                    return null
                }
                val contentType = resp.header("Content-Type").orEmpty().lowercase()
                if (contentType.contains("text/html") ||
                    contentType.contains("application/json") ||
                    contentType.contains("text/plain")
                ) {
                    Log.w(TAG, "Rejected non-audio Content-Type ($contentType) for $url")
                    return null
                }
                val contentLength = resp.body?.contentLength() ?: -1L
                if (contentLength > MAX_AUDIO_FILE_BYTES) {
                    Log.w(TAG, "Audio stream exceeds cache cap ($contentLength bytes) for $url")
                    return null
                }

                val bodyStream = resp.body?.byteStream() ?: return null
                var totalBytes = 0L
                FileOutputStream(tempFile).use { out ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = bodyStream.read(buffer)
                        if (read == -1) break
                        totalBytes += read
                        if (totalBytes > MAX_AUDIO_FILE_BYTES) {
                            return null
                        }
                        out.write(buffer, 0, read)
                    }
                }

                if (totalBytes < MIN_AUDIO_BYTES || !isValidAudioHeader(tempFile)) {
                    Log.w(TAG, "Downloaded payload failed audio header check ($totalBytes bytes) for $url")
                    return null
                }

                if (targetFile.exists()) {
                    targetFile.delete()
                }
                val committed = if (tempFile.renameTo(targetFile)) {
                    targetFile
                } else {
                    tempFile.copyTo(targetFile, overwrite = true)
                    tempFile.delete()
                    targetFile
                }
                pruneAudioCacheIfNeeded(keepFile = committed)
                committed
            }
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            Log.w(TAG, "Audio download failed for $url: ${t.message}")
            null
        } finally {
            if (tempFile.exists()) {
                runCatching { tempFile.delete() }
            }
        }
    }

    private fun isValidAudioHeader(file: File): Boolean {
        val head = ByteArray(16)
        val read = runCatching {
            FileInputStream(file).use { it.read(head) }
        }.getOrDefault(0)
        if (read < 12) return false

        // Reject HTML/XML/JSON error responses explicitly
        val firstNonWs = head.firstOrNull { it != ' '.code.toByte() && it != '\n'.code.toByte() && it != '\r'.code.toByte() && it != '\t'.code.toByte() }
        if (firstNonWs == '<'.code.toByte() || firstNonWs == '{'.code.toByte()) {
            return false
        }

        val b0 = head[0].toInt() and 0xFF
        val b1 = head[1].toInt() and 0xFF
        val b2 = head[2].toInt() and 0xFF
        val b3 = head[3].toInt() and 0xFF

        // MP4 / M4A / AAC ISO Base Media File Format ("ftyp" at offset 4)
        val isMp4Box = head[4] == 'f'.code.toByte() &&
            head[5] == 't'.code.toByte() &&
            head[6] == 'y'.code.toByte() &&
            head[7] == 'p'.code.toByte()
        // MP3 ID3 tag
        val isId3 = head[0] == 'I'.code.toByte() && head[1] == 'D'.code.toByte() && head[2] == '3'.code.toByte()
        // Raw MPEG audio or ADTS AAC sync word (11 high bits set: 0xFF 0xE0+)
        val isMpegSync = b0 == 0xFF && (b1 and 0xE0) == 0xE0
        // Ogg container
        val isOgg = head[0] == 'O'.code.toByte() && head[1] == 'g'.code.toByte() && head[2] == 'g'.code.toByte() && head[3] == 'S'.code.toByte()
        // WAV RIFF container
        val isRiff = head[0] == 'R'.code.toByte() && head[1] == 'I'.code.toByte() && head[2] == 'F'.code.toByte() && head[3] == 'F'.code.toByte()
        // FLAC container
        val isFlac = head[0] == 'f'.code.toByte() && head[1] == 'L'.code.toByte() && head[2] == 'a'.code.toByte() && head[3] == 'C'.code.toByte()
        // WebM / Matroska EBML header (0x1A 0x45 0xDF 0xA3)
        val isWebm = b0 == 0x1A && b1 == 0x45 && b2 == 0xDF && b3 == 0xA3

        return isMp4Box || isId3 || isMpegSync || isOgg || isRiff || isFlac || isWebm
    }

    private fun pruneAudioCacheIfNeeded(keepFile: File) {
        runCatching {
            val files = cacheDir.listFiles()
                ?.filter { it.isFile && it.name.endsWith(".audio") }
                ?: return
            var totalSize = files.sumOf { it.length() }
            if (totalSize <= MAX_CACHE_TOTAL_BYTES) return
            val oldestFirst = files.sortedBy { it.lastModified() }
            for (candidate in oldestFirst) {
                if (totalSize <= MAX_CACHE_TOTAL_BYTES * 3 / 4) break
                if (candidate.absolutePath == keepFile.absolutePath) continue
                val len = candidate.length()
                if (candidate.delete()) {
                    totalSize -= len
                }
            }
        }
    }

    private fun normalizeAudioUrl(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.startsWith("http://")) {
            return trimmed.replaceFirst("http://", "https://")
        }
        return trimmed
    }

    private fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }.take(32)
    }

    fun hasActivePlayer(): Boolean = mediaPlayer != null || prepareJob?.isActive == true

    fun play() {
        if (_volume.value <= 0.01f) {
            _volume.value = 1.0f
        }
        requestAudioFocus()
        checkDeviceMuteState(notifyIfMuted = true)

        if (_clockSource.value == AudioClockSource.EMBEDDED_FULL_PLAYER) {
            _embedCommands.tryEmit(EmbedPlayerCommand.Play)
            return
        }
        _isPlaying.value = true
        if (isPrepared) {
            runCatching {
                mediaPlayer?.let { mp ->
                    val vol = _volume.value.coerceIn(0.05f, 1.0f)
                    mp.setVolume(vol, vol)
                    if (!mp.isPlaying) mp.start()
                }
            }
        }
        startTicker()
    }

    fun pause() {
        if (_clockSource.value == AudioClockSource.EMBEDDED_FULL_PLAYER) {
            _isPlaying.value = false
            _embedCommands.tryEmit(EmbedPlayerCommand.Pause)
            return
        }
        _isPlaying.value = false
        if (isPrepared) {
            runCatching {
                mediaPlayer?.let { mp ->
                    if (mp.isPlaying) mp.pause()
                }
            }
        }
        tickerJob?.cancel()
    }

    fun togglePlayPause() {
        if (_clockSource.value == AudioClockSource.EMBEDDED_FULL_PLAYER) {
            _embedCommands.tryEmit(EmbedPlayerCommand.TogglePlay)
            return
        }
        if (_isPlaying.value) pause() else play()
    }

    fun seekTo(ms: Long) {
        val clamped = ms.coerceIn(0L, _durationMs.value)
        _positionMs.value = clamped
        if (_clockSource.value == AudioClockSource.EMBEDDED_FULL_PLAYER) {
            _embedCommands.tryEmit(EmbedPlayerCommand.SeekTo(clamped))
            return
        }
        if (isPrepared) {
            runCatching {
                mediaPlayer?.let { mp ->
                    val mpDur = mp.duration
                    if (mpDur > 0) {
                        mp.seekTo(clamped.coerceIn(0L, mpDur.toLong()).toInt())
                    }
                }
            }
        }
    }

    fun setVolume(vol: Float) {
        val clamped = vol.coerceIn(0f, 1f)
        _volume.value = clamped
        if (_clockSource.value == AudioClockSource.EMBEDDED_FULL_PLAYER) {
            _embedCommands.tryEmit(EmbedPlayerCommand.SetVolume(clamped))
        }
        if (isPrepared) {
            runCatching { mediaPlayer?.setVolume(clamped, clamped) }
        }
        checkDeviceMuteState(notifyIfMuted = false)
    }

    fun setEcho(level: Float) {
        _echoLevel.value = level.coerceIn(0f, 1f)
    }

    fun adjustLyricOffset(deltaMs: Long) {
        _lyricOffsetMs.value = (_lyricOffsetMs.value + deltaMs).coerceIn(-15_000L, 15_000L)
    }

    fun resetLyricOffset() {
        _lyricOffsetMs.value = 0L
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch(Dispatchers.Main) {
            var tickCount = 0
            while (isActive && _isPlaying.value && _clockSource.value == AudioClockSource.NATIVE_MEDIA_PLAYER) {
                delay(100L)
                tickCount++
                val mp = mediaPlayer
                if (isPrepared && mp != null) {
                    runCatching {
                        if (mp.isPlaying) {
                            _positionMs.value = mp.currentPosition.toLong()
                        }
                    }
                }
                if (tickCount % 15 == 0) {
                    checkDeviceMuteState(notifyIfMuted = false)
                }
            }
        }
    }

    private fun releasePlayer() {
        val old = mediaPlayer
        val wasPrepared = isPrepared
        mediaPlayer = null
        isPrepared = false
        if (old != null) {
            if (wasPrepared) {
                runCatching {
                    if (old.isPlaying) old.stop()
                }
            }
            runCatching { old.reset() }
            runCatching { old.release() }
        }
    }

    fun release() {
        prepareJob?.cancel()
        tickerJob?.cancel()
        releasePlayer()
        val am = audioManager
        val req = audioFocusRequest
        if (am != null && req != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching { am.abandonAudioFocusRequest(req) }
        }
    }

    companion object {
        private const val TAG = "CozyAudioEngine"
        private const val MIN_AUDIO_BYTES = 2_048L
        private const val MAX_AUDIO_FILE_BYTES = 18L * 1024L * 1024L
        private const val MAX_CACHE_TOTAL_BYTES = 45L * 1024L * 1024L
        private const val DEFAULT_AUDIO_USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
    }
}
