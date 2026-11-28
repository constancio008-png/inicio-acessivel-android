package br.com.leitorbrasil

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.speech.tts.TextToSpeech
import java.util.Locale

class MainActivity : Activity(), TextToSpeech.OnInitListener {
    private var demoTts: TextToSpeech? = null
    private var demoReady = false
    private val dark = 0xFF10212E.toInt()
    private val white = 0xFFFFFFFF.toInt()

    private fun label(text: String, size: Float = 19f) = TextView(this).apply {
        this.text = text
        textSize = size
        setTextColor(white)
        setPadding(20, 16, 20, 16)
        contentDescription = text
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
    }

    private fun action(text: String, description: String = text, run: () -> Unit) = Button(this).apply {
        this.text = text
        textSize = 18f
        contentDescription = description
        setOnClickListener {
            SoundCues.play(this@MainActivity, SoundCues.Cue.CONFIRM)
            run()
        }
        setPadding(16, 16, 16, 16)
        minHeight = (56 * resources.displayMetrics.density).toInt()
    }

    private fun sendCommand(command: String) {
        sendBroadcast(Intent(LeitorService.ACTION_COMMAND).setPackage(packageName)
            .putExtra(LeitorService.EXTRA_COMMAND, command))
    }

    private fun sayDemo(text: String) {
        if (demoReady) demoTts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "leitor-brasil-demo")
        else {
            demoTts?.shutdown()
            demoTts = TextToSpeech(this) { status ->
                demoReady = status == TextToSpeech.SUCCESS
                if (demoReady) {
                    demoTts?.language = Locale("pt", "BR")
                    demoTts?.setSpeechRate(0.9f)
                    demoTts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "leitor-brasil-demo")
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = dark
        window.navigationBarColor = dark
        SoundCues.init(this)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(dark)
        }
        root.addView(label("LEITOR BRASIL", 30f))
        root.addView(label("Versão 3.0 • grande revisão de acessibilidade", 17f))
        root.addView(label("Navegação por toque, foco acessível e seis temas sonoros completos.", 17f))

        val scroll = ScrollView(this)
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(14, 4, 14, 30)
        }
        content.addView(action("Ativar ou gerenciar o leitor", "Abrir configurações de acessibilidade do Android") {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        })
        content.addView(action("Ler a tela atual", "Ler os elementos acessíveis da tela atual") {
            sendCommand(LeitorService.CMD_READ_SCREEN)
            sayDemo("Comando enviado. O serviço Leitor Brasil precisa estar ativado nas configurações de acessibilidade.")
        })
        content.addView(action("Próximo elemento", "Mover o foco para o próximo elemento acessível") {
            sendCommand(LeitorService.CMD_NEXT)
        })
        content.addView(action("Elemento anterior", "Mover o foco para o elemento acessível anterior") {
            sendCommand(LeitorService.CMD_PREVIOUS)
        })
        content.addView(action("Repetir última fala", "Repetir o último texto falado pelo serviço") {
            sendCommand(LeitorService.CMD_REPEAT)
        })
        content.addView(action("Parar a fala", "Interromper a fala atual do serviço") {
            sendCommand(LeitorService.CMD_STOP)
            demoTts?.stop()
        })
        content.addView(action("Falar mais devagar", "Reduzir a velocidade da voz do leitor") {
            sendCommand(LeitorService.CMD_SLOWER)
        })
        content.addView(action("Falar mais rápido", "Aumentar a velocidade da voz do leitor") {
            sendCommand(LeitorService.CMD_FASTER)
        })

        content.addView(label("TEMAS DE SONS", 24f))
        content.addView(label("Escolha uma identidade sonora. Cada tema tem 15 sinais: foco, navegação, seleção, confirmação, alerta, erro, sucesso, rolagem, marcado, desmarcado, pressão longa, notificação, início, fim e texto.", 16f))
        var selected = SoundCues.selectedTheme(this)
        val selectedThemeLabel = label("Tema atual: ${selected.title}. ${selected.subtitle}.", 17f)
        content.addView(selectedThemeLabel)
        val themeButtons = mutableMapOf<SoundCues.ThemePack, Button>()
        SoundCues.ThemePack.values().forEach { pack ->
            val themeButton = action(
                if (pack == selected) "✓ ${pack.title} — selecionado" else pack.title,
                "Selecionar tema sonoro ${pack.title}. ${pack.subtitle}"
            ) {
                SoundCues.setTheme(this, pack)
                selected = pack
                selectedThemeLabel.text = "Tema atual: ${pack.title}. ${pack.subtitle}."
                themeButtons.forEach { (theme, button) ->
                    button.text = if (theme == selected) "✓ ${theme.title} — selecionado" else theme.title
                    button.contentDescription = if (theme == selected) "Tema sonoro ${theme.title}, selecionado. ${theme.subtitle}" else "Selecionar tema sonoro ${theme.title}. ${theme.subtitle}"
                }
                SoundCues.play(this, SoundCues.Cue.START)
                sayDemo("Tema sonoro ${pack.title} ativado. ${pack.subtitle}. São quinze sinais sonoros neste conjunto.")
            }
            themeButtons[pack] = themeButton
            content.addView(themeButton)
        }
        content.addView(action("Ouvir os 15 sinais do tema", "Reproduzir uma demonstração sequencial de todos os sinais do tema escolhido") {
            SoundCues.preview(this)
            sayDemo("Demonstração dos quinze sinais do tema ${SoundCues.selectedTheme(this).title}.")
        })

        content.addView(label("COMO USAR OS GESTOS", 22f))
        content.addView(label("1. Ative o Leitor Brasil em Configurações > Acessibilidade.\n2. Não deixe outro leitor com exploração por toque ativo ao mesmo tempo.\n3. Toque e arraste o dedo pela tela para explorar elementos.\n4. Deslize para a direita ou esquerda para avançar ou voltar.\n5. Toque duas vezes para ativar o item focado.\n6. Deslize para cima para ler a tela e para baixo para repetir a fala.", 17f))
        content.addView(label("ACESSIBILIDADE E PRIVACIDADE", 22f))
        content.addView(label("A leitura é processada localmente no aparelho. O conteúdo da tela não é enviado para servidores. A voz depende do mecanismo de síntese instalado no Android. Alguns aplicativos não expõem todos os seus elementos à acessibilidade.", 16f))
        content.addView(label("ESTADO DO PROJETO", 22f))
        content.addView(label("Versão de desenvolvimento. A arquitetura de gestos foi corrigida no código, mas ainda precisa de testes em aparelhos reais e em diferentes aplicativos antes de ser considerada substituta do TalkBack.", 16f))
        scroll.addView(content)
        root.addView(scroll)
        setContentView(root)
        demoTts = TextToSpeech(this, this)
    }

    override fun onInit(status: Int) {
        demoReady = status == TextToSpeech.SUCCESS
        if (demoReady) {
            demoTts?.language = Locale("pt", "BR")
            demoTts?.setSpeechRate(0.9f)
        }
    }

    override fun onResume() {
        super.onResume()
        SoundCues.init(this)
    }

    override fun onDestroy() {
        demoTts?.stop()
        demoTts?.shutdown()
        demoTts = null
        // Do not release the shared sound engine here; the accessibility service uses it too.
        super.onDestroy()
    }
}
