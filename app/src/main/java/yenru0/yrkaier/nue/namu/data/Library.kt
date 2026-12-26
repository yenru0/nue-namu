package yenru0.yrkaier.nue.namu.data

import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import yenru0.yrkaier.nue.namu.wiki.CapturedPage
import yenru0.yrkaier.nue.namu.wiki.Mhtml
import yenru0.yrkaier.nue.namu.wiki.NamuUrl

class Library(private val store: ArticleStore, private val settings: Settings, private val scope: CoroutineScope, private val resolver: ContentResolver) {
    var documents by mutableStateOf<List<SavedDocument>>(emptyList())
        private set
    var storageBytes by mutableLongStateOf(0)
        private set
    var autoBytes by mutableLongStateOf(0)
        private set
    var exporting by mutableStateOf(false)
        private set

    // 상태는 메인 스레드에서만 바꾼다. 이 객체는 컴포지션 도중에 만들어지므로,
    // 다른 스레드에서 쓴 값은 컴포지션이 확정될 때 사라질 수 있다.
    suspend fun refresh() {
        val (list, bytes, auto) = withContext(Dispatchers.IO) { Triple(store.documents(), store.totalBytes(), store.autoBytes()) }
        documents = list
        storageBytes = bytes
        autoBytes = auto
    }

    suspend fun save(title: String, url: String, page: CapturedPage, archive: File, auto: Boolean): Boolean {
        val cap = settings.saveCap
        val saved = withContext(Dispatchers.IO) {
            try {
                store.save(title, url, page, auto) { Mhtml(archive.readBytes()) }.also { if (auto && it) prune(cap) }
            } finally {
                archive.delete()
            }
        }
        refresh()
        return saved
    }

    suspend fun saveSource(title: String, page: CapturedPage): Boolean {
        val saved = withContext(Dispatchers.IO) { store.saveSource(title, page.revision, page.text) }
        refresh()
        return saved
    }

    suspend fun isSaved(title: String, modified: String) = withContext(Dispatchers.IO) { store.has(title, modified) }

    suspend fun keep(revision: Revision) {
        withContext(Dispatchers.IO) { store.keep(revision.title, revision.modified) }
        refresh()
    }

    fun changeCap(megabytes: Int) {
        settings.saveCap = megabytes
        change { prune(megabytes) }
    }

    private fun prune(megabytes: Int) {
        if (megabytes > 0) store.pruneAuto(megabytes * 1048576L)
    }

    fun delete(revision: Revision) = change { store.delete(revision) }

    fun delete(source: Source) = change { store.deleteSource(source) }

    fun deleteAutoSaved() = change { store.documents().flatMap { it.revisions }.filter { it.auto }.forEach(store::delete) }

    suspend fun delete(kinds: Set<Stored>) = withContext(Dispatchers.IO) { store.delete(kinds) }

    private fun change(work: () -> Unit) {
        scope.launch {
            withContext(Dispatchers.IO) { work() }
            refresh()
        }
    }

    fun export(uri: Uri, onDone: (Boolean) -> Unit) {
        if (exporting) return
        exporting = true
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching { resolver.openOutputStream(uri, "wt")!!.buffered().use(store::export) }.isSuccess
                    .also { if (!it) runCatching { DocumentsContract.deleteDocument(resolver, uri) } }
            }
            exporting = false
            onDone(ok)
        }
    }

    fun offlineFile(path: String): File? = store.offlineFile(path)

    fun offlineUrl(revision: Revision): String =
        if (revision.file.endsWith(".mht")) "file://" + store.fileOf(revision).absolutePath else NamuUrl.offline(revision.file)

    fun revisionAt(url: String): Revision? {
        val name = NamuUrl.offlineName(url) ?: if (url.startsWith("file:")) url.substringAfterLast('/') else return null
        return documents.firstNotNullOfOrNull { d -> d.revisions.firstOrNull { it.file == name } }
    }

    suspend fun page(revision: Revision) =
        withContext(Dispatchers.IO) { CapturedPage(revision.modified, revision.label, store.body(revision.id)) }

    suspend fun sourceText(source: Source): String = withContext(Dispatchers.IO) { store.sourceText(source) }

    suspend fun counts(): Map<Stored, Int> = withContext(Dispatchers.IO) { store.counts() }

    suspend fun links(): Map<String, Set<String>> = withContext(Dispatchers.IO) { store.links() }

    suspend fun suggest(query: String): List<String> = withContext(Dispatchers.IO) { store.suggest(query.trim()) }
}
