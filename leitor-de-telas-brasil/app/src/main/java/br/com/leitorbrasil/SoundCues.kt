package br.com.leitorbrasil

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Handler
import android.os.Looper
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Six original, locally synthesized UI sound themes.
 * Smooth additive/FM synthesis replaces harsh square-wave and 8-bit-style beeps.
 * Each theme contains 15 semantic cues. WAV files are cached on-device.
 */
object SoundCues {
    enum class ThemePack(val title: String, val subtitle: String, val baseHz: Double, val character: Int) {
        CLASSICO("Clássico", "Sinos discretos e equilibrados", 1.00, 0),
        CRISTAL("Cristal", "Vidro delicado e brilho suave", 1.12, 1),
        SUAVE("Suave", "Tons aveludados e acolhedores", 0.82, 2),
        RADAR("Radar", "Pulsos modernos e arredondados", 0.94, 3),
        RETRO("Retrô", "Sintetizador analógico quente", 0.92, 4),
        FESTIVAL("Festival", "Pequenas assinaturas melódicas", 1.06, 5)
    }

    enum class Cue {
        HOVER, NAVIGATION, SELECT, CONFIRM, ALERT, ERROR, SUCCESS,
        SCROLL, CHECKED, UNCHECKED, LONG_PRESS, NOTIFICATION, START, END, TEXT
    }

    private var pool: SoundPool? = null
    private val loaded = mutableMapOf<Cue, Int>()
    private val pending = mutableMapOf<Int, Cue>()
    private var appContext: Context? = null
    private var currentPack = ThemePack.CLASSICO
    private val previewHandler = Handler(Looper.getMainLooper())
    private var previewIndex = 0
    private var previewCues: List<Cue> = emptyList()

    @Synchronized
    fun init(context: Context) {
        if (pool != null) return
        appContext = context.applicationContext
        val prefs = appContext!!.getSharedPreferences("leitor_brasil_prefs", Context.MODE_PRIVATE)
        currentPack = runCatching { ThemePack.valueOf(prefs.getString("sound_theme", ThemePack.CLASSICO.name)!!) }
            .getOrDefault(ThemePack.CLASSICO)
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
        pool = SoundPool.Builder().setMaxStreams(5).setAudioAttributes(attributes).build().also { soundPool ->
            soundPool.setOnLoadCompleteListener { _, sampleId, status ->
                if (status == 0) pending.remove(sampleId)?.let { loaded[it] = sampleId }
                else pending.remove(sampleId)
            }
            Cue.values().forEach { cue ->
                runCatching {
                    val file = File(appContext!!.cacheDir, "lb-v2-${currentPack.name.lowercase()}-${cue.name.lowercase()}.wav")
                    if (!file.exists() || file.length() < 44L) FileOutputStream(file).use { it.write(makeWav(currentPack, cue)) }
                    val id = soundPool.load(file.absolutePath, 1)
                    pending[id] = cue
                }
            }
        }
    }

    @Synchronized
    fun setTheme(context: Context, pack: ThemePack) {
        context.applicationContext.getSharedPreferences("leitor_brasil_prefs", Context.MODE_PRIVATE)
            .edit().putString("sound_theme", pack.name).apply()
        previewHandler.removeCallbacksAndMessages(null)
        pool?.release()
        pool = null
        loaded.clear()
        pending.clear()
        currentPack = pack
        init(context)
    }

    fun selectedTheme(context: Context): ThemePack {
        val name = context.applicationContext.getSharedPreferences("leitor_brasil_prefs", Context.MODE_PRIVATE)
            .getString("sound_theme", ThemePack.CLASSICO.name)
        return runCatching { ThemePack.valueOf(name ?: ThemePack.CLASSICO.name) }.getOrDefault(ThemePack.CLASSICO)
    }

    @Synchronized
    fun play(context: Context, cue: Cue) {
        init(context)
        loaded[cue]?.let { pool?.play(it, 0.78f, 0.78f, 1, 0, 1f) }
    }

    fun preview(context: Context) {
        init(context)
        previewHandler.removeCallbacksAndMessages(null)
        previewCues = Cue.values().toList()
        previewIndex = 0
        fun playNext() {
            if (previewIndex >= previewCues.size) return
            play(context, previewCues[previewIndex++])
            previewHandler.postDelayed({ playNext() }, 300L)
        }
        playNext()
    }

    @Synchronized
    fun release() {
        previewHandler.removeCallbacksAndMessages(null)
        pool?.release()
        pool = null
        loaded.clear()
        pending.clear()
        appContext = null
    }

