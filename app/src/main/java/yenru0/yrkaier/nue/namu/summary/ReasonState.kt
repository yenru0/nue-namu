package yenru0.yrkaier.nue.namu.summary

import yenru0.yrkaier.nue.namu.search.WebSource
import yenru0.yrkaier.nue.namu.wiki.HotDetail

data class ReasonState(
    val term: String,
    val loading: Boolean = true,
    val detail: HotDetail? = null,
    val summary: String = "",
    val summarizing: Boolean = false,
    val searching: String? = null,
    val sources: List<WebSource> = emptyList(),
    val note: String? = null,
    val error: String? = null,
)
