package com.example.util

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.util.Log
import com.example.R

object OrderSuccessSoundPlayer {
    private const val TAG = "OrderSuccessSound"
    private const val PREFS_NAME = "kas_warung_prefs"
    private const val KEY_ENABLED = "order_success_music_enabled"

    @Volatile
    private var activePlayer: MediaPlayer? = null

    fun isEnabled(context: Context): Boolean {
        return context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_ENABLED, true)
    }

    fun setEnabled(context: Context, enabled: Boolean) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ENABLED, enabled)
            .apply()
    }

    fun play(context: Context, force: Boolean = false): Boolean {
        val appCtx = context.applicationContext
        if (!force && !isEnabled(appCtx)) return false
        return try {
            stopActive()
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                val afd = appCtx.resources.openRawResourceFd(R.raw.order_success_jingle)
                    ?: return false
                afd.use {
                    setDataSource(it.fileDescriptor, it.startOffset, it.length)
                }
                setOnCompletionListener { mp ->
                    mp.release()
                    if (activePlayer === mp) activePlayer = null
                }
                setOnErrorListener { mp, _, _ ->
                    mp.release()
                    if (activePlayer === mp) activePlayer = null
                    true
                }
                prepare()
                start()
            }
            activePlayer = player
            true
        } catch (e: Throwable) {
            Log.w(TAG, "Gagal memutar musik sukses pesanan: ${e.message}")
            stopActive()
            false
        }
    }

    /**
     * Memutar bunyi singkat saat pesanan baru masuk ke Antrian Makol.
     */
    fun playMakolAlert(context: Context, force: Boolean = false): Boolean {
        val appCtx = context.applicationContext
        if (!force && !isEnabled(appCtx)) return false
        return try {
            val tg = android.media.ToneGenerator(android.media.AudioManager.STREAM_NOTIFICATION, 85)
            tg.startTone(android.media.ToneGenerator.TONE_PROP_BEEP2, 220)
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                try { tg.release() } catch (_: Throwable) {}
            }, 350L)
            true
        } catch (e: Throwable) {
            Log.w(TAG, "Gagal memutar bunyi pesanan Makol: ${e.message}")
            false
        }
    }

    fun stopActive() {
        try {
            activePlayer?.let { mp ->
                if (mp.isPlaying) mp.stop()
                mp.release()
            }
        } catch (_: Throwable) {
        } finally {
            activePlayer = null
        }
    }
}
