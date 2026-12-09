package br.com.rttechnologygroup.rtkeyboard

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val TtsInk = Color(0xFF09111F)
private val TtsPanel = Color(0xFF142238)
private val TtsCyan = Color(0xFF69E2F2)
private val TtsViolet = Color(0xFF9B8CFF)

class RTTTSSettingsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { RTTTSSettingsScreen(
            onOpenConsole = { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://console.x.ai/"))) },
            onOpenSystem = {\n                val ttsSettings = Intent("com.android.settings.TTS_SETTINGS")\n                if (ttsSettings.resolveActivity(packageManager) != null) startActivity(ttsSettings)\n                else startActivity(Intent(Settings.ACTION_SETTINGS))\n            }
        ) }
    }
}

@Composable
private fun RTTTSSettingsScreen(onOpenConsole: () -> Unit, onOpenSystem: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember { context.getSharedPreferences("rt_tts_settings", android.content.Context.MODE_PRIVATE) }
    val scope = rememberCoroutineScope()
    var key by remember { mutableStateOf("") }
    var connected by remember { mutableStateOf(RTTTSKeyStore.hasKey(context)) }
    var voice by remember { mutableStateOf(prefs.getString("voice", "eve") ?: "eve") }
    var speed by remember { mutableFloatStateOf(prefs.getInt("speed", 100).toFloat()) }
    var contextAi by remember { mutableStateOf(prefs.getBoolean("context_ai", false)) }
    var mode by remember { mutableStateOf(prefs.getString("reading_mode", "auto") ?: "auto") }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf(if (connected) "Chave xAI protegida neste aparelho." else "Conecte sua conta xAI para ativar o RT TTS.") }
    var failure by remember { mutableStateOf(false) }
    val voices = listOf("eve" to "Eve · expressiva", "ara" to "Ara · acolhedora", "rex" to "Rex · confiante", "sal" to "Sal · equilibrada", "leo" to "Leo · firme")
    MaterialTheme(colorScheme = darkColorScheme(primary = TtsCyan, secondary = TtsViolet, background = TtsInk, surface = TtsPanel, onBackground = Color(0xFFF3F6FF), onSurface = Color(0xFFF3F6FF))) {
        Surface(Modifier.fillMaxSize(), color = TtsInk) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Surface(shape = RoundedCornerShape(18.dp), color = Color(0xFF1C3450), modifier = Modifier.size(58.dp)) {
                        Box(contentAlignment = Alignment.Center) { Text("RT", color = TtsCyan, fontSize = 22.sp, fontWeight = FontWeight.Black) }
                    }
                    Column { Text("RT TTS", fontSize = 30.sp, fontWeight = FontWeight.ExtraBold); Text("INTELLIGENT VOICE ENGINE", color = TtsCyan, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                }
                Surface(shape = RoundedCornerShape(28.dp), color = TtsPanel, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.background(Brush.linearGradient(listOf(Color(0xFF203B5A), Color(0xFF302A58)))).padding(22.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Sua voz. Seu jeito. Seu Android.", fontSize = 23.sp, fontWeight = FontWeight.Bold)
                        Text("Síntese expressiva, inteligência contextual opcional e integração nativa com o sistema.", color = Color(0xFFD7E3F4))
                        Surface(color = if (connected) Color(0xFF174A42) else Color(0xFF60452A), shape = RoundedCornerShape(50)) {
                            Text(if (connected) "● CONTA XAI CONECTADA" else "● CONFIGURAÇÃO PENDENTE", Modifier.padding(horizontal = 12.dp, vertical = 8.dp), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                TtsSection("01 · CONEXÃO XAI", "Uma chave exclusiva para a voz Grok.")
                TtsCard {
                    Text("Chave de API", fontWeight = FontWeight.Bold)
                    Text("Crie uma chave no console oficial da xAI. O RT TTS guarda a chave cifrada pelo Android Keystore.", color = Color(0xFFB9C8DA))
                    OutlinedButton(onClick = onOpenConsole, modifier = Modifier.fillMaxWidth()) { Text("Abrir console xAI · criar chave") }
                    OutlinedTextField(value = key, onValueChange = { key = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Chave xAI") }, singleLine = true, visualTransformation = PasswordVisualTransformation())
                    Button(enabled = !busy && key.isNotBlank(), onClick = {
                        busy = true; failure = false
                        scope.launch {
                            val result = withContext(Dispatchers.IO) { runCatching { RTTTSKeyStore.save(context, key.trim()); GrokTtsClient.test(context) } }
                            result.onSuccess { message = it; connected = true; key = "" }.onFailure { message = it.message ?: "Não foi possível conectar."; failure = true }
                            busy = false
                        }
                    }, modifier = Modifier.fillMaxWidth()) { Text(if (busy) "Validando conexão…" else "Proteger chave e testar conexão") }
                    TextButton(enabled = connected && !busy, onClick = {
                        busy = true
                        scope.launch { val result = withContext(Dispatchers.IO) { runCatching { GrokTtsClient.test(context) } }; result.onSuccess { message = it; failure = false }.onFailure { message = it.message ?: "Falha no teste"; failure = true }; busy = false }
                    }) { Text("Testar chave salva") }
                    if (connected) TextButton(onClick = { RTTTSKeyStore.clear(context); connected = false; message = "Chave removida do armazenamento protegido." }) { Text("Remover chave xAI") }
                    Text(message, color = if (failure) Color(0xFFFF8A80) else TtsCyan)
                }
                TtsSection("02 · IDENTIDADE DA VOZ", "Escolha como o RT TTS fala com você.")
                TtsCard {
                    Text("Voz principal", fontWeight = FontWeight.Bold)
                    voices.forEach { item ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = voice == item.first, onClick = { voice = item.first; prefs.edit().putString("voice", voice).apply() })
                            Text(item.second)
                        }
                    }
                    Text("Velocidade · " + String.format("%.2f", speed / 100f) + "×", fontWeight = FontWeight.Bold)
                    Slider(value = speed, onValueChange = { speed = it }, valueRange = 70f..150f, onValueChangeFinished = { prefs.edit().putInt("speed", speed.toInt()).apply() })
                    Text("A velocidade é aplicada às próximas frases.", color = Color(0xFFB9C8DA), fontSize = 12.sp)
                }
                TtsSection("03 · INTELIGÊNCIA DE CONTEXTO", "A IA entende a intenção antes da síntese.")
                TtsCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) { Text("Expressividade com IA", fontWeight = FontWeight.Bold); Text("Adapta a entrega sem inventar ou reescrever o conteúdo.", color = Color(0xFFB9C8DA)) }
                        Switch(checked = contextAi, onCheckedChange = { contextAi = it; prefs.edit().putBoolean("context_ai", it).apply() })
                    }
                    AnimatedVisibility(contextAi) {
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            listOf("auto" to "Automático · identifica o contexto", "emotional" to "Emocional · acolhedor e expressivo", "informative" to "Informativo · notícias e textos", "neutral" to "Neutro · leitura objetiva").forEach { item ->
                                Row(verticalAlignment = Alignment.CenterVertically) { RadioButton(selected = mode == item.first, onClick = { mode = item.first; prefs.edit().putString("reading_mode", mode).apply() }); Text(item.second) }
                            }
                            Text("Botões e controles curtos continuam com leitura direta para evitar atrasos.", color = TtsCyan, fontSize = 13.sp)
                        }
                    }
                }
                TtsSection("04 · INTEGRAÇÃO ANDROID", "Defina o mecanismo de fala do aparelho.")
                TtsCard {
                    Button(onClick = onOpenSystem, modifier = Modifier.fillMaxWidth()) { Text("Abrir configurações de síntese de fala") }
                    Text("Na tela do Android, escolha RT TTS como mecanismo preferencial. O mecanismo só poderá sintetizar após configurar a chave xAI.", color = Color(0xFFB9C8DA), fontSize = 13.sp)
                }
                Text("RT TECHNOLOGY GROUP  ·  RT TTS", color = Color(0xFF7F91A9), fontSize = 11.sp, modifier = Modifier.align(Alignment.CenterHorizontally).padding(vertical = 12.dp))
            }
        }
    }
}

@Composable private fun TtsSection(title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(title, color = TtsCyan, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.semantics { heading() })
        Text(subtitle, color = Color(0xFFB9C8DA), fontSize = 13.sp)
    }
}

@Composable private fun TtsCard(content: @Composable ColumnScope.() -> Unit) {
    Surface(color = TtsPanel, shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}