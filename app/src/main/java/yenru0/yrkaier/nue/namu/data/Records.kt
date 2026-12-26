package yenru0.yrkaier.nue.namu.data

import yenru0.yrkaier.nue.namu.Strings

data class Revision(
    val id: Long, val title: String, val url: String, val file: String,
    val modified: String, val label: String, val savedAt: Long, val auto: Boolean,
)

data class Source(val id: Long, val title: String, val file: String, val label: String, val savedAt: Long)

data class SavedDocument(val title: String, val revisions: List<Revision>, val sources: List<Source>)

data class SavedSummary(val text: String, val model: String, val createdAt: Long)

data class Visit(val title: String, val url: String, val visitedAt: Long, val count: Int)

enum class Stored(val label: String) {
    MANUAL(Strings.storedManual), AUTO(Strings.storedAuto), SOURCE(Strings.source), SUMMARY(Strings.aiSummary), HISTORY(Strings.storedHistory)
}
