package yenru0.yrkaier.nue.namu.data

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import yenru0.yrkaier.nue.namu.Strings

fun formatDate(time: Long): String = SimpleDateFormat("yyyy.MM.dd HH:mm", Locale.KOREA).format(Date(time))

fun describe(r: Revision): String = listOf(
    r.label,
    if (r.modified.isEmpty()) Strings.modifiedUnknown else Strings.modifiedAt(r.modified.take(16)),
).filter { it.isNotEmpty() }.joinToString(" · ")

fun describe(s: Source) = listOf(s.label, Strings.savedAt(formatDate(s.savedAt))).filter { it.isNotEmpty() }.joinToString(" · ")
