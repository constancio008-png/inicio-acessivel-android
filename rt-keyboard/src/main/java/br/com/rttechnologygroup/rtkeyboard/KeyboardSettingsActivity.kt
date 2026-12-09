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
            setPadding(28, 32, 28, 32)
            gravity = Gravity.CENTER_VERTICAL
        }
        root.addView(TextView(this).apply {
            text = "RT Keyboard"
            textSize = 28f
            contentDescription = "RT Keyboard, teclado acessível da RT Technology Group"
        })
        root.addView(TextView(this).apply {
            text = "Ative o teclado nas configurações de métodos de entrada do Android. Para usar o ditado por voz, autorize o microfone."
            textSize = 18f
            setPadding(0, 20, 0, 24)
        })
        root.addView(actionButton("Ativar RT Keyboard") {
            startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
        })
        root.addView(actionButton("Escolher teclado padrão") {
            (getSystemService(INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager)
                .showInputMethodPicker()
        })
        root.addView(actionButton("Autorizar microfone") { requestMicrophone() })
        setContentView(root)
    }

    private fun requestMicrophone() {
        if (Build.VERSION.SDK_INT >= 23 &&
            checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 41)
        } else {
            Toast.makeText(this, "Permissão de microfone já concedida.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun actionButton(label: String, action: () -> Unit) =
        Button(this).apply {
            text = label
            textSize = 17f
            contentDescription = label
            setOnClickListener { action() }
        }
}
