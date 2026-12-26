package yenru0.yrkaier.nue.namu.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import java.io.File
import java.io.OutputStream
import java.security.MessageDigest
import yenru0.yrkaier.nue.namu.ai.A2ui
import yenru0.yrkaier.nue.namu.wiki.CapturedPage
import yenru0.yrkaier.nue.namu.wiki.Mhtml
import yenru0.yrkaier.nue.namu.wiki.NamuUrl
import yenru0.yrkaier.nue.namu.wiki.PageArchive

class ArticleStore(context: Context) {
    private val database = Database(context)
    private val readableDatabase get() = database.readableDatabase
    private val writableDatabase get() = database.writableDatabase
    private val oldArchives = File(context.filesDir, "archives")
    private val revisions = File(context.filesDir, "library/rev").apply { mkdirs() }
    private val resources = File(context.filesDir, "library/res").apply { mkdirs() }
    private val sources = File(context.filesDir, "library/src").apply { mkdirs() }

    fun has(title: String, modified: String): Boolean =
        readableDatabase.rawQuery("SELECT 1 FROM revision WHERE title = ? AND modified = ?", arrayOf(title, modified)).use { it.moveToFirst() }

    @Synchronized
    fun keep(title: String, modified: String): Boolean = writableDatabase.update(
        "revision", ContentValues().apply { put("auto", 0) }, "title = ? AND modified = ? AND auto = 1", arrayOf(title, modified),
    ) > 0

    @Synchronized
    fun save(title: String, url: String, page: CapturedPage, auto: Boolean, mhtml: () -> Mhtml): Boolean {
        if (has(title, page.modified)) return !auto && keep(title, page.modified)

        val packed = PageArchive.pack(title, url, page, mhtml())
        for (r in packed.resources) File(resources, r.name).let { if (!it.exists()) it.writeBytes(r.bytes) }
        val now = System.currentTimeMillis()
        val file = File(revisions, "$now.html")
        val db = writableDatabase
        db.beginTransaction()
        try {
            file.writeText(packed.html)
            val id = db.insertOrThrow(
                "revision", null,
                ContentValues().apply {
                    put("title", title)
                    put("url", url)
                    put("file", file.name)
                    put("modified", page.modified)
                    put("label", page.revision)
                    put("body", page.text)
                    put("saved_at", now)
                    put("auto", if (auto) 1 else 0)
                },
            )
            for (r in packed.resources) {
                db.insertOrThrow("revision_resource", null, ContentValues().apply { put("revision_id", id); put("name", r.name) })
            }
            saveLinks(db, title, page.links)
            NamuUrl.redirectedFrom(url)?.let { putAlias(db, it, title) }
            db.setTransactionSuccessful()
        } catch (e: Exception) {
            file.delete()
            throw e
        } finally {
            db.endTransaction()
        }
        return true
    }

    private fun saveLinks(db: SQLiteDatabase, title: String, targets: List<String>) {
        db.delete("link", "title = ?", arrayOf(title))
        for (target in targets + title) db.insertWithOnConflict(
            "link", null, ContentValues().apply { put("title", title); put("target", target) }, SQLiteDatabase.CONFLICT_IGNORE,
        )
    }

    private fun putAlias(db: SQLiteDatabase, name: String, title: String) = db.insertWithOnConflict(
        "alias", null, ContentValues().apply { put("name", name); put("title", title) }, SQLiteDatabase.CONFLICT_REPLACE,
    )

