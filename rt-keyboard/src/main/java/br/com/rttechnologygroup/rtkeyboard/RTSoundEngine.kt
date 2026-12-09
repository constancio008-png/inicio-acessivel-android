package br.com.rttechnologygroup.rtkeyboard

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/** Sons originais sintetizados pelo RT Keyboard, com quantização PCM de 24 bits. */
object RTSoundEngine {
    enum class Event { KEY, LONG, SUCCESS, ERROR, SPACE, DELETE }
    private const val RATE = 48000
    private val queue = Executors.newSingleThreadExecutor()

    fun play(context: Context, event: Event) {
        val prefs = context.getSharedPreferences("rt_keyboard_settings", Context.MODE_PRIVATE)
        if (!prefs.getBoolean("sounds_enabled", true)) return
        val volume = prefs.getInt("sound_volume", 65).coerceIn(0, 100) / 100f
        if (volume <= 0f) return
        queue.execute {
            val (frequency, duration) = when (event) {
                Event.KEY -> 1180.0 to 0.038
                Event.LONG -> 620.0 to 0.075
                Event.SUCCESS -> 880.0 to 0.145
                Event.ERROR -> 260.0 to 0.115
                Event.SPACE -> 760.0 to 0.045
                Event.DELETE -> 430.0 to 0.060
            }
            val count = (RATE * duration).toInt()
            val pcm = FloatArray(count)
            for (i in 0 until count) {
                val t = i.toDouble() / RATE
                val phase = 2.0 * PI * frequency * t
                val attack = (i.toDouble() / (RATE * 0.004)).coerceAtMost(1.0)
                val release = ((count - i).toDouble() / (RATE * 0.012)).coerceIn(0.0, 1.0)
                val envelope = attack * release * exp(-t * 12.0)
                val raw = ((sin(phase) + 0.28 * sin(phase * 2.01) +
                    0.10 * sin(phase * 3.97)) / 1.38) * envelope * volume * 0.72
                val q24 = (raw.coerceIn(-1.0, 1.0) * 8_388_607.0).toInt()
                pcm[i] = q24 / 8_388_608f
            }
            val track = AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
                    .setSampleRate(RATE).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setBufferSizeInBytes(pcm.size * 4)
                .setTransferMode(AudioTrack.MODE_STATIC).build()
            try {
                track.write(pcm, 0, pcm.size, AudioTrack.WRITE_BLOCKING)
                track.play()
                Thread.sleep((duration * 1000).toLong() + 35)
            } catch (_: Exception) {
            } finally {
                track.release()
            }
        }
    }
}