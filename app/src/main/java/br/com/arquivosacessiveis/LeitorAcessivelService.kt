package br.com.arquivosacessiveis

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import java.util.Locale

/**
 * Leitor experimental com fala contextual em português brasileiro.
 * O usuário precisa ativá-lo manualmente em Configurações > Acessibilidade.
 */
class LeitorAcessivelService : AccessibilityService(), TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var lastSpoken = ""
    private var lastSpokenAt = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        if (!isAnotherScreenReaderEnabled()) {
            tts = TextToSpeech(this, this)
            speak("Leitor Acessível. Serviço iniciado. Toque em um item para ouvir sua descrição.")
        }
    }

    override fun onInit(status: Int) {
        ttsReady = status == TextToSpeech.SUCCESS
        if (ttsReady) {
            val result = tts?.setLanguage(Locale("pt", "BR"))
            tts?.setSpeechRate(0.92f)
            tts?.setPitch(1.0f)
            if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                tts?.language = Locale.getDefault()
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        event ?: return
        if (isAnotherScreenReaderEnabled()) return
        when (event.eventType) {
            AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUSED,
            AccessibilityEvent.TYPE_VIEW_FOCUSED -> {
                val node = event.source
                val description = describe(node, event)
                if (description.isNotBlank()) speakDistinct(description)
                node?.recycle()
            }
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> {
                val name = event.contentDescription?.toString()
                    ?: event.text?.joinToString(" ")?.trim().orEmpty()
                if (name.isNotBlank()) speakDistinct("Tela: $name")
            }
            AccessibilityEvent.TYPE_ANNOUNCEMENT -> {
                val announcement = event.text?.joinToString(" ")?.trim().orEmpty()
                if (announcement.isNotBlank()) speakDistinct(announcement)
            }
        }
    }

    private fun isAnotherScreenReaderEnabled(): Boolean {
        val enabled = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()
        return enabled.split(':').any { component ->
            val value = component.lowercase(Locale.ROOT)
            value.contains("talkback") || value.contains("screenreader") || value.contains("screen_reader")
        }
    }

    private fun describe(node: AccessibilityNodeInfo?, event: AccessibilityEvent): String {
        val label = node?.contentDescription?.toString()?.trim().orEmpty()
            .ifBlank { node?.text?.toString()?.trim().orEmpty() }
            .ifBlank { event.text?.joinToString(" ")?.trim().orEmpty() }
        if (label.isBlank()) return ""
        val className = node?.className?.toString().orEmpty()
        val role = when {
            node?.isCheckable == true -> "caixa de seleção"
            className.contains("Switch", true) -> "interruptor"
            className.contains("RadioButton", true) -> "opção"
            className.contains("SeekBar", true) || className.contains("ProgressBar", true) -> "controle de progresso"
            className.contains("EditText", true) || node?.isEditable == true -> "campo de edição"
            className.contains("Button", true) || node?.isClickable == true -> "botão"
            node?.isScrollable == true -> "área rolável"
            else -> "texto"
        }
        val states = mutableListOf<String>()
        if (node?.isCheckable == true) states += if (node.isChecked) "marcado" else "desmarcado"
        if (node?.isSelected == true) states += "selecionado"
        if (node?.isEnabled == false) states += "indisponível"
        if (node?.isFocusable == true) states += "focável"
        if (node?.isLongClickable == true) states += "aceita toque prolongado"
        if (node?.isClickable == true) states += "acionável"
        if (Build.VERSION.SDK_INT >= 30) node?.stateDescription?.toString()?.takeIf { it.isNotBlank() }?.let { states += it }
        val range = node?.rangeInfo
        val rangeDescription = if (range != null && range.max > range.min) {
            val percent = (((range.current - range.min) / (range.max - range.min)) * 100).toInt().coerceIn(0, 100)
            "$percent por cento"
        } else ""
        return listOf(label, role, states.distinct().joinToString(", "), rangeDescription)
            .filter { it.isNotBlank() }.joinToString(", ")
    }

    private fun speakDistinct(text: String) {
        val now = System.currentTimeMillis()
        if (text == lastSpoken && now - lastSpokenAt < 1200L) return
        lastSpoken = text
        lastSpokenAt = now
        speak(text)
    }

    private fun speak(text: String) {
        if (ttsReady && text.isNotBlank()) {
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, Bundle(), "leitor-${System.nanoTime()}")
        }
    }

    override fun onInterrupt() {
        tts?.stop()
    }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        super.onDestroy()
    }
}
