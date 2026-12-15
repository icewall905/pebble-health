package org.tdgs.ph.ui.screens

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.tdgs.ph.R
import org.tdgs.ph.data.BriefingPage
import org.tdgs.ph.data.InsightMetric
import org.tdgs.ph.data.InsightsReport
import org.tdgs.ph.data.Repository
import org.tdgs.ph.ui.Fmt
import org.tdgs.ph.ui.ServerText
import org.tdgs.ph.ui.components.Bar
import org.tdgs.ph.ui.components.BarChart
import org.tdgs.ph.ui.components.CardHeader
import org.tdgs.ph.ui.components.Note
import org.tdgs.ph.ui.components.PhCard
import org.tdgs.ph.ui.components.Pill
import org.tdgs.ph.ui.components.Segmented
import org.tdgs.ph.ui.components.StatRow
import org.tdgs.ph.ui.theme.LocalMetrics
import java.time.LocalDate

@Composable
fun InsightsScreen(repo: Repository, open: (String) -> Unit) {
    val state by repo.state.collectAsState()
    val insights by repo.insights.collectAsState()
    val dashboard = state.dashboard
    val report = insights.report
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var expandedMetric by rememberSaveable { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(state.fetchedAt) { repo.refreshInsights() }
    Page(repo, stringResource(R.string.tab_insights)) {
        item { Segmented(listOf(stringResource(R.string.today_patterns), stringResource(R.string.insights_ai_briefing)), tab, { tab = it }) }
        if (tab == 0) {
            insights.error?.let { message ->
                item {
                    PhCard {
                        Text(message, style = MaterialTheme.typography.bodyMedium)
                        if (report != null) Note(stringResource(R.string.insights_showing_saved, insightDate(report.through)))
                        TextButton(onClick = { scope.launch { repo.refreshInsights() } }) { Text(stringResource(R.string.common_retry)) }
                    }
                }
            }
            if (report == null) {
                if (insights.error == null) item { Loading() }
                return@Page
            }
            item { CoverageCard(report) }
            item { ActivityPlanningCard(report) }
            item {
                PhCard {
                    CardHeader(stringResource(R.string.insights_personal_baselines), Icons.Rounded.Timeline, LocalMetrics.current.steps, chevron = false)
                    Note(stringResource(R.string.insights_baselines_note))
                    report.metrics.forEach { metric ->
                        HorizontalDivider(Modifier.padding(top = 10.dp))
                        TextButton(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { expandedMetric = metric.key.takeUnless { it == expandedMetric } },
                        ) {
                            Text(stringResource(if (expandedMetric == metric.key) R.string.insights_hide_metric else R.string.insights_view_metric,
                                metric.label.lowercase()))
                        }
                        if (expandedMetric == metric.key) MetricComparison(report, metric)
                    }
                }
            }
            item { AssociationsCard(report) }
            if (report.actions.isNotEmpty()) item { ActionsCard(report, open) }
        } else {
            if (dashboard == null) {
                item { if (state.loading) Loading() else Empty(state.error ?: stringResource(R.string.insights_pull_briefing)) }
                return@Page
            }
            val briefingDay = dashboard.briefingDay
            if (dashboard.briefingNeedsRefresh) {
                item { Empty(stringResource(R.string.insights_briefing_rules_updated)) }
                return@Page
            }
            if (dashboard.briefing.isEmpty()) {
                item { Empty(stringResource(R.string.insights_no_briefing)) }
                return@Page
            }
            if (briefingDay != null) item {
                Text(stringResource(if (briefingDay == dashboard.today) R.string.insights_briefing_for else R.string.insights_saved_briefing_for,
                    insightDate(briefingDay)), style = MaterialTheme.typography.bodySmall,
                    color = LocalMetrics.current.muted, modifier = Modifier.padding(horizontal = 4.dp))
            }
            if (dashboard.patternsBriefingStatus == "error") item {
                Text(stringResource(R.string.insights_patterns_unavailable),
                    style = MaterialTheme.typography.bodySmall, color = LocalMetrics.current.muted,
                    modifier = Modifier.padding(horizontal = 4.dp))
            }
            items(dashboard.briefing.sortedBy { it.key != "patterns" }, key = { it.key }) { page -> BriefingCard(page) }
        }
    }
}

@Composable
private fun CoverageCard(report: InsightsReport) {
    val m = LocalMetrics.current
    val coverage = report.coverage
    PhCard {
        CardHeader(stringResource(R.string.insights_coverage), Icons.Rounded.Info, m.stress, chevron = false)
        Note(stringResource(R.string.insights_coverage_through, insightDate(report.through)))
        StatRow(
            stringResource(R.string.insights_minute_coverage) to (coverage.minutePercent?.let { "${Fmt.dec(it, 0)}%" } ?: "—"),
            stringResource(R.string.insights_step_days) to (coverage.stepDays?.let { "$it / 7" } ?: "—"),
        )
        StatRow(
            stringResource(R.string.insights_recorded_nights) to (coverage.sleepNights?.let { "$it / 7" } ?: "—"),
            stringResource(R.string.insights_confirmed_training) to (coverage.trainingDays?.let { "$it / 7" } ?: "—"),
        )
    }
}

@Composable
private fun ActivityPlanningCard(report: InsightsReport) {
    val m = LocalMetrics.current
    PhCard {
        CardHeader(stringResource(R.string.insights_planning), Icons.Rounded.Speed, m.intensity, chevron = false)
        report.stepEstimate?.date?.let { Note(stringResource(R.string.insights_plan_as_of, insightDate(it))) }
        val plan = report.intensityPlan
        if (plan != null) {
            StatRow(stringResource(R.string.insights_weekly_intensity) to "${Fmt.int(plan.observed)} / ${Fmt.int(plan.target)} min",
                stringResource(R.string.insights_left_to_record) to "${Fmt.int(plan.remaining)} min")
            if (plan.remaining > 0) {
                Note(pluralStringResource(R.plurals.insights_even_split, plan.daysLeft, plan.daysLeft, plan.minutesPerDay))
            }
        } else {
            Note(stringResource(R.string.insights_set_max_hr))
        }
        val forecast = report.stepEstimate
        if (forecast?.status == "available" && forecast.steps != null) {
            Note(stringResource(R.string.insights_step_estimate, Fmt.int(forecast.steps)))
            forecast.typicalError?.let { error ->
                Note(stringResource(R.string.insights_typical_error, Fmt.int(error), forecast.replayDays))
            }
        } else if (forecast?.status == "no_skill_over_persistence") {
            Note(stringResource(R.string.insights_no_skill))
        } else {
            Note(stringResource(R.string.insights_step_needs_days))
        }
    }
}

@Composable
private fun MetricComparison(report: InsightsReport, metric: InsightMetric) {
    val m = LocalMetrics.current
    StatRow(
        stringResource(R.string.insights_recent_median, metric.recentDays) to metricValue(metric.recentMedian, metric.unit),
        stringResource(R.string.insights_baseline_days, metric.baselineDays) to metricValue(metric.baselineMedian, metric.unit),
    )
    metric.baselineRange?.let { (low, high) ->
        Note(stringResource(R.string.insights_middle_80, metricValue(low, metric.unit), metricValue(high, metric.unit)))
    }
    metric.latest?.let { reading -> Note(stringResource(R.string.insights_latest_reading, metricValue(reading.value, metric.unit), insightDate(reading.date))) }
    if (report.days.any { metric.key in it.values }) {
        Note(stringResource(R.string.insights_tap_bar, report.windowDays))
        BarChart(
            report.days.map { day -> Bar(insightDate(day.date, compact = true), day.values[metric.key]) },
            m.steps, modifier = Modifier.fillMaxWidth().padding(top = 8.dp), height = 92.dp,
            valueText = { metricValue(it, metric.unit) }, labelEvery = 10,
        )
    } else {
        Note(stringResource(R.string.insights_no_observations))
    }
}

@Composable
private fun AssociationsCard(report: InsightsReport) {
    val labels = report.metrics.associate { it.key to it.label }
    val links = report.associations.filter { it.status == "exploratory_pattern" && it.correlation != null }
    PhCard {
        CardHeader(stringResource(R.string.insights_links), Icons.Rounded.Timeline, LocalMetrics.current.sleep, chevron = false)
        if (links.isEmpty()) {
            Note(stringResource(R.string.insights_no_links))
        }
        links.forEach { link ->
            val predictor = labels[link.predictor] ?: link.predictor
            val outcome = labels[link.outcome]?.lowercase() ?: link.outcome
            val timing = stringResource(if (link.lag > 0) R.string.insights_link_next else R.string.insights_link_same)
            val direction = stringResource(if ((link.correlation ?: 0.0) > 0) R.string.insights_link_together else R.string.insights_link_opposite)
            Note(stringResource(R.string.insights_link_sentence, predictor, outcome, timing, direction, link.pairs))
        }
        if (links.isNotEmpty()) Note(stringResource(R.string.insights_exploratory))
    }
}

@Composable
private fun ActionsCard(report: InsightsReport, open: (String) -> Unit) {
    PhCard {
        Text(stringResource(R.string.insights_review), style = MaterialTheme.typography.titleSmall)
        report.actions.forEach { action ->
            when (action) {
                "check_sync" -> TextButton(onClick = { open("settings") }) { Text(stringResource(R.string.insights_check_sync)) }
                "review_step_coverage" -> Note(stringResource(R.string.insights_check_coverage))
                "review_training_days" -> Note(stringResource(R.string.insights_review_training))
                "review_weekly_goal" -> TextButton(onClick = { open("metric/intensity") }) { Text(stringResource(R.string.insights_open_intensity)) }
            }
        }
    }
}

@Composable
private fun BriefingCard(page: BriefingPage) {
    val m = LocalMetrics.current
    val color = when (page.key) {
        "sleep" -> m.sleep
        "recovery" -> m.readiness
        "training" -> m.intensity
        "more" -> m.battery
        else -> m.steps
    }
    PhCard {
        Pill(ServerText.briefingPage(page.key), color)
        Spacer(Modifier.height(8.dp))
        page.headline?.let { Text(it, style = MaterialTheme.typography.titleMedium) }
        page.summary?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = m.muted, modifier = Modifier.padding(top = 6.dp))
        }
        page.highlights.forEach { highlight ->
            Row(Modifier.padding(top = 6.dp)) {
                Text("•", color = color)
                Spacer(Modifier.width(8.dp))
                Text(highlight, style = MaterialTheme.typography.bodyMedium)
            }
        }
        page.focus?.let {
            Text(stringResource(R.string.insights_focus), style = MaterialTheme.typography.labelSmall, color = color, modifier = Modifier.padding(top = 12.dp))
            Text(it, style = MaterialTheme.typography.bodyMedium)
        }
        page.dataNotes.forEach { Note(it) }
    }
}

private fun insightDate(value: String, compact: Boolean = false): String =
    runCatching { LocalDate.parse(value).let { if (compact) Fmt.dayTiny(it) else Fmt.dayShort(it) } }.getOrDefault(value)

private fun metricValue(value: Double?, unit: String): String {
    if (value == null) return "—"
    val display = if (value % 1 == 0.0) Fmt.int(value) else Fmt.dec(value)
    return "$display $unit".trimEnd()
}
