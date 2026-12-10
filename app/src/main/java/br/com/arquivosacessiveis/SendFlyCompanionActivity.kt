package br.com.arquivosacessiveis

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

/** Tela companheira do SendFly: integração informativa, sem incorporar ou modificar o leitor externo. */
class SendFlyCompanionActivity : Activity() {
    private lateinit var status: TextView
    private lateinit var primaryAction: Button
    private val packageNameSandFly = "io.github.aaron_gh.sandfly"
    private val green = Color.rgb(9, 54, 40)
    private val green2 = Color.rgb(24, 91, 65)
    private val gold = Color.rgb(179, 128, 39)
    private val ink = Color.rgb(28, 48, 39)
    private val muted = Color.rgb(91, 108, 96)
    private val pageBackground = Color.rgb(244, 247, 242)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = green
        window.navigationBarColor = green
        buildScreen()
    }

    override fun onResume() {
        super.onResume()
        if (::status.isInitialized) refreshInstallationState()
    }

    private fun buildScreen() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(pageBackground)
        }
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            contentDescription = "Tela companheira do SendFly. Deslize para conhecer o leitor e suas opções."
        }
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(16), dp(18), dp(20))
        }

        page.addView(label("ANDROID SPACE  /  COMPANHEIROS", 12, gold, true))
        page.addView(label("SendFly", 31, green, true).apply {
            setPadding(0, dp(5), 0, dp(3))
            if (android.os.Build.VERSION.SDK_INT >= 28) isAccessibilityHeading = true
        })
        page.addView(label("Um leitor de telas parceiro, integrado ao seu espaço.", 16, muted).apply {
            setPadding(0, 0, 0, dp(16))
        })

        val hero = card()
        hero.addView(label("♿  ACESSIBILIDADE EM PRIMEIRO LUGAR", 12, gold, true))
        hero.addView(label("Conheça o SendFly", 21, green, true).apply { setPadding(0, dp(5), 0, dp(5)) })
        hero.addView(label("O SendFly é um leitor de telas independente e de código aberto. O Android Space oferece este espaço companheiro para facilitar o acesso às informações, ao projeto original e às configurações do Android.", 15, ink))
        page.addView(hero, bottom(13))

        val stateCard = card()
        stateCard.addView(label("Estado neste aparelho", 19, green, true))
        status = label("Verificando se o SendFly está instalado...", 15, muted, true)
        status.setPadding(0, dp(7), 0, dp(10))
        status.contentDescription = status.text.toString()
        stateCard.addView(status)
        primaryAction = actionButton("Verificar instalação", "Atualizar o estado de instalação do SendFly") { refreshInstallationState() }
        stateCard.addView(primaryAction, bottom(8))
        stateCard.addView(actionButton("Abrir configurações de acessibilidade", "Abrir as configurações do Android para localizar e configurar serviços de acessibilidade") {
            try { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
            catch (_: Exception) { announce("Não foi possível abrir as configurações de acessibilidade.") }
        })
        page.addView(stateCard, bottom(13))

        val companionCard = card()
        companionCard.addView(label("Seu companheiro no Android Space", 19, green, true))
        companionCard.addView(label("O que você pode fazer por aqui", 14, gold, true).apply { setPadding(0, dp(7), 0, dp(4)) })
        listItem(companionCard, "Consultar se o SendFly está instalado no aparelho.")
        listItem(companionCard, "Abrir o aplicativo, quando ele disponibilizar uma tela de início.")
        listItem(companionCard, "Ir diretamente às configurações de acessibilidade do Android.")
        listItem(companionCard, "Visitar o projeto original e obter a versão oficial.")
        page.addView(companionCard, bottom(13))

        val infoCard = card()
        infoCard.addView(label("Uma informação importante", 19, green, true))
        infoCard.addView(label("O SendFly é instalado e atualizado pelo próprio projeto. O Android Space não incorpora, altera nem assina o APK dele. São aplicativos separados, cada um com sua própria instalação e serviço de acessibilidade.", 14, ink).apply {
            setPadding(0, dp(6), 0, dp(9))
        })
        infoCard.addView(label("Se você já utiliza outro leitor de telas, confira as opções de serviço ativo antes de habilitar mais um. Duas vozes lendo a mesma tela podem atrapalhar a navegação.", 14, muted))
        infoCard.addView(label("Dica de instalação: no Android 13 ou superior, o sistema pode bloquear a ativação de um serviço de acessibilidade instalado por navegador ou gerenciador de arquivos. Se isso acontecer, abra as informações do SendFly nas configurações do Android, entre no menu Mais e permita as configurações restritas.", 14, ink).apply {
            setPadding(0, dp(10), 0, 0)
        })
        page.addView(infoCard, bottom(13))

        val linksCard = card()
        linksCard.addView(label("Projeto e downloads oficiais", 19, green, true))
        linksCard.addView(actionButton("Abrir projeto no GitHub", "Visitar o repositório oficial do SendFly") {
            openUrl("https://github.com/aaron-gh/SandFly")
        }, bottom(7))
        linksCard.addView(actionButton("Baixar APK oficial", "Abrir o download da versão oficial publicada pelo projeto SendFly") {
            openUrl("https://github.com/aaron-gh/SandFly/releases/latest/download/sandfly.apk")
        })
        page.addView(linksCard, bottom(13))

        page.addView(actionButton("Voltar ao Android Space", "Fechar esta tela e retornar ao Android Space") { finish() })
        scroll.addView(page)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
        refreshInstallationState()
    }

    private fun card() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(15), dp(14), dp(15), dp(14))
        background = rounded(Color.WHITE, 19, Color.rgb(222, 231, 222))
    }

    private fun label(value: String, size: Int, color: Int, bold: Boolean = false) = TextView(this).apply {
        text = value
        textSize = size.toFloat()
        setTextColor(color)
        if (bold) setTypeface(null, Typeface.BOLD)
        setPadding(0, dp(2), 0, dp(2))
    }

    private fun listItem(parent: LinearLayout, value: String) {
        parent.addView(label("•  $value", 14, ink).apply {
            setPadding(0, dp(5), 0, dp(5))
            contentDescription = value
        })
    }

    private fun actionButton(value: String, description: String, action: () -> Unit) = Button(this).apply {
        text = value
        contentDescription = "$value. $description. Botão."
        setAllCaps(false)
        textSize = 15f
        minHeight = dp(54)
        minimumHeight = dp(54)
        setTextColor(green)
        background = rounded(Color.rgb(240, 246, 239), 14, Color.rgb(215, 227, 215))
        isFocusable = true
        isSoundEffectsEnabled = true
        setOnClickListener { playSoundEffect(android.view.SoundEffectConstants.CLICK); action() }
    }

    private fun rounded(color: Int, radius: Int, stroke: Int = color) =
        android.graphics.drawable.GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()
            setStroke(dp(1), stroke)
        }

    private fun bottom(value: Int) = LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
        bottomMargin = dp(value)
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    private fun isInstalled(): Boolean = try {
        @Suppress("DEPRECATION")
        packageManager.getPackageInfo(packageNameSandFly, 0)
        true
    } catch (_: Exception) { false }

    private fun refreshInstallationState() {
        val installed = isInstalled()
        status.text = if (installed) {
            "SendFly instalado neste aparelho. Você já pode tentar abrir o aplicativo ou configurar o serviço de acessibilidade."
        } else {
            "SendFly ainda não foi encontrado neste aparelho. Use o botão de download oficial para visitar a publicação do projeto."
        }
        status.contentDescription = status.text.toString()
        primaryAction.text = if (installed) "Abrir SendFly" else "Baixar SendFly oficial"
        primaryAction.contentDescription = if (installed) {
            "Abrir o aplicativo SendFly instalado"
        } else {
            "Abrir o download oficial do SendFly no GitHub"
        }
        primaryAction.setOnClickListener {
            if (installed) openSandFly() else openUrl("https://github.com/aaron-gh/SandFly/releases/download/v0.8.0/sandfly.apk")
        }
        status.announceForAccessibility(status.text)
    }

    private fun openSandFly() {
        val launch = packageManager.getLaunchIntentForPackage(packageNameSandFly)
        if (launch != null) {
            try { startActivity(launch) }
            catch (_: Exception) { announce("Não foi possível abrir o SendFly.") }
        } else {
            announce("O SendFly está instalado, mas não disponibilizou uma tela de início para abrir. Você pode configurar o serviço nas configurações de acessibilidade.")
        }
    }

    private fun openUrl(url: String) {
        try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
        catch (_: Exception) { announce("Não foi possível abrir o endereço do projeto SendFly.") }
    }

    private fun announce(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
        if (::status.isInitialized) status.announceForAccessibility(message)
    }
}
