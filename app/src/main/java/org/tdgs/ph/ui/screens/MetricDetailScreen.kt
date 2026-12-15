package org.tdgs.ph.ui.screens

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import org.tdgs.ph.R
import org.tdgs.ph.Str
import org.tdgs.ph.data.Dashboard
import org.tdgs.ph.data.DaySummary
import org.tdgs.ph.data.Intraday
import org.tdgs.ph.data.Prefs
import org.tdgs.ph.data.Repository
import org.tdgs.ph.ui.Fmt
import org.tdgs.ph.ui.ServerText
import org.tdgs.ph.ui.components.Bar
import org.tdgs.ph.ui.components.BarChart
import org.tdgs.ph.ui.components.BigValue
import org.tdgs.ph.ui.components.ComponentMeter
import org.tdgs.ph.ui.components.DayRibbon
import org.tdgs.ph.ui.components.RibbonLegend
import org.tdgs.ph.ui.components.SleepNightsChart
import org.tdgs.ph.ui.components.Note
import org.tdgs.ph.ui.components.PhCard
import org.tdgs.ph.ui.components.RangeChart
import org.tdgs.ph.ui.components.Segmented
import org.tdgs.ph.ui.components.SleepTimeline
import org.tdgs.ph.ui.components.StatRow
import org.tdgs.ph.ui.components.TimeLineChart
import org.tdgs.ph.ui.components.TrendSpark
import org.tdgs.ph.ui.theme.LocalMetrics
import java.time.LocalDate
import java.time.YearMonth

private val RANGES = listOf(R.string.range_day, R.string.range_week, R.string.range_month, R.string.range_year)
private val RANGE_DAYS = listOf(1, 7, 28, 365)

private val TITLES = mapOf(
    "steps" to R.string.metric_steps, "heart" to R.string.metric_heart_rate, "sleep" to R.string.metric_sleep,
    "stress" to R.string.metric_stress, "readiness" to R.string.metric_readiness,
    "oxygen" to R.string.metric_pulse_ox, "weight" to R.string.metric_weight, "battery" to R.string.metric_watch_battery,
    "intensity" to R.string.metric_intensity_minutes, "energy" to R.string.metric_calories, "recovery" to R.string.metric_recovery,
)

@Composable
fun MetricDetailScreen(repo: Repository, name: String, back: () -> Unit) {
    val state by repo.state.collectAsState()
    val d = state.dashboard
    val today = d?.today?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: LocalDate.now()
    Page(repo, TITLES[name]?.let { stringResource(it) } ?: name, back = back) {
        if (d == null) { item { Loading() }; return@Page }
        when (name) {
            "steps", "heart", "energy" -> item { RangedDaily(repo, d, name, today) }
            "sleep" -> sleepDetail(d)
            "stress" -> stressDetail(d)
            "readiness" -> readinessDetail(d)
            "recovery" -> recoveryDetail(d)
            "oxygen" -> oxygenDetail(d)
            "weight" -> weightDetail(d)
            "battery" -> batteryDetail(d)
            "intensity" -> intensityDetail(d)
        }
    }
}

/** Day view from intraday minutes; Week/Month/Year from the hub's daily rollup. */
@Composable
private fun RangedDaily(repo: Repository, d: Dashboard, name: String, today: LocalDate) {
    val m = LocalMetrics.current
    val prefs by repo.settings.prefs.collectAsState(initial = Prefs(8000, 8, "system"))
    var range by remember { mutableIntStateOf(0) }
    var day by remember { mutableStateOf(today) }
    var intraday by remember { mutableStateOf<Intraday?>(null) }
    var days by remember { mutableStateOf<List<DaySummary>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(range, day) {
        error = null
        if (range == 0) {
            intraday = null
            repo.intraday(day).onSuccess { intraday = it }.onFailure { error = it.message }
        } else {
            days = null
            repo.daily(today.minusDays(RANGE_DAYS[range] - 1L), today).onSuccess { days = it }.onFailure { error = it.message }
        }
    }
    val color = when (name) { "heart" -> m.heart; "energy" -> m.energy; else -> m.steps }
    androidx.compose.foundation.layout.Column {
        Segmented(RANGES.map { stringResource(it) }, range, { range = it })
        Spacer(Modifier.height(12.dp))
        if (range == 0) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { day = day.minusDays(1) }) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, stringResource(R.string.metric_prev_day)) }
                Text(if (day == today) stringResource(R.string.tab_today) else Fmt.dayShort(day), Modifier.weight(1f), textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.titleMedium)
                IconButton(onClick = { if (day < today) day = day.plusDays(1) }, enabled = day < today) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, stringResource(R.string.metric_next_day))
                }
            }
        }
        PhCard {
            error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            if (range == 0) {
                val i = intraday ?: run { Loading(); return@PhCard }
                DayView(name, i, d, color, prefs.stepGoal)
            } else {
                val list = days ?: run { Loading(); return@PhCard }
                RangeView(name, list, range, color, prefs.stepGoal)
            }
        }
    }
}


