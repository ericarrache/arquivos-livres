package app.arquivoslivres

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class Clipboard(val files: List<File>, val cut: Boolean)

enum class Overlay { NONE, CATEGORY, TRASH, SETTINGS }

class FilesViewModel(app: Application) : AndroidViewModel(app) {

    private val prefs = app.getSharedPreferences("prefs", Context.MODE_PRIVATE)

    private fun str(id: Int, vararg args: Any): String =
        getApplication<Application>().getString(id, *args)

    // --- Estado observado pela interface ---------------------------------

    var roots by mutableStateOf(storageRoots(app))
    var currentDir by mutableStateOf<File?>(null)
    var items by mutableStateOf<List<FileItem>>(emptyList())
    var loading by mutableStateOf(false)

    var selection by mutableStateOf<Set<File>>(emptySet())
    var clipboard by mutableStateOf<Clipboard?>(null)

    var message by mutableStateOf<String?>(null)
    var busy by mutableStateOf(false)

    var overlay by mutableStateOf(Overlay.NONE)
    var category by mutableStateOf<Category?>(null)
    var categoryItems by mutableStateOf<List<FileItem>>(emptyList())
    var categoryLoading by mutableStateOf(false)
    var trashItems by mutableStateOf<List<Trash.Entry>>(emptyList())

    var searchQuery by mutableStateOf<String?>(null)
    var searchResults by mutableStateOf<List<FileItem>>(emptyList())
    var searching by mutableStateOf(false)

    var showHidden by mutableStateOf(prefs.getBoolean("hidden", false))
    var sortBy by mutableStateOf(SortBy.values().getOrElse(prefs.getInt("sort", 0)) { SortBy.NAME })
    var ascending by mutableStateOf(prefs.getBoolean("asc", true))
    var useTrash by mutableStateOf(prefs.getBoolean("trash", true))

    private var searchJob: Job? = null
    private var categoryJob: Job? = null
    private var started = false

    val canGoBack: Boolean
        get() = selection.isNotEmpty() || searchQuery != null ||
            overlay != Overlay.NONE || currentDir != null

    fun start() {
        if (started) return
        started = true
        viewModelScope.launch(Dispatchers.IO) { Trash.purgeOld() }
    }

    // --- Navegação --------------------------------------------------------

    fun refreshRoots() {
        roots = storageRoots(getApplication())
    }

    fun goHome() {
        closeSearch()
        selection = emptySet()
        overlay = Overlay.NONE
        currentDir = null
        items = emptyList()
        refreshRoots()
    }

    fun openDir(dir: File) {
        closeSearch()
        selection = emptySet()
        overlay = Overlay.NONE
        currentDir = dir
        reload()
    }

