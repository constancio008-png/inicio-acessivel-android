package br.com.arquivosacessiveis

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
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

/** Assistente Grok do Android Space. A chave é cifrada localmente com Android Keystore. */
class GrokAssistantActivity : Activity() {
    private lateinit var root: LinearLayout
    private lateinit var conversation: LinearLayout
    private lateinit var input: EditText
    private lateinit var keyInput: EditText
    private lateinit var status: TextView
    private val history = JSONArray()
    private val prefs by lazy { getSharedPreferences("android_space_grok", MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(8, 48, 37)
        window.navigationBarColor = Color.rgb(8, 48, 37)
        buildScreen()
        keyInput.setText(readApiKey())
    }

    private fun buildScreen() {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(16), dp(18), dp(18))
            setBackgroundColor(Color.rgb(246, 247, 239))
        }
        root.addView(TextView(this).apply {
            text = "✦ ASSISTENTE GROK"
            textSize = 13f
            setTextColor(Color.rgb(151, 108, 30))
            setTypeface(null, Typeface.BOLD)
            contentDescription = "Assistente Grok do Android Space"
        })
        root.addView(TextView(this).apply {
            text = "Sua inteligência, no seu espaço."
            textSize = 25f
            setTextColor(Color.rgb(8, 48, 37))
            setTypeface(null, Typeface.BOLD)
            setPadding(0, dp(7), 0, dp(5))
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
            if (android.os.Build.VERSION.SDK_INT >= 28) isAccessibilityHeading = true
        })
        root.addView(TextView(this).apply {
            text = "Adicione sua chave Grok Cloud uma única vez. Ela fica protegida no armazenamento seguro do Android."
            textSize = 14f
            setTextColor(Color.rgb(75, 91, 79))
            setPadding(0, 0, 0, dp(12))
        })
        keyInput = EditText(this).apply {
            hint = "Chave de API Grok (xai-...)"
            contentDescription = "Campo para inserir a chave de API do Grok Cloud"
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
            isSingleLine = true
            textSize = 16f
        }
        root.addView(keyInput, LinearLayout.LayoutParams(-1, ViewGroupLayout.WRAP_CONTENT))
        val keyButtons = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        keyButtons.addView(actionButton("Salvar chave", "Protege e salva sua chave neste aparelho") { saveKey() }, LinearLayout.LayoutParams(0, dp(54), 1f))
        keyButtons.addView(actionButton("Testar conexão", "Envia uma solicitação curta para verificar a chave") { testConnection() }, LinearLayout.LayoutParams(0, dp(54), 1f))
        root.addView(keyButtons)
        status = TextView(this).apply {
            text = if (readApiKey().isBlank()) "Configure sua chave para começar." else "Chave protegida neste aparelho."
            textSize = 14f
            setTextColor(Color.rgb(25, 86, 58))
            setPadding(dp(2), dp(8), dp(2), dp(8))
            contentDescription = text.toString()
        }
        root.addView(status)
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            contentDescription = "Conversa com o assistente Grok. Role para ler as mensagens."
        }
        conversation = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(2), dp(4), dp(2), dp(10))
        }
        scroll.addView(conversation)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        input = EditText(this).apply {
            hint = "Digite sua mensagem para o Grok"
            contentDescription = "Mensagem para o assistente Grok"
            minLines = 2
            maxLines = 4
            textSize = 16f
            gravity = Gravity.TOP
        }
        root.addView(input, LinearLayout.LayoutParams(-1, ViewGroupLayout.WRAP_CONTENT))
        root.addView(actionButton("Enviar mensagem", "Envia a mensagem ao assistente Grok") { sendMessage() })
        root.addView(actionButton("Apagar conversa", "Limpa as mensagens desta sessão") {
            history.clear()
            conversation.removeAllViews()
            announce("Conversa apagada.")
        })
        root.addView(actionButton("Voltar ao Android Space", "Fecha o assistente e retorna à tela inicial") { finish() })
        setContentView(root)
    }

    private object ViewGroupLayout { const val WRAP_CONTENT = android.view.ViewGroup.LayoutParams.WRAP_CONTENT }
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun actionButton(label: String, description: String, action: () -> Unit) = Button(this).apply {
        text = label
        contentDescription = "$label. $description."
        isAllCaps = false
        textSize = 15f
        minHeight = dp(50)
        isFocusable = true
        isSoundEffectsEnabled = true
        setOnClickListener { playSoundEffect(android.view.SoundEffectConstants.CLICK); action() }
    }

    private fun saveKey() {
        val key = keyInput.text.toString().trim()
        if (!key.startsWith("xai-") || key.length < 20) {
            announce("A chave não parece válida. Confira se você copiou a chave Grok Cloud completa.")
            return
        }
        try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
            val encrypted = cipher.doFinal(key.toByteArray(Charsets.UTF_8))
            val packed = cipher.iv + encrypted
            prefs.edit().putString("encrypted_api_key", Base64.getEncoder().encodeToString(packed)).apply()
            keyInput.text.clear()
            status.text = "Chave protegida e salva neste aparelho."
            announce("Chave Grok salva com proteção do Android.")
        } catch (_: Exception) {
            announce("Não foi possível proteger a chave neste aparelho.")
        }
    }

    private fun readApiKey(): String {
        val packedText = prefs.getString("encrypted_api_key", null) ?: return ""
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
        val existing = store.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(KeyGenParameterSpec.Builder(
            KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        ).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true)
            .build())
        return generator.generateKey()
    }

    private fun testConnection() {
        if (keyInput.text.isNotBlank()) saveKey()
        val key = readApiKey()
        if (key.isBlank()) { announce("Adicione e salve sua chave Grok antes de testar."); return }
        requestGrok(key, "Responda somente: Conexão com o Grok Cloud funcionando.", true)
    }

    private fun sendMessage() {
        val message = input.text.toString().trim()
        val key = readApiKey()
        if (key.isBlank()) { announce("Primeiro, adicione e salve sua chave Grok."); return }
        if (message.isBlank()) { announce("Digite uma mensagem antes de enviar."); return }
        input.text.clear()
        addMessage("Você", message)
        history.put(JSONObject().put("role", "user").put("content", message))
        requestGrok(key, message, false)
    }

    private fun requestGrok(key: String, message: String, isTest: Boolean) {
        status.text = "Conectando ao Grok Cloud..."
        announce("Enviando mensagem ao Grok. Aguarde.")
        Thread {
            var connection: HttpURLConnection? = null
            try {
                connection = (URL("https://api.x.ai/v1/chat/completions").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 20000
                    readTimeout = 90000
                    doOutput = true
                    setRequestProperty("Authorization", "Bearer $key")
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    setRequestProperty("Accept", "application/json")
                }
                val messages = JSONArray().put(JSONObject()
                    .put("role", "system")
                    .put("content", "Você é o assistente do Android Space, prestativo, respeitoso e acessível. Responda em português brasileiro, com linguagem natural e clara. Considere usuários cegos e com baixa visão; descreva etapas de interface de forma objetiva."))
                if (!isTest) {
                    val start = (history.length() - 12).coerceAtLeast(0)
                    for (i in start until history.length()) messages.put(history.getJSONObject(i))
                } else messages.put(JSONObject().put("role", "user").put("content", message))
                val payload = JSONObject().put("model", "grok-4.7").put("messages", messages)
                connection.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
                val code = connection.responseCode
                val stream = if (code in 200..299) connection.inputStream else connection.errorStream
                val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                if (code !in 200..299) throw IllegalStateException("O servidor Grok retornou HTTP $code. Confira sua chave, o acesso ao modelo e os créditos da API.")
                val answer = JSONObject(body).optJSONArray("choices")
                    ?.optJSONObject(0)?.optJSONObject("message")?.optString("content").orEmpty()
                if (answer.isBlank()) throw IllegalStateException("O Grok respondeu, mas não retornou texto.")
                runOnUiThread {
                    if (isTest) {
                        status.text = "Conexão confirmada com o Grok Cloud."
                        announce("Conexão com o Grok Cloud funcionando.")
                    } else {
                        history.put(JSONObject().put("role", "assistant").put("content", answer))
                        addMessage("Grok", answer)
                        status.text = "Assistente conectado."
                        announce("Resposta do Grok recebida.")
                    }
                }
            } catch (error: Exception) {
                runOnUiThread {
                    val detail = error.message ?: "Verifique sua conexão com a internet."
                    status.text = "Não foi possível conectar ao Grok."
                    addMessage("Aviso", detail)
                    announce("Falha na conexão com o Grok. $detail")
                }
            } finally { connection?.disconnect() }
        }.start()
    }

    private fun addMessage(sender: String, message: String) {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(11), dp(14), dp(11))
            setBackgroundColor(if (sender == "Você") Color.rgb(229, 237, 224) else Color.WHITE)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
            contentDescription = "$sender. $message"
        }
        card.addView(TextView(this).apply {
            text = sender
            textSize = 13f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.rgb(151, 108, 30))
        })
        card.addView(TextView(this).apply {
            text = message
            textSize = 16f
            setTextColor(Color.rgb(25, 54, 43))
            setPadding(0, dp(4), 0, 0)
        })
        conversation.addView(card, LinearLayout.LayoutParams(-1, ViewGroupLayout.WRAP_CONTENT).apply {
            bottomMargin = dp(9)
        })
        conversation.announceForAccessibility("$sender: $message")
    }

    private fun announce(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
        root.announceForAccessibility(message)
    }

    companion object { private const val KEY_ALIAS = "android_space_grok_api_key_aes" }
}