@Composable
private fun DayView(name: String, i: Intraday, d: Dashboard, color: Color, goal: Int) {
    val m = LocalMetrics.current
    when (name) {
        "steps" -> {
            val total = i.points.sumOf { it.steps ?: 0 }
            val active = i.points.count { it.active == 1 }
            BigValue(Fmt.int(total), stringResource(R.string.metric_unit_steps), stringResource(R.string.metric_pct_of_goal, total * 100 / goal, Fmt.int(goal)))
            Spacer(Modifier.height(12.dp))
            val hourly = (0 until 24).map { h ->
                val from = i.start + h * 3600L
                val v = i.steps15.filter { it.first >= from && it.first < from + 3600 }.sumOf { it.second }
                Bar("%02d:00".format(h), v.toDouble())
            }
            BarChart(hourly, color, labelEvery = 6)
            StatRow(stringResource(R.string.metric_active) to Fmt.hm(active * 60), stringResource(R.string.metric_distance) to Fmt.km(d.days.firstOrNull { it.date == i.date }?.distanceM),
                stringResource(R.string.metric_minutes) to Fmt.int(i.points.size))
        }
        "heart" -> {
            val pts = i.points.mapNotNull { p -> p.hr?.let { p.ts to it.toDouble() } }
            val day = d.days.firstOrNull { it.date == i.date }
            BigValue(Fmt.int(day?.hrAvg), stringResource(R.string.metric_bpm_avg), pluralStringResource(R.plurals.plural_readings, pts.size, pts.size))
            Spacer(Modifier.height(12.dp))
            // The full-day timeline: sleep sessions, workouts, minute HR over zone bands, steps, stress and SpO2.
            val nights = i.sleep.map { (s, secs, kind) ->
                org.tdgs.ph.data.Night(i.date, secs, null, kind != "sleep", s, s + secs, listOf(s to s + secs), emptyList())
            }
            DayRibbon(i.start, i.end, d.now, d.tz,
                i.points.map { org.tdgs.ph.data.Observation(it.ts, it.hr, it.steps, false) }, nights, d.workouts,
                d.stressPoints, d.oxygenReadings, d.hrMax, hrHeight = 160.dp)
            RibbonLegend()
            StatRow(stringResource(R.string.metric_resting) to Fmt.int(day?.restingHr), stringResource(R.string.word_low) to Fmt.int(day?.hrMin), stringResource(R.string.word_high) to Fmt.int(day?.hrMax))
            if (pts.isNotEmpty()) zoneSummary(pts.map { it.second }, d.hrMax)
            if (pts.size < 120) Note(stringResource(R.string.metric_hr_sparse, pts.size, i.points.size))
        }
        else -> {
            val day = d.days.firstOrNull { it.date == i.date }
            BigValue(Fmt.int((day?.activeKcal ?: 0.0) + (day?.restingKcal ?: 0.0)), stringResource(R.string.metric_kcal_total))
            StatRow(stringResource(R.string.metric_active) to Fmt.int(day?.activeKcal), stringResource(R.string.metric_resting) to Fmt.int(day?.restingKcal), stringResource(R.string.metric_distance) to Fmt.km(day?.distanceM))
        }
    }
}

