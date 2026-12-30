package dev.securehlstransport

import android.util.Base64
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.ByteArrayDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.MediaSource
import java.io.IOException

/**
 * Supplies AES-128 keys for HLS segments. Media3 may cache keys by URI, so each
 * new key must have a distinct URI. Calls may overlap across loading threads.
 */
fun interface KeyProvider {
    /**
     * Returns a Base64-encoded 16-byte key for the resolved [keyUri].
     * Return null or blank to reject a key request. Only resolve trusted URIs.
     *
     * @throws IOException if the application cannot load the key.
     */
    @Throws(IOException::class)
    fun getKeyBase64(keyUri: String): String?
}

/** Creates Media3 HLS sources with optional application-supplied AES-128 keys. */
object EncryptedHls {
    /**
     * Creates a source for [playlistUrl] using [upstream] for playlists and segments.
     * The resolved key URI must match [keyUri] exactly. Other key requests fail locally.
     *
     * If either [keyUri] or [keyBase64] is null or blank, Media3 handles the playlist
     * normally, including any key requests declared by EXT-X-KEY.
     *
     * @throws IllegalArgumentException if both values are present and [keyBase64]
     * does not decode to a 16-byte AES key.
     */
    @JvmStatic
    @JvmOverloads
    @OptIn(UnstableApi::class)
    fun createMediaSource(
        playlistUrl: String,
        keyUri: String?,
        keyBase64: String?,
        upstream: DataSource.Factory = DefaultHttpDataSource.Factory()
    ): MediaSource {
        if (keyUri.isNullOrBlank() || keyBase64.isNullOrBlank()) {
            return HlsMediaSource.Factory(upstream).createMediaSource(MediaItem.fromUri(playlistUrl))
        }
        val key = decodeKey(keyBase64)
        return buildSource(playlistUrl, upstream) { uri -> key.takeIf { uri == keyUri } }
    }

    /** Loads [playlistUrl] over HTTP or HTTPS and delegates key requests to [provider]. */
    @JvmStatic
    @OptIn(UnstableApi::class)
    fun createMediaSource(playlistUrl: String, provider: KeyProvider): MediaSource =
        createMediaSource(playlistUrl, DefaultHttpDataSource.Factory(), provider)

    /**
     * Loads [playlistUrl] and segments through [upstream]. Only [provider] handles
     * AES-128 key requests. Missing or invalid keys surface as playback load errors.
     */
    @JvmStatic
    @OptIn(UnstableApi::class)
    fun createMediaSource(
        playlistUrl: String,
        upstream: DataSource.Factory,
        provider: KeyProvider
    ): MediaSource =
        buildSource(playlistUrl, upstream) { uri ->
            val encoded = try {
                provider.getKeyBase64(uri)
            } catch (error: RuntimeException) {
                throw IOException("HLS key provider failed", error)
            }
            if (encoded.isNullOrBlank()) return@buildSource null
            try {
                decodeKey(encoded)
            } catch (error: IllegalArgumentException) {
                throw IOException("Invalid AES-128 key", error)
            }
        }

    /** Validates the decoded key length before Media3 receives the key. */
    private fun decodeKey(encoded: String): ByteArray {
        val key = Base64.decode(encoded, Base64.DEFAULT)
        require(key.size == 16) { "Expected a 16-byte AES key" }
        return key
    }

    /** Routes HLS key loads to memory and all other loads to [upstream]. */
    @OptIn(UnstableApi::class)
    private fun buildSource(
        playlistUrl: String,
        upstream: DataSource.Factory,
        resolve: (String) -> ByteArray?
    ): MediaSource {
        return HlsMediaSource.Factory { type ->
            if (type == C.DATA_TYPE_DRM) {
                ByteArrayDataSource { uri ->
                    resolve(uri.toString()) ?: throw IOException("Unknown HLS key URI")
                }
            } else {
                upstream.createDataSource()
            }
        }.createMediaSource(MediaItem.fromUri(playlistUrl))
    }
}
