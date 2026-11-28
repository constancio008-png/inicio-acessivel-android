package br.com.leitorbrasil

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import java.util.Locale

class LeitorService : AccessibilityService(), TextToSpeech.OnInitListener {
    companion object {
        const val ACTION_COMMAND = "br.com.leitorbrasil.ACCESSIBILITY_COMMAND"
        const val EXTRA_COMMAND = "command"
        const val CMD_READ_SCREEN = "read_screen"
        const val CMD_REPEAT = "repeat"
        const val CMD_STOP = "stop"
        const val CMD_NEXT = "next"
        const val CMD_PREVIOUS = "previous"
        const val CMD_SLOWER = "slower"
        const val CMD_FASTER = "faster"
    }

    private var tts: TextToSpeech? = null
    private var ready = false
    private var lastText = ""
    private var lastAt = 0L
    private var lastSpoken = ""
    private var currentRate = 0.92f
    private val handler = Handler(Looper.getMainLooper())
    private var receiverRegistered = false
    private var pendingTypedText = ""

    private val textChangeAnnouncement = Runnable {
        pendingTypedText.trim().takeIf { it.isNotBlank() }?.let { speakDistinct("Texto digitado: $it") }
    }

    private val commandReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.getStringExtra(EXTRA_COMMAND)) {
                CMD_READ_SCREEN -> readCurrentScreen()
                CMD_REPEAT -> repeatLastSpeech()
                CMD_STOP -> stopSpeech()
                CMD_NEXT -> moveFocus(1)
                CMD_PREVIOUS -> moveFocus(-1)
                CMD_SLOWER -> { currentRate = (currentRate - 0.1f).coerceAtLeast(0.55f); speak("Velocidade de fala reduzida.") }
                CMD_FASTER -> { currentRate = (currentRate + 0.1f).coerceAtMost(1.35f); speak("Velocidade de fala aumentada.") }
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        SoundCues.init(this)
        val filter = IntentFilter(ACTION_COMMAND)
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(commandReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        else {
            @Suppress("DEPRECATION")
            registerReceiver(commandReceiver, filter)
        }
        receiverRegistered = true
        tts = TextToSpeech(this, this)
        // Apply the requested touch-exploration capability at runtime as well as in XML.
        runCatching {
            serviceInfo = serviceInfo.apply {
                flags = flags or android.accessibilityservice.AccessibilityServiceInfo.FLAG_REQUEST_TOUCH_EXPLORATION_MODE
            }
        }
    }

    override fun onInit(status: Int) {
        ready = status == TextToSpeech.SUCCESS
        if (!ready) return
        val result = tts?.setLanguage(Locale("pt", "BR"))
        tts?.setSpeechRate(currentRate)
        tts?.setPitch(1.0f)
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED)
            speak("A voz em português do Brasil não está disponível. Selecione uma voz em português nas configurações de síntese de fala do Android.")
        else {
            SoundCues.play(this, SoundCues.Cue.SUCCESS)
            speak("Leitor Brasil ativado. Toque na tela para explorar os itens. Deslize para a direita ou esquerda para navegar. Toque duas vezes para ativar.")
        }
    }

    /**
     * Android only delivers these gestures when touch exploration was granted.
     * Double-tap is handled by the platform touch-exploration interaction; this
     * callback remains a fallback for devices that dispatch it to the service.
     */
    override fun onGesture(gestureId: Int): Boolean {
        return when (gestureId) {
            GESTURE_SWIPE_RIGHT -> { moveFocus(1); true }
            GESTURE_SWIPE_LEFT -> { moveFocus(-1); true }
            GESTURE_SWIPE_UP -> { readCurrentScreen(); true }
            GESTURE_SWIPE_DOWN -> { repeatLastSpeech(); true }
            GESTURE_DOUBLE_TAP -> { activateFocusedNode(); true }
            GESTURE_SWIPE_LEFT_AND_RIGHT -> { stopSpeech(); true }
            GESTURE_SWIPE_RIGHT_AND_LEFT -> { stopSpeech(); true }
            else -> false
        }
    }

    private fun activateFocusedNode(): Boolean {
        val root = rootInActiveWindow ?: return false
        val focused = root.findFocus(AccessibilityNodeInfo.FOCUS_ACCESSIBILITY)
        val handled = focused?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true
        if (!handled) speak("Não foi possível ativar o item focado.")
        focused?.recycle()
        root.recycle()
        return true
    }

    private fun stopSpeech() {
        tts?.stop()
        SoundCues.play(this, SoundCues.Cue.END)
    }

    private fun repeatLastSpeech() {
        if (lastSpoken.isNotBlank()) speak(lastSpoken) else speak("Ainda não há uma fala para repetir.")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        event ?: return
        when (event.eventType) {
            AccessibilityEvent.TYPE_VIEW_HOVER_ENTER -> {
                val node = event.source
                if (node != null) {
                    val description = describe(node, event)
                    if (description.isNotBlank()) {
                        node.performAction(AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS)
                        SoundCues.play(this, SoundCues.Cue.HOVER)
                        speakDistinct(description)
                    }
                    node.recycle()
                }
            }
            AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUSED,
            AccessibilityEvent.TYPE_VIEW_FOCUSED -> {
                val node = event.source
                val description = describe(node, event)
                if (description.isNotBlank()) {
                    SoundCues.play(this, SoundCues.Cue.NAVIGATION)
                    speakDistinct(description)
                }
                node?.recycle()
            }
            AccessibilityEvent.TYPE_VIEW_SELECTED -> {
                val node = event.source
                val description = describe(node, event)
                SoundCues.play(this, SoundCues.Cue.SELECT)
                if (description.isNotBlank()) speakDistinct(description)
                node?.recycle()
            }
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> {
                val name = event.contentDescription?.toString()
                    ?: event.text?.joinToString(" ")?.trim().orEmpty()
                if (name.isNotBlank()) {
                    val lower = name.lowercase(Locale("pt", "BR"))
                    SoundCues.play(this, if (lower.contains("alerta") || lower.contains("diálogo") || lower.contains("erro")) SoundCues.Cue.ALERT else SoundCues.Cue.NOTIFICATION)
                    speakDistinct("Tela: $name")
                }
            }
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED -> {
                val node = event.source
                if (node?.isAccessibilityFocused == true) {
                    val description = describe(node, event)
                    if (description.isNotBlank()) speakDistinct(description)
                }
                node?.recycle()
            }
            AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED -> {
                val changed = event.text?.joinToString("")?.trim().orEmpty()
                if (changed.isNotBlank()) {
                    SoundCues.play(this, SoundCues.Cue.TEXT)
                    pendingTypedText = changed
                    handler.removeCallbacks(textChangeAnnouncement)
                    handler.postDelayed(textChangeAnnouncement, 450)
                }
            }
            AccessibilityEvent.TYPE_VIEW_CLICKED -> {
                event.source?.let { node ->
                    if (node.isCheckable) {
                        SoundCues.play(this, if (node.isChecked) SoundCues.Cue.CHECKED else SoundCues.Cue.UNCHECKED)
                    } else {
                        SoundCues.play(this, SoundCues.Cue.CONFIRM)
                    }
                    node.recycle()
                } ?: SoundCues.play(this, SoundCues.Cue.CONFIRM)
            }
            AccessibilityEvent.TYPE_VIEW_LONG_CLICKED -> {
                SoundCues.play(this, SoundCues.Cue.LONG_PRESS)
                event.source?.let { node ->
                    val label = node.contentDescription?.toString()?.ifBlank { node.text?.toString() }.orEmpty()
                    if (label.isNotBlank()) speakDistinct("Opções de $label")
                    node.recycle()
                }
            }
            AccessibilityEvent.TYPE_VIEW_SCROLLED -> {
                SoundCues.play(this, SoundCues.Cue.SCROLL)
                val node = event.source
                val rows = node?.collectionInfo?.rowCount ?: 0
                if (rows > 0) speakDistinct("Lista com $rows linhas")
                node?.recycle()
            }
            AccessibilityEvent.TYPE_ANNOUNCEMENT -> event.text?.joinToString(" ")?.trim()
                ?.takeIf { it.isNotBlank() }?.let {
                    val lower = it.lowercase(Locale("pt", "BR"))
                    SoundCues.play(this, if (lower.contains("erro") || lower.contains("falha") || lower.contains("inválido")) SoundCues.Cue.ERROR else SoundCues.Cue.NOTIFICATION)
                    speakDistinct(it)
                }
        }
    }

    private fun describe(node: AccessibilityNodeInfo?, event: AccessibilityEvent? = null): String {
        val label = node?.contentDescription?.toString()?.trim().orEmpty()
            .ifBlank { node?.text?.toString()?.trim().orEmpty() }
            .ifBlank { event?.text?.joinToString(" ")?.trim().orEmpty() }
        if (label.isBlank()) return ""
        val role = when {
            node?.isPassword == true -> "campo de senha"
            node?.isEditable == true -> "campo de edição"
            node?.isCheckable == true -> if (node.isChecked) "marcado" else "desmarcado"
            node?.className?.toString()?.contains("Switch") == true -> "interruptor"
            node?.className?.toString()?.contains("SeekBar") == true -> "controle deslizante"
            node?.isScrollable == true -> "área rolável"
            node?.isClickable == true -> "botão ou item acionável"
            else -> ""
        }
        val state = when {
            node?.isPassword == true -> "conteúdo oculto"
            node?.isSelected == true -> "selecionado"
            node?.isEnabled == false -> "indisponível"
            else -> ""
        }
        val hint = node?.hintText?.toString()?.trim().orEmpty()
        return listOf(label, role, state, hint).filter { it.isNotBlank() }.distinct().joinToString(", ")
    }

    private fun nodeKey(node: AccessibilityNodeInfo): String {
        val bounds = Rect().also { node.getBoundsInScreen(it) }
        return listOf(
            node.viewIdResourceName.orEmpty(), node.className?.toString().orEmpty(),
            node.text?.toString().orEmpty(), node.contentDescription?.toString().orEmpty(),
            bounds.left, bounds.top, bounds.right, bounds.bottom
        ).joinToString("|")
    }

    private fun collectReadableNodes(node: AccessibilityNodeInfo?, out: MutableList<AccessibilityNodeInfo>) {
        if (node == null || out.size >= 100 || !node.isVisibleToUser) return
        val label = node.contentDescription?.toString()?.trim().orEmpty()
            .ifBlank { node.text?.toString()?.trim().orEmpty() }
        val readable = label.isNotBlank() && (
            node.isFocusable || node.isClickable || node.isEditable ||
            node.isCheckable || node.isScrollable || node.isAccessibilityFocused ||
            node.isImportantForAccessibility
        )
        if (readable) {
            val key = nodeKey(node)
            if (out.none { nodeKey(it) == key }) out.add(AccessibilityNodeInfo.obtain(node))
        }
        for (i in 0 until node.childCount) {
            if (out.size >= 100) break
            val child = node.getChild(i)
            collectReadableNodes(child, out)
            child?.recycle()
        }
    }

    private fun readCurrentScreen() {
        val root = rootInActiveWindow
        if (root == null) {
            speak("Não consegui acessar a tela atual. Verifique se o serviço está ativado.")
            return
        }
        val nodes = mutableListOf<AccessibilityNodeInfo>()
        collectReadableNodes(root, nodes)
        val lines = nodes.map { describe(it) }.filter { it.isNotBlank() }.distinct()
        nodes.forEach { it.recycle() }
        root.recycle()
        if (lines.isEmpty()) speak("Não encontrei textos acessíveis nesta tela.")
        else {
            SoundCues.play(this, SoundCues.Cue.START)
            speak("Lendo a tela. " + lines.take(50).joinToString(". ") +
                if (lines.size > 50) ". Há mais elementos na tela." else "")
        }
    }

    private fun moveFocus(direction: Int) {
        val root = rootInActiveWindow
        if (root == null) {
            speak("Não consegui acessar a tela atual.")
            return
        }
        val nodes = mutableListOf<AccessibilityNodeInfo>()
        collectReadableNodes(root, nodes)
        if (nodes.isEmpty()) {
            speak("Não encontrei elementos navegáveis.")
            root.recycle()
            return
        }
        val focused = root.findFocus(AccessibilityNodeInfo.FOCUS_ACCESSIBILITY)
        val currentKey = focused?.let { nodeKey(it) }
        val index = if (currentKey == null) -1 else nodes.indexOfFirst { nodeKey(it) == currentKey }
        val nextIndex = if (direction > 0) {
            if (index + 1 >= nodes.size) 0 else index + 1
        } else {
            if (index <= 0) nodes.lastIndex else index - 1
        }
        val target = nodes[nextIndex]
        val didFocus = target.performAction(AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS)
        val description = describe(target)
        if (description.isNotBlank()) {
            SoundCues.play(this, SoundCues.Cue.NAVIGATION)
            speakDistinct(description)
        } else if (!didFocus) speak("Não foi possível mover o foco.")
        nodes.forEach { it.recycle() }
        focused?.recycle()
        root.recycle()
    }

    private fun speakDistinct(text: String) {
        val now = System.currentTimeMillis()
        if (text == lastText && now - lastAt < 750L) return
        lastText = text
        lastAt = now
        speak(text)
    }

    private fun speak(text: String) {
        if (text.isBlank()) return
        lastSpoken = text
        if (ready) {
            tts?.setSpeechRate(currentRate)
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, Bundle(), "leitorbrasil-${System.nanoTime()}")
        }
    }

    override fun onInterrupt() { tts?.stop() }

    override fun onDestroy() {
        handler.removeCallbacks(textChangeAnnouncement)
        if (receiverRegistered) runCatching { unregisterReceiver(commandReceiver) }
        tts?.stop()
        tts?.shutdown()
        tts = null
        ready = false
        SoundCues.release()
        super.onDestroy()
    }
}