@Composable
private fun zoneSummary(hr: List<Double>, hrMax: Int?) {
    val max = hrMax ?: return
    val m = LocalMetrics.current
    val bounds = listOf(0.5, 0.6, 0.7, 0.8, 0.9)
    val counts = bounds.mapIndexed { idx, lo ->
        val hi = bounds.getOrNull(idx + 1) ?: 9.0
        hr.count { it >= lo * max && it < hi * max }
    }
    Text(stringResource(R.string.metric_zones), style = MaterialTheme.typography.labelSmall, color = m.muted,
        modifier = Modifier.padding(top = 14.dp, bottom = 4.dp))
    BarChart(counts.mapIndexed { i, c -> Bar("Z${i + 1}", c.toDouble()) }, m.heart, height = 80.dp)
}

private fun monthly(list: List<DaySummary>, pick: (DaySummary) -> Double?): List<Bar> =
    list.groupBy { YearMonth.from(LocalDate.parse(it.date)) }.toSortedMap().map { (ym, ds) ->
        val vals = ds.mapNotNull(pick)
        Bar(Fmt.month(ym.atDay(1)), if (vals.isEmpty()) null else vals.average(), Str.plural(R.plurals.plural_days, vals.size, vals.size))
    }

@Composable
private fun RangeView(name: String, list: List<DaySummary>, range: Int, color: Color, goal: Int) {
    val labelEvery = when (range) { 1 -> 1; 2 -> 7; else -> 2 }
    fun label(s: String) = LocalDate.parse(s).let { if (range == 1) Fmt.weekday(it) else Fmt.dayTiny(it) }
    when (name) {
        "steps" -> {
            val vals = list.mapNotNull { it.steps }
            BigValue(Fmt.int(vals.takeIf { it.isNotEmpty() }?.average()), stringResource(R.string.metric_avg_per_day), stringResource(R.string.metric_total, Fmt.int(vals.sum())))
            Spacer(Modifier.height(12.dp))
            val bars = if (range == 3) monthly(list) { it.steps?.toDouble() } else list.map { Bar(label(it.date), it.steps?.toDouble()) }
            BarChart(bars, color, goal = goal.toDouble(), labelEvery = labelEvery)
            StatRow(stringResource(R.string.metric_best) to Fmt.int(vals.maxOrNull()), stringResource(R.string.metric_goal_days) to "${vals.count { it >= goal }}",
                stringResource(R.string.metric_active) to Fmt.hm(list.mapNotNull { it.activeMinutes }.sum() * 60))
        }
        "heart" -> {
            val rest = list.mapNotNull { it.restingHr }
            BigValue(Fmt.int(rest.takeIf { it.isNotEmpty() }?.average()), stringResource(R.string.metric_bpm_resting_avg))
            Spacer(Modifier.height(12.dp))
            if (range == 3) {
                BarChart(monthly(list) { it.restingHr?.toDouble() ?: it.hrMin?.toDouble() }, color, valueText = { "${Fmt.int(it)} bpm" })
            } else {
                RangeChart(list.map { Triple(it.hrMin?.toDouble(), it.hrAvg, it.hrMax?.toDouble()) },
                    list.map { label(it.date) }, color, labelEvery = labelEvery, unit = "bpm")
            }
            StatRow(stringResource(R.string.metric_lowest) to Fmt.int(list.mapNotNull { it.hrMin }.minOrNull()), stringResource(R.string.metric_highest) to Fmt.int(list.mapNotNull { it.hrMax }.maxOrNull()),
                stringResource(R.string.metric_hr_minutes) to Fmt.int(list.sumOf { it.hrMinutes }))
        }
        else -> {
            val totals = list.map { if (it.activeKcal == null && it.restingKcal == null) null else (it.activeKcal ?: 0.0) + (it.restingKcal ?: 0.0) }
            BigValue(Fmt.int(totals.filterNotNull().takeIf { it.isNotEmpty() }?.average()), stringResource(R.string.metric_kcal_per_day))
            Spacer(Modifier.height(12.dp))
            if (range == 3) BarChart(monthly(list) { it.activeKcal }, color)
            else BarChart(list.mapIndexed { i, it -> Bar(label(it.date), totals[i]) }, color.copy(alpha = 0.35f),
                labelEvery = labelEvery, stacked = list.map { it.activeKcal }, stackedColor = color)
            Note(stringResource(R.string.metric_energy_note))
        }
    }
}

