@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package org.tdgs.ph.workout

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import org.tdgs.ph.R
import org.tdgs.ph.Str

private val exercises = listOf(
    "1-hand chest press", "Bench press", "Biceps curl", "Bulgarian split squat",
    "Cable fly", "Calf raise", "Chest press", "Deadlift", "Dumbbell row", "Goblet squat",
    "Hip thrust", "Lat pulldown", "Lateral raise", "Leg curl", "Leg extension", "Leg press",
    "Overhead press", "Plank", "Pull-up", "Push-up", "Romanian deadlift", "Seated row",
    "Shoulder press", "Squat", "Triceps pulldown",
)
private val exerciseLabels = mapOf(
    "1-hand chest press" to R.string.ex_1_hand_chest_press,
    "Bench press" to R.string.ex_bench_press,
    "Biceps curl" to R.string.ex_biceps_curl,
    "Bulgarian split squat" to R.string.ex_bulgarian_split_squat,
    "Cable fly" to R.string.ex_cable_fly,
    "Calf raise" to R.string.ex_calf_raise,
    "Chest press" to R.string.ex_chest_press,
    "Deadlift" to R.string.ex_deadlift,
    "Dumbbell row" to R.string.ex_dumbbell_row,
    "Goblet squat" to R.string.ex_goblet_squat,
    "Hip thrust" to R.string.ex_hip_thrust,
    "Lat pulldown" to R.string.ex_lat_pulldown,
    "Lateral raise" to R.string.ex_lateral_raise,
    "Leg curl" to R.string.ex_leg_curl,
    "Leg extension" to R.string.ex_leg_extension,
    "Leg press" to R.string.ex_leg_press,
    "Overhead press" to R.string.ex_overhead_press,
    "Plank" to R.string.ex_plank,
    "Pull-up" to R.string.ex_pull_up,
    "Push-up" to R.string.ex_push_up,
    "Romanian deadlift" to R.string.ex_romanian_deadlift,
    "Seated row" to R.string.ex_seated_row,
    "Shoulder press" to R.string.ex_shoulder_press,
    "Squat" to R.string.ex_squat,
    "Triceps pulldown" to R.string.ex_triceps_pulldown,
)

/** Preset names stay English as stored data; only their display is localized. */
internal fun exerciseLabel(name: String): String = exerciseLabels[name]?.let { Str.get(it) } ?: name

private val restPresets = listOf(30, 60, 90)
private val weightPresets = listOf("10", "15", "20", "25", "30", "40")

