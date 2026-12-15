package org.tdgs.ph.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.Timeline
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.tdgs.ph.R
import org.tdgs.ph.data.Baseline
import org.tdgs.ph.data.Baselines
import org.tdgs.ph.data.Dashboard
import org.tdgs.ph.data.DaySummary
import org.tdgs.ph.data.InsightsReport
import org.tdgs.ph.data.Intraday
import org.tdgs.ph.data.Prefs
import org.tdgs.ph.data.Repository
import org.tdgs.ph.data.Tone
import org.tdgs.ph.data.Workout
import org.tdgs.ph.ui.Fmt
import org.tdgs.ph.ui.ServerText
import org.tdgs.ph.ui.components.Bar
import org.tdgs.ph.ui.components.BarChart
import org.tdgs.ph.ui.components.BigValue
import org.tdgs.ph.ui.components.CardHeader
import org.tdgs.ph.ui.components.ComponentMeter
import org.tdgs.ph.ui.components.DayRibbon
import org.tdgs.ph.ui.components.Heatmap
import org.tdgs.ph.ui.components.Note
import org.tdgs.ph.ui.components.PhCard
import org.tdgs.ph.ui.components.Pill
import org.tdgs.ph.ui.components.ProgressBar
import org.tdgs.ph.ui.components.RibbonLegend
import org.tdgs.ph.ui.components.Ring
import org.tdgs.ph.ui.components.Segmented
import org.tdgs.ph.ui.components.Sparkline
import org.tdgs.ph.ui.components.StatRow
import org.tdgs.ph.ui.components.StatusChip
import org.tdgs.ph.ui.components.TrendSpark
import org.tdgs.ph.ui.theme.LocalMetrics
import java.time.LocalDate

/**
 * Today: everything about the last day in one scroll, each metric shown once.
 * Status, a 30-hour timeline, readiness, sleep, recovery signals, activity, how the
 * last week compares with your usual, then training, the latest workout and your year.
 * On wide screens (tablets, unfolded phones) cards pair up side by side.
 */
@Composable
fun TodayScreen(repo: Repository, open: (String) -> Unit) {
    val state by repo.state.collectAsState()
    val insights by repo.insights.collectAsState()
    val prefs by repo.settings.prefs.collectAsState(initial = Prefs(8000, 8, "system"))
    val d = state.dashboard
    val today = d?.today?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    var intraday by remember { mutableStateOf<Intraday?>(null) }
    var year by remember { mutableStateOf<List<DaySummary>?>(null) }
    LaunchedEffect(today, state.fetchedAt) {
        val day = today ?: return@LaunchedEffect
        repo.intraday(day).onSuccess { intraday = it }
        repo.refreshInsights()
        repo.daily(day.minusDays(364), day).onSuccess { year = it }
    }
    val wide = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() } >= 600.dp
    val title = today?.let { Fmt.dayLong(it) } ?: stringResource(R.string.tab_today)
    val sub = d?.let { stringResource(R.string.today_synced, Fmt.ago(it.lastReceived?.let { r -> it.now - r })) + (it.wearer?.let { w -> " · $w" } ?: "") }
    Page(repo, title, sub) {
        if (d == null || today == null) {
            item { if (state.loading) Loading() else Empty(state.error ?: stringResource(R.string.today_pull_to_load)) }
            return@Page
        }
        item { StatusRow(d) }
        d.briefing.firstOrNull { it.key == "today" }?.takeUnless { d.briefingNeedsRefresh }?.let { b -> item { BriefingStrip(b) } }
        item { TimelineCard(d, today, open) }
        pair(wide, { ReadinessPanel(d, it) { open("metric/readiness") } }, { SleepPanel(d, it) { open("metric/sleep") } })
        pair(wide, { RecoverySignals(d, it, open) }, { ActivityPanel(d, intraday, insights.report, prefs.stepGoal, it) { open("metric/steps") } })
        coverageHint(d)
        item { TilesHeader { open("insights") } }
        baselineTiles(d, insights.report, today, if (wide) 4 else 2, open)
        pair(wide, { TrainingPanel(d, it) { open("activities") } }, { LatestActivity(d, it, open) })
        item { YearPanel(year, today) { open("metric/heart") } }
    }
}

