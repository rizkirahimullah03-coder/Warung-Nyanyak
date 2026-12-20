package com.example.util

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.ToneGenerator
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.util.Log
import com.example.R
import java.util.Locale

data class SoundSettings(
    val qrisVoiceEnabled: Boolean = true,
    val qrisVoiceVolume: Float = 0.9f,
    val orderSuccessMusicEnabled: Boolean = true
)

object QrisVoiceAnnouncer {
    private const val TAG = "QrisVoiceAnnouncer"
    private const val PREFS_NAME = "kas_warung_prefs"
    private const val KEY_VOICE_ENABLED = "qris_voice_enabled"
    private const val KEY_VOICE_VOLUME = "qris_voice_volume"

    private val mainHandler = Handler(Looper.getMainLooper())
    @Volatile
    private var tts: TextToSpeech? = null
    @Volatile
    private var ttsReady: Boolean = false
    @Volatile
    private var ttsInitializing: Boolean = false
    private val pendingSpeech = mutableListOf<Pair<String, Float>>()

    fun isVoiceEnabled(context: Context): Boolean =
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_VOICE_ENABLED, true)

    fun setVoiceEnabled(context: Context, enabled: Boolean) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_VOICE_ENABLED, enabled)
            .apply()
    }

    fun getVoiceVolume(context: Context): Float =
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getFloat(KEY_VOICE_VOLUME, 0.9f)
            .coerceIn(0f, 1f)

    fun setVoiceVolume(context: Context, volume: Float) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putFloat(KEY_VOICE_VOLUME, volume.coerceIn(0f, 1f))
            .apply()
    }

    fun loadSettings(context: Context): SoundSettings = SoundSettings(
        qrisVoiceEnabled = isVoiceEnabled(context),
        qrisVoiceVolume = getVoiceVolume(context),
        orderSuccessMusicEnabled = OrderSuccessSoundPlayer.isEnabled(context)
    )

    fun announcePaymentReceived(
        context: Context,
        amountRupiah: Long,
        force: Boolean = false
    ) {
        val appCtx = context.applicationContext
        if (!force && !isVoiceEnabled(appCtx)) return
        val volume = getVoiceVolume(appCtx)
        val phrase = TerbilangHelper.qrisConfirmationSpeech(amountRupiah)

        playShortChime(volume)
        mainHandler.postDelayed({
            speakIndonesianOrFallback(appCtx, phrase, volume)
        }, 260L)
    }

    fun testVoice(context: Context) {
        announcePaymentReceived(context = context, amountRupiah = 30_000L, force = true)
    }

    private fun playShortChime(volume: Float) {
        try {
            val toneVolume = (volume * 100).toInt().coerceIn(20, 100)
            val tg = ToneGenerator(AudioManager.STREAM_MUSIC, toneVolume)
            tg.startTone(ToneGenerator.TONE_PROP_ACK, 180)
            mainHandler.postDelayed({
                try {
                    tg.release()
                } catch (_: Throwable) {
                }
            }, 300L)
        } catch (e: Throwable) {
            Log.w(TAG, "Tone chime unavailable: ${e.message}")
        }
    }

    private fun playFallbackBell(appCtx: Context, volume: Float) {
        try {
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                val afd = appCtx.resources.openRawResourceFd(R.raw.order_success_jingle) ?: return
                afd.use { setDataSource(it.fileDescriptor, it.startOffset, it.length) }
                setVolume(volume, volume)
                setOnCompletionListener { it.release() }
                setOnErrorListener { mp, _, _ ->
                    mp.release()
                    true
                }
                prepare()
                start()
            }
            // Also keep reference alive until complete via listener
            if (!player.isPlaying) {
                player.start()
            }
        } catch (e: Throwable) {
            Log.w(TAG, "Fallback bell failed: ${e.message}")
        }
    }

    private fun speakIndonesianOrFallback(appCtx: Context, text: String, volume: Float) {
        if (ttsReady && tts != null) {
            val spoke = speakNow(tts!!, text, volume)
            if (!spoke) playFallbackBell(appCtx, volume)
            return
        }
        synchronized(pendingSpeech) {
            pendingSpeech.add(text to volume)
        }
        if (ttsInitializing) return
        ttsInitializing = true
        try {
            tts = TextToSpeech(appCtx) { status ->
                ttsInitializing = false
                if (status == TextToSpeech.SUCCESS) {
                    val engine = tts ?: return@TextToSpeech
                    val idLocale = Locale.forLanguageTag("id-ID")
                    val langRes = engine.setLanguage(idLocale)
                    val idSupported = langRes != TextToSpeech.LANG_MISSING_DATA &&
                        langRes != TextToSpeech.LANG_NOT_SUPPORTED
                    ttsReady = idSupported
                    if (idSupported) {
                        engine.setSpeechRate(0.95f)
                        engine.setPitch(1.02f)
                        val queue = synchronized(pendingSpeech) {
                            pendingSpeech.toList().also { pendingSpeech.clear() }
                        }
                        queue.forEach { (phrase, vol) ->
                            val ok = speakNow(engine, phrase, vol)
                            if (!ok) playFallbackBell(appCtx, vol)
                        }
                    } else {
                        Log.w(TAG, "Bahasa id-ID tidak tersedia di TTS; memakai lonceng cadangan.")
                        val queue = synchronized(pendingSpeech) {
                            pendingSpeech.toList().also { pendingSpeech.clear() }
                        }
                        queue.lastOrNull()?.let { (_, vol) -> playFallbackBell(appCtx, vol) }
                    }
                } else {
                    ttsReady = false
                    val queue = synchronized(pendingSpeech) {
                        pendingSpeech.toList().also { pendingSpeech.clear() }
                    }
                    queue.lastOrNull()?.let { (_, vol) -> playFallbackBell(appCtx, vol) }
                }
            }
        } catch (e: Throwable) {
            ttsInitializing = false
            ttsReady = false
            synchronized(pendingSpeech) { pendingSpeech.clear() }
            Log.w(TAG, "TTS init failed: ${e.message}")
            playFallbackBell(appCtx, volume)
        }
    }

    private fun speakNow(engine: TextToSpeech, text: String, volume: Float): Boolean {
        return try {
            val params = Bundle().apply {
                putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, volume.coerceIn(0f, 1f))
            }
            val result = engine.speak(
                text,
                TextToSpeech.QUEUE_FLUSH,
                params,
                "qris_paid_${System.currentTimeMillis()}"
            )
            result == TextToSpeech.SUCCESS
        } catch (e: Throwable) {
            Log.w(TAG, "TTS speak failed: ${e.message}")
            false
        }
    }
}
