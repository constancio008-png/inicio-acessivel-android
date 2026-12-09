package br.com.rttechnologygroup.rtkeyboard

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.text.InputType
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Switch
import android.widget.SeekBar
import android.widget.ScrollView
import android.widget.Toast
import androidx.core.view.ViewCompat
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

class KeyboardSettingsActivity : Activity() {
    private val io = Executors.newSingleThreadExecutor()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(28), dp(24), dp(28))
            gravity = Gravity.TOP
            setBackgroundColor(0xFF101722.toInt())
        }
        root.addView(TextView(this).apply {
            text = "RT Keyboard"
            textSize = 30f
            setTextColor(0xFF8FC5FF.toInt())
            contentDescription = "RT Keyboard, teclado acessível da RT Technology Group"
            ViewCompat.setAccessibilityHeading(this, true)
        })
        root.addView(info("Um espaço completo de escrita, pensado desde o início para pessoas cegas e com baixa visão."))
        root.addView(heading("Personalização e acessibilidade"))
        val prefs = getSharedPreferences("rt_keyboard_settings", MODE_PRIVATE)
        root.addView(Switch(this).apply {
            text = "Sons próprios do RT Keyboard"
            isChecked = prefs.getBoolean("sounds_enabled", true)
            setTextColor(0xFFE2EAF4.toInt())
            contentDescription = "Ativar ou desativar os sons próprios do RT Keyboard"
            setOnCheckedChangeListener { _, checked -> prefs.edit().putBoolean("sounds_enabled", checked).apply() }
        })
        root.addView(Switch(this).apply {
            text = "Vibração nas teclas"
            isChecked = prefs.getBoolean("vibration_enabled", true)
            setTextColor(0xFFE2EAF4.toInt())
            contentDescription = "Ativar ou desativar a vibração das teclas"
            setOnCheckedChangeListener { _, checked -> prefs.edit().putBoolean("vibration_enabled", checked).apply() }
        })
        root.addView(action("Escolher disposição do teclado") { chooseKeyboardLayout() })
        root.addView(action("Tamanho das teclas") { chooseKeySize() })
        root.addView(info("Volume dos sons"))
        root.addView(SeekBar(this).apply {
            max = 100
            progress = prefs.getInt("sound_volume", 65)
            contentDescription = "Volume dos sons próprios, de zero a cem por cento"
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(bar: SeekBar?, value: Int, user: Boolean) {
                    if (user) prefs.edit().putInt("sound_volume", value).apply()
                }
                override fun onStartTrackingTouch(bar: SeekBar?) {}
                override fun onStopTrackingTouch(bar: SeekBar?) {}
            })
        })
        root.addView(action("Testar identidade sonora") {
            RTSoundEngine.play(this, RTSoundEngine.Event.SUCCESS)
        })
        root.addView(info("Disposições disponíveis: QWERTY, AZERTY, QWERTZ e Dvorak. A escolha é aplicada ao abrir novamente o teclado."))
        root.addView(heading("Primeiros passos"))
        root.addView(action("Ativar RT Keyboard") {
            startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
        })
        root.addView(action("Escolher RT Keyboard como padrão") {
            (getSystemService(INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager)
                .showInputMethodPicker()
        })
        root.addView(action("Autorizar microfone para ditado") { requestMicrophone() })
        root.addView(heading("Atualizações e serviços remotos"))
        root.addView(info("O RT Keyboard consulta manifestos oficiais hospedados no GitHub."))
        root.addView(action("Verificar atualizações") { checkUpdates() })
        root.addView(action("Consultar avisos remotos") { checkRemoteNotices() })
        root.addView(heading("Recursos desta versão"))
        root.addView(info("• Teclado QWERTY, números e símbolos."))
        root.addView(info("• Acentos do português brasileiro e painel de emojis."))
        root.addView(info("• Shift, apagar palavra, ditado e Enter inteligente."))
        root.addView(info("• Feedback tátil e sonoro nas teclas."))
        root.addView(heading("Grok — ditado inteligente"))
        root.addView(info(if (GrokApiClient.hasKey(this)) {
            "Chave Grok configurada e protegida neste aparelho. O ditado por voz pode usar o reconhecimento de fala da xAI."
        } else {
            "Configure sua chave de API da xAI para ativar o reconhecimento de fala Grok no ditado do teclado."
        }))
        root.addView(action("Configurar Grok e chave de API") { showGrokSettings() })
        root.addView(info("A API é cobrada conforme o uso. O áudio do ditado será enviado à xAI para transcrição quando você acionar o microfone."))
        setContentView(ScrollView(this).apply { isFillViewport = true; addView(root) })
    }

    private fun showGrokSettings() {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(8), dp(22), dp(8))
        }
        val intro = info("1. Obtenha sua chave no Console oficial da xAI.\\n2. Cole a chave no campo protegido abaixo.\\n3. Teste a conexão. Se funcionar, a chave será salva e o ditado Grok ficará disponível.")
        layout.addView(intro)
        val openConsole = action("1 — Obter chave de API na xAI") {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://console.x.ai/team/default/api-keys")))
        }
        openConsole.contentDescription = "Abrir o Console oficial da xAI para criar ou consultar uma chave de API"
        layout.addView(openConsole, LinearLayout.LayoutParams(-1, -2))
        val fieldLabel = TextView(this).apply {
            text = "2 — Sua chave de API"
            textSize = 16f
            setTextColor(0xFFE2EAF4.toInt())
            setPadding(0, dp(16), 0, dp(6))
        }
        val keyInput = EditText(this).apply {
            id = android.view.View.generateViewId()
            hint = if (GrokApiClient.hasKey(this@KeyboardSettingsActivity)) {
                "Já existe uma chave salva. Cole outra para substituir."
            } else "Cole aqui sua chave xAI (xai-...)"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            singleLine = true
            textSize = 16f
            contentDescription = "Campo protegido para inserir ou substituir sua chave de API Grok"
            setTextColor(0xFFFFFFFF.toInt())
            setHintTextColor(0xFF9BAFC4.toInt())
        }
        fieldLabel.labelFor = keyInput.id
        layout.addView(fieldLabel)
        layout.addView(keyInput, LinearLayout.LayoutParams(-1, -2))
        layout.addView(info("A chave fica cifrada no armazenamento do Android Keystore. Ela não aparece na tela depois de salva."))
        val test = action("3 — Testar conexão e ativar Grok") {}
        test.contentDescription = "Testar a chave com a API Grok e salvar com segurança se a conexão funcionar"
        layout.addView(test, LinearLayout.LayoutParams(-1, -2))
        val testSaved = action("Testar chave já salva") {}
        testSaved.contentDescription = "Testar a chave Grok que já está salva neste aparelho"
        testSaved.visibility = if (GrokApiClient.hasKey(this)) android.view.View.VISIBLE else android.view.View.GONE
        layout.addView(testSaved, LinearLayout.LayoutParams(-1, -2))
        val clear = action("Remover chave salva") {}
        clear.contentDescription = "Apagar a chave Grok salva e desativar o ditado Grok"
        clear.visibility = if (GrokApiClient.hasKey(this)) android.view.View.VISIBLE else android.view.View.GONE
        layout.addView(clear, LinearLayout.LayoutParams(-1, -2))
        val dialog = AlertDialog.Builder(this)
            .setTitle("Conectar RT Keyboard ao Grok")
            .setView(layout)
            .setNegativeButton("Fechar", null)
            .create()
        test.setOnClickListener {
            val candidate = keyInput.text?.toString()?.trim().orEmpty()
            if (candidate.isBlank()) {
                keyInput.error = "Cole sua chave de API ou use a opção de testar a chave salva."
                keyInput.requestFocus()
                return@setOnClickListener
            }
            test.isEnabled = false
            test.text = "Testando conexão…"
            io.execute {
                try {
                    val result = GrokApiClient.testConnection(candidate)
                    GrokApiClient.saveKey(this, candidate)
                    runOnUiThread {
                        dialog.dismiss()
                        showMessage("Grok conectado!", "$result\\n\\nA chave foi salva com proteção do Android Keystore. O ditado por voz agora pode usar a transcrição da xAI.")
                        recreate()
                    }
                } catch (error: Exception) {
                    runOnUiThread {
                        test.isEnabled = true
                        test.text = "3 — Testar conexão e ativar Grok"
                        showMessage("Não foi possível conectar", error.message ?: "Confira a chave e tente novamente.")
                    }
                }
            }
        }
        testSaved.setOnClickListener {
            testSaved.isEnabled = false
            testSaved.text = "Testando chave salva…"
            io.execute {
                try {
                    val result = GrokApiClient.testSavedConnection(this)
                    runOnUiThread {
                        dialog.dismiss()
                        showMessage("Grok conectado!", "$result\\n\\nO ditado por voz está autorizado a usar a chave salva.")
                    }
                } catch (error: Exception) {
                    runOnUiThread {
                        testSaved.isEnabled = true
                        testSaved.text = "Testar chave já salva"
                        showMessage("Falha no teste", error.message ?: "Não foi possível validar a chave salva.")
                    }
                }
            }
        }
        clear.setOnClickListener {
            GrokApiClient.clearKey(this)
            dialog.dismiss()
            showMessage("Chave removida", "A chave foi apagada do armazenamento protegido. O ditado Grok está desativado.")
            recreate()
        }
        dialog.show()
    }

    private fun showCodexAuthorizationSetup() {
        val current = OpenAICodexAuth.status(this)
        val connected = current != null
        val message = if (connected) {
            "Sua conta está conectada.\\n\\n$current\\n\\nAs credenciais ficam protegidas pelo Android Keystore."
        } else {
            "Conecte sua conta ChatGPT em poucos passos.\\n\\n1. Toque em Continuar.\\n2. Entre na sua conta no navegador.\\n3. Aprove a solicitação.\\n4. O navegador retorna ao RT Keyboard para concluir a conexão.\\n\\nNão pedimos sua senha dentro do aplicativo nem uma chave de API."
        }
        val builder = AlertDialog.Builder(this)
            .setTitle(if (connected) "ChatGPT conectado" else "Conectar ao ChatGPT")
            .setMessage(message)
            .setPositiveButton(if (connected) "Conectar outra conta" else "Continuar") { _, _ ->
                startCodexAuthorization()
            }
            .setNegativeButton("Fechar", null)
            .setNeutralButton("Como funciona") { _, _ ->
                showMessage(
                    "Conexão protegida",
                    "O RT Keyboard abre o navegador oficial da OpenAI. Depois da aprovação, recebe um retorno local protegido por state e PKCE, valida a identidade e as permissões e guarda os tokens criptografados pelo Android Keystore.\\n\\nA conexão da conta e o runtime que executa tarefas Codex são componentes diferentes."
                )
            }
        if (connected) {
            builder.setNeutralButton("Desconectar") { _, _ ->
                OpenAICodexAuth.disconnect(this)
                showMessage("Conta desconectada", "As credenciais locais foram removidas. O cadastro seguro será mantido para facilitar uma nova conexão.")
            }
        }
        builder.show()
    }

    private fun chooseKeyboardLayout() {
        val labels = arrayOf("QWERTY — padrão", "AZERTY — francês", "QWERTZ — alemão", "Dvorak — alternativo")
        val values = arrayOf("QWERTY", "AZERTY", "QWERTZ", "DVORAK")
        val prefs = getSharedPreferences("rt_keyboard_settings", MODE_PRIVATE)
        val selected = values.indexOf(prefs.getString("keyboard_layout", "QWERTY")).coerceAtLeast(0)
        AlertDialog.Builder(this)
            .setTitle("Disposição das teclas")
            .setSingleChoiceItems(labels, selected) { dialog, which ->
                prefs.edit().putString("keyboard_layout", values[which]).apply()
                dialog.dismiss()
                showMessage("Disposição salva", "A disposição ${labels[which]} será usada quando o teclado for aberto novamente.")
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun chooseKeySize() {
        val labels = arrayOf("Compacto", "Normal", "Ampliado")
        val prefs = getSharedPreferences("rt_keyboard_settings", MODE_PRIVATE)
        val selected = prefs.getInt("key_size", 1).coerceIn(0, 2)
        AlertDialog.Builder(this)
            .setTitle("Tamanho das teclas")
            .setSingleChoiceItems(labels, selected) { dialog, which ->
                prefs.edit().putInt("key_size", which).apply()
                dialog.dismiss()
                showMessage("Tamanho salvo", "O tamanho ${labels[which].lowercase()} será aplicado quando o teclado for aberto novamente.")
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun startCodexAuthorization() {
        Toast.makeText(this, "Preparando conexão segura. O navegador retornará ao RT Keyboard…", Toast.LENGTH_LONG).show()
        io.execute {
            try {
                val result = OpenAICodexAuth.authorize(this) { authorizationUrl ->
                    runOnUiThread {
                        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(authorizationUrl)))
                    }
                }
                runOnUiThread {
                    showMessage(
                        "Conta ChatGPT conectada",
                        "Conta: ${result.email}\nPermissão de uso do plano: concedida.\n\nA autorização foi validada e salva com proteção do Android Keystore. O mecanismo Codex ainda precisa do runtime Android para executar tarefas."
                    )
                }
            } catch (error: Exception) {
                runOnUiThread {
                    showMessage(
                        "Não foi possível conectar",
                        error.message ?: "A autorização não foi concluída. Tente novamente."
                    )
                }
            }
        }
    }

    private fun checkRemoteNotices() {
        Toast.makeText(this, "Consultando avisos remotos…", Toast.LENGTH_SHORT).show()
        io.execute {
            try {
                val connection = (URL(NOTICES_URL).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 12000
                    readTimeout = 12000
                    requestMethod = "GET"
                    setRequestProperty("Accept", "application/json")
                    setRequestProperty("Cache-Control", "no-cache")
                }
                val data = connection.inputStream.bufferedReader().use { it.readText() }
                connection.disconnect()
                val json = JSONObject(data)
                if (json.optString("appId") != packageName) {
                    throw IllegalStateException("Manifesto de avisos pertence a outro aplicativo.")
                }
                val notices = json.optJSONArray("notices")
                var selected: JSONObject? = null
                if (notices != null) {
                    for (i in 0 until notices.length()) {
                        val notice = notices.optJSONObject(i) ?: continue
                        if (notice.optBoolean("active", false)) {
                            selected = notice
                            break
                        }
                    }
                }
                runOnUiThread {
                    val notice = selected
                    if (notice == null) {
                        showMessage("Avisos remotos funcionando", "Conexão concluída. Não há avisos ativos no momento.")
                    } else {
                        showMessage(
                            notice.optString("title", "Aviso remoto"),
                            notice.optString("message", "O aviso remoto chegou ao RT Keyboard.")
                        )
                    }
                }
            } catch (error: Exception) {
                runOnUiThread {
                    showMessage("Falha nos avisos remotos", "Não foi possível consultar o servidor de avisos. Verifique a conexão e tente novamente.")
                }
            }
        }
    }

    private fun checkUpdates() {
        Toast.makeText(this, "Consultando o manifesto de atualizações…", Toast.LENGTH_SHORT).show()
        io.execute {
            try {
                val connection = (URL(MANIFEST_URL).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 12000
                    readTimeout = 12000
                    requestMethod = "GET"
                    setRequestProperty("Accept", "application/json")
                    setRequestProperty("Cache-Control", "no-cache")
                }
                val data = connection.inputStream.bufferedReader().use { it.readText() }
                connection.disconnect()
                val json = JSONObject(data)
                val appId = json.getString("appId")
                val remoteCode = json.getLong("versionCode")
                val remoteName = json.getString("versionName")
                val download = json.getString("downloadUrl")
                val notes = json.optString("changelog", "Nova versão disponível.")
                runOnUiThread {
                    if (appId != packageName) {
                        showMessage("Manifesto inválido", "O manifesto recebido não pertence a este aplicativo.")
                    } else if (remoteCode > BuildConfig.VERSION_CODE) {
                        AlertDialog.Builder(this)
                            .setTitle("RT Keyboard $remoteName disponível")
                            .setMessage("$notes\n\nSua versão: ${BuildConfig.VERSION_NAME}. Nova versão: $remoteName.")
                            .setPositiveButton("Baixar atualização") { _, _ ->
                                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(download)))
                            }
                            .setNegativeButton("Mais tarde", null)
                            .show()
                    } else {
                        showMessage("Você está atualizado", "O RT Keyboard ${BuildConfig.VERSION_NAME} já é a versão mais recente.")
                    }
                }
            } catch (error: Exception) {
                runOnUiThread {
                    showMessage("Não foi possível verificar", "Confira sua conexão com a internet e tente novamente.")
                }
            }
        }
    }

    private fun showMessage(title: String, message: String) {
        AlertDialog.Builder(this).setTitle(title).setMessage(message)
            .setPositiveButton("Entendi", null).show()
    }

    private fun heading(value: String) = TextView(this).apply {
        text = value
        textSize = 19f
        setTextColor(0xFF8FC5FF.toInt())
        setPadding(0, dp(22), 0, dp(8))
        ViewCompat.setAccessibilityHeading(this, true)
    }

    private fun info(value: String) = TextView(this).apply {
        text = value
        textSize = 16f
        setTextColor(0xFFE2EAF4.toInt())
        setPadding(0, dp(7), 0, dp(7))
    }

    private fun requestMicrophone() {
        if (Build.VERSION.SDK_INT >= 23 &&
            checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 41)
        } else Toast.makeText(this, "Permissão de microfone já concedida.", Toast.LENGTH_SHORT).show()
    }

    private fun action(label: String, run: () -> Unit) = Button(this).apply {
        text = label
        textSize = 16f
        isAllCaps = false
        contentDescription = label
        ViewCompat.replaceAccessibilityAction(
            this,
            AccessibilityNodeInfoCompat.AccessibilityActionCompat.ACTION_CLICK,
            label,
            null
        )
        setOnClickListener { run() }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.data?.scheme == "rtkeyboard" && intent.data?.host == "oauth") {
            Toast.makeText(this, "Retorno recebido. Finalizando a conexão com a OpenAI…", Toast.LENGTH_LONG).show()
        }
    }

    override fun onDestroy() {
        io.shutdownNow()
        super.onDestroy()
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    companion object {
        private const val MANIFEST_URL =
            "https://raw.githubusercontent.com/constancio008-png/inicio-acessivel-android/main/updates/rt-keyboard-latest.json"
        private const val NOTICES_URL =
            "https://raw.githubusercontent.com/constancio008-png/inicio-acessivel-android/main/updates/rt-keyboard-notices.json"
    }
}
