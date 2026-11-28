package br.com.inicioacessivel.elevenlabs

import android.app.Activity
import android.media.MediaPlayer
import android.os.Bundle
import android.os.Build
import android.text.InputType
import android.view.View
import android.view.accessibility.AccessibilityEvent
import android.widget.*
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.concurrent.Executors
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class Voice(val id: String, val name: String, val gender: String, val accent: String) {
    fun label() = listOf(name, gender, accent).filter { it.isNotBlank() }.joinToString(" · ")
}

class MainActivity : Activity() {
    private val executor = Executors.newSingleThreadExecutor()
    private val prefs by lazy { getSharedPreferences("elevenlabs_secure", MODE_PRIVATE) }
    private lateinit var keyInput: EditText
    private lateinit var textInput: EditText
    private lateinit var voiceSpinner: Spinner
    private lateinit var statusText: TextView
    private lateinit var connectButton: Button
    private lateinit var speakButton: Button
    private lateinit var stopButton: Button
    private var voices: List<Voice> = emptyList()
    private var player: MediaPlayer? = null
    private var audioFile: File? = null
    private var busy = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildInterface()
        keyInput.setText(readApiKey())
        status(if (readApiKey().isBlank()) "Adicione sua chave da ElevenLabs para começar."
            else "Chave protegida encontrada. Toque em Salvar e conectar para carregar as vozes.")
    }

    private fun buildInterface() {
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(22), dp(20), dp(24))
        }
        val scroll = ScrollView(this).apply { addView(page) }
        page.addView(TextView(this).apply {
            text = "ElevenLabs"
            textSize = 28f
            setTypeface(null, android.graphics.Typeface.BOLD)
            if (Build.VERSION.SDK_INT >= 28) isAccessibilityHeading = true
        })
        page.addView(TextView(this).apply {
            text = "Motor de voz • versão 0.1.0"
            textSize = 15f
            setPadding(0, dp(4), 0, dp(18))
        })
        page.addView(heading("1. Conectar sua conta"))
        page.addView(label("Chave de API"))
        keyInput = EditText(this).apply {
            hint = "Cole aqui sua chave xi-api-key"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            contentDescription = "Chave de API da ElevenLabs"
            importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
        }
        page.addView(keyInput, matchWrap())
        page.addView(actionButton("Obter chave de API") {
            startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW,
                android.net.Uri.parse("https://elevenlabs.io/app/developers/api-keys")))
        })
        connectButton = actionButton("Salvar e conectar") { connect() }
        page.addView(connectButton)

        page.addView(heading("2. Escolher uma voz"))
        page.addView(TextView(this).apply {
            text = "Catálogo oficial de vozes pré-criadas (Premade), sem misturar vozes da comunidade ou clones pessoais."
            textSize = 14f
            setPadding(0, dp(4), 0, dp(8))
        })
        voiceSpinner = Spinner(this).apply {
            contentDescription = "Lista de vozes oficiais disponíveis"
            isEnabled = false
        }
        page.addView(voiceSpinner, matchWrap())

        page.addView(heading("3. Testar síntese"))
        textInput = EditText(this).apply {
            hint = "Digite algo para a voz falar"
            setText("Olá! Esta é uma demonstração do motor de voz ElevenLabs.")
            minLines = 3
            maxLines = 6
            gravity = android.view.Gravity.TOP
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            contentDescription = "Texto que será convertido em fala"
        }
        page.addView(textInput, matchWrap())
        speakButton = actionButton("Gerar e reproduzir áudio") { speak() }.also { it.isEnabled = false }
        page.addView(speakButton)
        stopButton = actionButton("Parar reprodução") { stopAudio() }.also { it.isEnabled = false }
        page.addView(stopButton)
        page.addView(heading("Estado do motor"))
        statusText = TextView(this).apply {
            textSize = 15f
            contentDescription = "Estado do motor ElevenLabs"
            setPadding(0, dp(8), 0, dp(12))
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        page.addView(statusText)
        page.addView(TextView(this).apply {
            text = "A geração utiliza sua conta ElevenLabs e pode consumir créditos ou limites do seu plano."
            textSize = 12f
            setPadding(0, dp(8), 0, 0)
        })
        setContentView(scroll)
    }

    private fun heading(value: String) = TextView(this).apply {
        text = value
        textSize = 19f
        setTypeface(null, android.graphics.Typeface.BOLD)
        isAccessibilityHeading = true
        setPadding(0, dp(20), 0, dp(8))
    }
    private fun label(value: String) = TextView(this).apply {
        text = value
        textSize = 14f
        setPadding(0, dp(4), 0, dp(4))
    }
    private fun actionButton(value: String, action: () -> Unit) = Button(this).apply {
        text = value
        contentDescription = value
        setOnClickListener { action() }
    }
    private fun matchWrap() = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
    ).apply { bottomMargin = dp(8) }
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    private fun connect() {
        val key = keyInput.text.toString().trim()
        if (key.isBlank()) {
            status("A chave está vazia. Use Obter chave de API para abrir o site oficial.")
            keyInput.requestFocus()
            return
        }
        if (busy) return
        saveApiKey(key)
        setBusy(true)
        status("Validando a chave e consultando o catálogo oficial...")
        executor.execute {
            try {
                val result = fetchPremadeVoices(key)
                runOnUiThread {
                    voices = result
                    voiceSpinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item,
                        result.map { it.label() }).also {
                        it.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
                    }
                    voiceSpinner.isEnabled = result.isNotEmpty()
                    speakButton.isEnabled = result.isNotEmpty()
                    setBusy(false)
                    status(if (result.isEmpty()) "Conexão realizada, mas nenhuma voz oficial foi retornada."
                        else "Conectado! ${result.size} vozes oficiais disponíveis. Escolha uma para testar.")
                    statusText.sendAccessibilityEvent(AccessibilityEvent.TYPE_ANNOUNCEMENT)
                }
            } catch (error: Exception) {
                runOnUiThread {
                    setBusy(false)
                    status("Falha na conexão: ${error.message ?: "erro desconhecido"}. Confira a chave e a internet.")
                    statusText.sendAccessibilityEvent(AccessibilityEvent.TYPE_ANNOUNCEMENT)
                }
            }
        }
    }

    private fun fetchPremadeVoices(key: String): List<Voice> {
        val found = mutableListOf<Voice>()
        var token: String? = null
        var pages = 0
        do {
            val address = buildString {
                append("https://api.elevenlabs.io/v2/voices?page_size=100&category=premade")
                if (!token.isNullOrBlank()) append("&next_page_token=").append(URLEncoder.encode(token, "UTF-8"))
            }
            val root = JSONObject(request("GET", address, key))
            val array = root.optJSONArray("voices") ?: org.json.JSONArray()
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val labels = item.optJSONObject("labels") ?: JSONObject()
                found.add(Voice(item.optString("voice_id"), item.optString("name", "Voz sem nome"),
                    labels.optString("gender").replaceFirstChar { it.uppercase() }, labels.optString("accent")))
            }
            token = root.optString("next_page_token").takeIf { it.isNotBlank() && it != "null" }
            pages++
        } while (token != null && pages < 5)
        return found.filter { it.id.isNotBlank() }.distinctBy { it.id }.sortedBy { it.name.lowercase() }
    }

    private fun speak() {
        if (busy) return
        val voice = voices.getOrNull(voiceSpinner.selectedItemPosition)
        val text = textInput.text.toString().trim()
        if (voice == null) { status("Escolha uma voz antes de gerar o áudio."); return }
        if (text.isBlank()) { status("Digite o texto que deseja ouvir."); textInput.requestFocus(); return }
        val key = readApiKey()
        if (key.isBlank()) { status("A chave não está salva. Conecte sua conta novamente."); return }
        setBusy(true)
        status("Gerando áudio com ${voice.name}...")
        executor.execute {
            try {
                val bytes = requestBytes("POST",
                    "https://api.elevenlabs.io/v1/text-to-speech/${voice.id}/stream?output_format=mp3_22050_32",
                    key, JSONObject().put("text", text).put("model_id", "eleven_multilingual_v2"))
                if (bytes.isEmpty()) throw IllegalStateException("A API retornou um áudio vazio.")
                val file = File(cacheDir, "elevenlabs-${System.currentTimeMillis()}.mp3")
                file.writeBytes(bytes)
                runOnUiThread {
                    setBusy(false)
                    playAudio(file)
                    status("Áudio recebido: ${bytes.size / 1024} KB. Reproduzindo ${voice.name}.")
                }
            } catch (error: Exception) {
                runOnUiThread {
                    setBusy(false)
                    status("Não foi possível gerar o áudio: ${error.message ?: "erro desconhecido"}.")
                }
            }
        }
    }

    private fun request(method: String, address: String, key: String) =
        String(requestBytes(method, address, key, null), StandardCharsets.UTF_8)

    private fun requestBytes(method: String, address: String, key: String, body: JSONObject? = null): ByteArray {
        val connection = (URL(address).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 20000
            readTimeout = 90000
            setRequestProperty("xi-api-key", key)
            setRequestProperty("Accept", if (method == "POST") "audio/mpeg, application/json" else "application/json")
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
        }
        try {
            if (body != null) connection.outputStream.use {
                it.write(body.toString().toByteArray(StandardCharsets.UTF_8))
            }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val bytes = stream?.use { it.readBytes() } ?: ByteArray(0)
            if (code !in 200..299) {
                val detail = try { JSONObject(String(bytes, StandardCharsets.UTF_8)).optString("detail") }
                    catch (_: Exception) { String(bytes, StandardCharsets.UTF_8).take(300) }
                throw IllegalStateException("HTTP $code: ${detail.ifBlank { "verifique chave, plano e limites da API" }}")
            }
            return bytes
        } finally { connection.disconnect() }
    }

    private fun playAudio(file: File) {
        stopAudio()
        audioFile = file
        player = MediaPlayer().apply {
            setDataSource(file.absolutePath)
            setOnPreparedListener { it.start(); stopButton.isEnabled = true }
            setOnCompletionListener {
                stopButton.isEnabled = false
                status("Reprodução concluída.")
                it.release()
                if (player === it) player = null
                audioFile?.delete()
                audioFile = null
            }
            setOnErrorListener { mp, what, extra ->
                status("Erro ao reproduzir o áudio ($what/$extra).")
                mp.release()
                player = null
                stopButton.isEnabled = false
                true
            }
            prepareAsync()
        }
    }

    private fun stopAudio() {
        player?.let {
            try { if (it.isPlaying) it.stop() } catch (_: Exception) {}
            it.release()
        }
        player = null
        audioFile?.delete()
        audioFile = null
        if (::stopButton.isInitialized) stopButton.isEnabled = false
    }

    private fun setBusy(value: Boolean) {
        busy = value
        connectButton.isEnabled = !value
        speakButton.isEnabled = !value && voices.isNotEmpty()
        keyInput.isEnabled = !value
        voiceSpinner.isEnabled = !value && voices.isNotEmpty()
    }
    private fun status(message: String) { statusText.text = message }

    private fun saveApiKey(value: String) {
        try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
            val encrypted = cipher.doFinal(value.toByteArray(StandardCharsets.UTF_8))
            prefs.edit().putString("api_key", Base64.encodeToString(cipher.iv + encrypted, Base64.NO_WRAP)).apply()
        } catch (error: Exception) {
            status("Não foi possível proteger a chave neste dispositivo: ${error.message}")
        }
    }

    private fun readApiKey(): String {
        return try {
            val packedText = prefs.getString("api_key", null) ?: return ""
            val packed = Base64.decode(packedText, Base64.NO_WRAP)
            if (packed.size <= 12) return ""
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(),
                GCMParameterSpec(128, packed.copyOfRange(0, 12)))
            String(cipher.doFinal(packed.copyOfRange(12, packed.size)), StandardCharsets.UTF_8)
        } catch (_: Exception) {
            ""
        }
    }

    private fun getOrCreateSecretKey(): SecretKey {
        val store = java.security.KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val alias = "elevenlabs_api_key_aes"
        (store.getKey(alias, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(KeyGenParameterSpec.Builder(alias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true).build())
        return generator.generateKey()
    }

    override fun onDestroy() {
        stopAudio()
        executor.shutdownNow()
        super.onDestroy()
    }
}
