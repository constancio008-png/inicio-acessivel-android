package br.com.rttechnologygroup.rtkeyboard

import android.content.Intent
import android.inputmethodservice.InputMethodService
import android.media.MediaRecorder
import android.os.Handler
import android.os.Looper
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
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat
import java.io.File
import java.util.Locale
import java.util.concurrent.Executors

class RTKeyboardService : InputMethodService() {
    private enum class Mode { LETTERS, SYMBOLS, EMOJI }
    private var mode = Mode.LETTERS
    private var shifted = false
    private var recorder: MediaRecorder? = null
    private var recordingFile: File? = null
    private var isRecording = false
    private val network = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    private data class Key(
        val label: String, val spoken: String, val weight: Float = 1f,
        val run: () -> Unit, val longRun: (() -> Unit)? = null,
        val longLabel: String? = null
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
            longRun = { deleteWord() },
            longLabel = "Apagar palavra anterior"
        )
        row(root, third, 57)
        row(root, listOf("á","é","í","ó","ú","ã","õ","ç").map {
            Key(it, "Inserir $it", run = { commit(if (shifted) it.uppercase(Locale.ROOT) else it) })
        }, 44)
        row(root, listOf(
            Key("?123", "Números e símbolos", 1.35f, { mode = Mode.SYMBOLS; refresh() }),
            Key(",", "Vírgula; toque longo para ponto e vírgula", .8f, { commit(",") }, { commit(";") }),
            Key(if (isRecording) "■" else "🎙", if (isRecording) "Finalizar ditado Groq" else "Iniciar ditado Groq", 1.1f, { dictate() }),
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
            Key("⌫", "Apagar caractere", 1f, { deleteChar() }, { deleteWord() }, "Apagar palavra anterior"),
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
        val actionDescription = when {
            spoken.startsWith("Letra ") -> "Inserir letra ${spoken.removePrefix("Letra ")}"
            spoken.startsWith("Número ") -> "Inserir número ${spoken.removePrefix("Número ")}"
            spoken.startsWith("Símbolo ") -> "Inserir símbolo ${spoken.removePrefix("Símbolo ")}"
            else -> spoken
        }
        return Key(shown, actionDescription, run = { commit(shown) })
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
            val button = key(spec.label, spec.spoken, spec.run, spec.longRun, spec.longLabel)
            line.addView(button, LinearLayout.LayoutParams(0, dp(adjustedHeight), spec.weight).apply {
                setMargins(dp(2), dp(2), dp(2), dp(2))
            })
        }
        root.addView(line, LinearLayout.LayoutParams(-1, dp(adjustedHeight + 5)))
    }

    private fun key(label: String, spoken: String, action: () -> Unit, long: (() -> Unit)? = null, longLabel: String? = null) =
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
            ViewCompat.replaceAccessibilityAction(
                this,
                AccessibilityNodeInfoCompat.AccessibilityActionCompat.ACTION_CLICK,
                spoken,
                null
            )
            if (long != null) {
                val announcedLongAction = longLabel
                    ?: spoken.substringAfter("toque longo para", "").trim()
                        .takeIf { it.isNotBlank() } ?: "Ação alternativa para $spoken"
                ViewCompat.replaceAccessibilityAction(
                    this,
                    AccessibilityNodeInfoCompat.AccessibilityActionCompat.ACTION_LONG_CLICK,
                    announcedLongAction,
                    null
                )
            }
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
        if (isRecording) {
            finishGroqRecording()
            return
        }
        if (!GroqApiClient.hasKey(this)) {
            toast("Configure e teste sua chave Groq nas configurações antes de usar o ditado.")
            startActivity(Intent(this, KeyboardSettingsActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return
        }
        if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) !=
            android.content.pm.PackageManager.PERMISSION_GRANTED) {
            toast("Autorize o microfone nas configurações do RT Keyboard.")
            startActivity(Intent(this, KeyboardSettingsActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return
        }
        try {
            val file = File(cacheDir, "rt-groq-dictation-${System.currentTimeMillis()}.m4a")
            recordingFile = file
            val audioRecorder = MediaRecorder()
            recorder = audioRecorder
            audioRecorder.setAudioSource(MediaRecorder.AudioSource.MIC)
            audioRecorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            audioRecorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            audioRecorder.setAudioSamplingRate(16000)
            audioRecorder.setAudioChannels(1)
            audioRecorder.setAudioEncodingBitRate(64000)
            audioRecorder.setMaxDuration(120000)
            audioRecorder.setOnInfoListener { _, what, _ ->
                if (what == MediaRecorder.MEDIA_RECORDER_INFO_MAX_DURATION_REACHED) {
                    mainHandler.post { if (isRecording) finishGroqRecording() }
                }
            }
            audioRecorder.setOutputFile(file.absolutePath)
            audioRecorder.prepare()
            audioRecorder.start()
            isRecording = true
            toast("Ditado Groq iniciado. Fale agora e toque novamente para finalizar.")
            refresh()
        } catch (error: Exception) {
            recorder?.release()
            recorder = null
            recordingFile?.delete()
            recordingFile = null
            isRecording = false
            toast("Não foi possível iniciar o microfone. Verifique a permissão.")
            refresh()
        }
    }

    private fun finishGroqRecording() {
        val audioFile = recordingFile
        try {
            recorder?.stop()
        } catch (_: Exception) {
            audioFile?.delete()
            toast("Áudio muito curto. Toque no microfone e tente falar novamente.")
            recorder?.release()
            recorder = null
            recordingFile = null
            isRecording = false
            refresh()
            return
        } finally {
            recorder?.release()
            recorder = null
        }
        recordingFile = null
        isRecording = false
        refresh()
        if (audioFile == null || !audioFile.exists() || audioFile.length() < 1000L) {
            audioFile?.delete()
            toast("Não foi possível obter áudio suficiente para transcrever.")
            return
        }
        toast("Enviando áudio para o Groq transcrever…")
        network.execute {
            try {
                val transcript = GroqApiClient.transcribeAudio(this, audioFile)
                mainHandler.post {
                    currentInputConnection?.commitText(transcript, 1)
                    RTSoundEngine.play(this, RTSoundEngine.Event.SUCCESS)
                    toast("Ditado Groq inserido.")
                }
            } catch (error: Exception) {
                mainHandler.post {
                    RTSoundEngine.play(this, RTSoundEngine.Event.ERROR)
                    toast(error.message ?: "Falha na transcrição Groq.")
                }
            } finally {
                audioFile.delete()
            }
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
        try { recorder?.stop() } catch (_: Exception) {}
        recorder?.release()
        recorder = null
        recordingFile?.delete()
        recordingFile = null
        network.shutdownNow()
        super.onDestroy()
    }
}
