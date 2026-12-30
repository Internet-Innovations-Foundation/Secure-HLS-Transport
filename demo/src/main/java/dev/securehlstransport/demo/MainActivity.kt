package dev.securehlstransport.demo

import android.app.Activity
import android.os.Bundle
import android.util.Base64
import android.view.View
import androidx.media3.common.VideoSize
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import android.net.Uri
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
        OkHttpDataSource.Factory(httpClient)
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
            setVideoSurfaceView(binding.video)
        }
        binding.status.text = getString(R.string.ready)
    }

    private fun startPlayback(player: ExoPlayer) {
        val playlist = binding.url.text.toString().trim()
        val uri = Uri.parse(playlist)
        if (!uri.scheme.equals("https", ignoreCase = true) || uri.host.isNullOrBlank()) {
            binding.url.error = getString(R.string.invalid_url)
            return
        }
        val keys = try {
            parseKeys(binding.key.text.toString())
        } catch (_: IllegalArgumentException) {
            binding.key.error = getString(R.string.invalid_key)
            return
        }
        session++
        binding.video.visibility = View.GONE
        player.apply {
            setMediaSource(createSource(playlist, keys))
            prepare()
            play()
        }
    }

    private fun createSource(playlist: String, keys: Map<String, String>): MediaSource {
        if (keys.size <= 1) {
            val pair = keys.entries.singleOrNull()
            binding.marker.text = pair?.let { getString(R.string.local_key, it.key) } ?: getString(R.string.standard_hls)
            return EncryptedHls.createMediaSource(playlist, pair?.key, pair?.value, upstream)
        }

        val currentSession = session
        binding.marker.text = null
        return EncryptedHls.createMediaSource(playlist, upstream) { uri ->
            binding.marker.post {
                if (session == currentSession) binding.marker.text = getString(R.string.requesting_key, uri)
            }
            keys[uri]
        }
    }

    override fun onVideoSizeChanged(videoSize: VideoSize) {
        if (videoSize.width == 0 || videoSize.height == 0) return
        binding.video.apply {
            visibility = View.VISIBLE
            post {
                layoutParams = layoutParams.apply {
                    val aspectRatio = videoSize.width * videoSize.pixelWidthHeightRatio / videoSize.height
                    height = (binding.video.width / aspectRatio).toInt()
                }
            }
        }
    }

    override fun onEvents(player: Player, events: Player.Events) {
        binding.status.text = when (player.playbackState) {
            Player.STATE_BUFFERING -> getString(R.string.buffering)
            Player.STATE_READY -> if (player.isPlaying) getString(R.string.playing) else getString(R.string.ready)
            Player.STATE_ENDED -> getString(R.string.stream_ended)
            else -> player.playerError?.errorCodeName ?: getString(R.string.stopped)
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
