package com.arkfile.suite.service

import android.app.PendingIntent
import android.content.Intent
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.arkfile.suite.MainActivity
import com.arkfile.suite.audio.AudioSessionBridge
import com.arkfile.suite.audio.SoundEngine

class ArkMediaService : MediaSessionService() {
    private var mediaSession: MediaSession? = null
    private var exoPlayer: ExoPlayer? = null

    override fun onCreate() {
        super.onCreate()
        val player = ExoPlayer.Builder(this)
            .setAudioAttributes(AudioAttributes.Builder().setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).setUsage(C.USAGE_MEDIA).build(), true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NONE)
            .build()
        exoPlayer = player

        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                exoPlayer?.setWakeMode(if (isPlaying) C.WAKE_MODE_LOCAL else C.WAKE_MODE_NONE)
                if (isPlaying) AudioSessionBridge.sessionId = player.audioSessionId
                else if (player.playbackState == Player.STATE_ENDED) SoundEngine.release()
            }
        })

        val launch = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        mediaSession = MediaSession.Builder(this, player).setSessionActivity(launch).build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val p = exoPlayer
        if (p == null || !p.playWhenReady) stopSelf()
    }

    override fun onDestroy() {
        SoundEngine.release()
        mediaSession?.run { player.release(); release() }
        mediaSession = null
        exoPlayer = null
        super.onDestroy()
    }
}