/** Two cards side by side on wide screens, stacked on phones. */
private fun LazyListScope.pair(wide: Boolean, a: @Composable (Modifier) -> Unit, b: @Composable (Modifier) -> Unit) {
    if (wide) item {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            a(Modifier.weight(1f).fillMaxHeight()); b(Modifier.weight(1f).fillMaxHeight())
        }
    } else {
        item { a(Modifier) }
        item { b(Modifier) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StatusRow(d: Dashboard) {
    val m = LocalMetrics.current
    val b = d.battery
    val pct = b.percent ?: b.lastPercent
    val left = if (b.percent != null && b.status != "stale") b.runtimeHours?.let { it * b.percent / 100 / 24 } else null
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        StatusChip(stringResource(R.string.today_chip_upload), Fmt.ago(d.lastReceived?.let { d.now - it }), m.battery)
        StatusChip(stringResource(R.string.today_chip_battery), (pct?.let { "$it%" } ?: "—") +
            (left?.let { " · " + stringResource(R.string.today_battery_days, Fmt.int(it)) } ?: "") +
            (if (b.status == "stale") " (" + stringResource(R.string.today_stale) + ")" else ""), m.battery)
        StatusChip(stringResource(R.string.today_chip_hr_coverage), d.hrCoveragePct?.let { "${Fmt.dec(it, 0)}%" } ?: "—", m.heart)
    }
}

@Composable
private fun BriefingStrip(b: org.tdgs.ph.data.BriefingPage) {
    val m = LocalMetrics.current
    var open by remember { mutableStateOf(false) }
    PhCard(Modifier.animateContentSize(), onClick = { open = !open }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Pill("AI", m.readiness)
            Spacer(Modifier.width(10.dp))
            Text(b.headline ?: b.summary ?: "", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f),
                maxLines = if (open) 6 else 1, overflow = TextOverflow.Ellipsis)
            Text(stringResource(if (open) R.string.today_less else R.string.today_more), style = MaterialTheme.typography.labelSmall, color = m.muted)
        }
        if (open) {
            b.summary?.takeIf { b.headline != null }?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = m.muted, modifier = Modifier.padding(top = 8.dp)) }
            b.highlights.forEach { Text("•  $it", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp)) }
            b.focus?.let { Note(stringResource(R.string.today_focus, it)) }
            Note(stringResource(R.string.today_written_by_ai))
        }
    }
}

@Composable
private fun TimelineCard(d: Dashboard, today: LocalDate, open: (String) -> Unit) {
    val m = LocalMetrics.current
    val zone = Fmt.zone(d.tz)
    val start = today.atStartOfDay(zone).toEpochSecond() - 6 * 3600
    val end = today.plusDays(1).atStartOfDay(zone).toEpochSecond()
    PhCard(onClick = { open("metric/heart") }) {
        CardHeader(stringResource(R.string.today_last_night_and_today), Icons.Rounded.Timeline, m.heart, "18:00 → 24:00")
        Spacer(Modifier.height(10.dp))
        DayRibbon(start, end, d.now, d.tz, d.observations, d.nights, d.workouts, d.stressPoints, d.oxygenReadings, d.hrMax,
            onWorkout = { open("activity/${it.id}") })
        RibbonLegend()
    }
}

@Composable
private fun ReadinessPanel(d: Dashboard, modifier: Modifier, onClick: () -> Unit) {
    val m = LocalMetrics.current
    val r = d.readinessDetail
    val focus = d.briefing.firstOrNull { it.key == "today" }?.takeUnless { d.briefingNeedsRefresh }?.focus
    PhCard(modifier, onClick) {
        CardHeader(stringResource(R.string.today_readiness), Icons.Rounded.Bolt, m.readiness,
            stringResource(when { r.stockEstimate -> R.string.today_estimate; r.provisional -> R.string.today_provisional; else -> R.string.today_experimental }))
        Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Ring((r.score ?: 0) / 100f, m.readiness, size = 96.dp, stroke = 9.dp) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(r.score?.toString() ?: "–", style = MaterialTheme.typography.headlineSmall)
                    Text(if (r.sleepOnly) stringResource(R.string.today_sleep_only) else Fmt.readinessWord(r.score), style = MaterialTheme.typography.labelSmall, color = m.muted)
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                r.components.forEach { c ->
                    ComponentMeter(ServerText.component(c.key), c.score, m.readiness, c.detail, c.weight)
                }
            }
        }
        focus?.let { Note(stringResource(R.string.today_focus, it)) } ?: r.reason?.let { Note(it) }
    }
}

