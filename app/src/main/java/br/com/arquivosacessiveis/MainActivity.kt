package br.com.arquivosacessiveis

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.view.View
import android.view.ViewGroup
import android.view.accessibility.AccessibilityManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import android.speech.tts.TextToSpeech
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import android.os.StatFs

class MainActivity : Activity(), TextToSpeech.OnInitListener {
    private lateinit var root: LinearLayout
    private lateinit var list: LinearLayout
    private lateinit var pathLabel: TextView
    private var currentDir: File = Environment.getExternalStorageDirectory()
    private var tts: TextToSpeech? = null
    private var pendingSource: File? = null
    private var pendingMove = false
    private var choosingDestination = false
    private var apkOnly = false
    private var showHidden = false
    private var sortMode = 0
    private val sortLabels = arrayOf("Nome: A a Z", "Nome: Z a A", "Mais recentes primeiro", "Maior tamanho primeiro")
    private val prefs by lazy { getSharedPreferences("file_manager_preferences", MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this, this)
        buildUi()
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) tts?.language = Locale("pt", "BR")
    }

    override fun onResume() {
        super.onResume()
        if (hasStorageAccess()) showChildren(currentDir)
        else showPermissionScreen()
    }

    private fun hasStorageAccess(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
        }
    }

    private fun requestStorageAccess() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:$packageName")))
            } catch (_: Exception) {
                try { startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)) }
                catch (_: Exception) { speakToast("Abra Acesso especial a apps e permita gerenciar todos os arquivos.") }
            }
        } else {
            requestPermissions(arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE), REQUEST_STORAGE)
        }
    }

    private fun showPermissionScreen() {
        list.removeAllViews()
        list.addView(TextView(this).apply {
            text = "Para funcionar como gerenciador de arquivos, este aplicativo precisa de acesso ao armazenamento compartilhado. Toque em Permitir acesso e ative permitir gerenciamento de todos os arquivos nas configurações do Android. Depois, volte para este aplicativo."
            textSize = 19f
            setPadding(dp(12), dp(16), dp(12), dp(16))
        })
        list.addView(actionButton("Permitir acesso ao armazenamento", "Abre as configurações de acesso a todos os arquivos") { requestStorageAccess() })
        announce("Permissão de armazenamento necessária. Ative o acesso a todos os arquivos e volte ao aplicativo.")
    }

    private fun buildUi() {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(14), dp(18), dp(14))
            setBackgroundColor(0xFFF3F6FB.toInt())
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
        }
        root.addView(TextView(this).apply {
            text = "ARQUIVOS ACESSÍVEIS"
            textSize = 25f
            setTypeface(null, android.graphics.Typeface.BOLD)
            setTextColor(0xFF142B4D.toInt())
            contentDescription = "Arquivos Acessíveis. Gerenciador de arquivos."
            setPadding(0, dp(5), 0, dp(3))
        })
        root.addView(TextView(this).apply {
            text = "OREO DANÇANTE  •  SEU ESPAÇO, DO SEU JEITO"
            textSize = 12f
            setTextColor(0xFF315F9D.toInt())
            setPadding(0, 0, 0, dp(13))
            contentDescription = "Edição Oreo Dançante. Seu espaço, do seu jeito."
        })
        pathLabel = TextView(this).apply {
            textSize = 15f
            setTextColor(0xFF142B4D.toInt())
            setPadding(dp(13), dp(13), dp(13), dp(13))
            contentDescription = "Caminho da pasta atual"
            setBackgroundColor(0xFFE2EBF8.toInt())
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
        }
        root.addView(pathLabel, LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = dp(10)
        })
        root.addView(actionButton("Memória interna", "Vai para a raiz do armazenamento compartilhado") {
            if (hasStorageAccess()) { currentDir = Environment.getExternalStorageDirectory(); apkOnly = false; choosingDestination = false; showChildren(currentDir) }
            else showPermissionScreen()
        })
        root.addView(actionButton("Pesquisar arquivos", "Pesquisa pelo nome dentro da pasta atual e suas subpastas") { searchItems() })
        root.addView(actionButton("Criar pasta", "Cria uma pasta dentro da pasta atual") { createFolder() })
        root.addView(actionButton("Voltar uma pasta", "Sobe para a pasta anterior") { goUp() })
        root.addView(actionButton("Mais ferramentas", "Abre favoritos, recentes, armazenamento, ordenação, instalação de APK e filtros") { showMoreFeatures() })
        root.addView(actionButton("Atualizar conteúdo", "Lê novamente os arquivos da pasta atual") { showChildren(currentDir) })
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            contentDescription = "Lista de arquivos e pastas. Deslize para percorrer os itens."
        }
        list = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
        }
        scroll.addView(list)
        root.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        setContentView(root)
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun actionButton(label: String, description: String, action: () -> Unit): Button =
        Button(this).apply {
            text = label
            contentDescription = "$label. $description."
            textSize = 17f
            isFocusable = true
            isSoundEffectsEnabled = true
            minHeight = dp(56)
            isAllCaps = false
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                .apply { setMargins(0, dp(2), 0, dp(2)) }
            setOnClickListener { playSoundEffect(android.view.SoundEffectConstants.CLICK); action() }
        }

    private fun showChildren(dir: File, filter: String? = null) {
        if (!hasStorageAccess()) { showPermissionScreen(); return }
        currentDir = dir
        pathLabel.text = "Pasta atual: " + (dir.absolutePath ?: "armazenamento")
        list.removeAllViews()
        if (choosingDestination) {
            list.addView(actionButton("Selecionar esta pasta como destino", "Confirma esta pasta para copiar ou mover o item") {
                val source = pendingSource
                if (source != null) performCopyMove(source, currentDir, pendingMove)
            })
        }
        val files = try {
            dir.listFiles()?.filter { file ->
                (showHidden || !file.isHidden) &&
                    (filter == null || file.name.contains(filter, true)) &&
                    (!apkOnly || file.isDirectory || file.extension.equals("apk", true))
            }?.sortedWith { a, b ->
                if (a.isDirectory != b.isDirectory) return@sortedWith if (a.isDirectory) -1 else 1
                when (sortMode) {
                    1 -> b.name.compareTo(a.name, ignoreCase = true)
                    2 -> b.lastModified().compareTo(a.lastModified())
                    3 -> b.length().compareTo(a.length())
                    else -> a.name.compareTo(b.name, ignoreCase = true)
                }
            } ?: emptyList()
        } catch (_: Exception) {
            speakToast("Não foi possível ler esta pasta.")
            emptyList()
        }
        list.addView(TextView(this).apply {
            text = "Itens encontrados: ${files.size}"
            textSize = 18f
            setTypeface(null, android.graphics.Typeface.BOLD)
            setTextColor(0xFF142B4D.toInt())
            contentDescription = "${files.size} itens encontrados nesta pasta."
            setPadding(dp(8), dp(12), dp(8), dp(12))
        })
        if (files.isEmpty()) list.addView(TextView(this).apply {
            text = "Nenhum arquivo ou pasta encontrado."
            textSize = 18f
            setPadding(dp(8), dp(12), dp(8), dp(12))
        })
        files.forEach { file ->
            val favoriteMark = if (isFavorite(file)) "Favorito. " else ""
            val label = favoriteMark + (if (file.isDirectory) "Pasta: " else "Arquivo: ") + file.name +
                if (file.isFile) ", tamanho " + formatSize(file.length()) else ""
            list.addView(actionButton(label, if (file.isDirectory) "Abre a pasta" else "Abre as ações do arquivo") {
                if (file.isDirectory) {
                    currentDir = file
                    showChildren(file)
                } else if (apkOnly && file.extension.equals("apk", true)) {
                    confirmInstallApk(file)
                } else showItemActions(file)
            })
        }
        announce("Pasta carregada. ${files.size} itens.")
    }

    private fun showItemActions(file: File) {
        addRecent(file)
        val actions = if (file.isDirectory)
            arrayOf("Abrir pasta", "Renomear", "Copiar pasta", "Mover pasta", "Excluir", "Informações", if (isFavorite(file)) "Remover dos favoritos" else "Adicionar aos favoritos", "Compactar em ZIP")
        else if (file.extension.equals("zip", true))
            arrayOf("Abrir arquivo", "Compartilhar", "Renomear", "Copiar", "Mover", "Excluir", "Informações", "Instalar APK se compatível", if (isFavorite(file)) "Remover dos favoritos" else "Adicionar aos favoritos", "Compactar em ZIP", "Extrair ZIP aqui")
        else
            arrayOf("Abrir arquivo", "Compartilhar", "Renomear", "Copiar", "Mover", "Excluir", "Informações", "Instalar APK se compatível", if (isFavorite(file)) "Remover dos favoritos" else "Adicionar aos favoritos", "Compactar em ZIP")
        AlertDialog.Builder(this).setTitle(file.name).setItems(actions) { _, which ->
            if (file.isDirectory) when (which) {
                0 -> { currentDir = file; showChildren(file) }
                1 -> renameItem(file)
                2 -> startCopyMove(file, false)
                3 -> startCopyMove(file, true)
                4 -> confirmDelete(file)
                5 -> announce("Pasta " + file.name + ". Caminho: " + file.absolutePath)
                6 -> toggleFavorite(file)
                7 -> compressItem(file)
            } else when (which) {
                0 -> openFile(file)
                1 -> shareFile(file)
                2 -> renameItem(file)
                3 -> startCopyMove(file, false)
                4 -> startCopyMove(file, true)
                5 -> confirmDelete(file)
                6 -> announce("Arquivo " + file.name + ". Tamanho: " + formatSize(file.length()) + ". Caminho: " + file.absolutePath)
                7 -> if (file.extension.equals("apk", true)) confirmInstallApk(file) else speakToast("Este arquivo não é APK.")
                8 -> toggleFavorite(file)
                9 -> compressItem(file)
                10 -> extractZip(file)
            }
        }.show()
    }

    private fun showMoreFeatures() {
        val options = arrayOf(
            "Meus favoritos", "Arquivos recentes", "Análise do armazenamento",
            "Alterar ordenação: " + sortLabels[sortMode],
            if (showHidden) "Ocultar arquivos ocultos" else "Mostrar arquivos ocultos",
            "Criar arquivo de texto", "Filtrar por tipo de arquivo",
            "Localizar e instalar APK", "Cancelar operação / mostrar tudo"
        )
        AlertDialog.Builder(this).setTitle("Ferramentas do gerenciador").setItems(options) { _, which ->
            when (which) {
                0 -> showSavedList("Meus favoritos", true)
                1 -> showSavedList("Arquivos recentes", false)
                2 -> showStorageOverview()
                3 -> { sortMode = (sortMode + 1) % sortLabels.size; showChildren(currentDir); announce("Ordenação: " + sortLabels[sortMode] + ".") }
                4 -> { showHidden = !showHidden; showChildren(currentDir); announce(if (showHidden) "Arquivos ocultos visíveis." else "Arquivos ocultos escondidos.") }
                5 -> createTextFile()
                6 -> filterByType()
                7 -> { apkOnly = true; scanApksAcrossStorage() }
                8 -> { pendingSource = null; choosingDestination = false; apkOnly = false; showChildren(currentDir); announce("Operação cancelada. Todos os arquivos serão mostrados.") }
            }
        }.show()
    }

    private fun isFavorite(file: File): Boolean =
        prefs.getStringSet("favorites", emptySet())?.contains(file.absolutePath) == true

    private fun toggleFavorite(file: File) {
        val paths = prefs.getStringSet("favorites", emptySet())?.toMutableSet() ?: mutableSetOf()
        val added = if (paths.contains(file.absolutePath)) { paths.remove(file.absolutePath); false }
                    else { paths.add(file.absolutePath); true }
        prefs.edit().putStringSet("favorites", paths).apply()
        announce(if (added) file.name + " adicionado aos favoritos." else file.name + " removido dos favoritos.")
        showChildren(currentDir)
    }

    private fun addRecent(file: File) {
        val paths = prefs.getString("recent", "").orEmpty().split("\n")
            .filter { it.isNotBlank() && it != file.absolutePath }.toMutableList()
        paths.add(0, file.absolutePath)
        prefs.edit().putString("recent", paths.take(100).joinToString("\n")).apply()
    }

    private fun showSavedList(title: String, favorites: Boolean) {
        val paths = if (favorites) prefs.getStringSet("favorites", emptySet())?.toList().orEmpty()
                    else prefs.getString("recent", "").orEmpty().split("\n").filter { it.isNotBlank() }
        val files = paths.map { File(it) }.filter { it.exists() }
        list.removeAllViews()
        list.addView(TextView(this).apply { text = title + ": " + files.size; textSize = 19f; setPadding(dp(8), dp(12), dp(8), dp(12)) })
        list.addView(actionButton("Voltar à pasta atual", "Retorna à pasta atual") { showChildren(currentDir) })
        files.forEach { file ->
            list.addView(actionButton((if (file.isDirectory) "Pasta: " else "Arquivo: ") + file.name, file.absolutePath) {
                if (file.isDirectory) { currentDir = file; showChildren(file) } else showItemActions(file)
            })
        }
        announce(title + ". " + files.size + " itens.")
    }

    private fun showStorageOverview() {
        try {
            val stats = StatFs(Environment.getExternalStorageDirectory().absolutePath)
            val total = stats.totalBytes
            val free = stats.availableBytes
            val used = (total - free).coerceAtLeast(0)
            val percent = if (total > 0) used * 100 / total else 0
            val message = "Usado: " + formatSize(used) + " (" + percent + "%)\nDisponível: " + formatSize(free) + "\nCapacidade total: " + formatSize(total) + "\n\nPasta atual: " + currentDir.absolutePath
            AlertDialog.Builder(this).setTitle("Análise do armazenamento").setMessage(message).setPositiveButton("OK", null).show()
            announce("Armazenamento usado " + formatSize(used) + ". Disponível " + formatSize(free) + ". Total " + formatSize(total) + ".")
        } catch (_: Exception) { speakToast("Não foi possível consultar o armazenamento.") }
    }

    private fun createTextFile() {
        val fields = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(8), dp(16), dp(4)) }
        val name = EditText(this).apply { hint = "Nome do arquivo, exemplo notas.txt"; contentDescription = "Nome do arquivo de texto"; setSingleLine(true) }
        val body = EditText(this).apply { hint = "Conteúdo do arquivo"; contentDescription = "Conteúdo do arquivo de texto"; minLines = 4; gravity = android.view.Gravity.TOP }
        fields.addView(name); fields.addView(body)
        AlertDialog.Builder(this).setTitle("Novo arquivo de texto").setView(fields)
            .setPositiveButton("Salvar") { _, _ ->
                var fileName = name.text.toString().trim()
                if (fileName.isBlank()) { speakToast("Digite o nome do arquivo."); return@setPositiveButton }
                if (!fileName.contains('.')) fileName += ".txt"
                val target = File(currentDir, fileName)
                if (target.exists()) { speakToast("Já existe um item com esse nome."); return@setPositiveButton }
                try { target.writeText(body.text.toString(), Charsets.UTF_8); showChildren(currentDir); announce("Arquivo " + fileName + " criado.") }
                catch (_: Exception) { speakToast("Não foi possível salvar o arquivo.") }
            }.setNegativeButton("Cancelar", null).show()
    }

    private fun filterByType() {
        val types = arrayOf("Imagens", "Áudios", "Vídeos", "Documentos", "Arquivos APK", "Arquivos ZIP")
        val extensions = arrayOf(
            setOf("jpg", "jpeg", "png", "gif", "webp", "bmp", "heic"),
            setOf("mp3", "wav", "ogg", "m4a", "aac", "flac"),
            setOf("mp4", "mkv", "mov", "webm", "3gp"),
            setOf("pdf", "txt", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "rtf", "odt"),
            setOf("apk"), setOf("zip")
        )
        AlertDialog.Builder(this).setTitle("Filtrar por tipo").setItems(types) { _, which ->
            val found = mutableListOf<File>()
            fun scan(dir: File) {
                dir.listFiles()?.forEach { file ->
                    if (!showHidden && file.isHidden) return@forEach
                    if (file.isFile && file.extension.lowercase(Locale.ROOT) in extensions[which]) found.add(file)
                    if (file.isDirectory && !file.name.equals("Android", true)) scan(file)
                }
            }
            try { scan(currentDir) } catch (_: Exception) {}
            list.removeAllViews()
            list.addView(TextView(this).apply { text = types[which] + " encontrados: " + found.size; textSize = 18f })
            found.take(500).forEach { file ->
                list.addView(actionButton(file.name + ", " + formatSize(file.length()), file.absolutePath) { showItemActions(file) })
            }
            announce("Filtro " + types[which] + " concluído. " + found.size + " arquivos encontrados.")
        }.show()
    }

    private fun compressItem(source: File) {
        val target = File(source.parentFile, source.name + ".zip")
        if (target.exists()) { speakToast("Já existe um arquivo " + target.name + "."); return }
        try {
            ZipOutputStream(FileOutputStream(target).buffered()).use { zip ->
                fun add(file: File, base: File) {
                    if (file.isDirectory) {
                        val children = file.listFiles() ?: emptyArray()
                        if (children.isEmpty()) {
                            val entryName = base.toPath().relativize(file.toPath()).toString().replace(File.separatorChar, '/') + "/"
                            zip.putNextEntry(ZipEntry(entryName)); zip.closeEntry()
                        } else children.forEach { add(it, base) }
                    } else {
                        val entryName = base.toPath().relativize(file.toPath()).toString().replace(File.separatorChar, '/')
                        zip.putNextEntry(ZipEntry(entryName))
                        FileInputStream(file).use { it.copyTo(zip) }
                        zip.closeEntry()
                    }
                }
                add(source, source.parentFile ?: currentDir)
            }
            showChildren(currentDir)
            announce("Arquivo compactado: " + target.name + ". Tamanho " + formatSize(target.length()) + ".")
        } catch (_: Exception) {
            target.delete()
            speakToast("Não foi possível compactar este item.")
        }
    }

    private fun extractZip(zipFile: File) {
        val target = File(currentDir, zipFile.nameWithoutExtension)
        if (target.exists()) { speakToast("A pasta " + target.name + " já existe. Remova ou renomeie antes de extrair."); return }
        try {
            if (!target.mkdirs()) throw Exception("Falha ao criar pasta")
            ZipInputStream(FileInputStream(zipFile).buffered()).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    val out = File(target, entry.name)
                    val canonicalRoot = target.canonicalPath + File.separator
                    if (out.canonicalPath != target.canonicalPath && !out.canonicalPath.startsWith(canonicalRoot)) {
                        throw SecurityException("Entrada ZIP fora da pasta de destino")
                    }
                    if (entry.isDirectory) out.mkdirs() else {
                        out.parentFile?.mkdirs()
                        FileOutputStream(out).use { zip.copyTo(it) }
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }
            showChildren(currentDir)
            announce("Arquivo " + zipFile.name + " extraído para a pasta " + target.name + ".")
        } catch (_: Exception) {
            deleteRecursively(target)
            speakToast("Não foi possível extrair este ZIP. Pode estar danificado ou faltar espaço.")
        }
    }

    private fun createFolder() {
        val input = EditText(this).apply { hint = "Nome da nova pasta"; contentDescription = "Nome da nova pasta"; setSingleLine(true) }
        AlertDialog.Builder(this).setTitle("Criar pasta").setView(input)
            .setPositiveButton("Criar") { _, _ ->
                val name = input.text.toString().trim()
                if (name.isBlank()) { speakToast("Digite um nome."); return@setPositiveButton }
                val ok = File(currentDir, name).mkdir()
                if (ok) { showChildren(currentDir); announce("Pasta $name criada.") }
                else speakToast("Não foi possível criar a pasta.")
            }.setNegativeButton("Cancelar", null).show()
    }

    private fun renameItem(file: File) {
        val input = EditText(this).apply { setText(file.name); contentDescription = "Novo nome para ${file.name}"; setSingleLine(true) }
        AlertDialog.Builder(this).setTitle("Renomear item").setView(input)
            .setPositiveButton("Renomear") { _, _ ->
                val name = input.text.toString().trim()
                if (name.isBlank()) { speakToast("O nome não pode ficar vazio."); return@setPositiveButton }
                val dest = File(file.parentFile, name)
                if (dest.exists()) { speakToast("Já existe um item com esse nome."); return@setPositiveButton }
                if (file.renameTo(dest)) { showChildren(currentDir); announce("Item renomeado para $name.") }
                else speakToast("Não foi possível renomear este item.")
            }.setNegativeButton("Cancelar", null).show()
    }

    private fun confirmDelete(file: File) {
        AlertDialog.Builder(this).setTitle("Excluir ${file.name}?")
            .setMessage("Esta ação pode não ser reversível.")
            .setPositiveButton("Excluir") { _, _ ->
                if (deleteRecursively(file)) { showChildren(currentDir); announce("${file.name} excluído.") }
                else speakToast("Não foi possível excluir este item.")
            }.setNegativeButton("Cancelar", null).show()
    }

    private fun deleteRecursively(file: File): Boolean {
        if (file.isDirectory) file.listFiles()?.forEach { if (!deleteRecursively(it)) return false }
        return file.delete()
    }

    private fun startCopyMove(file: File, move: Boolean) {
        pendingSource = file
        pendingMove = move
        choosingDestination = true
        apkOnly = false
        announce("Navegue até a pasta de destino e ative Selecionar esta pasta como destino.")
        showChildren(currentDir)
    }

    private fun performCopyMove(source: File, destination: File, move: Boolean) {
        if (destination == source || destination.absolutePath.startsWith(source.absolutePath + File.separator)) {
            speakToast("Não é possível copiar ou mover uma pasta para dentro dela mesma.")
            return
        }
        val target = File(destination, source.name)
        if (target.exists()) { speakToast("Já existe um item com esse nome no destino."); return }
        try {
            if (move) {
                if (!source.renameTo(target)) {
                    copyRecursively(source, target)
                    if (!deleteRecursively(source)) throw Exception("Não foi possível apagar a origem")
                }
            } else copyRecursively(source, target)
            pendingSource = null; choosingDestination = false
            showChildren(currentDir)
            announce(if (move) "Item movido." else "Item copiado.")
        } catch (_: Exception) {
            if (target.exists()) deleteRecursively(target)
            speakToast("Não foi possível concluir a operação neste local.")
        }
    }

    private fun copyRecursively(source: File, target: File) {
        if (source.isDirectory) {
            if (!target.mkdirs()) throw Exception("Não foi possível criar a pasta")
            source.listFiles()?.forEach { copyRecursively(it, File(target, it.name)) }
        } else {
            FileInputStream(source).use { input ->
                FileOutputStream(target).use { output -> input.copyTo(output) }
            }
        }
    }

    private fun searchItems() {
        val input = EditText(this).apply { hint = "Nome ou parte do nome"; contentDescription = "Nome ou parte do nome"; setSingleLine(true) }
        AlertDialog.Builder(this).setTitle("Pesquisar arquivos").setView(input)
            .setPositiveButton("Pesquisar") { _, _ ->
                val query = input.text.toString().trim()
                if (query.isBlank()) showChildren(currentDir) else {
                    val results = mutableListOf<File>()
                    fun scan(dir: File) {
                        dir.listFiles()?.forEach { f ->
                            if (f.name.contains(query, true)) results.add(f)
                            if (f.isDirectory && !f.name.equals("Android", true)) scan(f)
                        }
                    }
                    try { scan(currentDir) } catch (_: Exception) {}
                    list.removeAllViews()
                    list.addView(TextView(this).apply { text = "Resultados: ${results.size}"; textSize = 18f })
                    results.take(500).forEach { f -> list.addView(actionButton((if (f.isDirectory) "Pasta: " else "Arquivo: ") + f.name, f.absolutePath) {
                        if (f.isDirectory) { currentDir = f; showChildren(f) } else showItemActions(f)
                    }) }
                    announce("Pesquisa concluída. ${results.size} resultados.")
                }
            }.setNegativeButton("Cancelar", null).show()
    }

    private fun goUp() {
        if (choosingDestination && currentDir == Environment.getExternalStorageDirectory()) {
            speakToast("Você já está na raiz. Escolha esta pasta ou navegue para outra.")
            return
        }
        val parent = currentDir.parentFile
        if (parent != null && parent.canRead()) { currentDir = parent; showChildren(parent) }
        else speakToast("Você já está na pasta inicial.")
    }

    private fun confirmInstallApk(file: File) {
        AlertDialog.Builder(this).setTitle("Instalar ${file.name}?")
            .setMessage("O Android abrirá o instalador oficial. Você ainda precisará confirmar a instalação no sistema.")
            .setPositiveButton("Continuar") { _, _ -> installApk(file) }
            .setNegativeButton("Cancelar", null).show()
    }

    private fun installApk(file: File) {
        if (Build.VERSION.SDK_INT >= 26 && !packageManager.canRequestPackageInstalls()) {
            AlertDialog.Builder(this).setTitle("Permitir instalação de APK")
                .setMessage("Permita que Arquivos Acessíveis solicite instalações nas configurações.")
                .setPositiveButton("Abrir configurações") { _, _ ->
                    try { startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName"))) }
                    catch (_: Exception) { speakToast("Não foi possível abrir as configurações.") }
                }.setNegativeButton("Cancelar", null).show()
            return
        }
        try {
            val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", file)
            val intent = Intent(Intent.ACTION_INSTALL_PACKAGE).setData(uri)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            startActivityForResult(intent, REQUEST_INSTALL_APK)
        } catch (_: Exception) { speakToast("Não foi possível abrir o instalador oficial deste APK.") }
    }

    private fun scanApksAcrossStorage() {
        if (!hasStorageAccess()) { showPermissionScreen(); return }
        list.removeAllViews()
        list.addView(TextView(this).apply {
            text = "Procurando arquivos APK no armazenamento acessível…"
            textSize = 18f
            setPadding(dp(8), dp(16), dp(8), dp(16))
        })
        announce("Procurando arquivos APK no armazenamento acessível. Aguarde.")
        Thread {
            val found = mutableListOf<File>()
            val rootDir = Environment.getExternalStorageDirectory()
            fun scan(dir: File) {
                val children = try { dir.listFiles() } catch (_: Exception) { null } ?: return
                children.forEach { file ->
                    if (file.isFile && file.extension.equals("apk", true)) found.add(file)
                    else if (file.isDirectory && !file.isHidden) scan(file)
                }
            }
            scan(rootDir)
            runOnUiThread {
                apkOnly = true
                list.removeAllViews()
                list.addView(TextView(this).apply {
                    text = "APKs encontrados: ${found.size}"
                    textSize = 20f
                    setTypeface(null, android.graphics.Typeface.BOLD)
                    setPadding(dp(8), dp(12), dp(8), dp(12))
                })
                list.addView(actionButton("Voltar ao gerenciador", "Sai da lista de APKs e volta à pasta atual") {
                    apkOnly = false
                    showChildren(currentDir)
                })
                if (found.isEmpty()) {
                    list.addView(TextView(this).apply {
                        text = "Nenhum APK foi encontrado nas pastas acessíveis. Alguns locais protegidos pelo Android não podem ser pesquisados."
                        textSize = 17f
                        setPadding(dp(8), dp(12), dp(8), dp(12))
                    })
                }
                found.sortedBy { it.name.lowercase(Locale.ROOT) }.take(1000).forEach { file ->
                    list.addView(actionButton(
                        file.name + ", " + formatSize(file.length()),
                        "Arquivo APK. Local: ${file.parentFile?.absolutePath ?: "armazenamento"}. Toque para abrir o instalador oficial"
                    ) { confirmInstallApk(file) })
                }
                announce("Busca concluída. ${found.size} arquivos APK encontrados.")
            }
        }.start()
    }

    @Deprecated("Deprecated in Android, retained for compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_INSTALL_APK) {
            apkOnly = false
            if (hasStorageAccess()) showChildren(currentDir)
            announce(when (resultCode) {
                RESULT_OK -> "O instalador do Android informou que a instalação foi concluída. Gerenciador restaurado."
                RESULT_CANCELED -> "Instalação cancelada ou encerrada. Gerenciador restaurado."
                else -> "O instalador foi encerrado. Gerenciador restaurado."
            })
        }
    }

    private fun openFile(file: File) {
        try {
            val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", file)
            val mime = contentResolver.getType(uri) ?: guessMime(file.extension)
            startActivity(Intent.createChooser(Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "Abrir arquivo"))
        } catch (_: Exception) { speakToast("Não encontrei um aplicativo para abrir este arquivo.") }
    }

    private fun shareFile(file: File) {
        try {
            val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = guessMime(file.extension)
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(intent, "Compartilhar arquivo"))
        } catch (_: Exception) { speakToast("Não foi possível compartilhar este arquivo.") }
    }

    private fun guessMime(ext: String): String = when (ext.lowercase(Locale.ROOT)) {
        "apk" -> "application/vnd.android.package-archive"
        "pdf" -> "application/pdf"
        "jpg", "jpeg" -> "image/jpeg"
        "png" -> "image/png"
        "mp3" -> "audio/mpeg"
        "mp4" -> "video/mp4"
        "txt" -> "text/plain"
        else -> "*/*"
    }

    private fun formatSize(bytes: Long): String = when {
        bytes < 1024 -> "$bytes bytes"
        bytes < 1024 * 1024 -> String.format(Locale("pt", "BR"), "%.1f KB", bytes / 1024.0)
        bytes < 1024L * 1024L * 1024L -> String.format(Locale("pt", "BR"), "%.1f MB", bytes / (1024.0 * 1024.0))
        else -> String.format(Locale("pt", "BR"), "%.1f GB", bytes / (1024.0 * 1024.0 * 1024.0))
    }

    private fun announce(message: String) {
        val manager = getSystemService(ACCESSIBILITY_SERVICE) as AccessibilityManager
        if (manager.isEnabled && manager.isTouchExplorationEnabled) root.announceForAccessibility(message)
        else tts?.speak(message, TextToSpeech.QUEUE_ADD, null, "arquivos_accessiveis")
    }

    private fun speakToast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
        announce(message)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_STORAGE) {
            if (hasStorageAccess()) showChildren(Environment.getExternalStorageDirectory())
            else speakToast("A permissão de armazenamento não foi concedida.")
        }
    }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }

    companion object { private const val REQUEST_STORAGE = 4201; private const val REQUEST_INSTALL_APK = 4202 }
}
