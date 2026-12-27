package com.manbansanhe.app.data.local

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.UUID
import java.util.zip.ZipInputStream

@Serializable
data class LocalComicEntry(
    val id: String,
    val title: String,
    val coverPath: String?,
    val pagePaths: List<String>,
    val importedAt: Long,
    val lastReadPage: Int = 0,
    val finished: Boolean = false,
) {
    val pageCount: Int get() = pagePaths.size
}

private val SUPPORTED_IMAGE_EXTS = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp")

fun isSupportedComicImageName(name: String): Boolean {
    val normalized = name.replace('\\', '/').trim()
    if (normalized.isEmpty() || normalized.endsWith("/")) return false
    val segments = normalized.split('/')
    if (segments.any { it.equals("__MACOSX", ignoreCase = true) || it.startsWith(".") }) return false
    val fileName = segments.last()
    val dot = fileName.lastIndexOf('.')
    if (dot <= 0 || dot == fileName.lastIndex) return false
    val ext = fileName.substring(dot + 1).lowercase(Locale.ROOT)
    return ext in SUPPORTED_IMAGE_EXTS
}

/**
 * 人类自然数字排序（保证 1.jpg < 2.jpg < 10.jpg，避免字典序 1, 10, 2 错页）。
 */
fun naturalPageComparator(): Comparator<String> = Comparator { a, b ->
    val s1 = a.lowercase(Locale.ROOT)
    val s2 = b.lowercase(Locale.ROOT)
    var i = 0
    var j = 0
    while (i < s1.length && j < s2.length) {
        val c1 = s1[i]
        val c2 = s2[j]
        if (c1.isDigit() && c2.isDigit()) {
            var iEnd = i
            while (iEnd < s1.length && s1[iEnd].isDigit()) iEnd++
            var jEnd = j
            while (jEnd < s2.length && s2[jEnd].isDigit()) jEnd++
            val num1 = s1.substring(i, iEnd).trimStart('0')
            val num2 = s2.substring(j, jEnd).trimStart('0')
            if (num1.length != num2.length) return@Comparator num1.length.compareTo(num2.length)
            val cmp = num1.compareTo(num2)
            if (cmp != 0) return@Comparator cmp
            // 数值相等时比较前导零长度保证稳定性
            val lenCmp = (iEnd - i).compareTo(jEnd - j)
            if (lenCmp != 0) return@Comparator lenCmp
            i = iEnd
            j = jEnd
        } else {
            if (c1 != c2) return@Comparator c1.compareTo(c2)
            i++
            j++
        }
    }
    s1.length.compareTo(s2.length)
}

/**
 * 本地导入漫画存储（CBZ / ZIP / 图片目录）：
 * - 提取并复制到应用私有目录 `filesDir/local_comics/<id>/`，自动放置 `.nomedia` 防止系统相册扫描；
 * - 完整受应用锁保护，原压缩包/文件夹移动或删除后依然稳定可读；
 * - 自然数字序排列页码，持久记录本地阅读进度。
 */
object LocalComicStore {
    private const val PREF_NAME = "petalo_local_comics_v1"
    private const val KEY_JSON = "local_comics_json"
    private const val MAX_IMPORT_PAGES = 1000
    private const val MAX_IMPORT_BYTES = 350L * 1024L * 1024L

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private val _entries = MutableStateFlow<List<LocalComicEntry>>(emptyList())
    val entries: StateFlow<List<LocalComicEntry>> = _entries.asStateFlow()

    private val _importing = MutableStateFlow(false)
    val importing: StateFlow<Boolean> = _importing.asStateFlow()

    @Volatile
    private var appContext: Context? = null

