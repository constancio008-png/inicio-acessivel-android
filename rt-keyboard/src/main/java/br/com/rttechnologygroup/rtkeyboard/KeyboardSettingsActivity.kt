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
        root.addView(heading("Groq — ditado inteligente"))
        root.addView(info(if (GroqApiClient.hasKey(this)) {
            "Chave Groq configurada e protegida neste aparelho. O ditado por voz pode usar o reconhecimento de fala da Groq Cloud."
        } else {
            "Configure sua chave de API da Groq Cloud para ativar o reconhecimento de fala Groq no ditado do teclado."
        }))
        root.addView(action("Configurar Groq e chave de API") { showGroqSettings() })
        root.addView(info("A API é cobrada conforme o uso. O áudio do ditado será enviado à Groq Cloud para transcrição quando você acionar o microfone."))
        setContentView(ScrollView(this).apply { isFillViewport = true; addView(root) })
    }

    private fun showGroqSettings() {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(8), dp(22), dp(8))
        }
        val intro = info("1. Obtenha sua chave no Console oficial da Groq Cloud.\\n2. Cole a chave no campo protegido abaixo.\\n3. Teste a conexão. Se funcionar, a chave será salva e o ditado Groq ficará disponível.")
        layout.addView(intro)
        val openConsole = action("1 — Obter chave de API na Groq Cloud") {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://console.groq.com/keys")))
        }
        openConsole.contentDescription = "Abrir o Console oficial da Groq Cloud para criar ou consultar uma chave de API"
        ViewCompat.replaceAccessibilityAction(openConsole, AccessibilityNodeInfoCompat.AccessibilityActionCompat.ACTION_CLICK, openConsole.contentDescription, null)
        layout.addView(openConsole, LinearLayout.LayoutParams(-1, -2))
        val fieldLabel = TextView(this).apply {
            text = "2 — Sua chave de API"
            textSize = 16f
            setTextColor(0xFFE2EAF4.toInt())
            setPadding(0, dp(16), 0, dp(6))
        }
        val keyInput = EditText(this).apply {
            id = android.view.View.generateViewId()
            hint = if (GroqApiClient.hasKey(this@KeyboardSettingsActivity)) {
                "Já existe uma chave salva. Cole outra para substituir."
            } else "Cole aqui sua chave Groq Cloud (gsk_...)"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            setSingleLine(true)
            textSize = 16f
            contentDescription = "Campo protegido para inserir ou substituir sua chave de API Groq"
            setTextColor(0xFFFFFFFF.toInt())
            setHintTextColor(0xFF9BAFC4.toInt())
        }
        fieldLabel.labelFor = keyInput.id
        layout.addView(fieldLabel)
        layout.addView(keyInput, LinearLayout.LayoutParams(-1, -2))
        layout.addView(info("A chave fica cifrada no Android Keystore e não aparece na tela depois de salva. O teste consulta a lista de modelos para validar a chave, sem solicitar uma geração de texto. Em aparelhos comprometidos, nenhuma chave guardada localmente é totalmente invulnerável; prefira uma chave dedicada e acompanhe seus limites na Groq Cloud."))
        val test = action("3 — Testar conexão e ativar Groq") {}
        test.contentDescription = "Testar a chave com a API Groq e salvar com segurança se a conexão funcionar"
        ViewCompat.replaceAccessibilityAction(test, AccessibilityNodeInfoCompat.AccessibilityActionCompat.ACTION_CLICK, test.contentDescription, null)
        layout.addView(test, LinearLayout.LayoutParams(-1, -2))
        val testSaved = action("Testar chave já salva") {}
        testSaved.contentDescription = "Testar a chave Groq que já está salva neste aparelho"
        ViewCompat.replaceAccessibilityAction(testSaved, AccessibilityNodeInfoCompat.AccessibilityActionCompat.ACTION_CLICK, testSaved.contentDescription, null)
        testSaved.visibility = if (GroqApiClient.hasKey(this)) android.view.View.VISIBLE else android.view.View.GONE
        layout.addView(testSaved, LinearLayout.LayoutParams(-1, -2))
        val clear = action("Remover chave salva") {}
        clear.contentDescription = "Apagar a chave Groq salva e desativar o ditado Groq"
        ViewCompat.replaceAccessibilityAction(clear, AccessibilityNodeInfoCompat.AccessibilityActionCompat.ACTION_CLICK, clear.contentDescription, null)
        clear.visibility = if (GroqApiClient.hasKey(this)) android.view.View.VISIBLE else android.view.View.GONE
        layout.addView(clear, LinearLayout.LayoutParams(-1, -2))
        val dialog = AlertDialog.Builder(this)
            .setTitle("Conectar RT Keyboard ao Groq")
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
                    val result = GroqApiClient.testConnection(candidate)
                    GroqApiClient.saveKey(this, candidate)
                    runOnUiThread {
                        dialog.dismiss()
                        AlertDialog.Builder(this@KeyboardSettingsActivity)
                            .setTitle("Groq conectado!")
                            .setMessage("$result\\n\\nA chave foi salva com proteção do Android Keystore. O ditado por voz agora pode usar a transcrição da Groq Cloud.")
                            .setPositiveButton("Entendi") { _, _ -> recreate() }
                            .show()
                    }
                } catch (error: Exception) {
                    runOnUiThread {
                        test.isEnabled = true
                        test.text = "3 — Testar conexão e ativar Groq"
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
                    val result = GroqApiClient.testSavedConnection(this)
                    runOnUiThread {
                        dialog.dismiss()
                        showMessage("Groq conectado!", "$result\\n\\nO ditado por voz está autorizado a usar a chave salva.")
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
            GroqApiClient.clearKey(this)
            dialog.dismiss()
            AlertDialog.Builder(this@KeyboardSettingsActivity)
                .setTitle("Chave removida")
                .setMessage("A chave foi apagada do armazenamento protegido. O ditado Groq está desativado.")
                .setPositiveButton("Entendi") { _, _ -> recreate() }
                .show()
        }
        dialog.show()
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