    private fun makeWav(pack: ThemePack, cue: Cue): ByteArray {
        val rate = 24000
        // Notes and durations are intentionally short; contours carry meaning, not loudness.
        val notes: List<Pair<Double, Int>> = when (cue) {
            Cue.HOVER -> listOf(740.0 to 52)
            Cue.NAVIGATION -> listOf(520.0 to 42, 690.0 to 54)
            Cue.SELECT -> listOf(880.0 to 58)
            Cue.CONFIRM -> listOf(660.0 to 48, 880.0 to 72)
            Cue.ALERT -> listOf(620.0 to 65, 740.0 to 65)
            Cue.ERROR -> listOf(410.0 to 72, 330.0 to 88)
            Cue.SUCCESS -> listOf(587.0 to 44, 740.0 to 44, 988.0 to 78)
            Cue.SCROLL -> listOf(460.0 to 30, 560.0 to 34)
            Cue.CHECKED -> listOf(660.0 to 42, 880.0 to 58)
            Cue.UNCHECKED -> listOf(700.0 to 62, 560.0 to 42)
            Cue.LONG_PRESS -> listOf(440.0 to 115)
            Cue.NOTIFICATION -> listOf(784.0 to 48, 988.0 to 62)
            Cue.START -> listOf(523.0 to 42, 659.0 to 42, 784.0 to 74)
            Cue.END -> listOf(784.0 to 42, 659.0 to 42, 523.0 to 74)
            Cue.TEXT -> listOf(820.0 to 24)
        }
        val raw = ArrayList<Double>()
        notes.forEachIndexed { noteIndex, note ->
            val count = rate * note.second / 1000
            for (i in 0 until count) {
                val t = i.toDouble() / rate
                val progress = i.toDouble() / count
                val attack = (i.toDouble() / (rate * 0.012)).coerceIn(0.0, 1.0)
                val release = ((count - i).toDouble() / (rate * 0.030)).coerceIn(0.0, 1.0)
                val env = attack * release
                val f = note.first * pack.baseHz
                val phase = 2.0 * PI * f * t
                val fundamental = sin(phase)
                val harmonic2 = sin(phase * 2.0 + 0.18) * when (pack.character) {
                    0 -> 0.24
                    1 -> 0.12
                    2 -> 0.16
                    3 -> 0.30
                    4 -> 0.34
                    else -> 0.20
                }
                val harmonic3 = sin(phase * 3.0 + 0.4) * if (pack.character == 1) 0.045 else 0.09
                val fm = sin(phase + sin(2.0 * PI * (f * 1.48) * t) * when (pack.character) {
                    1 -> 0.20
                    3 -> 0.42
                    4 -> 0.34
                    else -> 0.12
                })
                val tone = when (pack.character) {
                    0 -> fundamental * 0.78 + harmonic2 + harmonic3
                    1 -> fundamental * 0.65 + sin(phase * 2.76) * 0.25 + sin(phase * 4.1) * 0.08
                    2 -> fundamental * 0.88 + harmonic2 * 0.55
                    3 -> fm * 0.74 + harmonic2 * 0.18
                    4 -> fundamental * 0.72 + harmonic2 + harmonic3 * 0.65
                    else -> fundamental * 0.70 + sin(phase * 1.5) * 0.17 + harmonic2 * 0.45
                }
                // Soft, filtered-feeling transient; no square wave or hard digital clipping.
                val transient = exp(-t * 95.0) * when (cue) {
                    Cue.SELECT, Cue.CHECKED, Cue.CONFIRM -> 0.08
                    Cue.ALERT, Cue.ERROR -> 0.04
                    else -> 0.025
                }
                val swell = if (pack.character == 2) 0.90 + 0.10 * sin(2.0 * PI * 3.0 * t) else 1.0
                raw.add((tone * env + transient) * swell * 0.34)
            }
            if (noteIndex != notes.lastIndex) repeat(rate * 12 / 1000) { raw.add(0.0) }
        }
        // A tiny decaying ambience tail gives the cue a polished, less synthetic edge.
        val tail = rate / 35
        repeat(tail) { i ->
            val previous = raw.lastOrNull() ?: 0.0
            raw.add(previous * (1.0 - i.toDouble() / tail) * 0.88)
        }
        val pcm = ByteArrayOutputStream().also { out ->
            raw.forEach { sample ->
                val v = (sample.coerceIn(-0.92, 0.92) * Short.MAX_VALUE).toInt()
                out.write(v and 255)
                out.write((v shr 8) and 255)
            }
        }.toByteArray()
        val out = ByteArrayOutputStream()
        fun ascii(s: String) = out.write(s.toByteArray(Charsets.US_ASCII))
        fun le16(v: Int) { out.write(v and 255); out.write((v shr 8) and 255) }
        fun le32(v: Int) { le16(v and 65535); le16((v ushr 16) and 65535) }
        ascii("RIFF"); le32(36 + pcm.size); ascii("WAVE"); ascii("fmt ")
        le32(16); le16(1); le16(1); le32(rate); le32(rate * 2); le16(2); le16(16)
        ascii("data"); le32(pcm.size); out.write(pcm)
        return out.toByteArray()
    }
}
