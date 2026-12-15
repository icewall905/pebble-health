package org.tdgs.ph.ui

import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlin.math.roundToInt
import org.tdgs.ph.R
import org.tdgs.ph.Str

object Fmt {
    private val nf = NumberFormat.getIntegerInstance()
    fun int(v: Number?): String = v?.let { nf.format(it.toDouble().roundToInt()) } ?: "—"
    fun dec(v: Double?, digits: Int = 1): String = v?.let { String.format(Locale.getDefault(), "%.${digits}f", it) } ?: "—"
    fun hm(seconds: Int?): String {
        if (seconds == null) return "—"
        val m = (seconds + 30) / 60
        return if (m >= 60) Str.get(R.string.fmt_hm, m / 60, m % 60) else Str.get(R.string.fmt_m, m)
    }
    fun km(m: Double?): String = m?.let { if (it >= 1000) "${dec(it / 1000, 2)} km" else "${it.roundToInt()} m" } ?: "—"
    fun zone(tz: String): ZoneId = runCatching { ZoneId.of(tz) }.getOrDefault(ZoneId.systemDefault())
    fun clock(ts: Long?, tz: String): String = ts?.let {
        DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).format(Instant.ofEpochSecond(it).atZone(zone(tz)))
    } ?: "—"
    fun dayLong(date: LocalDate): String = DateTimeFormatter.ofPattern("EEEE, d MMMM").format(date)
    fun dayShort(date: LocalDate): String = DateTimeFormatter.ofPattern("EEE d MMM").format(date)
    fun dayTiny(date: LocalDate): String = DateTimeFormatter.ofPattern("d/M").format(date)
    fun weekday(date: LocalDate): String = DateTimeFormatter.ofPattern("EEEEE").format(date)
    fun month(date: LocalDate): String = DateTimeFormatter.ofPattern("MMM").format(date)
    fun dateTime(ts: Long?, tz: String): String = ts?.let {
        DateTimeFormatter.ofPattern("EEE d MMM, HH:mm").format(Instant.ofEpochSecond(it).atZone(zone(tz)))
    } ?: "—"
    fun ago(seconds: Long?): String = when {
        seconds == null -> Str.get(R.string.fmt_never)
        seconds < 90 -> Str.get(R.string.fmt_just_now)
        seconds < 3600 -> Str.get(R.string.fmt_min_ago, seconds / 60)
        seconds < 172800 -> Str.get(R.string.fmt_h_ago, seconds / 3600)
        else -> Str.get(R.string.fmt_days_ago, seconds / 86400)
    }
    fun kind(kind: String): String = when (kind) {
        "walk" -> Str.get(R.string.kind_walk); "run" -> Str.get(R.string.kind_run)
        "open_workout", "workout" -> Str.get(R.string.kind_workout)
        "beat_saber" -> "Beat Saber"
        else -> kind.replace('_', ' ').replaceFirstChar { it.uppercase() }
    }
    fun sleepWord(score: Int?): String = when {
        score == null -> Str.get(R.string.word_no_score); score >= 90 -> Str.get(R.string.word_excellent)
        score >= 80 -> Str.get(R.string.word_good); score >= 60 -> Str.get(R.string.word_fair); else -> Str.get(R.string.word_poor)
    }
    fun stressWord(score: Int?): String = when {
        score == null -> Str.get(R.string.word_no_reading); score <= 25 -> Str.get(R.string.word_resting)
        score <= 50 -> Str.get(R.string.word_low); score <= 75 -> Str.get(R.string.word_medium); else -> Str.get(R.string.word_high)
    }
    fun readinessWord(score: Int?): String = when {
        score == null -> Str.get(R.string.word_not_enough_data); score >= 75 -> Str.get(R.string.word_high)
        score >= 50 -> Str.get(R.string.word_moderate); score >= 25 -> Str.get(R.string.word_low); else -> Str.get(R.string.word_poor)
    }
}
