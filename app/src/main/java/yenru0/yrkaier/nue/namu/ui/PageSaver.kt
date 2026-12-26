package yenru0.yrkaier.nue.namu.ui

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.File
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.delay
import yenru0.yrkaier.nue.namu.Strings
import yenru0.yrkaier.nue.namu.data.Library

@Stable
class PageSaver(private val library: Library, private val browser: Browser, private val folder: File) {
    var saving by mutableStateOf(false)
        private set
    var autoSavedUrl by mutableStateOf<String?>(null)
        private set

    fun reset() { saving = false }

    suspend fun save(page: Page): String = attempt {
        if (page.offline != null) {
            library.keep(page.offline)
            Strings.keptForever
        } else when (store(page, auto = false)) {
            null -> Strings.saveNotReady
            true -> Strings.articleSaved(page.title!!)
            false -> Strings.revisionExists
        }
    }

    suspend fun saveSource(page: Page): String = attempt {
        val title = page.rawTitle!!
        val source = browser.web.source()
        when {
            source == null || browser.url != page.url -> Strings.sourceNotReady
            library.saveSource(title, source) -> Strings.sourceSaved(title, source.revision)
            else -> Strings.sourceExists
        }
    }

    private suspend fun attempt(work: suspend () -> String): String {
        saving = true
        return try {
            work()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Strings.saveFailed(e.message)
        } finally {
            saving = false
        }
    }

    suspend fun autoSave(page: Page, allowed: () -> Boolean) {
        val title = page.title ?: return
        repeat(6) {
            delay(5000)
            if (!allowed()) return
            val captured = browser.web.capture(withHtml = false)?.takeIf { it.text.isNotBlank() && it.modified.isNotEmpty() } ?: return@repeat
            if (library.isSaved(title, captured.modified) || store(page, auto = true) != null) {
                autoSavedUrl = page.url
                return
            }
        }
    }

    private suspend fun store(page: Page, auto: Boolean): Boolean? {
        val web = browser.web
        web.loadLazyImages()
        val archive = File(folder, if (auto) "auto.mht" else "page.mht")
        val captured = web.capture(withHtml = true)
        if (captured == null || captured.text.isBlank() || browser.url != page.url || !web.archiveTo(archive) || browser.url != page.url) return null
        return library.save(page.title!!, page.url, captured, archive, auto)
    }
}
