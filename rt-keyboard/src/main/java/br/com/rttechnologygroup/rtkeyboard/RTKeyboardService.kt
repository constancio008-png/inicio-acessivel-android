package br.com.rttechnologygroup.rtkeyboard

import android.inputmethodservice.InputMethodService
import android.content.Intent
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.util.Locale

class RTKeyboardService : InputMethodService() {
    private var shifted = false
    private var symbols = false
    private var recognizer: SpeechRecognizer? = null

    override fun onCreateInputView(): View = buildKeyboard()

    private fun buildKeyboard(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(4, 8, 4, 8)
            setBackgroundColor(0xFF171C26.toInt())
        }
        root.addView(TextView(this).apply {
            text = if (symbols) "Números e símbolos" else "Letras"
            textSize = 14f
            setTextColor(0xFFB8D8FF.toInt())
            gravity = Gravity.CENTER
            contentDescription = text
        }, LinearLayout.LayoutParams(-1, 32))

        val rows = if (symbols) listOf(
            listOf("1","2","3","4","5","6","7","8","9","0"),
            listOf("@","#","$","%","&","-","+","(",")","/"),
            listOf("*","\"","'",":",";","!","?")
        ) else listOf(
            listOf("q","w","e","r","t","y","u","i","o","p"),
            listOf("a","s","d","f","g","h","j","k","l"),
            listOf("z","x","c","v","b","n","m")
        )

        rows.forEach { row ->
            val line = LinearLayout(this).apply {
                gravity = Gravity.CENTER
                orientation = LinearLayout.HORIZONTAL
            }
            row.forEach { key ->
                val shown = if (shifted && !symbols) key.uppercase(Locale.ROOT) else key
                line.addView(keyButton(shown, "Letra $shown") { commit(shown) },
                    LinearLayout.LayoutParams(0, 54, 1f))
            }
            root.addView(line, LinearLayout.LayoutParams(-1, 58))
        }

        val controls = LinearLayout(this).apply { gravity = Gravity.CENTER }
        controls.addView(keyButton("Shift", "Alternar maiúsculas") {
            shifted = !shifted
            refreshKeyboard()
        }, LinearLayout.LayoutParams(0, 54, 1f))
        controls.addView(keyButton("?123", "Alternar números e símbolos") {
            symbols = !symbols
            refreshKeyboard()
        }, LinearLayout.LayoutParams(0, 54, 1.3f))
        controls.addView(keyButton("á", "Inserir a com acento agudo") { commit("á") },
            LinearLayout.LayoutParams(0, 54, 0.8f))
        controls.addView(keyButton("⌫", "Apagar caractere anterior") {
            currentInputConnection?.deleteSurroundingText(1, 0)
        }, LinearLayout.LayoutParams(0, 54, 1f))
        root.addView(controls, LinearLayout.LayoutParams(-1, 58))

        val bottom = LinearLayout(this).apply { gravity = Gravity.CENTER }
        bottom.addView(keyButton("🎙", "Ditado por voz") { startDictation() },
            LinearLayout.LayoutParams(0, 54, 1f))
        bottom.addView(keyButton("Espaço", "Inserir espaço") { commit(" ") },
            LinearLayout.LayoutParams(0, 54, 3.5f))
        bottom.addView(keyButton("↵", "Enter") { sendEnter() },
            LinearLayout.LayoutParams(0, 54, 1f))
        root.addView(bottom, LinearLayout.LayoutParams(-1, 58))
        return root
    }

    private fun keyButton(label: String, spoken: String, action: () -> Unit) =
        Button(this).apply {
            text = label
            textSize = if (label.length > 2) 13f else 18f
            isAllCaps = false
            contentDescription = spoken
            setOnClickListener { action() }
        }

    private fun commit(value: String) {
        currentInputConnection?.commitText(value, 1)
        if (shifted && !symbols && value.length == 1 && value[0].isLetter()) {
            shifted = false
            refreshKeyboard()
        }
    }

    private fun refreshKeyboard() {
        setInputView(buildKeyboard())
    }

    private fun startDictation() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            Toast.makeText(this, "Reconhecimento de voz indisponível neste aparelho.", Toast.LENGTH_LONG).show()
            return
        }
        if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            Toast.makeText(this, "Abra as configurações do RT Keyboard e autorize o microfone.", Toast.LENGTH_LONG).show()
            return
        }
        recognizer?.destroy()
        recognizer = SpeechRecognizer.createSpeechRecognizer(this).also { speech ->
            speech.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: android.os.Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onError(error: Int) {
                    Toast.makeText(this@RTKeyboardService, "Não foi possível reconhecer a fala. Tente novamente.", Toast.LENGTH_SHORT).show()
                }
                override fun onResults(results: android.os.Bundle?) {
                    val words = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val text = words?.firstOrNull().orEmpty()
                    if (text.isNotBlank()) currentInputConnection?.commitText(text, 1)
                }
                override fun onPartialResults(partialResults: android.os.Bundle?) {}
                override fun onEvent(eventType: Int, params: android.os.Bundle?) {}
            })
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
            }
            speech.startListening(intent)
        }
    }

    private fun sendEnter() {
        val connection = currentInputConnection ?: return
        val action = currentInputEditorInfo?.imeOptions?.and(EditorInfo.IME_MASK_ACTION)
        if (action != null && action != EditorInfo.IME_ACTION_NONE && action != EditorInfo.IME_ACTION_UNSPECIFIED) {
            connection.performEditorAction(action)
        } else connection.commitText("\n", 1)
    }

    override fun onDestroy() {
        recognizer?.destroy()
        recognizer = null
        super.onDestroy()
    }
}
