package br.com.arquivosacessiveis

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import java.util.Locale
import android.text.InputType
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.security.KeyStore
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties

/** Assistente de IA Groq Cloud do Android Space. A chave é cifrada localmente com Android Keystore. */
class GrokAssistantActivity : Activity() {
    private lateinit var root: LinearLayout
    private lateinit var conversation: LinearLayout
    private lateinit var input: EditText
    private lateinit var keyInput: EditText
    private lateinit var status: TextView
    private lateinit var modelSpinner: Spinner
    private lateinit var modelStatus: TextView
    private val models = mutableListOf("openai/gpt-oss-20b")
    private var history = JSONArray()
    private var loadingModels = false
    private var requestRunning = false
    private var speech: TextToSpeech? = null
    private var lastAnswer = ""
    private val prefs by lazy { getSharedPreferences("android_space_groq", MODE_PRIVATE) }
    private val bg = Color.rgb(244, 247, 242)
    private val green = Color.rgb(9, 54, 40)
    private val green2 = Color.rgb(21, 91, 65)
    private val gold = Color.rgb(179, 128, 39)
    private val ink = Color.rgb(28, 48, 39)
    private val muted = Color.rgb(91, 108, 96)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = green
        window.navigationBarColor = green
        buildScreen()
        speech = TextToSpeech(this) { result ->
            if (result == TextToSpeech.SUCCESS) speech?.setLanguage(Locale("pt", "BR"))
        }
        if (readApiKey().isNotBlank()) loadModels()
    }

    private fun buildScreen() {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
        }
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            contentDescription = "Tela do Assistente Groq Cloud. Deslize para navegar pelas configurações e pela conversa."
        }
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(15), dp(18), dp(18))
        }
        page.addView(text("ANDROID SPACE  /  INTELIGÊNCIA", 12, gold, true).apply {
            contentDescription = "Android Space. Área de inteligência artificial."
        })
        page.addView(text("Assistente Groq Cloud", 29, green, true).apply {
            setPadding(0, dp(5), 0, dp(3))
            heading(this)
        })
        page.addView(text("Seu companheiro de ideias, respostas e descobertas.", 15, muted).apply {
            setPadding(0, 0, 0, dp(15))
        })

        val intro = card()
        intro.addView(text("CONEXÃO SEGURA", 12, gold, true))
        intro.addView(text("Sua chave fica no seu aparelho", 19, green, true).apply { setPadding(0, dp(4), 0, dp(5)) })
        intro.addView(text("O Android Space protege sua chave com o Android Keystore. Ela não é gravada no código do aplicativo nem enviada ao nosso repositório.", 14, muted))
        page.addView(intro, marginBottom(12))

        val keyCard = card()
        keyCard.addView(text("Sua chave Groq Cloud", 18, green, true))
        keyInput = EditText(this).apply {
            hint = "Cole sua chave de API (gsk_...)"
            contentDescription = "Campo protegido para inserir ou substituir sua chave de API Groq Cloud"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            isSingleLine = true
            textSize = 16f
            setPadding(dp(12), dp(12), dp(12), dp(12))
        }
        keyCard.addView(keyInput, marginBottom(8))
        keyCard.addView(actionButton("Obter API Key Groq Cloud", "Abrir a página oficial de API Keys da Groq Cloud") {
            openUrl("https://console.groq.com/keys")
        }, marginBottom(7))
        keyCard.addView(actionButton("Salvar e proteger chave", "Criptografar e guardar a chave neste aparelho") { saveKey() }, marginBottom(7))
        keyCard.addView(actionButton("Testar conexão", "Verificar se a chave consegue acessar a API Groq Cloud") { testConnection() }, marginBottom(7))
        keyCard.addView(actionButton("Apagar chave salva", "Excluir a chave protegida deste aparelho") {
            prefs.edit().remove("encrypted_groq_api_key").apply()
            keyInput.text.clear()
            status.text = "Nenhuma chave Groq configurada."
            announce("A chave salva foi apagada deste aparelho.")
        })
        status = text(if (readApiKey().isBlank()) "Configuração pendente. Adicione sua chave para começar." else "Chave protegida neste aparelho.", 14, green2, true)
        status.setPadding(0, dp(10), 0, 0)
        status.contentDescription = status.text.toString()
        keyCard.addView(status)
        page.addView(keyCard, marginBottom(12))

        val modelCard = card()
        modelCard.addView(text("Escolha seu modelo", 19, green, true))
        modelCard.addView(text("Os modelos ativos são consultados diretamente na Groq Cloud. A disponibilidade pode variar conforme sua conta.", 14, muted).apply {
            setPadding(0, dp(4), 0, dp(8))
        })
        modelSpinner = Spinner(this).apply {
            contentDescription = "Seletor de modelo Groq Cloud. Escolha o modelo que responderá às mensagens."
            isFocusable = true
            isFocusableInTouchMode = true
        }
        updateModelSpinner()
        modelCard.addView(modelSpinner, marginBottom(7))
        modelStatus = text("Modelo selecionado: ${selectedModel()}", 13, muted)
        modelCard.addView(modelStatus, marginBottom(7))
        modelCard.addView(actionButton("Atualizar lista de modelos", "Consultar novamente os modelos disponíveis para sua chave") { loadModels() })
        page.addView(modelCard, marginBottom(12))

        val conversationCard = card()
        conversationCard.addView(text("Sua conversa", 20, green, true).apply { heading(this) })
        conversationCard.addView(text("As mensagens aparecem abaixo. Você pode navegar por elas com o TalkBack.", 14, muted).apply {
            setPadding(0, dp(4), 0, dp(8))
        })
        val chatScroll = ScrollView(this).apply {
            isFillViewport = false
            contentDescription = "Histórico da conversa com Groq Cloud. Role para percorrer as mensagens."
        }
        conversation = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(2), dp(4), dp(2), dp(8))
        }
        chatScroll.addView(conversation)
        conversationCard.addView(chatScroll, LinearLayout.LayoutParams(-1, dp(260)))
        conversationCard.addView(actionButton("Ouvir última resposta", "Ler em voz alta a resposta mais recente da Groq Cloud") {
            speakLastAnswer()
        }, marginBottom(7))
        conversationCard.addView(actionButton("Limpar conversa", "Apagar o histórico desta sessão") {
            history = JSONArray()
            lastAnswer = ""
            conversation.removeAllViews()
            announce("Conversa limpa.")
        }, marginTop(8))
        page.addView(conversationCard, marginBottom(12))

        page.addView(actionButton("Voltar ao Android Space", "Fechar o assistente e retornar à área de trabalho") { finish() })
        scroll.addView(page)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        val composer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(9), dp(12), dp(12))
            setBackgroundColor(Color.WHITE)
            elevation = dp(8).toFloat()
        }
        input = EditText(this).apply {
            hint = "Escreva sua mensagem para a Groq Cloud"
            contentDescription = "Campo de mensagem para conversar com o assistente da Groq Cloud"
            minLines = 2
            maxLines = 4
            textSize = 16f
            gravity = Gravity.TOP
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        }
        composer.addView(input, marginBottom(7))
        composer.addView(actionButton("Ditar mensagem", "Usar o reconhecimento de voz do Android para preencher a mensagem") {
            startVoiceInput()
        }, marginBottom(7))
        composer.addView(actionButton("Enviar mensagem", "Enviar sua mensagem para o modelo selecionado") { sendMessage() })
        root.addView(composer)
        setContentView(root)
    }

    private fun card() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(15), dp(14), dp(15), dp(14))
        background = rounded(Color.WHITE, 19f, Color.rgb(222, 231, 222))
    }

    private fun text(value: String, size: Int, color: Int, bold: Boolean = false) = TextView(this).apply {
        text = value
        textSize = size.toFloat()
        setTextColor(color)
        if (bold) setTypeface(null, Typeface.BOLD)
        setPadding(0, dp(2), 0, dp(2))
    }

    private fun heading(view: TextView) {
        if (android.os.Build.VERSION.SDK_INT >= 28) view.isAccessibilityHeading = true
    }

    private fun rounded(color: Int, radius: Float, stroke: Int = color) =
        android.graphics.drawable.GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius.toInt()).toFloat()
            setStroke(dp(1), stroke)
        }

    private fun marginBottom(value: Int) = LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
        bottomMargin = dp(value)
    }
    private fun marginTop(value: Int) = LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
        topMargin = dp(value)
    }
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun actionButton(label: String, description: String,
        params: LinearLayout.LayoutParams = marginBottom(0), action: () -> Unit) = Button(this).apply {
        text = label
        contentDescription = "$label. $description. Botão."
        setAllCaps(false)
        textSize = 15f
        minHeight = dp(54)
        minimumHeight = dp(54)
        isFocusable = true
        isSoundEffectsEnabled = true
        setTextColor(green)
        background = rounded(Color.rgb(240, 246, 239), 14f, Color.rgb(215, 227, 215))
        setOnClickListener { playSoundEffect(android.view.SoundEffectConstants.CLICK); action() }
        layoutParams.also { /* assigned by parent addView overload */ }
    }.also { it.layoutParams = params }

    private fun openUrl(url: String) {
        try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
        catch (_: Exception) { announce("Não foi possível abrir o endereço. Acesse console ponto x a i.") }
    }

    private fun saveKey() {
        val key = keyInput.text.toString().trim()
        if (!key.startsWith("gsk_") || key.length < 20) {
            announce("A chave não parece válida. Confira se copiou a API Key Groq Cloud completa, que começa com gsk_. ")
            return
        }
        try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
            val encrypted = cipher.doFinal(key.toByteArray(Charsets.UTF_8))
            prefs.edit().putString("encrypted_groq_api_key", Base64.getEncoder().encodeToString(cipher.iv + encrypted)).apply()
            keyInput.text.clear()
            status.text = "Chave protegida e salva neste aparelho."
            status.contentDescription = status.text.toString()
            announce("Chave Groq Cloud salva com proteção do Android.")
            loadModels()
        } catch (_: Exception) { announce("Não foi possível proteger a chave neste aparelho.") }
    }

    private fun readApiKey(): String {
        val packedText = prefs.getString("encrypted_groq_api_key", null) ?: return ""
        return try {
            val packed = Base64.getDecoder().decode(packedText)
            val iv = packed.copyOfRange(0, 12)
            val encrypted = packed.copyOfRange(12, packed.size)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(encrypted), Charsets.UTF_8)
        } catch (_: Exception) { "" }
    }

    private fun getOrCreateSecretKey(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true).build())
        return generator.generateKey()
    }

    private fun testConnection() {
        if (keyInput.text.isNotBlank()) saveKey()
        val key = readApiKey()
        if (key.isBlank()) { announce("Adicione e salve sua chave Groq Cloud antes de testar."); return }
        requestGroq(key, "Responda somente: Conexão com a Groq Cloud funcionando.", true)
    }

    private fun selectedModel() = prefs.getString("groq_selected_model", "openai/gpt-oss-20b") ?: "openai/gpt-oss-20b"

    private fun updateModelSpinner() {
        if (!::modelSpinner.isInitialized) return
        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, models).apply {
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
        modelSpinner.adapter = adapter
        val selected = models.indexOf(selectedModel()).takeIf { it >= 0 } ?: 0
        modelSpinner.setSelection(selected)
        modelSpinner.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) {}
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: View?, position: Int, id: Long) {
                models.getOrNull(position)?.let {
                    prefs.edit().putString("groq_selected_model", it).apply()
                    if (::modelStatus.isInitialized) modelStatus.text = "Modelo selecionado: $it"
                }
            }
        }
    }

    private fun loadModels() {
        val key = readApiKey()
        if (key.isBlank()) { announce("Salve sua chave Groq Cloud para consultar os modelos disponíveis."); return }
        if (loadingModels) return
        loadingModels = true
        modelStatus.text = "Consultando os modelos da sua conta..."
        Thread {
            var connection: HttpURLConnection? = null
            try {
                connection = (URL("https://api.groq.com/openai/v1/models").openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 15000
                    readTimeout = 30000
                    setRequestProperty("Authorization", "Bearer $key")
                    setRequestProperty("Accept", "application/json")
                }
                val code = connection.responseCode
                val stream = if (code in 200..299) connection.inputStream else connection.errorStream
                val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                if (code !in 200..299) throw IllegalStateException("Não foi possível consultar os modelos. HTTP $code.")
                val data = JSONObject(body).optJSONArray("data") ?: JSONArray()
                val found = mutableListOf<String>()
                for (i in 0 until data.length()) {
                    val id = data.optJSONObject(i)?.optString("id").orEmpty()
                    if (id.isNotBlank() && !id.contains("whisper") && !id.contains("guard") && !id.contains("safeguard") && !id.contains("speech")) found.add(id)
                }
                if (found.isEmpty()) throw IllegalStateException("A conta não retornou modelos de texto disponíveis.")
                runOnUiThread {
                    models.clear()
                    models.addAll(found.distinct().sorted())
                    if (!models.contains(selectedModel())) prefs.edit().putString("groq_selected_model", models.first()).apply()
                    updateModelSpinner()
                    modelStatus.text = "${models.size} modelos disponíveis para sua chave."
                    announce("Lista de modelos atualizada. ${models.size} modelos disponíveis.")
                }
            } catch (e: Exception) {
                runOnUiThread {
                    modelStatus.text = "Não foi possível atualizar a lista. Modelo atual: ${selectedModel()}."
                    announce(e.message ?: "Falha ao consultar os modelos.")
                }
            } finally {
                connection?.disconnect()
                runOnUiThread { loadingModels = false }
            }
        }.start()
    }

    private fun sendMessage() {
        val message = input.text.toString().trim()
        val key = readApiKey()
        if (key.isBlank()) { announce("Primeiro, adicione e salve sua chave Groq Cloud."); return }
        if (message.isBlank()) { announce("Digite uma mensagem antes de enviar."); return }
        if (requestRunning) { announce("Aguarde a resposta anterior terminar."); return }
        input.text.clear()
        addMessage("Você", message)
        history.put(JSONObject().put("role", "user").put("content", message))
        requestGroq(key, message, false)
    }

    private fun requestGroq(key: String, message: String, isTest: Boolean) {
        if (requestRunning) return
        requestRunning = true
        status.text = "Conectando à Groq Cloud..."
        announce("Enviando mensagem para ${selectedModel()}. Aguarde.")
        Thread {
            var connection: HttpURLConnection? = null
            try {
                connection = (URL("https://api.groq.com/openai/v1/chat/completions").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 20000
                    readTimeout = 90000
                    doOutput = true
                    setRequestProperty("Authorization", "Bearer $key")
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    setRequestProperty("Accept", "application/json")
                }
                val messages = JSONArray().put(JSONObject().put("role", "system").put(
                    "content", "Você é o assistente do Android Space, prestativo, respeitoso e acessível. Responda em português brasileiro, com linguagem natural e clara. Considere usuários cegos e com baixa visão; descreva etapas de interface de forma objetiva."
                ))
                if (!isTest) {
                    val start = (history.length() - 12).coerceAtLeast(0)
                    for (i in start until history.length()) messages.put(history.getJSONObject(i))
                } else messages.put(JSONObject().put("role", "user").put("content", message))
                val payload = JSONObject().put("model", selectedModel()).put("messages", messages)
                connection.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
                val code = connection.responseCode
                val stream = if (code in 200..299) connection.inputStream else connection.errorStream
                val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                if (code !in 200..299) throw IllegalStateException("A Groq Cloud retornou HTTP $code. Confira sua API Key, o modelo selecionado e os limites da sua conta.")
                val answer = JSONObject(body).optJSONArray("choices")?.optJSONObject(0)
                    ?.optJSONObject("message")?.optString("content").orEmpty()
                if (answer.isBlank()) throw IllegalStateException("A Groq Cloud respondeu, mas não retornou texto.")
                runOnUiThread {
                    if (isTest) {
                        status.text = "Conexão confirmada com a Groq Cloud."
                        announce("Conexão com a Groq Cloud funcionando.")
                    } else {
                        history.put(JSONObject().put("role", "assistant").put("content", answer))
                        lastAnswer = answer
                        addMessage("Groq Cloud", answer)
                        status.text = "Conectado. Modelo: ${selectedModel()}."
                        announce("Resposta da Groq Cloud recebida.")
                    }
                }
            } catch (error: Exception) {
                runOnUiThread {
                    val detail = error.message ?: "Verifique sua conexão com a internet."
                    status.text = "Não foi possível conectar à Groq Cloud."
                    if (!isTest) addMessage("Aviso", detail)
                    announce("Falha na conexão com a Groq Cloud. $detail")
                }
            } finally {
                connection?.disconnect()
                runOnUiThread { requestRunning = false }
            }
        }.start()
    }


    private fun startVoiceInput() {
        try {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR")
                putExtra(RecognizerIntent.EXTRA_PROMPT, "Fale sua mensagem para o assistente")
            }
            @Suppress("DEPRECATION")
            startActivityForResult(intent, REQUEST_VOICE_INPUT)
        } catch (_: Exception) {
            announce("O reconhecimento de voz não está disponível neste aparelho.")
        }
    }

    @Deprecated("Compatibilidade com o reconhecimento de voz do Android")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_VOICE_INPUT && resultCode == RESULT_OK) {
            val spoken = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull().orEmpty()
            if (spoken.isNotBlank()) {
                input.setText(if (input.text.isNullOrBlank()) spoken else input.text.toString() + " " + spoken)
                input.setSelection(input.text.length)
                announce("Mensagem reconhecida. Revise o texto e toque em Enviar mensagem.")
            } else announce("Não consegui reconhecer a fala.")
        }
    }

    private fun speakLastAnswer() {
        if (lastAnswer.isBlank()) {
            announce("Ainda não há uma resposta do assistente para ouvir.")
            return
        }
        val engine = speech
        if (engine == null) {
            announce("A síntese de voz ainda está sendo preparada.")
            return
        }
        val result = engine.speak(lastAnswer, TextToSpeech.QUEUE_FLUSH, null, "android-space-groq-answer")
        if (result == TextToSpeech.ERROR) announce("Não foi possível reproduzir a resposta em voz alta.")
        else announce("Lendo a última resposta do assistente.")
    }

    override fun onDestroy() {
        speech?.stop()
        speech?.shutdown()
        speech = null
        super.onDestroy()
    }

    private fun addMessage(sender: String, message: String) {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(13), dp(10), dp(13), dp(10))
            background = rounded(if (sender == "Você") Color.rgb(231, 241, 228) else Color.rgb(248, 249, 245), 14f)
            contentDescription = "$sender. $message"
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
        }
        card.addView(text(sender, 13, gold, true))
        card.addView(text(message, 16, ink).apply { setPadding(0, dp(4), 0, 0) })
        conversation.addView(card, marginBottom(8))
        conversation.announceForAccessibility("$sender: $message")
    }

    private fun announce(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
        if (::root.isInitialized) root.announceForAccessibility(message)
    }

    companion object { private const val KEY_ALIAS = "android_space_groq_api_key_aes"; private const val REQUEST_VOICE_INPUT = 4102 }
}
