package br.com.rttechnologygroup.rtkeyboard

import android.content.Intent
import android.inputmethodservice.InputMethodService
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.view.ViewCompat
import java.util.Locale

class RTKeyboardService : InputMethodService() {
    private enum class Mode { LETTERS, SYMBOLS, EMOJI }
    private var mode = Mode.LETTERS
    private var shifted = false
    private var recognizer: SpeechRecognizer? = null

    private data class Key(
        val label: String, val spoken: String, val weight: Float = 1f,
        val run: () -> Unit, val longRun: (() -> Unit)? = null
    )

    override fun onCreateInputView(): View = keyboard()

    private fun keyboard(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(5), dp(6), dp(5), dp(6))
            setBackgroundColor(0xFF101722.toInt())
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(TextView(this).apply {
            text = "RT"
            textSize = 20f
            setTextColor(0xFF8FC5FF.toInt())
            contentDescription = "RT Keyboard"
            gravity = Gravity.CENTER
        }, LinearLayout.LayoutParams(dp(44), dp(44)))
        header.addView(TextView(this).apply {
            text = when (mode) {
                Mode.LETTERS -> "Teclado principal"
                Mode.SYMBOLS -> "Números e símbolos"
                Mode.EMOJI -> "Painel de emojis"
            }
            textSize = 15f
            setTextColor(0xFFFFFFFF.toInt())
            gravity = Gravity.CENTER_VERTICAL
            contentDescription = text
            ViewCompat.setAccessibilityHeading(this, true)
        }, LinearLayout.LayoutParams(0, dp(44), 1f))
        header.addView(key("🙂", "Abrir painel de emojis", action = {
            mode = if (mode == Mode.EMOJI) Mode.LETTERS else Mode.EMOJI
            refresh()
        }), LinearLayout.LayoutParams(dp(52), dp(44)))
        header.addView(key("⚙", "Configurações do RT Keyboard", action = {
            startActivity(Intent(this, KeyboardSettingsActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }), LinearLayout.LayoutParams(dp(52), dp(44)))
        root.addView(header, LinearLayout.LayoutParams(-1, dp(48)))

        when (mode) {
            Mode.LETTERS -> letters(root)
            Mode.SYMBOLS -> symbols(root)
            Mode.EMOJI -> emojis(root)
        }
        return root
    }

    private fun letters(root: LinearLayout) {
        val layout = getSharedPreferences("rt_keyboard_settings", MODE_PRIVATE)
            .getString("keyboard_layout", "QWERTY") ?: "QWERTY"
        val firstRow = when (layout) {
            "AZERTY" -> "azertyuiop"
            "QWERTZ" -> "qwertzuiop"
            "DVORAK" -> "',.pyfgcrl"
            else -> "qwertyuiop"
        }
        val secondRow = when (layout) {
            "AZERTY" -> "qsdfghjklm"
            "DVORAK" -> "aoeuidhtns"
            else -> "asdfghjkl"
        }
        val thirdRow = when (layout) {
            "AZERTY" -> "wxcvbn"
            "QWERTZ" -> "yxcvbnm"
            "DVORAK" -> ";qjkxbmwvz"
            else -> "zxcvbnm"
        }
        row(root, "1234567890".map { char(it.toString(), "Número $it") }, 45)
        row(root, firstRow.map { char(it.toString(), if (it.isLetter()) "Letra $it" else "Símbolo $it") }, 54)
        row(root, secondRow.map { char(it.toString(), if (it.isLetter()) "Letra $it" else "Símbolo $it") }, 54)
        val third = mutableListOf(Key(
            label = if (shifted) "⇧" else "↑",
            spoken = "Alternar maiúsculas",
            weight = 1.3f,
            run = {
                shifted = !shifted
                refresh()
            }
        ))
        thirdRow.forEach { third += char(it.toString(), if (it.isLetter()) "Letra $it" else "Símbolo $it") }
        third += Key(
            label = "⌫",
            spoken = "Apagar caractere anterior",
            weight = 1.4f,
            run = { deleteChar() },
            longRun = { deleteWord() }
        )
        row(root, third, 57)
        row(root, listOf("á","é","í","ó","ú","ã","õ","ç").map {
            Key(it, "Inserir $it", run = { commit(if (shifted) it.uppercase(Locale.ROOT) else it) })
        }, 44)
        row(root, listOf(
            Key("?123", "Números e símbolos", 1.35f, { mode = Mode.SYMBOLS; refresh() }),
            Key(",", "Vírgula; toque longo para ponto e vírgula", .8f, { commit(",") }, { commit(";") }),
            Key("🎙", "Ditado por voz", 1.1f, { dictate() }),
            Key("Espaço", "Inserir espaço", 4f, { commit(" ") }),
            Key(".", "Ponto; toque longo para interrogação", .8f, { commit(".") }, { commit("?") }),
            Key("↵", "Enter ou enviar", 1.15f, { enter() })
        ), 58)
    }

    private fun symbols(root: LinearLayout) {
        listOf("1234567890", "@#$%&-+()/", "*\"':;!?", "[]{}<>_=~").forEach { chars ->
            row(root, chars.map { char(it.toString(), "Símbolo $it") }, 55)
        }
        row(root, listOf(
            Key("ABC", "Voltar às letras", 1.3f, { mode = Mode.LETTERS; refresh() }),
            Key("⌫", "Apagar caractere", 1f, { deleteChar() }, { deleteWord() }),
            Key(",", "Vírgula", .8f, { commit(",") }),
            Key("Espaço", "Inserir espaço", 3f, { commit(" ") }),
            Key(".", "Ponto", .8f, { commit(".") }),
            Key("↵", "Enter ou enviar", 1f, { enter() })
        ), 58)
    }

    private fun emojis(root: LinearLayout) {
        listOf(
            listOf("😀","😃","😄","😁","😆","🥹","😂","🤣"),
            listOf("😊","😍","🥰","😘","😎","🤔","😴","😭"),
            listOf("👍","👎","👏","🙏","❤️","🔥","🎉","✨"),
            listOf("😢","😡","🤗","🤩","💯","💙","🌟","🚀")
        ).forEach { group ->
            row(root, group.map { emoji -> Key(emoji, "Emoji $emoji", run = { commit(emoji) }) }, 57)
        }
        row(root, listOf(
            Key("ABC", "Voltar às letras", 1.4f, { mode = Mode.LETTERS; refresh() }),
            Key("⌫", "Apagar caractere", 1f, { deleteChar() }),
            Key("Espaço", "Inserir espaço", 3f, { commit(" ") }),
            Key("↵", "Enter ou enviar", 1f, { enter() })
        ), 58)
    }

    private fun char(value: String, spoken: String): Key {
        val shown = if (shifted) value.uppercase(Locale.ROOT) else value
        return Key(shown, spoken, run = { commit(shown) })
    }

    private fun row(root: LinearLayout, keys: List<Key>, height: Int) {
        val sizeChoice = getSharedPreferences("rt_keyboard_settings", MODE_PRIVATE).getInt("key_size", 1)
        val scale = when (sizeChoice) { 0 -> 0.88f; 2 -> 1.14f; else -> 1f }
        val adjustedHeight = (height * scale).toInt()
        val line = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        keys.forEach { spec ->
            val button = key(spec.label, spec.spoken, spec.run, spec.longRun)
            line.addView(button, LinearLayout.LayoutParams(0, dp(adjustedHeight), spec.weight).apply {
                setMargins(dp(2), dp(2), dp(2), dp(2))
            })
        }
        root.addView(line, LinearLayout.LayoutParams(-1, dp(adjustedHeight + 5)))
    }

    private fun key(label: String, spoken: String, action: () -> Unit, long: (() -> Unit)? = null) =
        Button(this).apply {
            text = label
            textSize = if (label == "Espaço") 13f else if (label.length > 2) 14f else 19f
            isAllCaps = false
            minWidth = 0
            minimumWidth = 0
            minHeight = 0
            minimumHeight = 0
            setPadding(dp(2), 0, dp(2), 0)
            contentDescription = spoken
            isFocusable = true
            setTextColor(0xFFFFFFFF.toInt())
            setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFF26364A.toInt()))
            setOnClickListener {
                val prefs = getSharedPreferences("rt_keyboard_settings", MODE_PRIVATE)
                if (prefs.getBoolean("vibration_enabled", true)) {
                    it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                }
                val sound = when (label) {
                    "Espaço" -> RTSoundEngine.Event.SPACE
                    "⌫" -> RTSoundEngine.Event.DELETE
                    else -> RTSoundEngine.Event.KEY
                }
                RTSoundEngine.play(this@RTKeyboardService, sound)
                action()
            }
            if (long != null) setOnLongClickListener {
                val prefs = getSharedPreferences("rt_keyboard_settings", MODE_PRIVATE)
                if (prefs.getBoolean("vibration_enabled", true)) {
                    it.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                }
                RTSoundEngine.play(this@RTKeyboardService, RTSoundEngine.Event.LONG)
                long()
                true
            }
        }

    private fun commit(value: String) {
        currentInputConnection?.commitText(value, 1)
        if (shifted && value.any { it.isLetter() }) {
            shifted = false
            refresh()
        }
    }

    private fun deleteChar() { currentInputConnection?.deleteSurroundingText(1, 0) }

    private fun deleteWord() {
        val before = currentInputConnection?.getTextBeforeCursor(100, 0)?.toString().orEmpty()
        val count = before.takeLastWhile { !it.isWhitespace() }.length
        currentInputConnection?.deleteSurroundingText(if (count == 0) 1 else count, 0)
    }

    private fun refresh() { setInputView(keyboard()) }

    private fun dictate() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            toast("Reconhecimento de voz indisponível neste aparelho.")
            return
        }
        if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) !=
            android.content.pm.PackageManager.PERMISSION_GRANTED) {
            toast("Abra as configurações e autorize o microfone.")
            return
        }
        recognizer?.destroy()
        recognizer = SpeechRecognizer.createSpeechRecognizer(this).also { speech ->
            speech.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) { toast("Pode falar.") }
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onError(error: Int) { toast("Falha no ditado. Tente novamente.") }
                override fun onResults(results: Bundle?) {
                    val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull().orEmpty()
                    if (text.isNotBlank()) currentInputConnection?.commitText(text, 1)
                }
                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
            speech.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
            })
        }
    }

    private fun enter() {
        val connection = currentInputConnection ?: return
        val action = currentInputEditorInfo?.imeOptions?.and(EditorInfo.IME_MASK_ACTION)
        if (action != null && action != EditorInfo.IME_ACTION_NONE &&
            action != EditorInfo.IME_ACTION_UNSPECIFIED) connection.performEditorAction(action)
        else {
            connection.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER))
            connection.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ENTER))
        }
    }

    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    override fun onDestroy() {
        recognizer?.destroy()
        recognizer = null
        super.onDestroy()
    }
}
