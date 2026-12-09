package br.com.rttechnologygroup.rtkeyboard

import android.media.AudioFormat
import android.speech.tts.SynthesisCallback
import android.speech.tts.SynthesisRequest
import android.speech.tts.TextToSpeech
import android.speech.tts.TextToSpeechService

class RTTTSService : TextToSpeechService() {
    @Volatile private var stopped = false
    override fun onIsLanguageAvailable(lang: String?, country: String?, variant: String?): Int {
        return if (lang.equals("pt", true) || lang.equals("por", true)) TextToSpeech.LANG_COUNTRY_AVAILABLE else TextToSpeech.LANG_NOT_SUPPORTED
    }
    override fun onLoadLanguage(lang: String?, country: String?, variant: String?): Int = onIsLanguageAvailable(lang, country, variant)
    override fun onGetLanguage(): Array<String> = arrayOf("por", "BRA", "")
    override fun onStop() { stopped = true }
    override fun onSynthesizeText(request: SynthesisRequest, callback: SynthesisCallback) {
        stopped = false
        val original = request.charSequenceText?.toString().orEmpty()
        if (original.isBlank()) { callback.done(); return }
        try {
            val prefs = getSharedPreferences("rt_tts_settings", MODE_PRIVATE)
            val shortControl = original.length <= 100 || Regex("(?i).*(botão|toque duas vezes|campo de edição|caixa de seleção|aba|menu).*").matches(original)
            val enabled = prefs.getBoolean("context_ai", false)
            val mode = prefs.getString("reading_mode", "auto") ?: "auto"
            val prepared = if (enabled && !shortControl && original.length >= 180) GrokTtsClient.addContext(this, original, mode) else original
            val voice = prefs.getString("voice", "eve") ?: "eve"
            val speed = (prefs.getInt("speed", 100) / 100f).coerceIn(0.7f, 1.5f)
            val audio = GrokTtsClient.synthesize(this, prepared, voice, speed)
            if (stopped) { callback.done(); return }
            callback.start(24000, AudioFormat.ENCODING_PCM_16BIT, 1)
            var offset = 0
            while (offset + 1 < audio.size && !stopped) {
                val count = minOf(8192, audio.size - offset).let { it - it % 2 }
                if (count <= 0) break
                if (callback.audioAvailable(audio, offset, count) != TextToSpeech.SUCCESS) break
                offset += count
            }
            if (stopped) callback.error() else callback.done()
        } catch (_: Exception) { callback.error() }
    }
}