private fun LazyListScope.sleepDetail(d: Dashboard) {
    val nights = d.nights.takeLast(28)
    item {
        val m = LocalMetrics.current
        PhCard {
            BigValue(d.sleep.score?.toString() ?: "—", stringResource(R.string.metric_score_unit), "${Fmt.sleepWord(d.sleep.score)} · ${d.sleep.reason ?: ""}")
            StatRow(stringResource(R.string.metric_duration) to (d.sleep.duration?.toString() ?: "—"), stringResource(R.string.metric_regularity) to (d.sleep.regularity?.toString() ?: "—"),
                stringResource(R.string.metric_need) to Fmt.hm(d.sleep.needS))
            Spacer(Modifier.height(12.dp))
            BarChart(nights.takeLast(14).map { n -> Bar(Fmt.dayTiny(LocalDate.parse(n.night)), n.sleepS / 3600.0, if (n.estimated) stringResource(R.string.metric_estimated) else stringResource(R.string.metric_restful_detail, Fmt.hm(n.restfulS))) },
                m.sleep.copy(alpha = 0.55f), goal = (d.sleep.needS ?: 28800) / 3600.0, valueText = { "${Fmt.dec(it)} h" },
                labelEvery = 2, stacked = nights.takeLast(14).map { it.restfulS?.div(3600.0) }, stackedColor = m.restful)
            Note(stringResource(R.string.metric_sleep_note))
        }
    }
    if (nights.any { it.onset != null && it.wake != null }) item {
        val m = LocalMetrics.current
        PhCard {
            Text(stringResource(R.string.metric_night_by_night), style = MaterialTheme.typography.titleSmall)
            Text(stringResource(R.string.metric_night_legend),
                style = MaterialTheme.typography.labelSmall, color = m.muted, modifier = Modifier.padding(bottom = 8.dp))
            SleepNightsChart(nights.takeLast(21), d.tz)
            d.sleepRegularitySdMin?.let { Note(stringResource(R.string.metric_timing_spread, Fmt.int(it))) }
        }
    }
    items(nights.reversed().take(14)) { n ->
        val m = LocalMetrics.current
        PhCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(Fmt.dayShort(LocalDate.parse(n.night)), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                Text(Fmt.hm(n.sleepS) + if (n.estimated) " · " + stringResource(R.string.today_est) else "", style = MaterialTheme.typography.titleMedium)
            }
            if (n.onset != null && n.wake != null) {
                SleepTimeline(n.onset, n.wake, n.sleepIntervals, n.restfulIntervals, Modifier.padding(top = 8.dp), height = 22.dp)
                Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                    Text(Fmt.clock(n.onset, d.tz), style = MaterialTheme.typography.labelSmall, color = m.muted, modifier = Modifier.weight(1f))
                    Text(Fmt.clock(n.wake, d.tz), style = MaterialTheme.typography.labelSmall, color = m.muted)
                }
            }
        }
    }
}

private fun LazyListScope.stressDetail(d: Dashboard) {
    item {
        val m = LocalMetrics.current
        PhCard {
            val latest = d.stress.score ?: d.stressPoints.lastOrNull { it.score != null }?.score
            BigValue(latest?.toString() ?: "—", null, Fmt.stressWord(latest))
            val dayStart = d.now - 24 * 3600
            val pts = d.stressPoints.filter { it.ts >= dayStart && it.score != null }.map { it.ts to it.score!!.toDouble() }
            Spacer(Modifier.height(12.dp))
            if (pts.isEmpty()) Note(stringResource(R.string.metric_no_stress))
            else TimeLineChart(pts, dayStart, d.now, m.stress, yMin = 0.0, yMax = 100.0, gapS = 45 * 60)
            Spacer(Modifier.height(12.dp))
            val days = d.stressDays.takeLast(14)
            BarChart(days.map { Bar(Fmt.dayTiny(LocalDate.parse(it.date)), it.score?.toDouble()) }, m.stress, labelEvery = 2, height = 120.dp)
            Note(stringResource(R.string.metric_stress_note))
        }
    }
}

