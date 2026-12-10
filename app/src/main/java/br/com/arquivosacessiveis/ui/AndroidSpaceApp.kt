package br.com.arquivosacessiveis.ui

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import br.com.arquivosacessiveis.GrokAssistantActivity
import br.com.arquivosacessiveis.ComposeLauncherActivity
import br.com.arquivosacessiveis.MainActivity
import br.com.arquivosacessiveis.SendFlyCompanionActivity
import br.com.arquivosacessiveis.WorkspaceRepository
import br.com.arquivosacessiveis.DailyBriefingReceiver
import br.com.arquivosacessiveis.DailyBriefingScheduler

private data class Destination(val route: String, val label: String, val description: String, val symbol: String)
private val destinations = listOf(
    Destination("home", "Início", "Voltar para a área principal do Android Space", "⌂"),
    Destination("apps", "Aplicativos", "Pesquisar e abrir aplicativos instalados", "▦"),
    Destination("utilities", "Utilitários", "Abrir ferramentas e recursos", "⚙"),
    Destination("settings", "Configurações", "Configurar e conhecer o Android Space", "☷")
)

private data class RemoteNotice(val id: String, val title: String, val message: String)
private data class RemoteUpdate(
    val versionCode: Long,
    val versionName: String,
    val changelog: String,
    val downloadUrl: String,
    val releaseNotesUrl: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AndroidSpaceApp(openUpdatesOnStart: Boolean = false) {
    val context = LocalContext.current
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    var notice by remember { mutableStateOf<RemoteNotice?>(null) }

    LaunchedEffect(Unit) {
        val prefs = context.getSharedPreferences("inicio_acessivel_remote", android.content.Context.MODE_PRIVATE)
        while (true) {
            if (notice == null) {
                val next = withContext(Dispatchers.IO) {
                    runCatching {
                        val connection = (URL("https://raw.githubusercontent.com/constancio008-png/inicio-acessivel-android/main/updates/remote-notices.json").openConnection() as HttpURLConnection).apply {
                            connectTimeout = 12000
                            readTimeout = 12000
                            setRequestProperty("Cache-Control", "no-cache")
                        }
                        try {
                            val json = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
                            val array = json.optJSONArray("notices")
                            var found: RemoteNotice? = null
                            if (array != null) for (i in 0 until array.length()) {
                                val item = array.optJSONObject(i) ?: continue
                                val id = item.optString("id").trim()
                                if (item.optBoolean("active", true) && id.isNotBlank() &&
                                    item.optString("message").isNotBlank() &&
                                    !prefs.getBoolean("notice_seen_$id", false)) {
                                    found = RemoteNotice(id, item.optString("title", "Aviso do Android Space"), item.optString("message"))
                                    break
                                }
                            }
                            found
                        } finally { connection.disconnect() }
                    }.getOrNull()
                }
                if (next != null) notice = next
            }
            delay(60_000)
        }
    }

    if (notice != null) {
        AlertDialog(
            onDismissRequest = { },
            title = { Text(notice!!.title) },
            text = { Text(notice!!.message, modifier = Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) },
            confirmButton = {
                Button(onClick = {
                    context.getSharedPreferences("inicio_acessivel_remote", android.content.Context.MODE_PRIVATE)
                        .edit().putBoolean("notice_seen_${notice!!.id}", true).apply()
                    notice = null
                }) { Text("Entendi") }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text("Android Space", fontWeight = FontWeight.Bold)
                        Text("Seu espaço, do seu jeito", style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        },
        bottomBar = {
            NavigationBar {
                destinations.forEach { destination ->
                    val selected = backStack?.destination?.hierarchy?.any { it.route == destination.route } == true
                    NavigationBarItem(
                        selected = selected,
                        onClick = {
                            nav.navigate(destination.route) {
                                popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Text(destination.symbol, style = MaterialTheme.typography.titleLarge) },
                        label = { Text(destination.label) },
                        modifier = Modifier.semantics {
                            contentDescription = "${destination.label}. ${destination.description}."
                            stateDescription = if (selected) "Selecionada" else "Não selecionada"
                        }
                    )
                }
            }
        }
    ) { padding ->
        NavHost(
            navController = nav,
            startDestination = if (openUpdatesOnStart) "updates" else "home",
            modifier = Modifier.padding(padding).semantics { paneTitle = when (backStack?.destination?.route) {
                "apps" -> "Gaveta de aplicativos"
                "utilities" -> "Utilitários"
                "settings" -> "Configurações"
                "updates" -> "Central de atualizações"
                else -> "Tela inicial do Android Space"\n            } }
        ) {
            composable("home") { HomeScreen(
                onApps = { nav.navigate("apps") },
                onAssistant = { context.startActivity(Intent(context, GrokAssistantActivity::class.java)) },
                onSendFly = { context.startActivity(Intent(context, SendFlyCompanionActivity::class.java)) },
                onFiles = { context.startActivity(Intent(context, MainActivity::class.java)) },
                onUpdates = { nav.navigate("updates") },
                onAccessibility = { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
            ) }
            composable("apps") { AppsScreen() }
            composable("utilities") { UtilitiesScreen(
                onFiles = { context.startActivity(Intent(context, MainActivity::class.java)) },
                onSendFly = { context.startActivity(Intent(context, SendFlyCompanionActivity::class.java)) },
                onAccessibility = { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) },
                onSystemSettings = { context.startActivity(Intent(Settings.ACTION_SETTINGS)) }
            ) }
            composable("settings") { SettingsScreen(
                onAccessibility = { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) },
                onAppInfo = { context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))) },
                onUpdates = { nav.navigate("updates") }
            ) }
            composable("updates") { UpdatesScreen(onBack = { nav.popBackStack() }) }
        }
    }
}

