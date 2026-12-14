package app.arquivoslivres

import android.content.Context
import android.os.Environment
import android.os.StatFs
import android.webkit.MimeTypeMap
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.file.Files
import java.util.Locale
import java.util.Properties
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

// ---------------------------------------------------------------------------
// Modelos
// ---------------------------------------------------------------------------

data class FileItem(
    val file: File,
    val isDir: Boolean,
    val size: Long,
    val modified: Long,
    val children: Int,
) {
    val name: String get() = file.name
}

enum class SortBy { NAME, DATE, SIZE, TYPE }

enum class Category(val extensions: Set<String>) {
    IMAGES(setOf("jpg", "jpeg", "png", "gif", "webp", "bmp", "heic", "heif", "avif")),
    VIDEOS(setOf("mp4", "mkv", "webm", "avi", "mov", "3gp", "m4v", "wmv", "flv")),
    AUDIO(setOf("mp3", "m4a", "aac", "ogg", "opus", "wav", "flac", "wma", "amr")),
    DOCUMENTS(
        setOf(
            "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "odt", "ods", "odp",
            "txt", "rtf", "csv", "epub", "md",
        ),
    ),
    APKS(setOf("apk", "xapk", "apks")),
    ARCHIVES(setOf("zip", "rar", "7z", "tar", "gz", "bz2", "xz")),
}

data class Volume(val root: File, val total: Long, val free: Long)

// ---------------------------------------------------------------------------
// Utilidades
// ---------------------------------------------------------------------------

fun isImage(f: File): Boolean = f.extension.lowercase() in Category.IMAGES.extensions

fun categoryOf(f: File): Category? {
    val e = f.extension.lowercase()
    return Category.values().firstOrNull { e in it.extensions }
}

fun mimeOf(f: File): String =
    MimeTypeMap.getSingleton().getMimeTypeFromExtension(f.extension.lowercase()) ?: "*/*"

fun formatSize(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val units = arrayOf("KB", "MB", "GB", "TB")
    var v = bytes.toDouble()
    var i = -1
    while (v >= 1024 && i < units.lastIndex) {
        v /= 1024
        i++
    }
    return String.format(Locale.getDefault(), "%.1f %s", v, units[i])
}

fun validName(name: String): Boolean =
    name.isNotEmpty() && name != "." && name != ".." && !name.contains('/') && !name.contains('\u0000')

fun isInside(child: File, parent: File): Boolean {
    val c = child.canonicalFile.path
    val p = parent.canonicalFile.path
    return c == p || c.startsWith(p + File.separator)
}

/** Devolve um arquivo que ainda não existe em [dir], acrescentando " (1)", " (2)"... se preciso. */
fun uniqueFile(dir: File, name: String, isDir: Boolean): File {
    val first = File(dir, name)
    if (!first.exists()) return first
    val dot = name.lastIndexOf('.')
    val hasExt = !isDir && dot > 0
    val base = if (hasExt) name.substring(0, dot) else name
    val ext = if (hasExt) name.substring(dot) else ""
    var n = 1
    while (true) {
        val candidate = File(dir, "$base ($n)$ext")
        if (!candidate.exists()) return candidate
        n++
    }
}

fun storageRoots(ctx: Context): List<File> {
    val primary = Environment.getExternalStorageDirectory()
    val result = mutableListOf(primary)
    for (dir in ctx.getExternalFilesDirs(null)) {
        if (dir == null) continue
        val path = dir.absolutePath
        val idx = path.indexOf("/Android/data")
        if (idx > 0) {
            val root = File(path.substring(0, idx))
            if (root.absolutePath != primary.absolutePath && root !in result) result.add(root)
        }
    }
    return result
}

fun volumeInfo(root: File): Volume {
    return try {
        val st = StatFs(root.path)
        Volume(root, st.totalBytes, st.availableBytes)
    } catch (e: Exception) {
        Volume(root, 0L, 0L)
    }
}

// ---------------------------------------------------------------------------
// Listagem, busca e categorias
// ---------------------------------------------------------------------------