private fun LazyListScope.readinessDetail(d: Dashboard) {
    val r = d.readinessDetail
    item {
        val m = LocalMetrics.current
        PhCard {
            BigValue(r.score?.toString() ?: "—", null,
                (if (r.sleepOnly) stringResource(R.string.metric_sleep_only) else Fmt.readinessWord(r.score)) + " · " +
                    stringResource(when { r.stockEstimate -> R.string.metric_stock_estimate; r.provisional -> R.string.metric_provisional; else -> R.string.metric_experimental }))
            Spacer(Modifier.height(8.dp))
            r.components.forEach { c -> ComponentMeter(ServerText.component(c.key), c.score, m.readiness, c.detail, c.weight) }
            r.reason?.let { Note(it) }
            r.missing.forEach { Note(stringResource(R.string.metric_missing, ServerText.component(it))) }
            Note(stringResource(if (r.stockEstimate) R.string.metric_readiness_note_stock else R.string.metric_readiness_note))
        }
    }
    item {
        PhCard {
            StatRow(stringResource(R.string.metric_training) to (d.trainingStatus ?: "—"), stringResource(R.string.today_acute) to Fmt.int(d.acuteLoad), stringResource(R.string.today_chronic) to Fmt.int(d.chronicLoad))
        }
    }
}

/** HRV against its usual range, the stock overnight pulse estimate and pulse during sleep. */
private fun LazyListScope.recoveryDetail(d: Dashboard) {
    val hs = d.hrvStatus
    item {
        val m = LocalMetrics.current
        PhCard {
            BigValue(hs.lastNightMs?.let { Fmt.int(it) } ?: "—", "ms", stringResource(R.string.metric_hrv_last_night, hs.status?.let { ServerText.hrvStatus(it) ?: it } ?: stringResource(R.string.metric_no_status)))
            StatRow(stringResource(R.string.metric_7_night_avg) to (hs.weeklyMs?.let { Fmt.dec(it) } ?: "—"),
                stringResource(R.string.metric_usual) to (if (hs.lowMs != null && hs.highMs != null) "${Fmt.int(hs.lowMs)}–${Fmt.int(hs.highMs)}" else "—"),
                stringResource(R.string.metric_nights) to (hs.nightsThisWeek?.let { "$it / 7" } ?: "—"))
            val byNight = d.hrvNights.associateBy { it.night }
            val today = LocalDate.parse(d.today)
            val series = (27 downTo 0).map { byNight[today.minusDays(it.toLong()).toString()]?.rmssdMs }
            if (series.any { it != null }) {
                Text(stringResource(R.string.metric_last_28), style = MaterialTheme.typography.labelSmall, color = m.muted,
                    modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
                TrendSpark(series, m.readiness, Modifier.fillMaxWidth().height(120.dp),
                    if (hs.lowMs != null && hs.highMs != null) hs.lowMs to hs.highMs else null)
            }
            hs.reason?.let { Note(it) }
            if (hs.estimate) Note(stringResource(R.string.metric_rmssd_note))
            if (hs.baselineNights != null && hs.requiredNights != null && hs.baselineNights < hs.requiredNights)
                Note(stringResource(R.string.metric_usual_range_building, hs.baselineNights, hs.requiredNights))
        }
    }
    if (d.overnightPulse.isNotEmpty() || d.sleepPulse.isNotEmpty()) item {
        val m = LocalMetrics.current
        PhCard {
            Text(stringResource(R.string.today_sig_overnight_pulse), style = MaterialTheme.typography.titleSmall)
            val p = d.overnightPulse.takeLast(14)
            if (p.isNotEmpty()) BarChart(p.map { Bar(Fmt.dayTiny(LocalDate.parse(it.night)), it.value) }, m.heart, Modifier.padding(top = 8.dp),
                height = 110.dp, valueText = { "${Fmt.dec(it)} bpm" }, labelEvery = 2)
            val sp = d.sleepPulse.takeLast(14)
            if (sp.isNotEmpty()) {
                Text(stringResource(R.string.today_sig_sleep_pulse), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 12.dp))
                BarChart(sp.map { Bar(Fmt.dayTiny(LocalDate.parse(it.night)), it.value) }, m.heart.copy(alpha = 0.7f), Modifier.padding(top = 8.dp),
                    height = 110.dp, valueText = { "${Fmt.dec(it)} bpm" }, labelEvery = 2)
            }
            Note(stringResource(if (d.stockMode) R.string.metric_overnight_pulse_stock else R.string.metric_overnight_pulse_spot))
            if (d.stockMode && d.strainScore != null) Note(stringResource(R.string.metric_strain_note, d.strainScore.toString()))
        }
    }
}

