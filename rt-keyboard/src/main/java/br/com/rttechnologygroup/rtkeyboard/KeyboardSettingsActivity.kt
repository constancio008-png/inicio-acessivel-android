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
        root.addView(heading("RT Connect — ChatGPT"))
        root.addView(info("Conecte sua conta ChatGPT pelo navegador, sem precisar de domínio próprio ou chave de API. A autorização usa callback local protegido por PKCE. O runtime de execução Codex para Android continua em etapa separada de validação."))
        root.addView(action("Configurar conexão OpenAI Codex") { showCodexAuthorizationSetup() })
        setContentView(ScrollView(this).apply { isFillViewport = true; addView(root) })
    }

    private fun showCodexAuthorizationSetup() {
        val current = OpenAICodexAuth.status(this)
        val message = current?.let { "Conta conectada:\n$it\n\nAs credenciais ficam protegidas pelo Android Keystore. A execução do Codex app-server no Android ainda está sendo validada." }
            ?: "Nenhuma conta ChatGPT conectada. Toque em Continuar com ChatGPT para abrir o navegador e autorizar o RT Keyboard. Não é necessário domínio próprio, senha no aplicativo ou chave de API."
        val dialog = AlertDialog.Builder(this)
            .setTitle("RT Connect — OpenAI Codex")
            .setMessage(message)
            .setPositiveButton(if (current == null) "Continuar com ChatGPT" else "Conectar outra conta") { _, _ ->
                startCodexAuthorization()
            }
            .setNegativeButton("Fechar", null)
        if (current != null) {
            dialog.setNeutralButton("Desconectar") { _, _ ->
                OpenAICodexAuth.disconnect(this)
                showMessage("Conta desconectada", "As credenciais locais foram removidas.")
            }
        }
        dialog.show()
    }

    private fun startCodexAuthorization() {
        Toast.makeText(this, "Preparando autorização segura…", Toast.LENGTH_LONG).show()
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