    @Synchronized
    fun links(): Map<String, Set<String>> {
        val saved = documents().filter { it.revisions.isNotEmpty() && !NamuUrl.isMeta(it.title) }
        val done = readableDatabase.rawQuery("SELECT title FROM link WHERE title = target", null).map { getString(0) }.toSet()
        for (d in saved) if (d.title !in done) {
            val file = fileOf(d.revisions.first())
            val html = if (file.name.endsWith(".html") && file.isFile) file.readText() else ""
            val targets = Regex("href=\"(https://namu\\.wiki/w/[^\"]+)\"").findAll(html).mapNotNull { NamuUrl.articleTitle(it.groupValues[1]) }
            val db = writableDatabase
            db.beginTransaction()
            try {
                saveLinks(db, d.title, targets.distinct().toList())
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
        }
        val alias = readableDatabase.rawQuery("SELECT name, title FROM alias", null).map { getString(0) to getString(1) }.toMap()
        val all = readableDatabase.rawQuery("SELECT title, target FROM link", null).map { getString(0) to getString(1) }
            .groupBy({ it.first }, { it.second })
        return saved.associate { d ->
            d.title to all[d.title].orEmpty().map { alias[it] ?: it }.filter { it != d.title && !NamuUrl.isMeta(it) }.toSet()
        }
    }

    fun documents(): List<SavedDocument> {
        val revisions = readableDatabase.rawQuery(
            "SELECT id, title, url, file, modified, label, saved_at, auto FROM revision ORDER BY saved_at DESC", null,
        ).map { Revision(getLong(0), getString(1), getString(2), getString(3), getString(4), getString(5), getLong(6), getInt(7) == 1) }
        val sources = readableDatabase.rawQuery("SELECT id, title, file, label, saved_at FROM source ORDER BY saved_at DESC", null)
            .map { Source(getLong(0), getString(1), getString(2), getString(3), getLong(4)) }
        val latest = (revisions.map { it.title to it.savedAt } + sources.map { it.title to it.savedAt })
            .groupBy({ it.first }, { it.second }).mapValues { it.value.max() }
        return latest.keys.sortedByDescending { latest.getValue(it) }.map { title ->
            SavedDocument(
                title,
                revisions.filter { it.title == title }.sortedByDescending { it.modified },
                sources.filter { it.title == title },
            )
        }
    }

    // 본문이 커서 CursorWindow(2MB) 한도를 넘을 수 있어 잘라서 읽는다.
    fun body(id: Long): String = buildString {
        val step = 200_000
        var pos = 1
        while (true) {
            val part = readableDatabase.rawQuery(
                "SELECT substr(body, $pos, $step) FROM revision WHERE id = ?", arrayOf(id.toString()),
            ).use { c -> if (c.moveToFirst()) c.getString(0) else "" }
            append(part)
            if (part.codePointCount(0, part.length) < step) break
            pos += step
        }
    }

    @Synchronized
    fun delete(revision: Revision) {
        val names = readableDatabase.rawQuery(
            "SELECT name FROM revision_resource WHERE revision_id = ?", arrayOf(revision.id.toString()),
        ).map { getString(0) }
        writableDatabase.delete("revision", "id = ?", arrayOf(revision.id.toString()))
        fileOf(revision).delete()
        for (name in names) {
            val used = readableDatabase.rawQuery("SELECT 1 FROM revision_resource WHERE name = ? LIMIT 1", arrayOf(name))
                .use { it.moveToFirst() }
            if (!used) File(resources, name).delete()
        }
    }

    fun autoBytes(): Long = readableDatabase.rawQuery(
        "SELECT 'rev/' || file FROM revision WHERE auto = 1 UNION ALL SELECT 'res/' || name FROM revision_resource " +
            "GROUP BY name HAVING min((SELECT auto FROM revision WHERE id = revision_id)) = 1", null,
    ).map { getString(0) }.sumOf { File(revisions.parentFile, it).length() }

    @Synchronized
    fun pruneAuto(limit: Long) {
        for (r in documents().flatMap { it.revisions }.filter { it.auto }.sortedBy { it.savedAt }.dropLast(1)) {
            if (autoBytes() <= limit) return
            delete(r)
        }
    }

    fun fileOf(revision: Revision) = File(if (revision.file.endsWith(".mht")) oldArchives else revisions, revision.file)

    fun offlineFile(path: String): File? {
        val match = Regex("/(rev|res)/([0-9a-z]+\\.[a-z]+)").matchEntire(path) ?: return null
        return File(if (match.groupValues[1] == "rev") revisions else resources, match.groupValues[2]).takeIf { it.isFile }
    }

    @Synchronized
    fun saveSource(title: String, label: String, text: String): Boolean {
        val bytes = text.toByteArray()
        val hash = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
        val now = System.currentTimeMillis()
        val file = File(sources, "$now.txt").apply { writeBytes(bytes) }
        val id = writableDatabase.insertWithOnConflict(
            "source", null,
            ContentValues().apply {
                put("title", title)
                put("file", file.name)
                put("hash", hash)
                put("label", label)
                put("saved_at", now)
            },
            SQLiteDatabase.CONFLICT_IGNORE,
        )
        if (id == -1L) file.delete()
        return id != -1L
    }

    fun sourceText(source: Source): String = File(sources, source.file).readText()

    fun deleteSource(source: Source) {
        writableDatabase.delete("source", "id = ?", arrayOf(source.id.toString()))
        File(sources, source.file).delete()
    }

    fun counts(): Map<Stored, Int> = Stored.entries.associateWith { kind ->
        val from = when (kind) {
            Stored.MANUAL -> "revision WHERE auto = 0"
            Stored.AUTO -> "revision WHERE auto = 1"
            Stored.SOURCE -> "source"
            Stored.SUMMARY -> "summary"
            Stored.HISTORY -> "history"
        }
        readableDatabase.rawQuery("SELECT count(*) FROM $from", null).map { getInt(0) }.single()
    }

    fun delete(kinds: Set<Stored>) {
        val documents = documents()
        for (r in documents.flatMap { it.revisions }) if ((if (r.auto) Stored.AUTO else Stored.MANUAL) in kinds) delete(r)
        if (Stored.SOURCE in kinds) documents.flatMap { it.sources }.forEach(::deleteSource)
        if (Stored.SUMMARY in kinds) writableDatabase.delete("summary", null, null)
        if (Stored.HISTORY in kinds) clearHistory()
        if (Stored.MANUAL in kinds && Stored.AUTO in kinds) {
            writableDatabase.delete("link", null, null)
            writableDatabase.delete("alias", null, null)
        }
    }

    fun export(out: OutputStream) {
        val summaries = readableDatabase.rawQuery("SELECT title, modified, text FROM summary ORDER BY title, modified DESC", null)
            .map { LibraryExport.Summary(getString(0), getString(1), A2ui.plain(getString(2))) }
            .filterNot { it.modified.endsWith("#research") } // 잠깐 쓰던 형식
        LibraryExport.write(out, documents(), summaries, resources.listFiles().orEmpty().toList(), ::fileOf) { File(sources, it.file) }
    }

    fun totalBytes(): Long = listOf(oldArchives, revisions, resources, sources).sumOf { d -> d.listFiles().orEmpty().sumOf { it.length() } }

    fun summary(title: String, modified: String): SavedSummary? =
        readableDatabase.rawQuery(
            "SELECT text, model, created_at FROM summary WHERE title = ? AND modified = ?", arrayOf(title, modified),
        ).map { SavedSummary(getString(0), getString(1), getLong(2)) }.firstOrNull()

    fun saveSummary(title: String, modified: String, text: String, model: String) {
        replace("summary") {
            put("title", title)
            put("modified", modified)
            put("text", text)
            put("model", model)
            put("created_at", System.currentTimeMillis())
        }
    }

    @Synchronized
    fun visit(title: String, url: String) {
        val now = System.currentTimeMillis()
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.execSQL("INSERT OR IGNORE INTO history(title, url, visited_at, count) VALUES(?, ?, ?, 0)", arrayOf<Any>(title, url, now))
            db.execSQL("UPDATE history SET url = ?, visited_at = ?, count = count + 1 WHERE title = ?", arrayOf<Any>(url, now, title))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun history(frequent: Boolean = false): List<Visit> =
        readableDatabase.rawQuery(
            "SELECT title, url, visited_at, count FROM history ORDER BY ${if (frequent) "count DESC, " else ""}visited_at DESC LIMIT 500", null,
        ).map { Visit(getString(0), getString(1), getLong(2), getInt(3)) }

    fun visitCounts(): Map<String, Int> =
        readableDatabase.rawQuery("SELECT title, count FROM history", null).map { getString(0) to getInt(1) }.toMap()

    fun clearHistory() {
        writableDatabase.delete("history", null, null)
    }

    fun suggest(query: String): List<String> {
        val escaped = query.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")
        return readableDatabase.rawQuery(
            "SELECT title FROM (SELECT title FROM history UNION SELECT title FROM revision UNION SELECT title FROM source) " +
                "WHERE title LIKE ? ESCAPE '\\' ORDER BY title LIKE ? ESCAPE '\\' DESC, length(title) LIMIT 6",
            arrayOf("%$escaped%", "$escaped%"),
        ).map { getString(0) }
    }

    private fun replace(table: String, values: ContentValues.() -> Unit) {
        writableDatabase.insertWithOnConflict(table, null, ContentValues().apply(values), SQLiteDatabase.CONFLICT_REPLACE)
    }

    private fun <T> Cursor.map(row: Cursor.() -> T): List<T> = use { buildList { while (moveToNext()) add(row()) } }
}