@Composable
internal fun StrengthRecording(state: LiveWorkout) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("strength_recording", 0) }
    var favorites by remember { mutableStateOf(prefs.getStringSet("favorites", emptySet()).orEmpty().toSet()) }
    var choose by rememberSaveable { mutableStateOf(false) }
    var favoriteLimit by rememberSaveable { mutableStateOf(false) }

    fun select(name: String) {
        WorkoutRecorder.command(context, WorkoutRecorder.SELECT_EXERCISE) { putExtra("exercise", name) }
        choose = false
        favoriteLimit = false
    }

    ElevatedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.str_set_log), style = MaterialTheme.typography.titleLarge)
                Text(stringResource(R.string.str_logged, state.sets), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
            if (favorites.isNotEmpty()) {
                Text(stringResource(R.string.str_favorites), style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    favorites.sorted().forEach { name ->
                        FilterChip(selected = state.exercise == name, onClick = { select(name) }, label = { Text(exerciseLabel(name)) })
                    }
                }
            }
            OutlinedButton(onClick = { choose = true }, modifier = Modifier.fillMaxWidth()) {
                Text(if (state.exercise.isBlank()) stringResource(R.string.str_find_exercise) else stringResource(R.string.str_change_exercise))
            }
            if (state.exercise.isNotBlank()) {
                Text(exerciseLabel(state.exercise), style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = {
                    val name = state.exercise
                    if (name in favorites) favorites = favorites - name
                    else if (favorites.size < 5) favorites = favorites + name
                    else { favoriteLimit = true; return@TextButton }
                    favoriteLimit = false
                    prefs.edit().putStringSet("favorites", favorites).apply()
                }) { Text(if (state.exercise in favorites) stringResource(R.string.str_remove_from_favorites) else stringResource(R.string.str_add_to_favorites)) }
                if (favoriteLimit) Text(stringResource(R.string.str_you_have_five_favorites),
                    style = MaterialTheme.typography.bodySmall)
                key(state.exercise) {
                    val previous = state.lastSet?.takeIf { it.exercise == state.exercise }
                    var count by rememberSaveable { mutableIntStateOf(1) }
                    var reps by rememberSaveable { mutableStateOf((previous?.reps ?: 10).toString()) }
                    var weight by rememberSaveable { mutableStateOf(previous?.kg?.toString().orEmpty()) }
                    Text(stringResource(R.string.str_sets_to_log), style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        (1..5).forEach { n ->
                            FilterChip(selected = count == n, onClick = { count = n }, label = { Text("$n") })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(reps, { reps = it.filter(Char::isDigit).take(3) }, Modifier.weight(1f),
                            label = { Text(stringResource(R.string.str_reps_per_set)) }, singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                        OutlinedTextField(weight, { weight = it.take(8) }, Modifier.weight(1f),
                            label = { Text(stringResource(R.string.str_weight_kg)) }, placeholder = { Text(stringResource(R.string.str_optional)) }, singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                    }
                    val kilos = weight.replace(',', '.').toDoubleOrNull()
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        weightPresets.forEach { preset ->
                            FilterChip(selected = kilos == preset.toDouble(), onClick = { weight = preset },
                                label = { Text(stringResource(R.string.str_preset_kg, preset)) })
                        }
                    }
                    val repCount = reps.toIntOrNull()
                    Button(modifier = Modifier.fillMaxWidth(), enabled = !state.paused && repCount != null && repCount in 1..999 &&
                        (weight.isBlank() || kilos != null && kilos in 0.0..10000.0), onClick = {
                        WorkoutRecorder.command(context, WorkoutRecorder.SET) {
                            putExtra("exercise", state.exercise)
                            putExtra("reps", repCount ?: 0)
                            putExtra("kg", kilos ?: Double.NaN)
                            putExtra("count", count)
                        }
                    }) { Text(pluralStringResource(R.plurals.str_log_sets, count, count)) }
                    state.lastSet?.takeIf { it.exercise == state.exercise }?.let {
                        val load = it.kg?.let { kg -> " " + stringResource(R.string.str_last_at, org.tdgs.ph.ui.Fmt.dec(kg, 2)) }.orEmpty()
                        Text(stringResource(R.string.str_last_logged, pluralStringResource(R.plurals.str_last_reps, it.reps, it.reps), load), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }

    if (choose) ExercisePicker(favorites, dismiss = { choose = false }, select = ::select)
}

@Composable
internal fun StrengthRest(state: LiveWorkout) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("strength_recording", 0) }
    var preset by remember { mutableIntStateOf(prefs.getInt("rest_seconds", 60)) }
    fun start(seconds: Int) = WorkoutRecorder.command(context, WorkoutRecorder.REST) { putExtra("seconds", seconds) }
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.str_set_rest), style = MaterialTheme.typography.titleMedium)
            if (state.restSeconds > 0 || state.restComplete) {
                Text(if (state.restComplete) stringResource(R.string.str_rest_complete) else "${state.restSeconds / 60}:${(state.restSeconds % 60).toString().padStart(2, '0')}",
                    Modifier.semantics { if (state.restComplete) liveRegion = LiveRegionMode.Polite },
                    style = MaterialTheme.typography.headlineMedium)
                OutlinedButton(onClick = { start(0) }) { Text(if (state.restComplete) stringResource(R.string.str_dismiss) else stringResource(R.string.str_cancel_rest)) }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    restPresets.forEach { seconds ->
                        FilterChip(enabled = !state.paused, selected = preset == seconds, onClick = {
                            preset = seconds
                            prefs.edit().putInt("rest_seconds", seconds).apply()
                        }, label = { Text("$seconds s") })
                    }
                }
                FilledTonalButton(enabled = !state.paused, modifier = Modifier.fillMaxWidth(), onClick = { start(preset) }) {
                    Text(stringResource(R.string.str_start_rest, preset))
                }
            }
        }
    }
}

@Composable
private fun ExercisePicker(favorites: Set<String>, dismiss: () -> Unit, select: (String) -> Unit) {
    var filter by rememberSaveable { mutableStateOf("") }
    val query = filter.trim()
    val matches = (favorites.sorted() + exercises).distinctBy { it.lowercase() }.filter { name ->
        query.split(Regex("\\s+")).all { name.contains(it, ignoreCase = true) || exerciseLabel(name).contains(it, ignoreCase = true) }
    }
    AlertDialog(onDismissRequest = dismiss, title = { Text(stringResource(R.string.str_find_exercise)) }, text = {
        Column {
            OutlinedTextField(filter, { filter = it.take(100) }, label = { Text(stringResource(R.string.str_search_exercises)) },
                singleLine = true, modifier = Modifier.fillMaxWidth())
            LazyColumn(Modifier.heightIn(max = 250.dp)) {
                items(matches, key = { it }) { name ->
                    TextButton(onClick = { select(name) }, modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(8.dp)) {
                        Text(exerciseLabel(name), Modifier.fillMaxWidth())
                    }
                }
                if (query.isNotEmpty() && matches.none { it.equals(query, ignoreCase = true) || exerciseLabel(it).equals(query, ignoreCase = true) }) item {
                    TextButton(onClick = { select(query) }) { Text(stringResource(R.string.str_use_query, query)) }
                }
            }
        }
    }, confirmButton = { TextButton(onClick = dismiss) { Text(stringResource(R.string.common_close)) } })
}