@Composable
private fun SleepPanel(d: Dashboard, modifier: Modifier, onClick: () -> Unit) {
    val m = LocalMetrics.current
    val n = d.lastNight
    val zone = Fmt.zone(d.tz)
    val prior = d.nights.filter { it.night != d.today && it.onset != null && it.wake != null }.takeLast(14)
    fun minutes(ts: Long, evening: Boolean): Double {
        val t = java.time.Instant.ofEpochSecond(ts).atZone(zone).toLocalTime()
        val v = t.hour * 60 + t.minute
        return (if (evening && v < 12 * 60) v + 1440 else v).toDouble()
    }
    fun clockOf(v: Double?) = v?.let { "%02d:%02d".format((it.toInt() / 60) % 24, it.toInt() % 60) } ?: "—"
    val usualBed = Baselines.median(prior.map { minutes(it.onset!!, true) })
    val usualUp = Baselines.median(prior.map { minutes(it.wake!!, false) })
    PhCard(modifier, onClick) {
        CardHeader(stringResource(R.string.today_sleep), Icons.Rounded.Bedtime, m.sleep, d.sleep.score?.let { stringResource(R.string.today_sleep_score, it, Fmt.sleepWord(it)) })
        Spacer(Modifier.height(10.dp))
        if (n == null) {
            Text(stringResource(R.string.today_no_sleep), style = MaterialTheme.typography.bodyMedium, color = m.muted)
            return@PhCard
        }
        val need = d.sleep.needS
        BigValue(Fmt.hm(n.sleepS), sub = need?.let { val diff = n.sleepS - it; stringResource(R.string.today_sleep_vs_need, (if (diff >= 0) "+" else "−") + Fmt.hm(kotlin.math.abs(diff)), Fmt.hm(it)) })
        StatRow(
            stringResource(R.string.today_bed) to "${Fmt.clock(n.onset, d.tz)}",
            stringResource(R.string.today_up) to "${Fmt.clock(n.wake, d.tz)}",
            stringResource(R.string.word_restful) to (n.restfulS?.let { "${Fmt.int(it * 100.0 / n.sleepS.coerceAtLeast(1))}%" } ?: "—"),
        )
        Text(stringResource(R.string.today_usually, clockOf(usualBed), clockOf(usualUp)) +
            (d.sleepRegularitySdMin?.let { " · " + stringResource(R.string.today_timing_spread, Fmt.int(it)) } ?: ""),
            style = MaterialTheme.typography.labelSmall, color = m.muted, modifier = Modifier.padding(top = 6.dp))
        val last14 = d.nights.takeLast(14)
        if (last14.size >= 3) {
            BarChart(last14.map { Bar(Fmt.dayTiny(LocalDate.parse(it.night)), it.sleepS / 3600.0) }, m.sleep, Modifier.padding(top = 8.dp),
                goal = need?.let { it / 3600.0 }, height = 70.dp, valueText = { "${Fmt.dec(it)} h" }, labelEvery = 4,
                stacked = last14.map { it.restfulS?.div(3600.0) }, stackedColor = m.restful)
        }
        if (n.estimated) Note(stringResource(R.string.today_sleep_estimated))
    }
}

@Composable
private fun SignalRow(label: String, note: String?, value: String?, values: List<Double?>, color: Color,
                      band: Pair<Double, Double>? = null, onClick: () -> Unit) {
    val m = LocalMetrics.current
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            note?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = m.muted, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
        if (values.any { it != null }) TrendSpark(values, color, Modifier.width(76.dp).height(26.dp).padding(horizontal = 6.dp), band)
        Text(value ?: "—", style = MaterialTheme.typography.titleMedium, color = if (value != null) MaterialTheme.colorScheme.onSurface else m.muted,
            modifier = Modifier.width(78.dp), textAlign = androidx.compose.ui.text.style.TextAlign.End, maxLines = 1)
    }
}