    fun reload() {
        val dir = currentDir ?: return
        loading = true
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { listDirectory(dir, showHidden, sortBy, ascending) }
            if (currentDir == dir) {
                if (result == null) {
                    items = emptyList()
                    message = str(R.string.err_cannot_read)
                } else {
                    items = result
                }
                loading = false
            }
        }
    }

    fun navigateUp() {
        val dir = currentDir ?: return
        if (roots.any { it.absolutePath == dir.absolutePath }) {
            goHome()
        } else {
            val parent = dir.parentFile
            if (parent == null) goHome() else openDir(parent)
        }
    }

    /** Trata o botão "voltar". Devolve false se não havia nada para voltar. */
    fun handleBack(): Boolean {
        if (selection.isNotEmpty()) {
            selection = emptySet()
            return true
        }
        if (searchQuery != null) {
            closeSearch()
            return true
        }
        if (overlay != Overlay.NONE) {
            overlay = Overlay.NONE
            selection = emptySet()
            return true
        }
        if (currentDir != null) {
            navigateUp()
            return true
        }
        return false
    }

    // --- Seleção ----------------------------------------------------------

    fun toggleSelect(f: File) {
        selection = if (f in selection) selection - f else selection + f
    }

    fun selectAll(list: List<FileItem>) {
        selection = list.map { it.file }.toSet()
    }

    fun clearSelection() {
        selection = emptySet()
    }

    // --- Área de transferência -------------------------------------------

    fun copySelection() {
        if (selection.isEmpty()) return
        clipboard = Clipboard(selection.toList(), cut = false)
        selection = emptySet()
    }

    fun cutSelection() {
        if (selection.isEmpty()) return
        clipboard = Clipboard(selection.toList(), cut = true)
        selection = emptySet()
    }

    fun clearClipboard() {
        clipboard = null
    }

    fun paste() {
        val clip = clipboard ?: return
        val dest = currentDir ?: return
        if (clip.cut) clipboard = null
        runOp {
            var fail = 0
            for (f in clip.files) {
                val ok = if (clip.cut) moveInto(f, dest) else copyInto(f, dest)
                if (!ok) fail++
            }
            if (fail == 0) str(R.string.msg_done) else str(R.string.msg_failed_n, fail)
        }
    }

    // --- Operações --------------------------------------------------------

    private fun runOp(block: suspend () -> String?) {
        viewModelScope.launch {
            busy = true
            val msg = try {
                withContext(Dispatchers.IO) { block() }
            } catch (e: Exception) {
                str(R.string.err_generic)
            }
            busy = false
            afterChange()
            if (msg != null) message = msg
        }
    }

    private fun afterChange() {
        reload()
        if (searchQuery != null) searchResults = searchResults.filter { it.file.exists() }
        if (overlay == Overlay.CATEGORY) categoryItems = categoryItems.filter { it.file.exists() }
        if (overlay == Overlay.TRASH) loadTrash()
    }

    fun delete(files: List<File>, permanent: Boolean) {
        selection = emptySet()
        runOp {
            var fail = 0
            for (f in files) {
                val ok = if (permanent) f.deleteRecursively() else Trash.moveToTrash(f)
                if (!ok) fail++
            }
            if (fail == 0) str(R.string.msg_done) else str(R.string.msg_failed_n, fail)
        }
    }

    fun rename(file: File, newName: String) {
        val name = newName.trim()
        val parent = file.parentFile
        if (!validName(name) || parent == null) {
            message = str(R.string.err_invalid_name)
            return
        }
        val target = File(parent, name)
        if (target.exists()) {
            message = str(R.string.err_exists)
            return
        }
        selection = emptySet()
        runOp { if (file.renameTo(target)) null else str(R.string.err_generic) }
    }

    fun newFolder(rawName: String) {
        val dir = currentDir ?: return
        val name = rawName.trim()
        if (!validName(name)) {
            message = str(R.string.err_invalid_name)
            return
        }
        val target = File(dir, name)
        if (target.exists()) {
            message = str(R.string.err_exists)
            return
        }
        runOp { if (target.mkdir()) null else str(R.string.err_generic) }
    }

    fun newFile(rawName: String) {
        val dir = currentDir ?: return
        val name = rawName.trim()
        if (!validName(name)) {
            message = str(R.string.err_invalid_name)
            return
        }
        val target = File(dir, name)
        if (target.exists()) {
            message = str(R.string.err_exists)
            return
        }
        runOp { if (target.createNewFile()) null else str(R.string.err_generic) }
    }

    fun zipSelected(files: List<File>, rawName: String) {
        val dir = currentDir ?: files.firstOrNull()?.parentFile ?: return
        var name = rawName.trim()
        if (!validName(name)) {
            message = str(R.string.err_invalid_name)
            return
        }
        if (!name.endsWith(".zip", ignoreCase = true)) name += ".zip"
        val dest = uniqueFile(dir, name, false)
        selection = emptySet()
        runOp { if (zipFiles(files, dest)) str(R.string.msg_zip_done, dest.name) else str(R.string.err_generic) }
    }

    fun extractZip(file: File) {
        val parent = file.parentFile ?: return
        val dest = uniqueFile(parent, file.nameWithoutExtension, true)
        selection = emptySet()
        runOp { if (unzip(file, dest)) str(R.string.msg_unzip_done, dest.name) else str(R.string.err_generic) }
    }

    // --- Busca ------------------------------------------------------------

    fun startSearch() {
        if (searchQuery == null) searchQuery = ""
    }

    fun closeSearch() {
        searchJob?.cancel()
        searchQuery = null
        searchResults = emptyList()
        searching = false
    }

    fun updateSearch(q: String) {
        searchQuery = q
        searchJob?.cancel()
        if (q.trim().length < 2) {
            searchResults = emptyList()
            searching = false
            return
        }
        val root = currentDir ?: return
        searchJob = viewModelScope.launch {
            searching = true
            delay(350)
            val res = withContext(Dispatchers.IO) { searchFiles(root, q.trim(), showHidden) }
            searchResults = res
            searching = false
        }
    }

    // --- Categorias -------------------------------------------------------

    fun openCategory(cat: Category) {
        categoryJob?.cancel()
        category = cat
        overlay = Overlay.CATEGORY
        selection = emptySet()
        categoryItems = emptyList()
        categoryLoading = true
        categoryJob = viewModelScope.launch {
            val res = withContext(Dispatchers.IO) { scanCategory(roots, cat, showHidden) }
            categoryItems = res
            categoryLoading = false
        }
    }

    // --- Lixeira ----------------------------------------------------------

    fun openTrash() {
        selection = emptySet()
        overlay = Overlay.TRASH
        loadTrash()
    }

    fun loadTrash() {
        viewModelScope.launch {
            trashItems = withContext(Dispatchers.IO) { Trash.list() }
        }
    }

    fun restore(e: Trash.Entry) {
        runOp { if (Trash.restore(e)) str(R.string.msg_done) else str(R.string.err_generic) }
    }

    fun deleteForever(e: Trash.Entry) {
        runOp { if (Trash.deleteForever(e)) null else str(R.string.err_generic) }
    }

    fun emptyTrash() {
        runOp {
            Trash.empty()
            null
        }
    }

    // --- Configurações ----------------------------------------------------

    fun openSettings() {
        selection = emptySet()
        overlay = Overlay.SETTINGS
    }

    fun updateShowHidden(v: Boolean) {
        showHidden = v
        prefs.edit().putBoolean("hidden", v).apply()
        reload()
    }

    fun updateSort(by: SortBy, asc: Boolean) {
        sortBy = by
        ascending = asc
        prefs.edit().putInt("sort", by.ordinal).putBoolean("asc", asc).apply()
        reload()
    }

    fun updateUseTrash(v: Boolean) {
        useTrash = v
        prefs.edit().putBoolean("trash", v).apply()
    }
}
