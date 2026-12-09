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
        root.addView(action("Baixar APK diretamente pelo GitHub") { downloadLatestFromGithub() })
        root.addView(action("Consultar avisos remotos") { checkRemoteNotices() })
        root.addView(heading("Recursos desta versão"))
        root.addView(info("• Teclado QWERTY, números e símbolos."))
        root.addView(info("• Acentos do português brasileiro e painel de emojis."))
        root.addView(info("• Shift, apagar palavra, ditado e Enter inteligente."))
        root.addView(info("• Feedback tátil e sonoro nas teclas."))
        root.addView(heading("RT TTS — mecanismo de voz"))
        root.addView(info("Mecanismo de síntese de fala com vozes Grok, controles expressivos e interpretação contextual opcional."))
        root.addView(action("Abrir configurações do RT TTS") { startActivity(Intent(this, RTTTSSettingsActivity::class.java)) })
        root.addView(action("Selecionar RT TTS no Android") { openAndroidTtsSettings() })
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


    private fun openAndroidTtsSettings() {
        val ttsSettings = Intent("com.android.settings.TTS_SETTINGS")
        if (ttsSettings.resolveActivity(packageManager) != null) {
            startActivity(ttsSettings)
        } else {
            startActivity(Intent(Settings.ACTION_SETTINGS))
        }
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

    private data class UpdateCandidate(
        val versionName: String,
        val versionCode: Long,
        val downloadUrl: String,
        val changelog: String,
        val source: String
    )

    private fun compareVersions(first: String, second: String): Int {
        fun parts(value: String) = value.split(".").map { it.toIntOrNull() ?: 0 }
        val a = parts(first)
        val b = parts(second)
        for (index in 0 until maxOf(a.size, b.size)) {
            val left = a.getOrElse(index) { 0 }
            val right = b.getOrElse(index) { 0 }
            if (left != right) return left.compareTo(right)
        }
        return 0
    }

    private fun readRemoteJson(url: String, githubApi: Boolean = false): String {
        val separator = if (url.contains("?")) "&" else "?"
        val freshUrl = "$url${separator}cache_bust=${System.currentTimeMillis()}"
        val connection = (URL(freshUrl).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15000
            readTimeout = 20000
            requestMethod = "GET"
            useCaches = false
            setRequestProperty("Accept", if (githubApi) "application/vnd.github+json" else "application/json")
            setRequestProperty("Cache-Control", "no-cache, no-store, max-age=0")
            setRequestProperty("Pragma", "no-cache")
            setRequestProperty("User-Agent", "RT-Keyboard-Android")
        }
        try {
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (status !in 200..299) throw IllegalStateException("Servidor respondeu HTTP $status.")
            return body
        } finally {
            connection.disconnect()
        }
    }

    private fun fetchLatestGithubRelease(): UpdateCandidate? {
        val body = readRemoteJson(
            "https://api.github.com/repos/constancio008-png/inicio-acessivel-android/releases?per_page=30",
            githubApi = true
        )
        val releases = org.json.JSONArray(body)
        for (index in 0 until releases.length()) {
            val release = releases.optJSONObject(index) ?: continue
            if (release.optBoolean("draft", false)) continue
            val name = release.optString("name")
            val version = Regex("""RT Keyboard v([0-9]+(?:\.[0-9]+){1,3})""", RegexOption.IGNORE_CASE)
                .find(name)?.groupValues?.getOrNull(1) ?: continue
            val assets = release.optJSONArray("assets") ?: continue
            var apkUrl: String? = null
            for (assetIndex in 0 until assets.length()) {
                val asset = assets.optJSONObject(assetIndex) ?: continue
                if (asset.optString("name") == "RT-Keyboard.apk") {
                    apkUrl = asset.optString("browser_download_url")
                        .takeIf { it.startsWith("https://github.com/") }
                    break
                }
            }
            if (apkUrl != null) {
                return UpdateCandidate(
                    versionName = version,
                    versionCode = -1,
                    downloadUrl = apkUrl,
                    changelog = release.optString("body", "Nova versão publicada no GitHub."),
                    source = "GitHub Releases"
                )
            }
        }
        return null
    }

    private fun checkUpdates() {
        Toast.makeText(this, "Verificando atualizações no GitHub…", Toast.LENGTH_SHORT).show()
        io.execute {
            var manifestCandidate: UpdateCandidate? = null
            var manifestError: String? = null
            var githubCandidate: UpdateCandidate? = null
            var githubError: String? = null

            try {
                val json = JSONObject(readRemoteJson(MANIFEST_URL))
                if (json.optString("appId") != packageName) {
                    throw IllegalStateException("O manifesto recebido pertence a outro aplicativo.")
                }
                val url = json.getString("downloadUrl")
                if (!url.startsWith("https://github.com/") || !url.endsWith("/RT-Keyboard.apk")) {
                    throw IllegalStateException("O endereço de download do manifesto não é confiável.")
                }
                manifestCandidate = UpdateCandidate(
                    versionName = json.getString("versionName"),
                    versionCode = json.getLong("versionCode"),
                    downloadUrl = url,
                    changelog = json.optString("changelog", "Nova versão disponível."),
                    source = "manifesto remoto"
                )
            } catch (error: Exception) {
                manifestError = error.message ?: "Falha ao ler o manifesto."
            }

            try {
                githubCandidate = fetchLatestGithubRelease()
            } catch (error: Exception) {
                githubError = error.message ?: "Falha ao consultar GitHub Releases."
            }

            val candidates = listOfNotNull(manifestCandidate, githubCandidate)
            val newest = candidates.maxWithOrNull { left, right ->
                val byName = compareVersions(left.versionName, right.versionName)
                if (byName != 0) byName else left.versionCode.compareTo(right.versionCode)
            }

            runOnUiThread {
                if (newest == null) {
                    showMessage(
                        "Não foi possível verificar",
                        "Não consegui consultar o manifesto nem as publicações do GitHub.\n\n" +
                            "Manifesto: ${manifestError ?: "sem resposta"}.\n" +
                            "GitHub Releases: ${githubError ?: "sem resposta"}."
                    )
                    return@runOnUiThread
                }

                val newerByCode = newest.versionCode > BuildConfig.VERSION_CODE
                val newerByName = compareVersions(newest.versionName, BuildConfig.VERSION_NAME) > 0
                if (newerByCode || newerByName) {
                    AlertDialog.Builder(this)
                        .setTitle("RT Keyboard ${newest.versionName} disponível")
                        .setMessage(
                            "${newest.changelog}\n\n" +
                                "Instalada: ${BuildConfig.VERSION_NAME} (código ${BuildConfig.VERSION_CODE}).\n" +
                                "Disponível: ${newest.versionName}.\n" +
                                "Fonte: ${newest.source}."
                        )
                        .setPositiveButton("Baixar APK pelo GitHub") { _, _ ->
                            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(newest.downloadUrl)))
                        }
                        .setNegativeButton("Mais tarde", null)
                        .show()
                } else {
                    val githubStatus = githubCandidate?.let { "GitHub Releases: ${it.versionName}." }
                        ?: "GitHub Releases indisponível nesta consulta."
                    showMessage(
                        "Verificação concluída",
                        "Versão instalada: ${BuildConfig.VERSION_NAME} (código ${BuildConfig.VERSION_CODE}).\n" +
                            "Manifesto: ${manifestCandidate?.versionName ?: "indisponível"}.\n" +
                            "$githubStatus\n\n" +
                            "Não foi encontrada uma versão mais recente."
                    )
                }
            }
        }
    }

    private fun downloadLatestFromGithub() {
        Toast.makeText(this, "Localizando o APK mais recente no GitHub…", Toast.LENGTH_SHORT).show()
        io.execute {
            try {
                val release = fetchLatestGithubRelease()
                    ?: throw IllegalStateException("Nenhuma publicação do RT Keyboard com APK foi encontrada.")
                runOnUiThread {
                    AlertDialog.Builder(this)
                        .setTitle("RT Keyboard ${release.versionName}")
                        .setMessage("Abrir o download oficial do APK no GitHub?\n\nA versão instalada é ${BuildConfig.VERSION_NAME}.")
                        .setPositiveButton("Abrir download") { _, _ ->
                            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(release.downloadUrl)))
                        }
                        .setNegativeButton("Cancelar", null)
                        .show()
                }
            } catch (error: Exception) {
                runOnUiThread {
                    showMessage("Download indisponível", error.message ?: "Não foi possível localizar o APK no GitHub.")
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