private fun LazyListScope.oxygenDetail(d: Dashboard) {
    item {
        val m = LocalMetrics.current
        PhCard {
            BigValue(d.oxygenLatest?.percent?.let { Fmt.int(it) } ?: "—", "%", d.oxygenLatest?.ts?.let { Fmt.dateTime(it, d.tz) })
            Spacer(Modifier.height(12.dp))
            val days = d.oxygenDays.takeLast(14)
            RangeChart(days.map { Triple(it.min, it.mean, it.max) }, days.map { Fmt.dayTiny(LocalDate.parse(it.date)) }, m.oxygen,
                labelEvery = 2, unit = "%")
            Note(stringResource(R.string.metric_spo2_note))
        }
    }
}

private fun LazyListScope.weightDetail(d: Dashboard) {
    item {
        val m = LocalMetrics.current
        PhCard {
            val last = d.weight.lastOrNull()
            BigValue(Fmt.dec(last?.kg), "kg", last?.trendKg?.let { stringResource(R.string.metric_trend, Fmt.dec(it)) })
            Spacer(Modifier.height(12.dp))
            val pts = d.weight.map { LocalDate.parse(it.date).toEpochDay() * 86400 to (it.trendKg ?: it.kg) }
            if (pts.size > 1) TimeLineChart(pts, pts.first().first, pts.last().first, m.weight, gapS = 30L * 86400, fill = false)
            StatRow(stringResource(R.string.metric_7_days) to (d.weightChange7d?.let { "${if (it >= 0) "+" else ""}${Fmt.dec(it)} kg" } ?: "—"),
                stringResource(R.string.metric_lowest) to Fmt.dec(d.weight.minOfOrNull { it.kg }), stringResource(R.string.metric_highest) to Fmt.dec(d.weight.maxOfOrNull { it.kg }))
        }
    }
}

private fun LazyListScope.batteryDetail(d: Dashboard) {
    item {
        val m = LocalMetrics.current
        val b = d.battery
        PhCard {
            BigValue((b.percent ?: b.lastPercent)?.toString() ?: "—", "%", b.observedAt?.let { stringResource(R.string.metric_read_at, Fmt.dateTime(it, d.tz)) })
            Spacer(Modifier.height(12.dp))
            val s = b.series.map { it.first to it.second.toDouble() }
            if (s.size > 1) TimeLineChart(s, s.first().first, d.now, m.battery, yMin = 0.0, yMax = 100.0, gapS = 3600)
            StatRow(stringResource(R.string.metric_per_charge) to (b.runtimeHours?.let { stringResource(R.string.metric_days_unit, Fmt.dec(it / 24)) } ?: "—"), stringResource(R.string.metric_status) to (b.status ?: "—"))
        }
    }
}

private fun LazyListScope.intensityDetail(d: Dashboard) {
    item {
        val m = LocalMetrics.current
        PhCard {
            BigValue(Fmt.int(d.intensityWeek), "min", stringResource(R.string.metric_of_weekly_goal, Fmt.int(d.intensityGoal ?: 150.0)))
            Spacer(Modifier.height(12.dp))
            val days = d.intensityDays.takeLast(14)
            BarChart(days.map { Bar(Fmt.dayTiny(LocalDate.parse(it.date)), it.total) }, m.intensity, labelEvery = 2,
                stacked = days.map { it.vigorous?.times(2) }, stackedColor = m.heart)
            Note(stringResource(R.string.metric_intensity_note))
        }
    }
}