fun listDirectory(dir: File, showHidden: Boolean, sortBy: SortBy, ascending: Boolean): List<FileItem>? {
    val files = dir.listFiles() ?: return null
    val items = ArrayList<FileItem>(files.size)
    for (f in files) {
        if (!showHidden && f.name.startsWith(".")) continue
        val d = f.isDirectory
        items.add(
            FileItem(
                file = f,
                isDir = d,
                size = if (d) 0L else f.length(),
                modified = f.lastModified(),
                children = if (d) (f.list()?.size ?: 0) else 0,
            ),
        )
    }
    val byName = compareBy<FileItem, String>(String.CASE_INSENSITIVE_ORDER) { it.name }
    val cmp: Comparator<FileItem> = when (sortBy) {
        SortBy.NAME -> byName
        SortBy.DATE -> compareBy<FileItem> { it.modified }.then(byName)
        SortBy.SIZE -> compareBy<FileItem> { it.size }.then(byName)
        SortBy.TYPE -> compareBy<FileItem, String>(String.CASE_INSENSITIVE_ORDER) { it.file.extension }.then(byName)
    }
    val ordered = if (ascending) cmp else cmp.reversed()
    // Pastas sempre primeiro
    return items.sortedWith(compareBy<FileItem> { !it.isDir }.then(ordered))
}

suspend fun searchFiles(root: File, query: String, showHidden: Boolean, limit: Int = 500): List<FileItem> {
    val q = query.lowercase()
    val out = ArrayList<FileItem>()
    val stack = ArrayDeque<File>()
    stack.add(root)
    while (stack.isNotEmpty() && out.size < limit) {
        currentCoroutineContext().ensureActive()
        val dir = stack.removeLast()
        val children = dir.listFiles() ?: continue
        for (c in children) {
            if (!showHidden && c.name.startsWith(".")) continue
            val d = c.isDirectory
            if (c.name.lowercase().contains(q)) {
                out.add(FileItem(c, d, if (d) 0L else c.length(), c.lastModified(), 0))
                if (out.size >= limit) break
            }
            if (d && !Files.isSymbolicLink(c.toPath())) stack.add(c)
        }
    }
    return out.sortedBy { it.name.lowercase() }
}

suspend fun scanCategory(roots: List<File>, cat: Category, showHidden: Boolean, limit: Int = 3000): List<FileItem> {
    val out = ArrayList<FileItem>()
    for (root in roots) {
        val stack = ArrayDeque<File>()
        stack.add(root)
        while (stack.isNotEmpty() && out.size < limit) {
            currentCoroutineContext().ensureActive()
            val dir = stack.removeLast()
            val children = dir.listFiles() ?: continue
            for (c in children) {
                val name = c.name
                if (!showHidden && name.startsWith(".")) continue
                if (c.isDirectory) {
                    // "Android" na raiz guarda dados de outros apps (e é ilegível no Android 11+)
                    if (dir == root && name == "Android") continue
                    if (!Files.isSymbolicLink(c.toPath())) stack.add(c)
                } else if (c.extension.lowercase() in cat.extensions) {
                    out.add(FileItem(c, false, c.length(), c.lastModified(), 0))
                }
            }
        }
    }
    return out.sortedByDescending { it.modified }
}

suspend fun dirSize(f: File): Long {
    if (f.isFile) return f.length()
    var total = 0L
    for (x in f.walkTopDown()) {
        currentCoroutineContext().ensureActive()
        if (x.isFile) total += x.length()
    }
    return total
}

// ---------------------------------------------------------------------------
// Copiar, mover, compactar
// ---------------------------------------------------------------------------

fun copyInto(src: File, destDir: File): Boolean {
    if (src.isDirectory && isInside(destDir, src)) return false
    val target = uniqueFile(destDir, src.name, src.isDirectory)
    return try {
        val ok = src.copyRecursively(target, overwrite = false)
        if (!ok) target.deleteRecursively()
        ok
    } catch (e: Exception) {
        target.deleteRecursively()
        false
    }
}

fun moveInto(src: File, destDir: File): Boolean {
    if (src.isDirectory && isInside(destDir, src)) return false
    if (src.parentFile?.canonicalPath == destDir.canonicalPath) return true // já está aí
    return moveExact(src, uniqueFile(destDir, src.name, src.isDirectory))
}

/** Move [src] para exatamente [target]: tenta renomear e, se for outro volume, copia e apaga. */
fun moveExact(src: File, target: File): Boolean {
    if (src.renameTo(target)) return true
    return try {
        if (src.copyRecursively(target, overwrite = false)) {
            src.deleteRecursively()
        } else {
            target.deleteRecursively()
            false
        }
    } catch (e: Exception) {
        target.deleteRecursively()
        false
    }
}

fun zipFiles(sources: List<File>, dest: File): Boolean {
    return try {
        val destPath = dest.canonicalPath
        ZipOutputStream(BufferedOutputStream(FileOutputStream(dest))).use { zos ->
            for (src in sources) addToZip(zos, src, src.name, destPath)
        }
        true
    } catch (e: Exception) {
        dest.delete()
        false
    }
}

