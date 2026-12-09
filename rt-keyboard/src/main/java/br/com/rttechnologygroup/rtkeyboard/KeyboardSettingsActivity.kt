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
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Switch
import android.widget.SeekBar
import android.widget.ScrollView
import android.widget.Toast
import androidx.core.view.ViewCompat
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
        root.addView(heading("RT Connect — sua conta ChatGPT"))
        root.addView(info(OpenAICodexAuth.status(this)?.let { "Conexão salva e protegida neste aparelho.\\n$it" }
            ?: "Conecte sua conta ChatGPT com segurança. O navegador retorna automaticamente para o RT Keyboard quando a autorização termina."))
        root.addView(action("Gerenciar conexão ChatGPT") { showCodexAuthorizationSetup() })
        root.addView(info("A autorização da conta está implementada. O mecanismo Codex para executar tarefas ainda depende da integração do runtime Android; conectar a conta, por si só, não significa que esse runtime já esteja disponível."))
        setContentView(ScrollView(this).apply { isFillViewport = true; addView(root) })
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