    fun init(context: Context) {
        val app = context.applicationContext
        appContext = app
        val raw = app.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).getString(KEY_JSON, null)
        if (!raw.isNullOrBlank()) {
            val decoded = runCatching { json.decodeFromString<List<LocalComicEntry>>(raw) }.getOrNull()
            if (decoded != null) {
                val alive = decoded.filter { entry ->
                    entry.pagePaths.isNotEmpty() && File(entry.pagePaths.first()).exists()
                }
                _entries.value = alive
                if (alive.size != decoded.size) persist(alive)
                return
            }
        }
        _entries.value = emptyList()
    }

    private fun persist(next: List<LocalComicEntry>) {
        _entries.value = next
        val encoded = runCatching { json.encodeToString(next) }.getOrNull() ?: return
        appContext?.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            ?.edit()
            ?.putString(KEY_JSON, encoded)
            ?.apply()
    }

    fun getById(id: String): LocalComicEntry? = _entries.value.firstOrNull { it.id == id }

    private fun ensurePrivateRoot(context: Context): File {
        val root = File(context.applicationContext.filesDir, "local_comics")
        if (!root.exists()) root.mkdirs()
        val nomedia = File(root, ".nomedia")
        if (!nomedia.exists()) runCatching { nomedia.createNewFile() }
        return root
    }

    private fun queryDisplayName(context: Context, uri: Uri, fallback: String): String {
        val name = runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull()
        val raw = name?.trim().orEmpty().ifEmpty { uri.lastPathSegment?.substringAfterLast('/') ?: fallback }
        return raw.replace(Regex("""\.(cbz|zip)$""", RegexOption.IGNORE_CASE), "").trim().ifEmpty { fallback }
    }

    suspend fun importArchive(context: Context, uri: Uri): Result<LocalComicEntry> = withContext(Dispatchers.IO) {
        if (_importing.value) return@withContext Result.failure(IllegalStateException("正在导入其他本地漫画，请稍候"))
        _importing.value = true
        val id = "loc_${UUID.randomUUID().toString().take(10)}"
        val root = ensurePrivateRoot(context)
        val destDir = File(root, id)
        try {
            destDir.mkdirs()
            val title = queryDisplayName(context, uri, "本地漫画")
            val extracted = ArrayList<Pair<String, File>>()
            var totalBytes = 0L
            val buf = ByteArray(16 * 1024)

            context.contentResolver.openInputStream(uri)?.use { rawIn ->
                ZipInputStream(BufferedInputStream(rawIn)).use { zis ->
                    var entry = zis.nextEntry
                    var seq = 0
                    while (entry != null) {
                        if (!entry.isDirectory && isSupportedComicImageName(entry.name)) {
                            if (extracted.size >= MAX_IMPORT_PAGES) break
                            val ext = entry.name.substringAfterLast('.', "jpg").lowercase(Locale.ROOT)
                            val outFile = File(destDir, "raw_${seq++}.$ext")
                            FileOutputStream(outFile).use { fos ->
                                while (true) {
                                    val n = zis.read(buf)
                                    if (n <= 0) break
                                    totalBytes += n
                                    if (totalBytes > MAX_IMPORT_BYTES) {
                                        throw IllegalStateException("压缩包体积超过 350MB 上限")
                                    }
                                    fos.write(buf, 0, n)
                                }
                            }
                            if (outFile.length() > 0L) {
                                extracted.add(entry.name to outFile)
                            } else {
                                outFile.delete()
                            }
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }
            } ?: error("无法读取所选压缩包")

            if (extracted.isEmpty()) {
                destDir.deleteRecursively()
                return@withContext Result.failure(IllegalStateException("压缩包内未找到可读图片（支持 JPG/PNG/WEBP）"))
            }

            val cmp = naturalPageComparator()
            val ordered = extracted.sortedWith { a, b -> cmp.compare(a.first, b.first) }
            val finalPaths = ordered.mapIndexed { idx, (_, file) ->
                val ext = file.extension.ifBlank { "jpg" }
                val renamed = File(destDir, String.format(Locale.US, "%04d.%s", idx + 1, ext))
                if (file.renameTo(renamed)) renamed.absolutePath else file.absolutePath
            }
            val item = LocalComicEntry(
                id = id,
                title = title,
                coverPath = finalPaths.firstOrNull(),
                pagePaths = finalPaths,
                importedAt = System.currentTimeMillis(),
            )
            persist(listOf(item) + _entries.value)
            Result.success(item)
        } catch (t: Throwable) {
            destDir.deleteRecursively()
            Result.failure(t)
        } finally {
            _importing.value = false
        }
    }

    suspend fun importFolder(context: Context, treeUri: Uri): Result<LocalComicEntry> = withContext(Dispatchers.IO) {
        if (_importing.value) return@withContext Result.failure(IllegalStateException("正在导入其他本地漫画，请稍候"))
        _importing.value = true
        val id = "loc_${UUID.randomUUID().toString().take(10)}"
        val root = ensurePrivateRoot(context)
        val destDir = File(root, id)
        try {
            destDir.mkdirs()
            val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val title = rootDocId.substringAfterLast('/').substringAfterLast(':').trim().ifEmpty { "本地文件夹漫画" }
            val imageDocs = ArrayList<Pair<String, Uri>>()

            fun scanDir(parentDocId: String, prefix: String, depth: Int) {
                if (depth > 2 || imageDocs.size >= MAX_IMPORT_PAGES) return
                val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
                val cols = arrayOf(
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_MIME_TYPE,
                )
                context.contentResolver.query(childrenUri, cols, null, null, null)?.use { c ->
                    while (c.moveToNext() && imageDocs.size < MAX_IMPORT_PAGES) {
                        val docId = c.getString(0) ?: continue
                        val name = c.getString(1) ?: continue
                        val mime = c.getString(2).orEmpty()
                        val rel = if (prefix.isEmpty()) name else "$prefix/$name"
                        if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                            scanDir(docId, rel, depth + 1)
                        } else if (isSupportedComicImageName(rel)) {
                            val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                            imageDocs.add(rel to docUri)
                        }
                    }
                }
            }

            scanDir(rootDocId, "", 0)
            if (imageDocs.isEmpty()) {
                destDir.deleteRecursively()
                return@withContext Result.failure(IllegalStateException("文件夹内未找到支持的图片文件"))
            }

            val cmp = naturalPageComparator()
            val ordered = imageDocs.sortedWith { a, b -> cmp.compare(a.first, b.first) }
            val buf = ByteArray(16 * 1024)
            var totalBytes = 0L
            val finalPaths = ArrayList<String>(ordered.size)
            ordered.forEachIndexed { idx, (rel, docUri) ->
                val ext = rel.substringAfterLast('.', "jpg").lowercase(Locale.ROOT)
                val outFile = File(destDir, String.format(Locale.US, "%04d.%s", idx + 1, ext))
                context.contentResolver.openInputStream(docUri)?.use { inp ->
                    FileOutputStream(outFile).use { fos ->
                        while (true) {
                            val n = inp.read(buf)
                            if (n <= 0) break
                            totalBytes += n
                            if (totalBytes > MAX_IMPORT_BYTES) {
                                throw IllegalStateException("导入图片总大小超过 350MB 上限")
                            }
                            fos.write(buf, 0, n)
                        }
                    }
                }
                if (outFile.length() > 0L) finalPaths.add(outFile.absolutePath) else outFile.delete()
            }

            if (finalPaths.isEmpty()) {
                destDir.deleteRecursively()
                return@withContext Result.failure(IllegalStateException("未能成功复制图片文件"))
            }

            val item = LocalComicEntry(
                id = id,
                title = title,
                coverPath = finalPaths.firstOrNull(),
                pagePaths = finalPaths,
                importedAt = System.currentTimeMillis(),
            )
            persist(listOf(item) + _entries.value)
            Result.success(item)
        } catch (t: Throwable) {
            destDir.deleteRecursively()
            Result.failure(t)
        } finally {
            _importing.value = false
        }
    }

    fun updateProgress(id: String, pageIndex: Int, finished: Boolean) {
        val cur = _entries.value
        val existing = cur.firstOrNull { it.id == id } ?: return
        val clamped = pageIndex.coerceIn(0, (existing.pageCount - 1).coerceAtLeast(0))
        if (existing.lastReadPage == clamped && existing.finished == finished) return
        val next = cur.map { if (it.id == id) it.copy(lastReadPage = clamped, finished = finished || it.finished) else it }
        persist(next)
    }

    fun rename(id: String, newTitle: String): Boolean {
        val clean = newTitle.trim().take(60)
        if (clean.isEmpty()) return false
        val cur = _entries.value
        if (cur.none { it.id == id }) return false
        persist(cur.map { if (it.id == id) it.copy(title = clean) else it })
        return true
    }

    fun delete(id: String) {
        val target = _entries.value.firstOrNull { it.id == id }
        val next = _entries.value.filterNot { it.id == id }
        persist(next)
        val firstPath = target?.pagePaths?.firstOrNull()
        if (!firstPath.isNullOrBlank()) {
            runCatching { File(firstPath).parentFile?.deleteRecursively() }
        }
    }

    fun addEntryForTest(entry: LocalComicEntry) {
        _entries.value = listOf(entry) + _entries.value
    }

    fun resetForTest() {
        appContext = null
        _entries.value = emptyList()
        _importing.value = false
    }
}
