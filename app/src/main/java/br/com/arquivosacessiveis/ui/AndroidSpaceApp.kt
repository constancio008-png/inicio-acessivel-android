package br.com.arquivosacessiveis.ui

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import br.com.arquivosacessiveis.GrokAssistantActivity
import br.com.arquivosacessiveis.LauncherActivity
import br.com.arquivosacessiveis.MainActivity
import br.com.arquivosacessiveis.SendFlyCompanionActivity

private data class Destination(val route: String, val label: String, val description: String, val symbol: String)
private val destinations = listOf(
    Destination("home", "Início", "Voltar para a área principal do Android Space", "⌂"),
    Destination("apps", "Aplicativos", "Pesquisar e abrir aplicativos instalados", "▦"),
    Destination("utilities", "Utilitários", "Abrir ferramentas e recursos", "⚙"),
    Destination("settings", "Configurações", "Configurar e conhecer o Android Space", "☷")
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AndroidSpaceApp(openUpdatesOnStart: Boolean = false) {
    val context = LocalContext.current
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    LaunchedEffect(openUpdatesOnStart) {
        if (openUpdatesOnStart) context.startActivity(
            Intent(context, LauncherActivity::class.java).putExtra(LauncherActivity.EXTRA_OPEN_UPDATES, true)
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
        NavHost(navController = nav, startDestination = "home", modifier = Modifier.padding(padding)) {
            composable("home") { HomeScreen(
                onApps = { nav.navigate("apps") },
                onAssistant = { context.startActivity(Intent(context, GrokAssistantActivity::class.java)) },
                onSendFly = { context.startActivity(Intent(context, SendFlyCompanionActivity::class.java)) },
                onFiles = { context.startActivity(Intent(context, MainActivity::class.java)) },
                onUpdates = { context.startActivity(Intent(context, LauncherActivity::class.java).putExtra(LauncherActivity.EXTRA_OPEN_UPDATES, true)) },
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
                onUpdates = { context.startActivity(Intent(context, LauncherActivity::class.java).putExtra(LauncherActivity.EXTRA_OPEN_UPDATES, true)) }
            ) }
        }
    }
}

@Composable
private fun HomeScreen(
    onApps: () -> Unit, onAssistant: () -> Unit, onSendFly: () -> Unit,
    onFiles: () -> Unit, onUpdates: () -> Unit, onAccessibility: () -> Unit
) {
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
        item { Text("Arthur Technology Group Ltd.  •  Tecnologia com propósito.",
            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp)) }
    }
}

@Composable
private fun AppsScreen() {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    val apps = remember {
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
        if (matches.isEmpty()) item { Text("Nenhum aplicativo encontrado.", modifier = Modifier.padding(12.dp)) }
        else items(matches, key = { it.packageName }) { app ->
            val label = context.packageManager.getApplicationLabel(app).toString()
            SpaceActionCard(label, "Aplicativo instalado", "Abrir $label", "●") {
                context.packageManager.getLaunchIntentForPackage(app.packageName)?.let(context::startActivity)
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
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
        item { SectionHeading("Configurações", "Preferências e informações do Android Space.") }
        item { SpaceActionCard("Acessibilidade do Android", "Configurar o TalkBack e os serviços ativos", "Abrir configurações de acessibilidade", "◉", onAccessibility) }
        item { SpaceActionCard("Informações do aplicativo", "Permissões, notificações e armazenamento", "Abrir informações do Android Space", "ⓘ", onAppInfo) }
        item { SpaceActionCard("Atualizações", "Consultar versão e comunicados", "Abrir a central de atualizações", "↻", onUpdates) }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("Android Space 5.4", fontWeight = FontWeight.Bold)
                    Text("Nova arquitetura de interface baseada em Jetpack Compose. Acessibilidade semântica e navegação são tratadas como parte da estrutura.")
                }
            }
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
