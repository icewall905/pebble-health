@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package org.tdgs.ph.workout

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.tdgs.ph.R
import org.tdgs.ph.Str
import org.tdgs.ph.data.Api
import org.tdgs.ph.data.Repository
import org.tdgs.ph.planner.PlannerApi
import org.tdgs.ph.planner.PlannerLogin
import org.tdgs.ph.planner.PlannerLoginRequired
import org.tdgs.ph.ui.Fmt
import org.tdgs.ph.ui.components.CardHeader
import org.tdgs.ph.ui.components.Note
import org.tdgs.ph.ui.components.PhCard
import org.tdgs.ph.ui.components.SectionTitle
import org.tdgs.ph.ui.theme.LocalMetrics

@Composable
internal fun TrainerReviewEntry(open: () -> Unit) {
    PhCard(onClick = open) {
        CardHeader(stringResource(R.string.review_trainer_review), Icons.Rounded.AutoAwesome, LocalMetrics.current.sleep)
        Note(stringResource(R.string.review_review_the_activity_minute))
    }
}

@Composable
internal fun ActivityTrainerReview(
    repo: Repository,
    title: String,
    detail: WorkoutDetail? = null,
    hubId: String? = null,
    back: () -> Unit,
) {
    val hub by repo.settings.config.collectAsState(initial = null)
    val endpoint = hub?.baseUrl?.let(Api::normalize)
    val api = remember(endpoint) { endpoint?.let { PlannerApi(it, repo.settings) } }
    val scope = rememberCoroutineScope()
    var busy by remember(api) { mutableStateOf(false) }
    var login by remember(api) { mutableStateOf(false) }
    var error by remember(api) { mutableStateOf<String?>(null) }
    var result by remember(api) { mutableStateOf<JSONObject?>(null) }

    fun run(action: suspend () -> Unit) {
        if (busy) return
        busy = true
        error = null
        scope.launch {
            try {
                action()
            } catch (_: PlannerLoginRequired) {
                login = true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message ?: Str.get(R.string.review_failed)
            } finally {
                busy = false
            }
        }
    }

    val evidence = result?.optJSONObject("timeline")
    val columns = evidence?.optJSONArray("columns")
    val minutes = evidence?.optJSONArray("minutes")
    val activeClock = evidence?.optString("clock") == "active"
    BackHandler(onBack = back)
    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(stringResource(R.string.review_trainer_review)) },
            navigationIcon = {
                IconButton(onClick = back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.common_back)) }
            },
        )
        LazyColumn(
            Modifier.fillMaxSize().navigationBarsPadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { SectionTitle(title) }
            if (result == null) item {
                PhCard {
                    Note(stringResource(R.string.review_trainer_uses_the_available))
                    if (login && api != null) {
                        PlannerLogin(busy) { user, password ->
                            run { api.login(user, password); login = false }
                        }
                    } else if (api == null) {
                        Note(stringResource(R.string.review_connect_your_pebble_health))
                    } else {
                        Button(enabled = !busy, onClick = {
                            run {
                                val payload = if (detail != null) withContext(Dispatchers.Default) {
                                    JSONObject(detail.trainerEvidence().toString())
                                } else JSONObject().put("id", requireNotNull(hubId))
                                result = api.activityReview(payload)
                            }
                        }) { Text(if (busy) stringResource(R.string.review_reviewing_activity) else stringResource(R.string.review_generate_review)) }
                    }
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            }
            result?.let { review ->
                item {
                    PhCard {
                        Text(review.optString("reply"), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
            if (minutes != null && columns != null) {
                item {
                    SectionTitle(stringResource(if (activeClock) R.string.review_active_minutes else R.string.review_elapsed_minutes))
                    Note(stringResource(if (activeClock) R.string.review_note_active else R.string.review_note_elapsed))
                }
                items((0 until minutes.length()).toList(), key = { it }) { index ->
                    val row = minutes.getJSONArray(index)
                    val metrics = (2 until columns.length()).mapNotNull { column ->
                        if (row.isNull(column)) null else minuteMetric(columns.getString(column), row.getDouble(column))
                    }
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Text(stringResource(R.string.review_minute_n, row.getInt(0)), Modifier.width(88.dp), style = MaterialTheme.typography.labelLarge)
                        Text(buildList {
                            if (row.getInt(1) < 60) add("${row.getInt(1)} s")
                            addAll(metrics.ifEmpty { listOf(stringResource(R.string.review_no_samples)) })
                        }.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = LocalMetrics.current.muted)
                    }
                    HorizontalDivider()
                }
            }
        }
    }
}

private fun minuteMetric(key: String, value: Double): String? {
    val n = Fmt.int(value)
    return when (key) {
        "hr" -> Str.get(R.string.review_bpm_avg, n)
        "peak_hr" -> Str.get(R.string.review_bpm_peak, n)
        "hr_seconds" -> Str.get(R.string.review_hr_s, n)
        "distance_m" -> "$n m"
        "gps_seconds" -> Str.get(R.string.review_gps_s, n)
        "steps" -> Str.get(R.string.review_steps, n)
        "active" -> Str.get(if (value == 1.0) R.string.review_active else R.string.review_inactive)
        "elevation_m" -> Str.get(R.string.review_elevation, n)
        else -> null
    }
}