@Composable
private fun UpdatesScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var refreshToken by remember { mutableStateOf(0) }
    var remote by remember { mutableStateOf<RemoteUpdate?>(null) }
    var status by remember { mutableStateOf("Aguardando consulta.") }
    val installedCode = remember {
        try {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            if (android.os.Build.VERSION.SDK_INT >= 28) info.longVersionCode else info.versionCode.toLong()
        } catch (_: Exception) { 0L }
    }
    val installedName = remember {
        try { context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "desconhecida" }
        catch (_: Exception) { "desconhecida" }
    }

    LaunchedEffect(refreshToken) {
        status = "Consultando o manifesto oficial..."
        val result = withContext(Dispatchers.IO) {
            runCatching {
                val connection = (URL("https://raw.githubusercontent.com/constancio008-png/inicio-acessivel-android/main/updates/latest.json?nocache=${System.currentTimeMillis()}").openConnection() as HttpURLConnection).apply {
                    connectTimeout = 10000
                    readTimeout = 10000
                    setRequestProperty("Cache-Control", "no-cache, no-store")
                }
                try {
                    val json = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
                    require(json.optString("appId") == context.packageName) { "O manifesto pertence a outro aplicativo." }
                    RemoteUpdate(
                        json.optLong("versionCode"),
                        json.optString("versionName"),
                        json.optString("changelog"),
                        json.optString("downloadUrl"),
                        json.optString("releaseNotesUrl")
                    ).also { require(it.versionCode > 0 && it.versionName.isNotBlank()) }
                } finally { connection.disconnect() }
            }
        }
        remote = result.getOrNull()
        status = if (remote == null) "Não foi possível consultar o servidor. Verifique a conexão e tente novamente."
            else "Conectado ao servidor oficial."
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { SectionHeading("Atualizações e comunicados", "Acompanhe a versão instalada e consulte o canal oficial.") }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Versão instalada", fontWeight = FontWeight.Bold)
                    Text(installedName, style = MaterialTheme.typography.titleLarge)
                    Text("Código $installedCode", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(status, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        val update = remote
        if (update != null) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Versão anunciada", fontWeight = FontWeight.Bold)
                        Text(update.versionName, style = MaterialTheme.typography.titleLarge)
                        Text(if (update.versionCode > installedCode) "Uma versão mais recente está disponível." else "Você está usando a versão mais recente anunciada.")
                        Text(update.changelog)
                        if (update.versionCode > installedCode && update.downloadUrl.startsWith("https://")) {
                            Button(onClick = {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(update.downloadUrl)))
                            }, modifier = Modifier.fillMaxWidth()) { Text("Baixar APK oficial pelo GitHub") }
                        }
                        if (update.releaseNotesUrl.startsWith("https://")) {
                            TextButton(onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(update.releaseNotesUrl))) }) {
                                Text("Abrir publicação e detalhes")
                            }
                        }
                    }
                }
            }
        }
        item {
            Button(onClick = { refreshToken++ }, modifier = Modifier.fillMaxWidth()) { Text("Verificar novamente") }
            Button(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Voltar") }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomeScreen(
    onApps: () -> Unit, onAssistant: () -> Unit, onSendFly: () -> Unit,
    onFiles: () -> Unit, onUpdates: () -> Unit, onAccessibility: () -> Unit
) {
    val context = LocalContext.current
    val launchablePackages = remember(context) {
        try {
            @Suppress("DEPRECATION")
            context.packageManager.getInstalledApplications(PackageManager.GET_META_DATA)
                .map { it.packageName }
                .filter { context.packageManager.getLaunchIntentForPackage(it) != null }
        } catch (_: Exception) { emptyList() }
    }
    val workspace = remember(context) {
        WorkspaceRepository(context).also { it.initializeIfNeeded(launchablePackages) }
    }
    var refreshWorkspace by remember { mutableStateOf(0) }
    var currentPage by remember { mutableStateOf(0) }
    val snapshot = remember(refreshWorkspace) { workspace.snapshot() }
    val pageApps = snapshot.pages.getOrNull(currentPage).orEmpty()
    val briefingPrefs = remember(context) {
        context.getSharedPreferences(DailyBriefingReceiver.PREFS, android.content.Context.MODE_PRIVATE)
    }
    val weather = briefingPrefs.getString(DailyBriefingReceiver.KEY_LAST_WEATHER, null)
        ?.takeIf { briefingPrefs.getBoolean("show_weather_on_desktop", true) && it.isNotBlank() }
    val news = briefingPrefs.getString(DailyBriefingReceiver.KEY_LAST_NEWS, null)
        ?.takeIf { briefingPrefs.getBoolean("show_news_on_desktop", true) && it.isNotBlank() }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Surface(color = MaterialTheme.colorScheme.primary, shape = RoundedCornerShape(26.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("ESPAÇO DE TRABALHO", color = MaterialTheme.colorScheme.secondary,
                        style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    Text("Tudo no seu lugar.", color = MaterialTheme.colorScheme.onPrimary,
                        style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold,
                        modifier = Modifier.semantics { heading() })
                    Text("Uma experiência pensada para facilitar o acesso, a organização e a autonomia.",
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.88f), style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
        item { SectionHeading("Acesso rápido", "Escolha uma área para continuar.") }
        item { SpaceActionCard("Aplicativos", "Pesquisar e abrir os aplicativos instalados", "Abrir a gaveta de aplicativos", "▦", onApps) }
        item { SpaceActionCard("Assistente Groq Cloud", "Conversar com o assistente de inteligência artificial", "Abrir o assistente Groq Cloud", "✦", onAssistant) }
        item { SpaceActionCard("SendFly", "Acessar o espaço companheiro do leitor de telas", "Abrir a área companheira do SendFly", "♿", onSendFly) }
        item { SpaceActionCard("Meus arquivos", "Gerenciar pastas, documentos e arquivos APK", "Abrir o gerenciador de arquivos", "▤", onFiles) }
        item { SpaceActionCard("Atualizações e comunicados", "Consultar a versão e acompanhar os avisos", "Abrir a central de atualizações", "↻", onUpdates) }
        item { SpaceActionCard("Acessibilidade do Android", "Configurar os serviços de acessibilidade do aparelho", "Abrir as configurações de acessibilidade", "◉", onAccessibility) }
        if (snapshot.dock.isNotEmpty()) {
            item { SectionHeading("Aplicativos favoritos", "Atalhos fixados no dock da sua área de trabalho.") }
            items(snapshot.dock, key = { "dock-$it" }) { packageName ->
                val label = runCatching {
                    context.packageManager.getApplicationLabel(context.packageManager.getApplicationInfo(packageName, 0)).toString()
                }.getOrDefault(packageName)
                SpaceActionCard(label, "Aplicativo favorito", "Abrir $label", "★") {
                    context.packageManager.getLaunchIntentForPackage(packageName)?.let(context::startActivity)
                }
            }
        }
        item {
            SectionHeading("Sua área de trabalho", if (snapshot.pageCount == 0) "Adicione aplicativos pela gaveta." else
                "Página ${currentPage + 1} de ${snapshot.pageCount}. Toque em um aplicativo para abrir.")
        }
        items(pageApps, key = { "desktop-${it.packageName}" }) { desktopApp ->
            val label = runCatching {
                context.packageManager.getApplicationLabel(context.packageManager.getApplicationInfo(desktopApp.packageName, 0)).toString()
            }.getOrDefault(desktopApp.packageName)
            DesktopAppCard(
                label = label,
                packageName = desktopApp.packageName,
                onOpen = {
                    context.packageManager.getLaunchIntentForPackage(desktopApp.packageName)?.let(context::startActivity)
                },
                onRemove = {
                    workspace.removeFromDesktop(desktopApp.packageName)
                    currentPage = 0
                    refreshWorkspace++
                },
                onPin = {
                    workspace.pinToDock(desktopApp.packageName)
                    refreshWorkspace++
                }
            )
        }
        if (snapshot.pageCount > 1) {
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { currentPage = (currentPage - 1).coerceAtLeast(0) },
                        enabled = currentPage > 0, modifier = Modifier.weight(1f)) { Text("Página anterior") }
                    Button(onClick = { currentPage = (currentPage + 1).coerceAtMost(snapshot.pageCount - 1) },
                        enabled = currentPage < snapshot.pageCount - 1, modifier = Modifier.weight(1f)) { Text("Próxima página") }
                }
            }
        }
        if (weather != null) item { InfoSummaryCard("Previsão do tempo", weather) }
        if (news != null) item { InfoSummaryCard("Notícias do dia", news) }
        item { Text("Arthur Technology Group Ltd.  •  Tecnologia com propósito.",
            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp)) }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DesktopAppCard(
    label: String,
    packageName: String,
    onOpen: () -> Unit,
    onRemove: () -> Unit,
    onPin: () -> Unit
) {
    var showActions by remember { mutableStateOf(false) }
    Card(
        modifier = Modifier.fillMaxWidth().combinedClickable(
            role = Role.Button,
            onClickLabel = "abrir $label",
            onLongClickLabel = "mostrar opções de $label",
            onClick = onOpen,
            onLongClick = { showActions = true }
        ).semantics { contentDescription = "$label. Aplicativo da área de trabalho." },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(label, fontWeight = FontWeight.SemiBold)
                Text("Toque duas vezes para abrir. Pressione e segure para ver opções.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text("›", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.secondary)
        }
    }
    if (showActions) {
        AlertDialog(
            onDismissRequest = { showActions = false },
            title = { Text(label) },
            text = { Text("Escolha uma ação para este aplicativo.") },
            confirmButton = {
                TextButton(onClick = { showActions = false; onPin() }) { Text("Fixar nos favoritos") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { showActions = false; onRemove() }) { Text("Remover") }
                    TextButton(onClick = { showActions = false }) { Text("Cancelar") }
                }
            }
        )
    }
}