@Composable
private fun RecoverySignals(d: Dashboard, modifier: Modifier, open: (String) -> Unit) {
    val m = LocalMetrics.current
    val today = LocalDate.parse(d.today)
    val span = (13 downTo 0).map { today.minusDays(it.toLong()).toString() }
    val hrv = d.hrvStatus
    val hrvBy = d.hrvNights.associateBy { it.night }
    val pulseBy = d.overnightPulse.associateBy { it.night }
    val sleepPulseBy = d.sleepPulse.associateBy { it.night }
    val oxBy = d.oxygenDays.associateBy { it.date }
    val stressBy = d.stressDays.associateBy { it.date }
    val ox = oxBy[d.today]
    val strainFresh = d.strainMeasuredAt?.let { d.now - it in 0..36 * 3600 } == true
    val stressNow = d.stress.score ?: d.stressToday
    PhCard(modifier) {
        CardHeader(stringResource(R.string.today_recovery_signals), Icons.Rounded.MonitorHeart, m.readiness, stringResource(R.string.today_14_nights), chevron = false)
        Spacer(Modifier.height(4.dp))
        SignalRow(stringResource(R.string.today_sig_hrv),
            listOfNotNull(hrv.status?.let { ServerText.hrvStatus(it) ?: it.replace('_', ' ') },
                if (hrv.lowMs != null && hrv.highMs != null) stringResource(R.string.today_usual_range, Fmt.int(hrv.lowMs), Fmt.int(hrv.highMs)) else null,
                if (hrv.estimate) stringResource(R.string.today_estimate_lc) else null).joinToString(" · "),
            hrv.lastNightMs?.let { "${Fmt.int(it)} ms" }, span.map { hrvBy[it]?.rmssdMs }, m.readiness,
            if (hrv.lowMs != null && hrv.highMs != null) hrv.lowMs to hrv.highMs else null) { open("metric/recovery") }
        SignalRow(stringResource(R.string.today_sig_overnight_pulse), stringResource(if (d.stockMode) R.string.today_stock_estimate else R.string.today_spot_pulse),
            d.overnightPulse.lastOrNull()?.value?.let { "${Fmt.dec(it)} bpm" }, span.map { pulseBy[it]?.value }, m.heart) { open("metric/recovery") }
        SignalRow(stringResource(R.string.today_sig_sleep_pulse), null, sleepPulseBy[d.today]?.value?.let { "${Fmt.dec(it)} bpm" },
            span.map { sleepPulseBy[it]?.value }, m.heart) { open("metric/recovery") }
        SignalRow(stringResource(R.string.today_sig_spo2), ox?.let { pluralStringResource(R.plurals.today_spo2_note, it.count, Fmt.int(it.min), it.count) } ?: stringResource(R.string.today_no_readings),
            ox?.mean?.let { "${Fmt.dec(it)}%" }, span.map { oxBy[it]?.mean }, m.oxygen) { open("metric/oxygen") }
        if (d.stockMode) SignalRow(stringResource(R.string.today_sig_strain), stringResource(R.string.today_strain_note),
            d.strainScore?.takeIf { strainFresh }?.let { "$it / 100" }, emptyList(), m.stress) { open("metric/recovery") }
        SignalRow(stringResource(R.string.today_sig_stress), stringResource(R.string.today_stress_note), stressNow?.let { "$it / 100" },
            span.map { stressBy[it]?.score?.toDouble() }, m.stress) { open("metric/stress") }
    }
}

@Composable
private fun ActivityPanel(d: Dashboard, intraday: Intraday?, report: InsightsReport?, goal: Int, modifier: Modifier, onClick: () -> Unit) {
    val m = LocalMetrics.current
    val steps = d.stepsToday ?: d.todayDay?.steps
    val usual = report?.metrics?.firstOrNull { it.key == "steps" }?.baselineMedian
    val hourly = intraday?.let { i -> (0 until 24).map { h -> i.points.filter { p -> (p.ts - i.start) / 3600 == h.toLong() }.sumOf { it.steps ?: 0 }.toDouble() } }
    PhCard(modifier, onClick) {
        CardHeader(stringResource(R.string.today_activity_today), Icons.AutoMirrored.Rounded.DirectionsWalk, m.steps, stringResource(R.string.today_goal, Fmt.int(goal)))
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
            Ring((steps ?: 0) / goal.toFloat(), m.steps, size = 96.dp, stroke = 9.dp) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(Fmt.int(steps), style = MaterialTheme.typography.titleLarge)
                    Text(stringResource(R.string.today_pct_of_goal, (steps ?: 0) * 100 / goal), style = MaterialTheme.typography.labelSmall, color = m.muted)
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                usual?.let { Text(stringResource(R.string.today_pct_of_usual, Fmt.int((steps ?: 0) * 100.0 / it), Fmt.int(it)), style = MaterialTheme.typography.bodySmall, color = m.muted) }
                Text(stringResource(R.string.today_dist_active, Fmt.km(d.distanceTodayM), Fmt.hm(d.activeSecondsToday)), style = MaterialTheme.typography.bodySmall)
                Text(stringResource(R.string.today_kcal, Fmt.int((d.activeKcalToday ?: 0.0) + (d.restingKcalToday ?: 0.0)), Fmt.int(d.activeKcalToday)),
                    style = MaterialTheme.typography.bodySmall)
                val goalMin = d.intensityGoal ?: 150.0
                Text(stringResource(R.string.today_intensity_week, Fmt.int(d.intensityWeek), Fmt.int(goalMin)), style = MaterialTheme.typography.bodySmall)
                ProgressBar(((d.intensityWeek ?: 0.0) / goalMin).toFloat(), m.intensity)
            }
        }
        if (hourly != null && hourly.any { it > 0 }) {
            Text(stringResource(R.string.today_steps_per_hour), style = MaterialTheme.typography.labelSmall, color = m.muted, modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
            Sparkline(hourly, m.steps, Modifier.fillMaxWidth().height(40.dp), bars = true)
        }
    }
}

