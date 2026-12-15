package com.novera.app.media

import android.content.Intent
import android.app.PendingIntent
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.novera.app.ui.music.MusicNowPlayingActivity

/**
 * M6: satu engine pemutaran untuk seluruh aplikasi.
 *
 * - `ExoPlayer` memegang audio + antrean; `MediaSession` memberi kontrol ke notifikasi,
 *   lock screen, headset/Bluetooth, dan `MediaController` di UI.
 * - Audio focus ditangani ExoPlayer (`setAudioAttributes(..., handleAudioFocus = true)`);
 *   kabel tercabut dijeda otomatis (`setHandleAudioBecomingNoisy`).
 * - Service ini `exported="false"`: hanya aplikasi ini yang boleh mengontrol sesi.
 * - Sesinya berhenti bersih saat tugas dihapus dan tidak sedang memutar.
 */
class NoveraMediaService : MediaSessionService() {

    private var player: ExoPlayer? = null
    private var session: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        val exo = ExoPlayer.Builder(this)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .setUsage(C.USAGE_MEDIA)
                    .build(),
                /* handleAudioFocus = */ true
            )
            .setHandleAudioBecomingNoisy(true)
            .build()
        player = exo

        val openUi = PendingIntent.getActivity(
            this, 0,
            Intent(this, MusicNowPlayingActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        session = MediaSession.Builder(this, exo)
            .setSessionActivity(openUi)
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    /** Tugas dihapus + tidak memutar: hentikan service supaya tidak menahan sumber daya. */
    override fun onTaskRemoved(rootIntent: Intent?) {
        val p = player
        if (p == null || !p.playWhenReady || p.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        session?.let { s ->
            s.player.release()
            s.release()
        }
        session = null
        player = null
        super.onDestroy()
    }
}
