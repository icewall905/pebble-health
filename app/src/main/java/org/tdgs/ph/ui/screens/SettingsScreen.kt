package org.tdgs.ph.ui.screens

import android.content.Intent

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.tdgs.ph.Lang
import org.tdgs.ph.R
import org.tdgs.ph.checkin.TrainerCheckInSettings
import org.tdgs.ph.data.Api
import org.tdgs.ph.data.HubConfig
import org.tdgs.ph.planner.WorkoutPlannerActivity
import org.tdgs.ph.data.Prefs
import org.tdgs.ph.data.Repository
import org.tdgs.ph.ui.Fmt
import org.tdgs.ph.ui.components.PhCard
import org.tdgs.ph.ui.components.Segmented
import org.tdgs.ph.ui.theme.LocalMetrics
import org.tdgs.ph.widget.RefreshWorker
import org.tdgs.ph.workout.WorkoutEntry
import org.tdgs.ph.workout.WorkoutUploadDialog
import org.tdgs.ph.workout.InstallWorkoutWatch
import androidx.compose.material3.Switch

@Composable
fun SettingsScreen(repo: Repository) {
    val prefs by repo.settings.prefs.collectAsState(initial = Prefs(8000, 8, "system"))
    val config by repo.settings.config.collectAsState(initial = null)
    val state by repo.state.collectAsState()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val m = LocalMetrics.current
    var workoutSettings by remember { mutableStateOf(false) }
    if (workoutSettings) WorkoutUploadDialog(repo) { workoutSettings = false }
    Page(repo, stringResource(R.string.tab_settings)) {
        item {
            PhCard(onClick = {
                context.startActivity(Intent(context, WorkoutPlannerActivity::class.java).putExtra("model_settings", true))
            }) {
                Text(stringResource(R.string.settings_trainer), style = MaterialTheme.typography.titleMedium)
            }
        }
        item {
            val workoutPreferences = remember { context.getSharedPreferences("workout_setup", 0) }
            var watch by remember { mutableStateOf(workoutPreferences.getBoolean("mirror_watch", false)) }
            var details by remember { mutableStateOf(workoutPreferences.getBoolean("sync_activity_details", false)) }
            PhCard {
                Text(stringResource(R.string.settings_workouts), style = MaterialTheme.typography.titleMedium)
                InstallWorkoutWatch()
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text(stringResource(R.string.settings_launch_workout), Modifier.weight(1f))
                    Switch(watch, { watch = it; workoutPreferences.edit().putBoolean("mirror_watch", it).apply() })
                }
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text(stringResource(R.string.settings_sync_detailed))
                    Switch(details, { details = it; workoutPreferences.edit().putBoolean("sync_activity_details", it).apply() })
                }
                Text(stringResource(R.string.settings_sync_note),
                    style = MaterialTheme.typography.bodySmall)
            }
        }
        item { TrainerCheckInSettings(repo) }
        item {
            PhCard {
                Text(stringResource(R.string.settings_goals), style = MaterialTheme.typography.titleSmall)
                Text(stringResource(R.string.settings_daily_steps, Fmt.int(prefs.stepGoal)), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 10.dp))
                Slider(prefs.stepGoal.toFloat(), { v -> scope.launch { repo.settings.setStepGoal((v / 500).toInt() * 500) } },
                    valueRange = 2000f..20000f)
                Text(stringResource(R.string.settings_sleep_goal, prefs.sleepGoalH), style = MaterialTheme.typography.bodyMedium)
                Slider(prefs.sleepGoalH.toFloat(), { v -> scope.launch { repo.settings.setSleepGoal(v.toInt()) } },
                    valueRange = 5f..10f, steps = 4)
            }
        }
        item {
            PhCard {
                Text(stringResource(R.string.settings_appearance), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(bottom = 10.dp))
                val modes = listOf("system", "dark", "light")
                Segmented(listOf(stringResource(R.string.settings_theme_system), stringResource(R.string.settings_theme_dark),
                    stringResource(R.string.settings_theme_light)), modes.indexOf(prefs.theme).coerceAtLeast(0),
                    { scope.launch { repo.settings.setTheme(modes[it]) } })
            }
        }
        item {
            PhCard {
                Text(stringResource(R.string.settings_language), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(bottom = 10.dp))
                val tags = listOf("", "de", "en")
                Segmented(listOf(stringResource(R.string.settings_theme_system), "Deutsch", "English"),
                    tags.indexOf(Lang.current(context)).coerceAtLeast(0), {
                        Lang.set(context, tags[it])
                        // Android 13+ recreates the activity itself.
                        if (android.os.Build.VERSION.SDK_INT < 33) (context as? android.app.Activity)?.recreate()
                    })
            }
        }
        item {
            PhCard {
                Text(stringResource(R.string.settings_hub), style = MaterialTheme.typography.titleSmall)
                Text(config?.baseUrl ?: "—", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 6.dp))
                Text(stringResource(R.string.settings_last_refresh, Fmt.ago(state.fetchedAt?.let { System.currentTimeMillis() / 1000 - it })) +
                    (state.dashboard?.let { stringResource(R.string.settings_data_ago, Fmt.ago(it.lastReceived?.let { r -> it.now - r })) } ?: ""),
                    style = MaterialTheme.typography.bodySmall, color = m.muted)
                Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { scope.launch { repo.refresh(); RefreshWorker.updateWidgets(context) } }) { Text(stringResource(R.string.settings_refresh_now)) }
                    OutlinedButton(onClick = { scope.launch { repo.settings.clear(); repo.forget() } }) { Text(stringResource(R.string.settings_disconnect)) }
                }
                OutlinedButton(onClick = { workoutSettings = true }) { Text(stringResource(R.string.settings_dashboard_signin)) }
            }
        }
        item {
            PhCard {
                Text(stringResource(R.string.settings_watch_tips_title), style = MaterialTheme.typography.titleSmall)
                Text(
                    stringResource(R.string.settings_watch_tips),
                    style = MaterialTheme.typography.bodySmall, color = m.muted, modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
        item {
            Text(stringResource(R.string.settings_footer, appVersion(context)),
                style = MaterialTheme.typography.bodySmall, color = m.muted, modifier = Modifier.padding(4.dp))
        }
    }
}

private fun appVersion(context: android.content.Context): String =
    runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: ""

@Composable
fun SetupScreen(repo: Repository) {
    var url by remember { mutableStateOf("") }
    var token by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val m = LocalMetrics.current
    val enterHttps = stringResource(R.string.setup_enter_https)
    val connectionFailed = stringResource(R.string.setup_connection_failed)
    Column(
        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).imePadding()
            .verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Spacer(Modifier.height(32.dp))
        Text("Pebble Health", style = MaterialTheme.typography.displaySmall, color = m.steps)
        Text(stringResource(R.string.setup_intro), style = MaterialTheme.typography.bodyMedium, color = m.muted)
        OutlinedTextField(url, { url = it }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.setup_hub_address)) },
            placeholder = { Text("https://health.example.com") }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri))
        OutlinedTextField(token, { token = it.trim() }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.setup_api_token)) },
            singleLine = true, visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        Button(
            onClick = {
                val base = Api.normalize(url)
                if (base == null) { error = enterHttps; return@Button }
                busy = true; error = null
                scope.launch {
                    val cfg = HubConfig(base.toString(), token)
                    repo.test(cfg).onSuccess {
                        repo.settings.save(cfg)
                        repo.refresh()
                    }.onFailure { error = it.message ?: connectionFailed }
                    busy = false
                }
            },
            enabled = !busy && url.isNotBlank() && token.isNotBlank(),
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) { Text(stringResource(if (busy) R.string.setup_connecting else R.string.setup_connect)) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.setup_keystore),
                style = MaterialTheme.typography.bodySmall, color = m.muted)
        }
        WorkoutEntry()
    }
}