@Composable
private fun TilesHeader(onAll: () -> Unit) {
    val m = LocalMetrics.current
    Row(Modifier.fillMaxWidth().padding(top = 8.dp, start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.today_compared_title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.today_compared_sub), style = MaterialTheme.typography.labelSmall, color = m.muted)
        }
        Text(stringResource(R.string.today_patterns), style = MaterialTheme.typography.labelSmall, color = m.readiness, modifier = Modifier.clickable(onClick = onAll).padding(8.dp))
    }
}

private data class TileDef(val key: String, val label: String, val color: Color, val route: String, val good: Int, val unit: String,
                           val insight: String?, val estimate: Boolean, val format: (Double) -> String, val value: (String) -> Double?, val endsYesterday: Boolean)

private fun LazyListScope.baselineTiles(d: Dashboard, report: InsightsReport?, today: LocalDate, perRow: Int, open: (String) -> Unit) {
    val daily = d.days.associateBy { it.date }
    val nights = d.nights.associateBy { it.night }
    val hrv = d.hrvNights.associateBy { it.night }
    val pulse = d.overnightPulse.associateBy { it.night }
    val weight = d.weight.associateBy { it.date }
    val ox = d.oxygenDays.associateBy { it.date }
    val stress = d.stressDays.associateBy { it.date }
    item {
        val m = LocalMetrics.current
        val defs = listOf(
            TileDef("steps", stringResource(R.string.tile_steps), m.steps, "metric/steps", 1, "", "steps", false, { Fmt.int(it) }, { daily[it]?.steps?.toDouble() }, true),
            TileDef("sleep", stringResource(R.string.tile_sleep), m.sleep, "metric/sleep", 1, "", "sleep_minutes", false, { Fmt.hm((it * 60).toInt()) }, { nights[it]?.sleepS?.div(60.0) }, false),
            TileDef("hrv", stringResource(R.string.tile_hrv), m.readiness, "metric/recovery", 1, "ms", "rmssd_ms", true, { Fmt.int(it) }, { hrv[it]?.rmssdMs }, false),
            TileDef("pulse", stringResource(R.string.tile_pulse), m.heart, "metric/recovery", -1, "bpm", "overnight_pulse", true, { Fmt.dec(it) }, { pulse[it]?.value }, false),
            TileDef("active", stringResource(R.string.tile_active), m.intensity, "metric/intensity", 1, "min", "active_minutes", false, { Fmt.int(it) }, { daily[it]?.activeMinutes?.toDouble() }, true),
            TileDef("weight", stringResource(R.string.tile_weight), m.weight, "metric/weight", 0, "kg", "weight_kg", false, { Fmt.dec(it) }, { weight[it]?.kg }, false),
            TileDef("spo2", stringResource(R.string.tile_spo2), m.oxygen, "metric/oxygen", 1, "%", null, true, { Fmt.dec(it) }, { ox[it]?.mean }, false),
            TileDef("stress", stringResource(R.string.tile_stress), m.stress, "metric/stress", -1, "/100", null, true, { Fmt.int(it) }, { stress[it]?.score?.toDouble() }, false),
        )
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            defs.chunked(perRow).forEach { row ->
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { def ->
                        val end = if (def.endsYesterday) today.minusDays(1) else today
                        val series = (34 downTo 0).map { def.value(end.minusDays(it.toLong()).toString()) }
                        val fromServer = def.insight?.let { k -> report?.metrics?.firstOrNull { it.key == k } }
                            ?.takeIf { it.recentMedian != null || it.baselineMedian != null }
                        val b = fromServer?.let(Baselines::fromInsight) ?: Baselines.compute(series)
                        BaselineTile(def, b, series.takeLast(28), Modifier.weight(1f).fillMaxHeight()) { open(def.route) }
                    }
                    repeat(perRow - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun BaselineTile(def: TileDef, b: Baseline, series: List<Double?>, modifier: Modifier, onClick: () -> Unit) {
    val m = LocalMetrics.current
    val tone = Baselines.tone(b, def.good)
    val toneColor = when (tone) { Tone.UP -> m.steps; Tone.DOWN -> m.stress; else -> m.muted }
    PhCard(modifier, onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(def.label, style = MaterialTheme.typography.labelSmall, color = m.muted, modifier = Modifier.weight(1f), maxLines = 1)
            if (def.estimate) Text(stringResource(R.string.today_est), style = MaterialTheme.typography.labelSmall, color = m.muted)
        }
        Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.padding(top = 2.dp)) {
            Text(b.recent?.let(def.format) ?: "—", style = MaterialTheme.typography.titleLarge, color = def.color.takeIf { b.recent != null } ?: m.muted)
            if (def.unit.isNotEmpty() && b.recent != null) Text(" ${def.unit}", style = MaterialTheme.typography.labelSmall, color = m.muted,
                modifier = Modifier.padding(bottom = 3.dp))
        }
        val diff = b.diff
        Text(
            if (diff == null) pluralStringResource(R.plurals.today_baseline_building, b.baseDays, b.baseDays)
            else "${if (diff > 0) "↑" else if (diff < 0) "↓" else "→"} ${def.format(kotlin.math.abs(diff))}${if (def.unit.isNotEmpty() && def.unit != "/100") " ${def.unit}" else ""} · " +
                stringResource(if (b.outside) R.string.today_outside_usual else R.string.today_within_usual),
            style = MaterialTheme.typography.labelSmall, color = toneColor, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        val band = if (b.low != null && b.high != null) b.low to b.high else null
        if (series.any { it != null }) TrendSpark(series, def.color, Modifier.fillMaxWidth().height(30.dp).padding(top = 6.dp), band)
    }
}

@Composable
private fun TrainingPanel(d: Dashboard, modifier: Modifier, onClick: () -> Unit) {
    val m = LocalMetrics.current
    val week = sessions(d.workouts.filter { !it.ignored && it.start >= d.now - 7 * 86400 })
    PhCard(modifier, onClick) {
        CardHeader(stringResource(R.string.today_training), Icons.Rounded.FitnessCenter, m.intensity, if (d.trainingStatus != "ready") stringResource(R.string.today_building_baseline) else null)
        StatRow(stringResource(R.string.today_sessions) to "${week.size}", stringResource(R.string.today_time) to Fmt.hm(week.sumOf { it.seconds }),
            stringResource(R.string.today_intensity) to "${Fmt.int(d.intensityWeek)} min")
        val days = d.intensityDays.takeLast(7)
        if (days.isNotEmpty()) {
            BarChart(days.map { Bar(Fmt.weekday(LocalDate.parse(it.date)), it.total) }, m.intensity, Modifier.padding(top = 8.dp),
                height = 60.dp, valueText = { "${Fmt.int(it)} min" })
        }
        if (d.trainingStatus == "ready") StatRow(stringResource(R.string.today_acute) to Fmt.int(d.acuteLoad), stringResource(R.string.today_chronic) to Fmt.int(d.chronicLoad), "VO₂max" to Fmt.dec(d.vo2max))
        else Note(stringResource(R.string.today_training_load_needs, Fmt.dec(d.vo2max)))
    }
}

/** Phone and watch often record the same session; overlapping recordings count once, preferring the phone one. */
fun sessions(ws: List<Workout>): List<Workout> {
    val groups = mutableListOf<MutableList<Workout>>()
    var groupEnd = Long.MIN_VALUE
    ws.sortedBy { it.start }.forEach { w ->
        if (groups.isNotEmpty() && w.start < groupEnd) {
            groups.last().add(w); groupEnd = maxOf(groupEnd, w.start + w.seconds)
        } else {
            groups.add(mutableListOf(w)); groupEnd = w.start + w.seconds
        }
    }
    return groups.map { g -> g.firstOrNull { it.id.startsWith("phone:") } ?: g.first() }
}

@Composable
private fun LatestActivity(d: Dashboard, modifier: Modifier, open: (String) -> Unit) {
    val m = LocalMetrics.current
    val all = sessions(d.workouts.filter { !it.ignored && it.start <= d.now }).sortedByDescending { it.start }
    val w = all.firstOrNull()
    PhCard(modifier, onClick = { if (w != null) open("activity/${w.id}") else open("activities") }) {
        CardHeader(stringResource(R.string.today_latest_activity), Icons.Rounded.Favorite, m.intensity, w?.let { Fmt.dateTime(it.start, d.tz) })
        Spacer(Modifier.height(8.dp))
        if (w == null) { Text(stringResource(R.string.today_no_workouts), style = MaterialTheme.typography.bodyMedium, color = m.muted); return@PhCard }
        BigValue(Fmt.kind(w.kind), sub = listOfNotNull(Fmt.hm(w.activeSeconds ?: w.seconds), w.distanceM?.let { Fmt.km(it) },
            w.rpe?.let { stringResource(R.string.today_effort, Fmt.int(it)) }).joinToString(" · "))
        val hr = d.observations.filter { it.hr != null && it.ts in w.start..(w.start + w.seconds) }.map { it.hr!!.toDouble() }
        if (hr.size > 5) {
            Sparkline(hr, m.heart, Modifier.fillMaxWidth().height(36.dp).padding(top = 8.dp))
            Text(stringResource(R.string.today_avg_max, Fmt.int(hr.average()), Fmt.int(hr.max())), style = MaterialTheme.typography.labelSmall, color = m.muted)
        }
        all.drop(1).take(3).forEach { o ->
            Row(Modifier.fillMaxWidth().clickable { open("activity/${o.id}") }.padding(top = 6.dp)) {
                Text(Fmt.kind(o.kind), style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                Text("${Fmt.dateTime(o.start, d.tz)} · ${Fmt.hm(o.seconds)}", style = MaterialTheme.typography.labelSmall, color = m.muted)
            }
        }
    }
}

@Composable
private fun YearPanel(year: List<DaySummary>?, today: LocalDate, onClick: () -> Unit) {
    val m = LocalMetrics.current
    var metric by remember { mutableIntStateOf(0) }
    val colors = listOf(m.steps, m.intensity, m.heart)
    val pick: (DaySummary) -> Double? = when (metric) {
        1 -> { s -> s.activeMinutes?.toDouble() }
        2 -> { s -> s.restingHr?.toDouble() }
        else -> { s -> s.steps?.toDouble() }
    }
    PhCard {
        CardHeader(stringResource(R.string.today_your_year), Icons.Rounded.CalendarMonth, colors[metric], chevron = false)
        Spacer(Modifier.height(8.dp))
        Segmented(listOf(stringResource(R.string.today_year_steps), stringResource(R.string.today_year_active), stringResource(R.string.today_year_resting_hr)), metric, { metric = it })
        Spacer(Modifier.height(10.dp))
        if (year == null) { Loading(80); return@PhCard }
        val byDate = year.associateBy { it.date }
        val days = (364 downTo 0).map { today.minusDays(it.toLong()) }.map { it to byDate[it.toString()]?.let(pick) }
        Heatmap(days, colors[metric], onPick = { onClick() })
        val vals = days.mapNotNull { it.second }
        StatRow(stringResource(R.string.today_days_recorded) to "${vals.size}", stringResource(R.string.today_average) to Fmt.int(vals.average().takeIf { vals.isNotEmpty() }),
            stringResource(if (metric == 2) R.string.today_lowest else R.string.today_best) to Fmt.int(if (metric == 2) vals.minOrNull() else vals.maxOrNull()))
        Note(stringResource(R.string.today_year_note))
    }
}

private fun LazyListScope.coverageHint(d: Dashboard) {
    val pct = d.hrCoveragePct ?: return
    if (pct >= 50) return
    item {
        val m = LocalMetrics.current
        PhCard {
            CardHeader(stringResource(R.string.today_hr_coverage_title), Icons.Rounded.Info, m.stress, stringResource(R.string.today_hr_coverage_trailing, Fmt.dec(pct, 0)), chevron = false)
            Text(
                stringResource(R.string.today_hr_coverage_text, Fmt.dec(pct, 0)),
                style = MaterialTheme.typography.bodySmall, color = m.muted, modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}