private fun addToZip(zos: ZipOutputStream, file: File, entryName: String, skipPath: String) {
    if (file.canonicalPath == skipPath) return // não colocar o ZIP dentro dele mesmo
    if (file.isDirectory) {
        val children = file.listFiles() ?: emptyArray()
        if (children.isEmpty()) {
            zos.putNextEntry(ZipEntry("$entryName/"))
            zos.closeEntry()
        }
        for (c in children) addToZip(zos, c, "$entryName/${c.name}", skipPath)
    } else {
        zos.putNextEntry(ZipEntry(entryName))
        FileInputStream(file).use { it.copyTo(zos) }
        zos.closeEntry()
    }
}

fun unzip(zip: File, destDir: File): Boolean {
    return try {
        destDir.mkdirs()
        val base = destDir.canonicalPath
        ZipInputStream(BufferedInputStream(FileInputStream(zip))).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                val out = File(destDir, entry.name)
                // Proteção contra "zip slip" (entradas com ../)
                if (!out.canonicalPath.startsWith(base + File.separator)) {
                    throw SecurityException("Entrada inválida no ZIP")
                }
                if (entry.isDirectory) {
                    out.mkdirs()
                } else {
                    out.parentFile?.mkdirs()
                    FileOutputStream(out).use { zis.copyTo(it) }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        true
    } catch (e: Exception) {
        destDir.deleteRecursively()
        false
    }
}

// ---------------------------------------------------------------------------
// Lixeira
// ---------------------------------------------------------------------------

object Trash {
    const val MAX_AGE_MS = 30L * 24 * 60 * 60 * 1000

    data class Entry(
        val id: String,
        val stored: File,
        val originalPath: String,
        val name: String,
        val deletedAt: Long,
        val isDir: Boolean,
        val size: Long,
    )

    private fun root(): File = File(Environment.getExternalStorageDirectory(), ".ArquivosLivres/lixeira")

    fun moveToTrash(file: File): Boolean {
        val dir = root()
        dir.mkdirs()
        val id = "${System.currentTimeMillis()}_${(1000..9999).random()}"
        val stored = File(dir, id)
        if (!moveExact(file, stored)) return false
        val p = Properties()
        p.setProperty("original", file.absolutePath)
        p.setProperty("name", file.name)
        p.setProperty("deleted", System.currentTimeMillis().toString())
        try {
            FileOutputStream(File(dir, "$id.meta")).use { p.store(it, null) }
        } catch (e: Exception) {
            // sem metadados o item ainda fica guardado, só não aparece na lista
        }
        return true
    }

    fun list(): List<Entry> {
        val dir = root()
        val metas = dir.listFiles { f -> f.name.endsWith(".meta") } ?: return emptyList()
        val result = ArrayList<Entry>()
        for (m in metas) {
            val id = m.name.removeSuffix(".meta")
            val stored = File(dir, id)
            if (!stored.exists()) {
                m.delete()
                continue
            }
            val p = Properties()
            try {
                FileInputStream(m).use { p.load(it) }
            } catch (e: Exception) {
                continue
            }
            val isDir = stored.isDirectory
            val size = if (isDir) stored.walkTopDown().filter { it.isFile }.sumOf { it.length() } else stored.length()
            result.add(
                Entry(
                    id = id,
                    stored = stored,
                    originalPath = p.getProperty("original") ?: "",
                    name = p.getProperty("name") ?: id,
                    deletedAt = p.getProperty("deleted")?.toLongOrNull() ?: 0L,
                    isDir = isDir,
                    size = size,
                ),
            )
        }
        return result.sortedByDescending { it.deletedAt }
    }

    fun restore(e: Entry): Boolean {
        val original = File(e.originalPath)
        val parent = original.parentFile ?: return false
        parent.mkdirs()
        val target = uniqueFile(parent, e.name, e.isDir)
        val ok = moveExact(e.stored, target)
        if (ok) File(e.stored.parentFile, e.id + ".meta").delete()
        return ok
    }

    fun deleteForever(e: Entry): Boolean {
        val ok = e.stored.deleteRecursively()
        File(e.stored.parentFile, e.id + ".meta").delete()
        return ok
    }

    fun empty() {
        root().listFiles()?.forEach { it.deleteRecursively() }
    }

    fun purgeOld() {
        val now = System.currentTimeMillis()
        for (e in list()) {
            if (e.deletedAt > 0 && now - e.deletedAt > MAX_AGE_MS) deleteForever(e)
        }
    }
}
