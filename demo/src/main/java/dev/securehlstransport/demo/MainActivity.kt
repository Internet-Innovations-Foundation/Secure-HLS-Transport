package dev.securehlstransport.demo

import android.app.Activity
import android.os.Bundle
import android.util.Base64
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.MediaSource
import dev.securehlstransport.EncryptedHls
import dev.securehlstransport.demo.databinding.PlayerBinding
import okhttp3.OkHttpClient

private val httpClient by lazy { OkHttpClient() }

@androidx.annotation.OptIn(UnstableApi::class)
class MainActivity : Activity(), Player.Listener {
    private var player: ExoPlayer? = null
    private lateinit var binding: PlayerBinding
    private val upstream by lazy {
        DefaultDataSource.Factory(applicationContext, OkHttpDataSource.Factory(httpClient))
    }
    private var session = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = PlayerBinding.inflate(layoutInflater).apply {
            setContentView(root)
            play.setOnClickListener { player?.let(::startPlayback) }
            stop.setOnClickListener {
                session++
                player?.stop()
            }
        }
    }

    override fun onStart() {
        super.onStart()
        player = ExoPlayer.Builder(this).build().apply {
            addListener(this@MainActivity)
        }
        binding.status.text = "Ready"
    }

    private fun startPlayback(player: ExoPlayer) {
        val playlist = binding.url.text.toString().trim()
        if (playlist.isEmpty()) {
            binding.url.error = "Enter the playlist URL."
            return
        }
        val keys = try {
            parseKeys(binding.key.text.toString())
        } catch (_: IllegalArgumentException) {
            binding.key.error = "Use a unique URI for each key. Each Base64 key must decode to 16 bytes."
            return
        }
        session++
        player.apply {
            setMediaSource(createSource(playlist, keys))
            prepare()
            play()
        }
    }

    private fun createSource(playlist: String, keys: Map<String, String>): MediaSource {
        if (keys.size <= 1) {
            val pair = keys.entries.singleOrNull()
            binding.marker.text = pair?.let { "Local key: ${it.key}" } ?: "Standard HLS"
            return EncryptedHls.createMediaSource(playlist, pair?.key, pair?.value, upstream)
        }

        val currentSession = session
        binding.marker.text = ""
        return EncryptedHls.createMediaSource(playlist, upstream) { uri ->
            binding.marker.post {
                if (session == currentSession) binding.marker.text = "Requesting key: $uri"
            }
            keys[uri]
        }
    }

    override fun onPlaybackStateChanged(playbackState: Int) {
        binding.status.text = when (playbackState) {
            Player.STATE_BUFFERING -> "Buffering…"
            Player.STATE_READY -> "Playing"
            Player.STATE_ENDED -> "Stream ended"
            else -> player?.playerError?.errorCodeName ?: "Stopped"
        }
    }

    override fun onStop() {
        session++
        player?.release()
        player = null
        super.onStop()
    }
}

private fun parseKeys(input: String): Map<String, String> = buildMap {
    for (line in input.lineSequence().filter { it.isNotBlank() }) {
        val fields = line.trim().split(Regex("\\s+"), limit = 2)
        require(fields.size == 2)
        val (uri, encoded) = fields
        require(Base64.decode(encoded, Base64.DEFAULT).size == 16)
        require(put(uri, encoded) == null)
    }
}
