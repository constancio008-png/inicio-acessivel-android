package br.com.rttechnologygroup.rtkeyboard

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class KeyboardSettingsActivity : Activity() {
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
        root.addView(heading("Primeiros passos"))
        root.addView(action("Ativar RT Keyboard") {
            startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
        })
        root.addView(action("Escolher RT Keyboard como padrão") {
            (getSystemService(INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager)
                .showInputMethodPicker()
        })
        root.addView(action("Autorizar microfone para ditado") { requestMicrophone() })
        root.addView(heading("Recursos desta versão"))
        root.addView(info("• Teclado QWERTY, números e símbolos."))
        root.addView(info("• Acentos do português brasileiro e painel de emojis."))
        root.addView(info("• Shift, apagar palavra, ditado e Enter inteligente."))
        root.addView(info("• Feedback tátil e sonoro nas teclas."))
        root.addView(heading("RT Connect — ChatGPT"))
        root.addView(info("A conexão oficial com a conta ChatGPT está em desenvolvimento. A meta é permitir autorização pelo navegador e uso do plano elegível, sem pedir uma chave de API."))
        root.addView(info("A função só será ativada depois de validar o fluxo oficial, o armazenamento seguro e a permissão de uso do plano."))
        setContentView(root)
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

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
}
