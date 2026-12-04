package br.com.arquivosacessiveis

import android.app.AlertDialog
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import java.security.MessageDigest
import java.io.FileOutputStream
import java.io.File
import androidx.core.content.FileProvider
import android.os.Looper
import android.os.Handler
import android.app.ProgressDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.SoundEffectConstants
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.compose.ui.platform.ComposeView
import androidx.activity.ComponentActivity
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.app.NotificationCompat
import androidx.core.view.ViewCompat
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.Calendar

/** Android Space — launcher Android nativo, com alvos grandes e rótulos para TalkBack. */
class LauncherActivity : ComponentActivity() {
    private lateinit var root: LinearLayout
    private lateinit var content: LinearLayout
    private lateinit var workspace: WorkspaceRepository
    private var currentDesktopPage = 0
    private var installedApps: List<ApplicationInfo> = emptyList()
    private var latestVersionName = ""
    private var latestVersionCode = 0L
    private var latestNotes = ""
    private var latestDownloadUrl = ""
    private var latestSha256 = ""
    private var isResumed = false
    private val updateHandler = Handler(Looper.getMainLooper())
    private val noticeHandler = Handler(Looper.getMainLooper())

    // Cada manifesto tem seu próprio ciclo de consulta.
    private val updatePoll = object : Runnable {
        override fun run() {
            if (isResumed) {
                checkForUpdates(false)
                updateHandler.postDelayed(this, UPDATE_POLL_INTERVAL)
            }
        }
    }
    private val noticePoll = object : Runnable {
        override fun run() {
            if (isResumed) {
                checkForNotices()
                noticeHandler.postDelayed(this, NOTICE_POLL_INTERVAL)
            }
        }
    }
    private var noticeShownThisSession = false
    private var updateStatus = "Ainda não consultado"
    private var activeSection = "Início"
    private val navigationTabs = linkedMapOf<String, View>()
    private val navy = Color.rgb(13, 31, 61)
    private val blue = Color.rgb(34, 100, 220)
    private val ink = Color.rgb(24, 37, 59)
    private val muted = Color.rgb(93, 108, 130)
    private val canvas = Color.rgb(243, 246, 251)
    private val white = Color.WHITE

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = "Android Space"
        window.statusBarColor = navy
        window.navigationBarColor = navy
        createUpdateChannel()
        workspace = WorkspaceRepository(this)
        val launchable = try {
            @Suppress("DEPRECATION")
            packageManager.getInstalledApplications(PackageManager.GET_META_DATA)
                .map { it.packageName }
                .filter { packageManager.getLaunchIntentForPackage(it) != null }
        } catch (_: Exception) { emptyList() }
        workspace.initializeIfNeeded(launchable)
        buildShell()
        if (intent.getBooleanExtra(EXTRA_OPEN_UPDATES, false)) showUpdates() else showHome()
    }

    override fun onResume() {
        super.onResume()
        isResumed = true
        updateHandler.removeCallbacks(updatePoll)
        noticeHandler.removeCallbacks(noticePoll)
        checkForUpdates(false)
        checkForNotices()
        DailyBriefingScheduler.schedule(this)
        if (activeSection == "Início") showHome()
        updateHandler.postDelayed(updatePoll, UPDATE_POLL_INTERVAL)
        noticeHandler.postDelayed(noticePoll, NOTICE_POLL_INTERVAL)
    }

    override fun onPause() {
        isResumed = false
        noticeShownThisSession = false
        updateHandler.removeCallbacks(updatePoll)
        noticeHandler.removeCallbacks(noticePoll)
        super.onPause()
    }

    private fun selectSection(section: String) {
        activeSection = section
        navigationTabs.forEach { (name, tab) ->
            val selected = name == activeSection
            tab.isSelected = selected
            tab.contentDescription = "Aba $name, botão. " + if (selected) "Selecionada." else "Não selecionada."
            ViewCompat.setStateDescription(tab, if (selected) "Selecionada" else "Não selecionada")
        }
    }

    private fun setCurrentPane(title: String) {
        ViewCompat.setAccessibilityPaneTitle(content, title)
    }

    private fun markHeading(view: View) {
        if (Build.VERSION.SDK_INT >= 28) view.isAccessibilityHeading = true
    }

    private fun rounded(color: Int, radius: Float = 22f, stroke: Int = Color.TRANSPARENT): GradientDrawable =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = radius * resources.displayMetrics.density
            if (stroke != Color.TRANSPARENT) setStroke(1, stroke)
        }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun buildShell() {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(canvas)
        }
        setContentView(root)
        val scroll = ScrollView(this).apply {
            clipToPadding = false
            isFillViewport = false
            contentDescription = "Conteúdo da tela inicial"
        }
        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(18), dp(18), dp(24))
        }
        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        buildBottomNavigation()
    }

    private fun buildBottomNavigation() {
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(5), dp(7), dp(5), dp(7))
            setBackgroundColor(white)
            elevation = dp(10).toFloat()
            contentDescription = "Barra inferior: aplicativos favoritos e controles da tela inicial"
        }
        val dock = workspace.snapshot().dock
        dock.forEach { packageName ->
            val label = try {
                packageManager.getApplicationLabel(packageManager.getApplicationInfo(packageName, 0)).toString()
            } catch (_: Exception) { packageName }
            val item = TextView(this).apply {
                text = label
                textSize = 10f
                gravity = Gravity.CENTER
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
                setTextColor(ink)
                isClickable = true
                isFocusable = true
                isSoundEffectsEnabled = true
                contentDescription = "$label, aplicativo favorito no dock. Toque duas vezes para abrir."
                setOnClickListener { launchDesktopApp(packageName) }
            }
            try {
                val icon = packageManager.getApplicationIcon(packageName)
                item.setCompoundDrawablesWithIntrinsicBounds(null, icon, null, null)
                item.compoundDrawablePadding = dp(3)
            } catch (_: Exception) {}
            bar.addView(item, LinearLayout.LayoutParams(0, dp(58), 1f))
        }
        fun control(symbol: String, label: String, description: String, action: () -> Unit) {
            val item = TextView(this).apply {
                text = "$symbol\n$label"
                textSize = 10f
                gravity = Gravity.CENTER
                setTypeface(null, Typeface.BOLD)
                setTextColor(blue)
                isClickable = true
                isFocusable = true
                isSoundEffectsEnabled = true
                contentDescription = description
                setOnClickListener {
                    playSoundEffect(SoundEffectConstants.CLICK)
                    action()
                }
            }
            bar.addView(item, LinearLayout.LayoutParams(0, dp(58), 1f))
        }
        control("▦", "Apps", "Abrir gaveta de aplicativos", { showDrawer() })
        control("⌂", "Início", "Menu da tela inicial", { showHomeMenu() })
        control("▤", "Utilitários", "Abrir menu de utilitários", { showUtilitiesMenu() })
        root.addView(bar)
    }

    private fun addHero(kicker: String, title: String, detail: String) {
        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(22), dp(22), dp(24))
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(12, 35, 75), Color.rgb(32, 91, 177))
            ).apply { cornerRadius = dp(26).toFloat() }
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
        }
        hero.addView(TextView(this).apply {
            text = kicker.uppercase(Locale("pt", "BR"))
            textSize = 12f
            letterSpacing = 0.13f
            setTextColor(Color.rgb(190, 216, 255))
        })
        hero.addView(TextView(this).apply {
            text = title
            textSize = 27f
            setTypeface(null, Typeface.BOLD)
            setTextColor(white)
            setPadding(0, dp(9), 0, dp(7))
            markHeading(this)
        })
        hero.addView(TextView(this).apply {
            text = detail
            textSize = 15f
            setTextColor(Color.rgb(229, 238, 255))
            setLineSpacing(dp(3).toFloat(), 1f)
        })
        hero.contentDescription = "$kicker. $title. $detail"
        content.addView(hero, LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = dp(22)
        })
    }

    private fun sectionTitle(title: String, subtitle: String? = null) {
        content.addView(TextView(this).apply {
            text = title
            textSize = 20f
            markHeading(this)
            setTypeface(null, Typeface.BOLD)
            setTextColor(ink)
            setPadding(dp(2), dp(5), dp(2), dp(4))
        })
        if (subtitle != null) content.addView(TextView(this).apply {
            text = subtitle
            textSize = 14f
            setTextColor(muted)
            setPadding(dp(2), 0, dp(2), dp(12))
        })
    }

    private fun tile(icon: String, title: String, detail: String, action: () -> Unit): View {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.START
            setPadding(dp(16), dp(16), dp(14), dp(16))
            background = rounded(white, 20f, Color.rgb(225, 232, 243))
            isClickable = true
            isFocusable = true
            isSoundEffectsEnabled = true
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
            minimumHeight = dp(148)
            contentDescription = "$title. $detail. Botão para abrir esta área."
            ViewCompat.setStateDescription(this, "Disponível")
            accessibilityDelegate = object : View.AccessibilityDelegate() {
                override fun onInitializeAccessibilityNodeInfo(host: View, info: android.view.accessibility.AccessibilityNodeInfo) {
                    super.onInitializeAccessibilityNodeInfo(host, info)
                    info.className = Button::class.java.name
                    info.isClickable = true
                }
            }
            setOnClickListener {
                playSoundEffect(SoundEffectConstants.CLICK)
                action()
            }
        }
        card.addView(TextView(this).apply {
            text = icon
            textSize = 29f
            setTextColor(blue)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        })
        card.addView(TextView(this).apply {
            text = title
            textSize = 16f
            setTypeface(null, Typeface.BOLD)
            setTextColor(ink)
            setPadding(0, dp(10), 0, dp(5))
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        })
        card.addView(TextView(this).apply {
            text = detail
            textSize = 13f
            setTextColor(muted)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        })
        return card
    }

    private fun addTileGrid(items: List<Triple<String, String, () -> Unit>>) {
        val grid = GridLayout(this).apply {
            columnCount = 2
            useDefaultMargins = false
            alignmentMode = GridLayout.ALIGN_BOUNDS
        }
        items.forEachIndexed { index, item ->
            val card = tile(item.first, item.second, tileDescription(item.second), item.third)
            val params = GridLayout.LayoutParams(
                GridLayout.spec(index / 2, 1f),
                GridLayout.spec(index % 2, 1f)
            ).apply {
                width = 0
                height = ViewGroup.LayoutParams.WRAP_CONTENT
                setMargins(dp(3), dp(3), dp(7), dp(9))
            }
            grid.addView(card, params)
        }
        content.addView(grid)
    }

    private fun tileDescription(title: String): String = when (title) {
        "Aplicativos" -> "Abre e pesquisa os aplicativos instalados"
        "Meus arquivos" -> "Navega por pastas, documentos e arquivos APK"
        "Atualizações" -> "Consulta a versão mais recente e as novidades"
        "Acessibilidade" -> "Abre as configurações de acessibilidade do Android"
        "Configurações" -> "Abre as configurações gerais do aparelho"
        "Sobre o launcher" -> "Mostra informações da versão instalada"
        else -> "Abre $title"
    }

    /**
     * SandFly is distributed as a separate accessibility service with its own package and
     * signing key. Keep it separate from the launcher so its updates and service remain intact.
     */
    private fun showSandFlyOptions() {
        val packageNameSandFly = "io.github.aaron_gh.sandfly"
        val installed = try {
            packageManager.getPackageInfo(packageNameSandFly, 0)
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }

        val message = if (installed) {
            "O SandFly já está instalado neste aparelho! Você pode abrir o leitor, ativar ou ajustar o serviço nas configurações de acessibilidade ou visitar o projeto original.\n\nO SandFly funciona como um leitor de telas independente e pode coexistir com o Android Space. Ative apenas um leitor de telas por vez para evitar duas vozes falando ao mesmo tempo."
        } else {
            "O SandFly é um leitor de telas completo e de código aberto, com gestos avançados, leitura contínua, temas sonoros, vibração, braille, macros, scripts e vários recursos de navegação.\n\nA versão oficial para celular tem aproximadamente 223 MB. O download e a instalação são feitos pelo projeto original; o Android Space não incorpora nem modifica o APK do SandFly.\n\nDepois de instalar, volte aqui para abrir o leitor ou ativá-lo nas configurações de acessibilidade."
        }

        val builder = AlertDialog.Builder(this)
            .setTitle("SandFly — leitor de telas")
            .setMessage(message)
            .setNegativeButton("Configurar acessibilidade") { _, _ ->
                try {
                    startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                } catch (_: Exception) {
                    Toast.makeText(this, "Não foi possível abrir as configurações de acessibilidade.", Toast.LENGTH_LONG).show()
                }
            }
            .setNeutralButton("Ver código-fonte") { _, _ ->
                openExternalUrl("https://github.com/aaron-gh/SandFly")
            }

        if (installed) {
            builder.setPositiveButton("Abrir SandFly") { _, _ ->
                val launch = packageManager.getLaunchIntentForPackage(packageNameSandFly)
                if (launch != null) startActivity(launch)
                else Toast.makeText(this, "SandFly está instalado, mas não foi possível abrir sua tela inicial.", Toast.LENGTH_LONG).show()
            }
        } else {
            builder.setPositiveButton("Baixar SandFly oficial") { _, _ ->
                openExternalUrl("https://github.com/aaron-gh/SandFly/releases/download/v0.8.0/sandfly.apk")
            }
        }
        builder.show()
    }

    private fun openExternalUrl(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: Exception) {
            Toast.makeText(this, "Não foi possível abrir o link. Visite github.com/aaron-gh/SandFly.", Toast.LENGTH_LONG).show()
        }
    }

    private fun addComposeHomeBanner() {
        val composeView = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent { ComposeHomeBanner() }
        }
        content.addView(composeView, LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = dp(22)
        })
    }

    private fun showHome() {
        activeSection = "Início"
        if (root.childCount > 1) root.removeViewAt(root.childCount - 1)
        content.removeAllViews()
        setCurrentPane("Área de trabalho do Android Space")
        val available = try {
            @Suppress("DEPRECATION")
            packageManager.getInstalledApplications(PackageManager.GET_META_DATA)
                .map { it.packageName }
                .filter { packageManager.getLaunchIntentForPackage(it) != null }
        } catch (_: Exception) { emptyList() }
        workspace.initializeIfNeeded(available)
        val snapshot = workspace.snapshot()
        if (snapshot.pageCount ==  0) {
            addHero("Android Space", "Sua área de trabalho", "Adicione aplicativos pela gaveta para começar.")
        } else {
            currentDesktopPage = currentDesktopPage.coerceIn(0, snapshot.pageCount - 1)
            addHero("ANDROID SPACE", "Sua área de trabalho", "Seus aplicativos, organizados em páginas que aparecem conforme você adiciona novos itens.")
            val pageHeader = TextView(this).apply {
                text = "Tela inicial ${currentDesktopPage + 1} de ${snapshot.pageCount}"
                textSize = 18f
                setTypeface(null, Typeface.BOLD)
                setTextColor(ink)
                contentDescription = "Tela inicial, página ${currentDesktopPage + 1} de ${snapshot.pageCount}"
                markHeading(this)
                setPadding(dp(2), dp(4), dp(2), dp(12))
            }
            content.addView(pageHeader)
            val pageApps = snapshot.pages.getOrNull(currentDesktopPage).orEmpty()
            val grid = GridLayout(this).apply {
                columnCount = 3
                rowCount = 4
                useDefaultMargins = false
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
            }
            pageApps.forEach { app ->
                val label = try {
                    packageManager.getApplicationLabel(packageManager.getApplicationInfo(app.packageName, 0)).toString()
                } catch (_: Exception) { app.packageName }
                val cell = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    setPadding(dp(5), dp(8), dp(5), dp(8))
                    background = rounded(white, 17f, Color.rgb(226, 233, 243))
                    isClickable = true
                    isFocusable = true
                    isSoundEffectsEnabled = true
                    contentDescription = "$label. Aplicativo na página ${currentDesktopPage + 1}. Toque duas vezes para abrir. Pressione e segure e arraste para outra página."
                    setOnClickListener { launchDesktopApp(app.packageName) }
                    setOnLongClickListener { draggedView ->
                        val clip = android.content.ClipData.newPlainText("android_space_app", app.packageName)
                        draggedView.startDragAndDrop(clip, View.DragShadowBuilder(draggedView), app.packageName, 0)
                    }
                    setOnDragListener { _, event ->
                        when (event.action) {
                            android.view.DragEvent.ACTION_DRAG_STARTED -> true
                            android.view.DragEvent.ACTION_DROP -> {
                                val draggedPackage = event.localState as? String
                                if (draggedPackage != null && workspace.moveBefore(draggedPackage, app.packageName)) {
                                    currentDesktopPage = workspace.snapshot().pages.indexOfFirst { page ->
                                        page.any { it.packageName == draggedPackage }
                                    }.coerceAtLeast(0)
                                    showHome()
                                    content.announceForAccessibility("Aplicativo reposicionado na tela inicial.")
                                }
                                true
                            }
                            else -> true
                        }
                    }
                }
                val iconView = TextView(this).apply {
                    text = "●"
                    textSize = 24f
                    gravity = Gravity.CENTER
                    setTextColor(blue)
                    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                    try {
                        setCompoundDrawablesWithIntrinsicBounds(null, packageManager.getApplicationIcon(app.packageName), null, null)
                        compoundDrawablePadding = dp(2)
                    } catch (_: Exception) {}
                }
                cell.addView(iconView, LinearLayout.LayoutParams(dp(52), dp(52)))
                cell.addView(TextView(this).apply {
                    text = label
                    textSize = 11f
                    maxLines = 2
                    gravity = Gravity.CENTER
                    setTextColor(ink)
                    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                })
                cell.addView(Button(this).apply {
                    text = "Ações"
                    contentDescription = "Ações para $label"
                    textSize = 10f
                    minHeight = dp(30)
                    setPadding(dp(4), 0, dp(4), 0)
                    setOnClickListener { showDesktopAppActions(app.packageName, label) }
                }, LinearLayout.LayoutParams(-1, dp(34)))
                val params = GridLayout.LayoutParams().apply {
                    width = 0
                    height = dp(124)
                    columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                    setMargins(dp(3), dp(3), dp(3), dp(3))
                }
                grid.addView(cell, params)
            }
            grid.setOnDragListener { _, event ->
                when (event.action) {
                    android.view.DragEvent.ACTION_DRAG_STARTED -> true
                    android.view.DragEvent.ACTION_DROP -> {
                        val packageName = event.localState as? String
                        if (packageName != null && workspace.moveToPage(packageName, currentDesktopPage)) {
                            currentDesktopPage = workspace.snapshot().pages.indexOfFirst { page -> page.any { it.packageName == packageName } }.coerceAtLeast(0)
                            showHome()
                        }
                        true
                    }
                    else -> true
                }
            }
            content.addView(grid, LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT))
            val pager = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                setPadding(0, dp(14), 0, dp(10))
            }
            val previous = Button(this).apply {
                text = "Página anterior"
                contentDescription = "Ir para a página anterior"
                isEnabled = currentDesktopPage > 0
                setOnClickListener {
                    currentDesktopPage--
                    showHome()
                    content.announceForAccessibility("Tela inicial, página ${currentDesktopPage + 1} de ${snapshot.pageCount}")
                }
            }
            val next = Button(this).apply {
                text = "Próxima página"
                contentDescription = "Ir para a próxima página"
                isEnabled = currentDesktopPage < snapshot.pageCount - 1
                setOnClickListener {
                    currentDesktopPage++
                    showHome()
                    content.announceForAccessibility("Tela inicial, página ${currentDesktopPage + 1} de ${snapshot.pageCount}")
                }
            }
            attachPageDropTarget(previous, currentDesktopPage - 1)
            attachPageDropTarget(next, if (currentDesktopPage < snapshot.pageCount - 1) currentDesktopPage + 1 else -1)
            pager.addView(previous, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            pager.addView(next, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            content.addView(pager)
        }
        val briefingPrefs = getSharedPreferences(DailyBriefingReceiver.PREFS, MODE_PRIVATE)
        if (briefingPrefs.getBoolean("show_weather_on_desktop", true)) {
            briefingPrefs.getString(DailyBriefingReceiver.KEY_LAST_WEATHER, null)?.takeIf { it.isNotBlank() }?.let { weatherText ->
                val weatherCard = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp(16), dp(14), dp(16), dp(14))
                    background = rounded(Color.rgb(231, 239, 252), 18f)
                    contentDescription = "Previsão do tempo. $weatherText"
                }
                weatherCard.addView(TextView(this).apply {
                    text = "PREVISÃO DO TEMPO"
                    textSize = 12f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(blue)
                })
                weatherCard.addView(TextView(this).apply {
                    text = weatherText
                    textSize = 14f
                    setTextColor(ink)
                    setPadding(0, dp(6), 0, 0)
                })
                content.addView(weatherCard, LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = dp(8)
                })
            }
        }
        if (briefingPrefs.getBoolean("show_news_on_desktop", true)) {
            briefingPrefs.getString(DailyBriefingReceiver.KEY_LAST_NEWS, null)?.takeIf { it.isNotBlank() }?.let { newsText ->
                addInfoCard("Notícias do dia", newsText)
            }
        }
        val hint = TextView(this).apply {
            text = "Dica: pressione e segure um aplicativo para mover, remover da área de trabalho ou desinstalar."
            textSize = 13f
            setTextColor(muted)
            setPadding(dp(4), dp(8), dp(4), dp(8))
        }
        content.addView(hint)
        buildBottomNavigation()
    }

    private fun attachPageDropTarget(target: View, targetPage: Int) {
        if (targetPage !in 0 until WorkspaceRepository.MAX_PAGES) return
        target.setOnDragListener { _, event ->
            when (event.action) {
                android.view.DragEvent.ACTION_DRAG_STARTED -> true
                android.view.DragEvent.ACTION_DROP -> {
                    val packageName = event.localState as? String
                    if (packageName != null && workspace.moveToPage(packageName, targetPage)) {
                        currentDesktopPage = workspace.snapshot().pages.indexOfFirst { page -> page.any { it.packageName == packageName } }.coerceAtLeast(0)
                        showHome()
                        content.announceForAccessibility("Aplicativo movido para a tela inicial ${currentDesktopPage + 1}.")
                    } else {
                        Toast.makeText(this, "Não foi possível mover. Verifique se há espaço na página.", Toast.LENGTH_SHORT).show()
                    }
                    true
                }
                else -> true
            }
        }
    }

    private fun launchDesktopApp(packageName: String) {
        try {
            packageManager.getLaunchIntentForPackage(packageName)?.let { startActivity(it) }
        } catch (_: Exception) {
            Toast.makeText(this, "Não foi possível abrir este aplicativo.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun showDesktopAppActions(packageName: String, label: String) {
        val options = arrayOf("Mover para outra página", "Remover da área de trabalho", "Desinstalar aplicativo")
        AlertDialog.Builder(this)
            .setTitle(label)
            .setItems(options) { _, which ->
                when (which) {
                    0 -> {
                        val snapshot = workspace.snapshot()
                        val choices = (0 until snapshot.pageCount)
                            .map { "Página ${it + 1}" }.toTypedArray()
                        AlertDialog.Builder(this).setTitle("Mover $label para")
                            .setItems(choices) { _, target ->
                                if (workspace.moveToPage(packageName, target)) {
                                    currentDesktopPage = workspace.snapshot().pages.indexOfFirst { page -> page.any { it.packageName == packageName } }.coerceAtLeast(0)
                                    showHome()
                                } else Toast.makeText(this, "Não há espaço nessa página.", Toast.LENGTH_SHORT).show()
                            }.show()
                    }
                    1 -> {
                        workspace.removeFromDesktop(packageName)
                        currentDesktopPage = 0
                        showHome()
                    }
                    2 -> {
                        val intent = Intent(Intent.ACTION_DELETE, Uri.parse("package:$packageName"))
                        try { startActivity(intent) } catch (_: Exception) {
                            Toast.makeText(this, "O Android não permitiu abrir a desinstalação.", Toast.LENGTH_LONG).show()
                        }
                    }
                }
            }.show()
    }

    private fun showHomeMenu() {
        AlertDialog.Builder(this)
            .setTitle("Menu da tela inicial")
            .setItems(arrayOf(
                "Configurações da tela inicial",
                "Organizar aplicativos favoritos do dock",
                "Atualizações e comunicados",
                "Sobre o Android Space"
            )) { _, which ->
                when (which) {
                    0 -> showHomeSettings()
                    1 -> showDockManager()
                    2 -> showUpdates()
                    3 -> showAbout()
                }
            }
            .setNegativeButton("Fechar", null)
            .show()
    }

    private fun showDockManager() {
        val dock = workspace.snapshot().dock.toMutableList()
        val labels = dock.map { packageName ->
            try { packageManager.getApplicationLabel(packageManager.getApplicationInfo(packageName, 0)).toString() }
            catch (_: Exception) { packageName }
        }.toTypedArray()
        val builder = AlertDialog.Builder(this).setTitle("Aplicativos favoritos do dock")
        builder.setItems(labels) { _, index ->
            val packageName = dock[index]
            val label = labels[index]
            val actions = mutableListOf<String>()
            if (index > 0) actions += "Mover para a esquerda"
            if (index < dock.lastIndex) actions += "Mover para a direita"
            actions += "Desafixar do dock"
            AlertDialog.Builder(this).setTitle(label)
                .setItems(actions.toTypedArray()) { _, action ->
                    val selected = actions[action]
                    when (selected) {
                        "Mover para a esquerda" -> {
                            val swap = dock[index - 1]
                            dock[index - 1] = dock[index]
                            dock[index] = swap
                            workspace.reorderDock(dock)
                        }
                        "Mover para a direita" -> {
                            val swap = dock[index + 1]
                            dock[index + 1] = dock[index]
                            dock[index] = swap
                            workspace.reorderDock(dock)
                        }
                        "Desafixar do dock" -> workspace.unpinFromDock(packageName)
                    }
                    refreshDock()
                    showDockManager()
                }.show()
        }
        builder.setNeutralButton("Adicionar aplicativo") { _, _ ->
            val apps = try {
                @Suppress("DEPRECATION")
                packageManager.getInstalledApplications(PackageManager.GET_META_DATA)
                    .filter { packageManager.getLaunchIntentForPackage(it.packageName) != null }
                    .sortedBy { packageManager.getApplicationLabel(it).toString().lowercase(Locale("pt", "BR")) }
            } catch (_: Exception) { emptyList() }
            val available = apps.filter { it.packageName !in dock }
            val names = available.map { packageManager.getApplicationLabel(it).toString() }.toTypedArray()
            AlertDialog.Builder(this).setTitle("Adicionar ao dock")
                .setItems(names) { _, selected ->
                    if (workspace.pinToDock(available[selected].packageName)) {
                        refreshDock()
                        Toast.makeText(this, "Aplicativo fixado no dock.", Toast.LENGTH_SHORT).show()
                    } else Toast.makeText(this, "O dock já tem cinco aplicativos.", Toast.LENGTH_LONG).show()
                    showDockManager()
                }.setNegativeButton("Cancelar", null).show()
        }
        builder.setPositiveButton("Concluir") { _, _ -> showHome() }
        builder.show()
    }

    private fun refreshDock() {
        if (::root.isInitialized && root.childCount > 1) root.removeViewAt(root.childCount - 1)
        if (::root.isInitialized) buildBottomNavigation()
    }

    private fun showUtilitiesMenu() {
        AlertDialog.Builder(this)
            .setTitle("Utilitários")
            .setItems(arrayOf("Abrir gerenciador de arquivos")) { _, _ -> openFileManager() }
            .setNegativeButton("Voltar", null)
            .show()
    }

    private fun showHomeSettings() {
        val prefs = getSharedPreferences(DailyBriefingReceiver.PREFS, MODE_PRIVATE)
        val news = CheckBox(this).apply {
            text = "Receber notícias uma vez por dia"
            isChecked = prefs.getBoolean(DailyBriefingReceiver.KEY_NEWS_ENABLED, true)
            textSize = 15f
        }
        val weather = CheckBox(this).apply {
            text = "Consultar previsão do tempo da minha cidade"
            isChecked = prefs.getBoolean(DailyBriefingReceiver.KEY_WEATHER_ENABLED, false)
            textSize = 15f
        }
        val showNews = CheckBox(this).apply {
            text = "Exibir notícias também na área de trabalho"
            isChecked = prefs.getBoolean("show_news_on_desktop", true)
            textSize = 15f
        }
        val showWeather = CheckBox(this).apply {
            text = "Exibir previsão do tempo na área de trabalho"
            isChecked = prefs.getBoolean("show_weather_on_desktop", true)
            textSize = 15f
        }
        val hour = prefs.getInt(DailyBriefingReceiver.KEY_NEWS_HOUR, 8)
        val minute = prefs.getInt(DailyBriefingReceiver.KEY_NEWS_MINUTE, 0)
        val timeLabel = TextView(this).apply {
            text = "Horário diário: %02d:%02d".format(hour, minute)
            textSize = 16f
            setTypeface(null, Typeface.BOLD)
            setTextColor(ink)
            setPadding(0, dp(10), 0, dp(8))
        }
        val chooseTime = Button(this).apply {
            text = "Escolher horário das notícias e do clima"
            setOnClickListener {
                TimePickerDialog(this@LauncherActivity, { _, selectedHour, selectedMinute ->
                    prefs.edit()
                        .putInt(DailyBriefingReceiver.KEY_NEWS_HOUR, selectedHour)
                        .putInt(DailyBriefingReceiver.KEY_NEWS_MINUTE, selectedMinute)
                        .apply()
                    timeLabel.text = "Horário diário: %02d:%02d".format(selectedHour, selectedMinute)
                    DailyBriefingScheduler.schedule(this@LauncherActivity)
                }, prefs.getInt(DailyBriefingReceiver.KEY_NEWS_HOUR, 8),
                    prefs.getInt(DailyBriefingReceiver.KEY_NEWS_MINUTE, 0), true).show()
            }
        }
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), dp(4))
            addView(news)
            addView(weather)
            addView(showNews)
            addView(showWeather)
            addView(timeLabel)
            addView(chooseTime)
            addView(TextView(this@LauncherActivity).apply {
                text = "Privacidade: a localização só será consultada se você ativar a previsão do tempo e autorizar a permissão. As coordenadas são usadas pelo serviço Open-Meteo para obter a previsão e pelo serviço de geocodificação do Android para identificar a cidade. O Android Space guarda o resumo do clima, não as coordenadas."
                textSize = 12f
                setTextColor(muted)
                setPadding(0, dp(12), 0, dp(4))
            })
        }
        AlertDialog.Builder(this)
            .setTitle("Configurações da tela inicial")
            .setView(container)
            .setPositiveButton("Salvar") { _, _ ->
                prefs.edit()
                    .putBoolean(DailyBriefingReceiver.KEY_NEWS_ENABLED, news.isChecked)
                    .putBoolean(DailyBriefingReceiver.KEY_WEATHER_ENABLED, weather.isChecked)
                    .putBoolean("show_news_on_desktop", showNews.isChecked)
                    .putBoolean("show_weather_on_desktop", showWeather.isChecked)
                    .apply()
                if (weather.isChecked &&
                    checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED &&
                    checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
                    requestPermissions(
                        arrayOf(android.Manifest.permission.ACCESS_COARSE_LOCATION, android.Manifest.permission.ACCESS_FINE_LOCATION),
                        REQUEST_LOCATION
                    )
                } else {
                    DailyBriefingScheduler.schedule(this)
                }
                showHome()
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_LOCATION) {
            val granted = grantResults.any { it == PackageManager.PERMISSION_GRANTED }
            val prefs = getSharedPreferences(DailyBriefingReceiver.PREFS, MODE_PRIVATE)
            if (!granted) {
                prefs.edit().putBoolean(DailyBriefingReceiver.KEY_WEATHER_ENABLED, false).apply()
                Toast.makeText(this, "Sem localização, a previsão do tempo permanece desativada.", Toast.LENGTH_LONG).show()
            } else {
                Toast.makeText(this, "Localização autorizada. A previsão será consultada no horário escolhido.", Toast.LENGTH_LONG).show()
            }
            DailyBriefingScheduler.schedule(this)
            showHome()
        }
    }

    private fun showDrawer() {
        activeSection = "Aplicativos"
        content.removeAllViews()
        setCurrentPane("Gaveta de aplicativos")

        // Na gaveta, os aplicativos ocupam a área principal e substituem o dock.
        if (root.childCount > 1) root.removeViewAt(root.childCount - 1)

        installedApps = try {
            @Suppress("DEPRECATION")
            packageManager.getInstalledApplications(PackageManager.GET_META_DATA)
                .filter { packageManager.getLaunchIntentForPackage(it.packageName) != null }
                .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) {
                    packageManager.getApplicationLabel(it).toString()
                })
        } catch (_: Exception) { emptyList() }

        val grid = GridLayout(this).apply {
            columnCount = 3
            useDefaultMargins = false
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
            contentDescription = "Aplicativos instalados, em ordem alfabética"
        }
        content.addView(grid, LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT))

        fun render(query: String) {
            grid.removeAllViews()
            val matches = installedApps.filter { info ->
                packageManager.getApplicationLabel(info).toString().contains(query, ignoreCase = true)
            }
            matches.forEach { info ->
                val label = packageManager.getApplicationLabel(info).toString()
                val cell = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    setPadding(dp(5), dp(9), dp(5), dp(9))
                    background = rounded(white, 15f, Color.rgb(226, 233, 243))
                    isClickable = true
                    isFocusable = true
                    isSoundEffectsEnabled = true
                    contentDescription = "$label. Toque duas vezes para abrir."
                    setOnClickListener {
                        playSoundEffect(SoundEffectConstants.CLICK)
                        packageManager.getLaunchIntentForPackage(info.packageName)?.let { startActivity(it) }
                    }
                    setOnLongClickListener {
                        AlertDialog.Builder(this@LauncherActivity)
                            .setTitle(label)
                            .setItems(arrayOf("Adicionar à área de trabalho", "Fixar no dock", "Abrir aplicativo")) { _, action ->
                                when (action) {
                                    0 -> {
                                        if (workspace.addToDesktop(info.packageName)) {
                                            Toast.makeText(this@LauncherActivity, "$label adicionado à área de trabalho.", Toast.LENGTH_SHORT).show()
                                        } else Toast.makeText(this@LauncherActivity, "A área de trabalho atingiu o limite de cinco páginas.", Toast.LENGTH_LONG).show()
                                    }
                                    1 -> {
                                        if (!workspace.pinToDock(info.packageName)) Toast.makeText(this@LauncherActivity, "O dock está cheio ou este aplicativo já está fixado.", Toast.LENGTH_SHORT).show()
                                        showHome()
                                    }
                                    2 -> launchDesktopApp(info.packageName)
                                }
                            }
                            .setNegativeButton("Voltar", null)
                            .show()
                        true
                    }
                }
                val icon = try { packageManager.getApplicationIcon(info) } catch (_: Exception) { null }
                val iconView = TextView(this).apply {
                    text = if (icon == null) "●" else ""
                    textSize = 26f
                    gravity = Gravity.CENTER
                    setTextColor(blue)
                    if (icon != null) setCompoundDrawablesWithIntrinsicBounds(null, icon, null, null)
                    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                }
                cell.addView(iconView, LinearLayout.LayoutParams(dp(52), dp(52)))
                cell.addView(TextView(this).apply {
                    text = label
                    textSize = 12f
                    maxLines = 2
                    gravity = Gravity.CENTER
                    setTextColor(ink)
                    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                }, LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT))
                val params = GridLayout.LayoutParams().apply {
                    width = 0
                    height = dp(106)
                    columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                    setMargins(dp(3), dp(3), dp(3), dp(3))
                }
                grid.addView(cell, params)
            }
            if (matches.isEmpty()) {
                grid.addView(TextView(this).apply {
                    text = "Nenhum aplicativo encontrado."
                    textSize = 15f
                    setTextColor(muted)
                    contentDescription = "Nenhum aplicativo encontrado"
                    setPadding(dp(8), dp(20), dp(8), dp(20))
                }, GridLayout.LayoutParams().apply { columnSpec = GridLayout.spec(0, 3) })
            }
        }

        val search = EditText(this).apply {
            hint = "Nome do aplicativo"
            contentDescription = "Campo de pesquisa de aplicativos"
            textSize = 14f
            setSingleLine(true)
            setSelectAllOnFocus(false)
            setPadding(dp(12), dp(9), dp(12), dp(9))
            background = rounded(canvas, 14f, Color.rgb(210, 220, 235))
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    render(s?.toString().orEmpty())
                }
                override fun afterTextChanged(s: Editable?) {}
            })
        }

        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(7), dp(7), dp(7), dp(7))
            setBackgroundColor(white)
            elevation = dp(10).toFloat()
            contentDescription = "Controles da gaveta: pesquisar, pesquisa por voz e voltar"
        }
        bar.addView(search, LinearLayout.LayoutParams(0, dp(48), 1f))
        fun drawerControl(symbol: String, label: String, description: String, action: () -> Unit) {
            bar.addView(Button(this).apply {
                text = symbol
                contentDescription = description
                textSize = 17f
                minWidth = dp(48)
                minHeight = dp(48)
                setPadding(dp(5), 0, dp(5), 0)
                setOnClickListener {
                    playSoundEffect(SoundEffectConstants.CLICK)
                    action()
                }
            }, LinearLayout.LayoutParams(dp(52), dp(48)).apply {
                marginStart = dp(3)
            })
        }
        drawerControl("⌕", "Pesquisar", "Pesquisar aplicativos", {
            search.requestFocus()
            val keyboard = getSystemService(INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager
            keyboard.showSoftInput(search, android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT)
        })
        drawerControl("🎙", "Pesquisa por voz", "Pesquisar aplicativos por voz", {
            try {
                val voice = Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, "pt-BR")
                    putExtra(android.speech.RecognizerIntent.EXTRA_PROMPT, "Diga o nome do aplicativo")
                }
                @Suppress("DEPRECATION")
                startActivityForResult(voice, REQUEST_DRAWER_VOICE)
            } catch (_: Exception) {
                Toast.makeText(this, "Pesquisa por voz indisponível neste aparelho.", Toast.LENGTH_LONG).show()
            }
        })
        drawerControl("←", "Voltar", "Fechar gaveta e voltar à tela inicial", { showHome() })
        root.addView(bar)
        render("")
    }

    @Deprecated("Deprecated in Android API; kept for broad device compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_DRAWER_VOICE && resultCode == RESULT_OK && activeSection == "Aplicativos") {
            val spoken = data?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)?.firstOrNull().orEmpty()
            if (spoken.isNotBlank()) {
                // Rebuild the drawer with the recognized query in its search field.
                showDrawer()
                val bar = root.getChildAt(root.childCount - 1) as? LinearLayout
                val field = bar?.getChildAt(0) as? EditText
                field?.setText(spoken)
                field?.setSelection(field.text.length)
                content.announceForAccessibility("Resultados para $spoken")
            }
        }
    }

    @Deprecated("Deprecated in Android API; kept for launcher back navigation")
    override fun onBackPressed() {
        if (activeSection == "Aplicativos") showHome() else super.onBackPressed()
    }

    private fun openFileManager() {
        try {
            startActivity(Intent(this, MainActivity::class.java))
        } catch (_: Exception) {
            Toast.makeText(this, "Não foi possível abrir o gerenciador de arquivos.", Toast.LENGTH_LONG).show()
        }
    }

    private fun showAbout() {
        selectSection("Início")
        content.removeAllViews()
        setCurrentPane("Sobre o Android Space")
        addHero("Android Space", "Um launcher em evolução.", "Desenvolvido para tornar a navegação pelo Android mais clara e acessível.")
        sectionTitle("Versão instalada")
        addInfoCard("Versão ${installedVersionName()}", "Código de versão ${installedVersionCode()}")
        sectionTitle("Recursos desta edição")
        addInfoCard("Tela inicial organizada", "Cartões de acesso rápido e navegação inferior.")
        addInfoCard("Gaveta de aplicativos", "Lista pesquisável dos aplicativos com atalho de abertura.")
        addInfoCard("Canal de atualizações", "Consulta de manifesto remoto e avisos quando uma versão nova é publicada.")
    }

    private fun addInfoCard(title: String, detail: String) {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = rounded(white, 16f, Color.rgb(226, 233, 243))
        }
        card.addView(TextView(this).apply {
            text = title
            textSize = 16f
            setTypeface(null, Typeface.BOLD)
            setTextColor(ink)
        })
        card.addView(TextView(this).apply {
            text = detail
            textSize = 14f
            setTextColor(muted)
            setPadding(0, dp(5), 0, 0)
        })
        content.addView(card, LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = dp(9)
        })
    }

    private fun showUpdates() {
        selectSection("Atualizações")
        content.removeAllViews()
        setCurrentPane("Central de atualizações")
        addHero("Central de software", "Atualizações.", "Veja a versão instalada, confira as novidades e procure uma versão mais recente.")
        sectionTitle("Estado do aplicativo")
        addInfoCard("Instalada: ${installedVersionName()}", "Código ${installedVersionCode()}")
        addInfoCard("Servidor: $updateStatus", if (latestVersionName.isNotBlank()) "Última versão anunciada: $latestVersionName" else "A consulta ainda não retornou uma versão.")
        if (latestVersionName.isNotBlank()) {
            sectionTitle("Novidades disponíveis")
            addInfoCard("Versão $latestVersionName", latestNotes.ifBlank { "Sem descrição de novidades." })
            if (latestVersionCode > installedVersionCode()) {
                actionCardButton("Baixar versão $latestVersionName") { downloadUpdate(latestDownloadUrl, latestSha256, latestVersionName) }
                actionCardButton("Baixar APK diretamente pelo GitHub") { openRepositoryDownload(latestDownloadUrl) }
            } else {
                addInfoCard("Você está atualizado", "Não há uma versão mais nova no servidor.")
            }
        }
        actionCardButton("Escolher canal de atualizações") { showUpdateChannelPicker() }
        addInfoCard("Canal selecionado", selectedUpdateChannelLabel())
        actionCardButton("Verificar atualizações agora") { checkForUpdates(true) }
        sectionTitle("Como funciona")
        addInfoCard("Canal oficial", "O aplicativo lê um manifesto JSON no servidor, compara o código da versão e mostra as notas antes de encaminhar o download.")
    }

    private fun selectedUpdateChannel(): String {
        return getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
            .getString(KEY_UPDATE_CHANNEL, CHANNEL_STABLE) ?: CHANNEL_STABLE
    }

    private fun selectedUpdateChannelLabel(): String {
        return if (selectedUpdateChannel() == CHANNEL_DEVELOPMENT)
            "Canal de desenvolvimento — versões beta e alfa"
        else "Canal estável — versões oficiais"
    }

    private fun showUpdateChannelPicker() {
        val labels = arrayOf(
            "Canal estável — versões oficiais",
            "Canal de desenvolvimento — versões beta e alfa"
        )
        val values = arrayOf(CHANNEL_STABLE, CHANNEL_DEVELOPMENT)
        val current = values.indexOf(selectedUpdateChannel()).coerceAtLeast(0)
        AlertDialog.Builder(this)
            .setTitle("De onde deseja receber atualizações?")
            .setSingleChoiceItems(labels, current) { dialog, which ->
                getSharedPreferences(PREFS_NAME, MODE_PRIVATE).edit()
                    .putString(KEY_UPDATE_CHANNEL, values[which]).apply()
                dialog.dismiss()
                latestVersionName = ""
                latestVersionCode = 0L
                latestNotes = ""
                latestDownloadUrl = ""
                latestSha256 = ""
                updateStatus = "Canal alterado — consulte novamente"
                showUpdates()
                checkForUpdates(true)
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun actionCardButton(label: String, action: () -> Unit) {
        val button = Button(this).apply {
            text = label
            textSize = 16f
            isAllCaps = false
            minHeight = dp(56)
            setTextColor(white)
            background = rounded(blue, 16f)
            contentDescription = label
            ViewCompat.setStateDescription(this, "Disponível. Ative para continuar.")
            isSoundEffectsEnabled = true
            setOnClickListener {
                playSoundEffect(SoundEffectConstants.CLICK)
                action()
            }
        }
        content.addView(button, LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(8)
            bottomMargin = dp(8)
        })
    }

    private fun installedVersionCode(): Long {
        return try {
            val info = packageManager.getPackageInfo(packageName, 0)
            if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else info.versionCode.toLong()
        } catch (_: Exception) { 0L }
    }

    private fun installedVersionName(): String {
        return try { packageManager.getPackageInfo(packageName, 0).versionName ?: "desconhecida" }
        catch (_: Exception) { "desconhecida" }
    }

    private fun createUpdateChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(
                UPDATE_CHANNEL_ID,
                "Atualizações do Android Space",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply { description = "Avisos sobre novas versões e novidades do launcher" }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    @Volatile private var updateCheckRunning = false

    private fun checkForUpdates(showFeedback: Boolean) {
        if (updateCheckRunning) return
        updateCheckRunning = true
        Thread {
            var connection: HttpURLConnection? = null
            try {
                // Evita que o CDN do GitHub entregue uma cópia antiga do manifesto.
                val manifestBaseUrl = if (selectedUpdateChannel() == CHANNEL_DEVELOPMENT)
                    DEVELOPMENT_UPDATE_MANIFEST_URL else STABLE_UPDATE_MANIFEST_URL
                val requestUrl = "$manifestBaseUrl?nocache=${System.currentTimeMillis()}"
                connection = (URL(requestUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 10000
                    readTimeout = 10000
                    requestMethod = "GET"
                    useCaches = false
                    instanceFollowRedirects = true
                    setRequestProperty("Accept", "application/json")
                    setRequestProperty("Cache-Control", "no-cache, no-store")
                    setRequestProperty("Pragma", "no-cache")
                    setRequestProperty("User-Agent", "InicioAcessivel-Android")
                }
                val responseCode = connection.responseCode
                if (responseCode !in 200..299) error("HTTP $responseCode")
                val json = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val manifest = JSONObject(json)
                val remoteAppId = manifest.optString("appId", packageName)
                require(remoteAppId == packageName) { "Manifesto pertence a outro aplicativo" }
                val remoteCode = manifest.optLong("versionCode", 0L)
                val remoteName = manifest.optString("versionName", "")
                val remoteNotes = manifest.optString("changelog", "")
                val remoteDownload = manifest.optString("downloadUrl", "")
                val remoteSha256 = manifest.optString("sha256", "")
                require(remoteCode > 0 && remoteName.isNotBlank()) { "Manifesto sem versão válida" }
                android.util.Log.i(
                    "InicioAcessivel",
                    "Manifesto de atualização recebido: instalada=${installedVersionCode()}, servidor=$remoteCode ($remoteName)"
                )
                runOnUiThread {
                    latestVersionCode = remoteCode
                    latestVersionName = remoteName
                    latestNotes = remoteNotes
                    latestDownloadUrl = remoteDownload
                    latestSha256 = remoteSha256
                    updateStatus = "Conectado"
                    if (remoteCode > installedVersionCode() && remoteDownload.startsWith("https://")) {
                        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
                        val alreadyNotified = prefs.getLong(KEY_LAST_NOTIFIED_VERSION, 0L) >= remoteCode
                        if (!alreadyNotified) {
                            publishUpdateNotification(remoteName, remoteNotes)
                            prefs.edit().putLong(KEY_LAST_NOTIFIED_VERSION, remoteCode).apply()
                        }
                        val alreadyOffered = prefs.getLong(KEY_LAST_OFFERED_VERSION, 0L) >= remoteCode
                        if (showFeedback || (isResumed && !alreadyOffered)) {
                            showUpdateDialog(remoteName, remoteNotes, remoteDownload, remoteSha256, remoteCode)
                        }
                    } else if (showFeedback) {
                        Toast.makeText(this, "Você está usando a versão mais recente disponível.", Toast.LENGTH_LONG).show()
                        showUpdates()
                    }
                }
            } catch (error: Exception) {
                android.util.Log.e("InicioAcessivel", "Falha ao consultar manifesto de atualizações", error)
                runOnUiThread {
                    updateStatus = "Não foi possível conectar"
                    if (showFeedback) {
                        Toast.makeText(this, "Não foi possível consultar o servidor. Verifique a conexão e tente novamente.", Toast.LENGTH_LONG).show()
                        showUpdates()
                    }
                }
            } finally {
                connection?.disconnect()
                updateCheckRunning = false
            }
        }.start()
    }

    private fun showUpdateDialog(
        version: String,
        notes: String,
        download: String,
        sha256: String,
        versionCode: Long
    ) {
        AlertDialog.Builder(this)
            .setTitle("Nova versão disponível: $version")
            .setMessage(notes.ifBlank { "Uma nova versão do Android Space está pronta." })
            .setPositiveButton("Tentar atualizar pelo aplicativo") { _, _ -> downloadUpdate(download, sha256, version) }
            .setNeutralButton("Baixar diretamente pelo GitHub") { _, _ -> openRepositoryDownload(download) }
            .setNegativeButton("Mais tarde") { _, _ ->
                getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
                    .edit().putLong(KEY_LAST_OFFERED_VERSION, versionCode).apply()
            }
            .show()
    }

    private fun openRepositoryDownload(download: String) {
        val safeUrl = if (download.startsWith("https://")) download else
            "https://github.com/constancio008-png/inicio-acessivel-android/releases/latest"
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)))
        } catch (_: Exception) {
            Toast.makeText(this, "Não foi possível abrir o repositório do GitHub.", Toast.LENGTH_LONG).show()
        }
    }

    private fun downloadUpdate(download: String, expectedSha256: String, version: String) {
        if (!download.startsWith("https://")) {
            Toast.makeText(this, "O endereço de download não é seguro ou está inválido.", Toast.LENGTH_LONG).show()
            return
        }
        val progress = ProgressDialog(this).apply {
            setTitle("Baixando Android Space")
            setMessage("Preparando download…")
            setProgressStyle(ProgressDialog.STYLE_HORIZONTAL)
            setCancelable(false)
            max = 100
            progress = 0
            show()
        }
        Thread {
            var connection: HttpURLConnection? = null
            try {
                connection = (URL(download).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15000
                    readTimeout = 30000
                    instanceFollowRedirects = true
                    requestMethod = "GET"
                }
                if (connection.responseCode !in 200..299) error("HTTP ${connection.responseCode}")
                val total = connection.contentLengthLong
                val apk = File(cacheDir, "inicio-acessivel-update.apk")
                val digest = MessageDigest.getInstance("SHA-256")
                var received = 0L
                val started = System.currentTimeMillis()
                connection.inputStream.buffered().use { input ->
                    FileOutputStream(apk).use { output ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            output.write(buffer, 0, count)
                            digest.update(buffer, 0, count)
                            received += count
                            val elapsed = ((System.currentTimeMillis() - started).coerceAtLeast(1)) / 1000.0
                            val speed = received / elapsed
                            val remaining = if (total > 0 && speed > 0) ((total - received) / speed).toLong() else -1L
                            val percent = if (total > 0) ((received * 100) / total).toInt().coerceIn(0, 100) else 0
                            runOnUiThread {
                                progress.progress = percent
                                progress.setMessage(
                                    "${formatSize(received)} de ${if (total > 0) formatSize(total) else "tamanho desconhecido"}\n" +
                                    "Velocidade: ${formatSize(speed.toLong())}/s\n" +
                                    "Tempo restante: ${if (remaining >= 0) "${remaining}s" else "calculando…"}"
                                )
                            }
                        }
                        output.flush()
                    }
                }
                val actualHash = digest.digest().joinToString("") { "%02x".format(it) }
                if (expectedSha256.isNotBlank() && !actualHash.equals(expectedSha256, true)) {
                    apk.delete()
                    error("A verificação de integridade SHA-256 falhou")
                }
                runOnUiThread {
                    progress.dismiss()
                    installDownloadedApk(apk, version)
                }
            } catch (error: Exception) {
                runOnUiThread {
                    progress.dismiss()
                    AlertDialog.Builder(this)
                        .setTitle("Falha no download")
                        .setMessage(error.message ?: "Não foi possível baixar a atualização.")
                        .setPositiveButton("Tentar novamente") { _, _ -> downloadUpdate(download, expectedSha256, version) }
                        .setNegativeButton("Fechar", null)
                        .show()
                }
            } finally {
                connection?.disconnect()
            }
        }.start()
    }

    private fun formatSize(bytes: Long): String {
        if (bytes < 1024L) return "$bytes B"
        val units = arrayOf("KB", "MB", "GB", "TB")
        var value = bytes.toDouble()
        var unit = -1
        do { value /= 1024.0; unit++ } while (value >= 1024.0 && unit < units.lastIndex)
        return String.format(Locale.US, "%.1f %s", value, units[unit])
    }

    private fun installDownloadedApk(apk: File, version: String) {
        if (Build.VERSION.SDK_INT >= 26 && !packageManager.canRequestPackageInstalls()) {
            AlertDialog.Builder(this)
                .setTitle("Permitir instalação")
                .setMessage("Autorize o Android Space a instalar a atualização nas configurações do Android.")
                .setPositiveButton("Abrir configurações") { _, _ ->
                    startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName")))
                }
                .setNegativeButton("Cancelar", null)
                .show()
            return
        }
        try {
            val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", apk)
            val install = Intent(Intent.ACTION_INSTALL_PACKAGE).setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            startActivity(install)
        } catch (_: Exception) {
            Toast.makeText(this, "Não foi possível abrir o instalador do Android.", Toast.LENGTH_LONG).show()
        }
    }

    @Volatile private var noticeCheckRunning = false

    // Build 2.0.1: manifesto remoto dedicado, sem cache
    private fun checkForNotices() {
        if (noticeCheckRunning || noticeShownThisSession) return
        noticeCheckRunning = true
        Thread {
            var connection: HttpURLConnection? = null
            try {
                val requestUrl = "$NOTICES_URL?nocache=${System.currentTimeMillis()}"
                connection = (URL(requestUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15000
                    readTimeout = 15000
                    requestMethod = "GET"
                    useCaches = false
                    instanceFollowRedirects = true
                    setRequestProperty("Cache-Control", "no-cache, no-store")
                    setRequestProperty("Pragma", "no-cache")
                    setRequestProperty("Accept", "application/json")
                    setRequestProperty("User-Agent", "InicioAcessivel-Android")
                }
                val response = connection.responseCode
                if (response !in 200..299) return@Thread
                val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val json = JSONObject(body)
                val notices = json.optJSONArray("notices") ?: return@Thread
                val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
                for (i in 0 until notices.length()) {
                    val notice = notices.optJSONObject(i) ?: continue
                    if (!notice.optBoolean("active", true)) continue
                    val id = notice.optString("id", "").trim()
                    val title = notice.optString("title", "Aviso do Android Space").trim()
                    val message = notice.optString("message", "").trim()
                    if (id.isBlank() || message.isBlank()) continue
                    runOnUiThread {
                        if (!isFinishing && !isDestroyed && !noticeShownThisSession) {
                            noticeShownThisSession = true
                            AlertDialog.Builder(this)
                                .setTitle(title)
                                .setMessage(message)
                                .setCancelable(false)
                                .setPositiveButton("Entendi") { _, _ ->
                                    prefs.edit().putBoolean("notice_seen_$id", true).apply()
                                }
                                .show()
                        }
                    }
                    break
                }
            } catch (error: Exception) {
                android.util.Log.e("InicioAcessivel", "Falha ao consultar manifesto remoto de avisos", error)
            } finally {
                connection?.disconnect()
                noticeCheckRunning = false
            }
        }.start()
    }

    private fun publishUpdateNotification(version: String, notes: String) {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), REQUEST_NOTIFICATIONS)
            return
        }
        val openApp = PendingIntent.getActivity(
            this, 410, Intent(this, LauncherActivity::class.java).putExtra(EXTRA_OPEN_UPDATES, true),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(this, UPDATE_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle("Android Space: versão $version")
            .setContentText("Há uma atualização disponível. Toque para ver as novidades.")
            .setStyle(NotificationCompat.BigTextStyle().bigText("Versão $version. $notes"))
            .setContentIntent(openApp)
            .setAutoCancel(true)
            .build()
        getSystemService(NotificationManager::class.java).notify(UPDATE_NOTIFICATION_ID, notification)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(EXTRA_OPEN_UPDATES, false)) showUpdates()
    }

    companion object {
        private const val UPDATE_CHANNEL_ID = "launcher_updates"
        private const val UPDATE_NOTIFICATION_ID = 411
        private const val REQUEST_NOTIFICATIONS = 410
        private const val REQUEST_LOCATION = 416
        private const val REQUEST_DRAWER_VOICE = 417
        private const val PREFS_NAME = "inicio_acessivel_remote"
        private const val KEY_LAST_OFFERED_VERSION = "last_offered_version"
        private const val KEY_LAST_NOTIFIED_VERSION = "last_notified_version"
        // Avisos podem chegar rapidamente; atualizações de versão mudam com bem menos frequência.
        private const val NOTICE_POLL_INTERVAL = 60 * 1000L
        private const val UPDATE_POLL_INTERVAL = 30 * 60 * 1000L
        private const val EXTRA_OPEN_UPDATES = "open_updates"
        private const val KEY_UPDATE_CHANNEL = "update_channel"
        private const val CHANNEL_STABLE = "stable"
        private const val CHANNEL_DEVELOPMENT = "development"
        // Endpoint JSON público. Repositórios privados exigem autenticação e não podem ser consultados pelo APK.
        private const val NOTICES_URL =
            "https://raw.githubusercontent.com/constancio008-png/inicio-acessivel-android/main/updates/remote-notices.json"
        private const val STABLE_UPDATE_MANIFEST_URL =
            "https://raw.githubusercontent.com/constancio008-png/inicio-acessivel-android/main/updates/latest.json"
        private const val DEVELOPMENT_UPDATE_MANIFEST_URL =
            "https://raw.githubusercontent.com/constancio008-png/inicio-acessivel-android/developer-versions/updates/latest.json"
    }
}