@Composable
private fun InfoSummaryCard(title: String, message: String) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() })
            Text(message)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppsScreen() {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var refreshWorkspace by remember { mutableStateOf(0) }
    val workspace = remember(context) { WorkspaceRepository(context) }
    val apps = remember(context) {
        val pm = context.packageManager
        try {
            @Suppress("DEPRECATION")
            pm.getInstalledApplications(PackageManager.GET_META_DATA)
                .filter { pm.getLaunchIntentForPackage(it.packageName) != null }
                .sortedBy { pm.getApplicationLabel(it).toString().lowercase() }
        } catch (_: Exception) { emptyList() }
    }
    val matches = apps.filter { context.packageManager.getApplicationLabel(it).toString().contains(query, ignoreCase = true) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        item {
            SectionHeading("Aplicativos", "${apps.size} aplicativos disponíveis neste aparelho.")
            OutlinedTextField(
                value = query, onValueChange = { query = it }, modifier = Modifier.fillMaxWidth(),
                label = { Text("Pesquisar aplicativos") },
                supportingText = { Text("Digite o nome do aplicativo que deseja encontrar.") }, singleLine = true
            )
        }
        item { Text("Toque duas vezes para abrir. Pressione e segure para adicionar à área de trabalho ou aos favoritos.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        if (matches.isEmpty()) item { Text("Nenhum aplicativo encontrado.", modifier = Modifier.padding(12.dp)) }
        else items(matches, key = { it.packageName }) { app ->
            val label = context.packageManager.getApplicationLabel(app).toString()
            var showActions by remember { mutableStateOf(false) }
            Card(
                modifier = Modifier.fillMaxWidth().combinedClickable(
                    role = Role.Button,
                    onClickLabel = "abrir $label",
                    onLongClickLabel = "adicionar $label à área de trabalho",
                    onClick = { context.packageManager.getLaunchIntentForPackage(app.packageName)?.let(context::startActivity) },
                    onLongClick = { showActions = true }
                ).semantics { contentDescription = "$label. Aplicativo instalado." },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(label, modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                    Text("›", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.secondary)
                }
            }
            if (showActions) {
                AlertDialog(
                    onDismissRequest = { showActions = false },
                    title = { Text(label) },
                    text = { Text("Onde deseja colocar este aplicativo?") },
                    confirmButton = {
                        TextButton(onClick = {
                            workspace.addToDesktop(app.packageName)
                            refreshWorkspace++
                            showActions = false
                        }) { Text("Adicionar à área de trabalho") }
                    },
                    dismissButton = {
                        Row {
                            TextButton(onClick = {
                                workspace.pinToDock(app.packageName)
                                refreshWorkspace++
                                showActions = false
                            }) { Text("Fixar favorito") }
                            TextButton(onClick = { showActions = false }) { Text("Cancelar") }
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun UtilitiesScreen(onFiles: () -> Unit, onSendFly: () -> Unit, onAccessibility: () -> Unit, onSystemSettings: () -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
        item { SectionHeading("Utilitários", "Ferramentas do Android Space e atalhos do sistema.") }
        item { SpaceActionCard("Meus arquivos", "Abrir e organizar arquivos e pastas", "Abrir o gerenciador de arquivos", "▤", onFiles) }
        item { SpaceActionCard("SendFly", "Consultar instalação e acessar o leitor parceiro", "Abrir o SendFly", "♿", onSendFly) }
        item { SpaceActionCard("Acessibilidade", "Gerenciar TalkBack e outros serviços", "Abrir configurações de acessibilidade", "◉", onAccessibility) }
        item { SpaceActionCard("Configurações do aparelho", "Abrir as configurações gerais do Android", "Abrir configurações do aparelho", "⚙", onSystemSettings) }
    }
}

@Composable
private fun SettingsScreen(onAccessibility: () -> Unit, onAppInfo: () -> Unit, onUpdates: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember(context) {
        context.getSharedPreferences(DailyBriefingReceiver.PREFS, android.content.Context.MODE_PRIVATE)
    }
    var newsEnabled by remember { mutableStateOf(prefs.getBoolean(DailyBriefingReceiver.KEY_NEWS_ENABLED, true)) }
    var weatherEnabled by remember { mutableStateOf(prefs.getBoolean(DailyBriefingReceiver.KEY_WEATHER_ENABLED, false)) }
    var showNews by remember { mutableStateOf(prefs.getBoolean("show_news_on_desktop", true)) }
    var showWeather by remember { mutableStateOf(prefs.getBoolean("show_weather_on_desktop", true)) }
    var hour by remember { mutableStateOf(prefs.getInt(DailyBriefingReceiver.KEY_NEWS_HOUR, 8)) }
    var minute by remember { mutableStateOf(prefs.getInt(DailyBriefingReceiver.KEY_NEWS_MINUTE, 0)) }

    fun saveBriefing() {
        prefs.edit()
            .putBoolean(DailyBriefingReceiver.KEY_NEWS_ENABLED, newsEnabled)
            .putBoolean(DailyBriefingReceiver.KEY_WEATHER_ENABLED, weatherEnabled)
            .putBoolean("show_news_on_desktop", showNews)
            .putBoolean("show_weather_on_desktop", showWeather)
            .putInt(DailyBriefingReceiver.KEY_NEWS_HOUR, hour)
            .putInt(DailyBriefingReceiver.KEY_NEWS_MINUTE, minute)
            .apply()
        DailyBriefingScheduler.schedule(context)
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
        item { SectionHeading("Configurações", "Preferências e informações do Android Space.") }
        item { PreferenceSwitch("Receber notícias diariamente", "Ativa o resumo de notícias no horário escolhido.", newsEnabled) {
            newsEnabled = it; saveBriefing()
        } }
        item { PreferenceSwitch("Consultar previsão do tempo", "Usa a localização do aparelho quando autorizada.", weatherEnabled) {
            weatherEnabled = it; saveBriefing()
        } }
        item { PreferenceSwitch("Mostrar notícias na área de trabalho", "Exibe o último resumo recebido na tela inicial.", showNews) {
            showNews = it; saveBriefing()
        } }
        item { PreferenceSwitch("Mostrar clima na área de trabalho", "Exibe o último resumo do tempo na tela inicial.", showWeather) {
            showWeather = it; saveBriefing()
        } }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Horário do resumo diário", fontWeight = FontWeight.Bold)
                    Text("%02d:%02d".format(hour, minute), style = MaterialTheme.typography.headlineMedium)
                    Button(onClick = {
                        android.app.TimePickerDialog(context, { _, selectedHour, selectedMinute ->
                            hour = selectedHour
                            minute = selectedMinute
                            saveBriefing()
                        }, hour, minute, true).show()
                    }, modifier = Modifier.fillMaxWidth()) { Text("Escolher horário") }
                }
            }
        }
        item { SpaceActionCard("Acessibilidade do Android", "Configurar o TalkBack e os serviços ativos", "Abrir configurações de acessibilidade", "◉", onAccessibility) }
        item { SpaceActionCard("Informações do aplicativo", "Permissões, notificações e armazenamento", "Abrir informações do Android Space", "ⓘ", onAppInfo) }
        item { SpaceActionCard("Atualizações", "Consultar versão e comunicados", "Abrir a central de atualizações", "↻", onUpdates) }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("Android Space 5.4", fontWeight = FontWeight.Bold)
                    Text("Interface principal em Jetpack Compose. Acessibilidade semântica e navegação fazem parte da estrutura.")
                }
            }
        }
    }
}

@Composable
private fun PreferenceSwitch(title: String, detail: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, fontWeight = FontWeight.SemiBold)
                Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                modifier = Modifier.semantics {
                    contentDescription = title
                    stateDescription = if (checked) "Ativado" else "Desativado"
                }
            )
        }
    }
}

@Composable
private fun SectionHeading(title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(bottom = 4.dp)) {
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
            modifier = Modifier.semantics { heading() })
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SpaceActionCard(title: String, detail: String, actionLabel: String, symbol: String, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().height(92.dp)
            .clickable(role = Role.Button, onClickLabel = actionLabel, onClick = onClick)
            .semantics { contentDescription = "$title. $detail."; stateDescription = "Disponível" },
        shape = RoundedCornerShape(19.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(14.dp), modifier = Modifier.size(50.dp)) {
                androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                    Text(symbol, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleMedium)
                Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text("›", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.secondary)
        }
    }
}
