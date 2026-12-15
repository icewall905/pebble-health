package org.tdgs.ph.workout

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.tdgs.ph.R
import org.tdgs.ph.Str
import org.tdgs.ph.data.Api
import org.tdgs.ph.data.Repository
import org.tdgs.ph.planner.PlannerApi
import org.tdgs.ph.planner.PlannerLogin
import org.tdgs.ph.planner.PlannerLoginRequired

@Composable
internal fun WorkoutUploadDialog(repo: Repository, close: () -> Unit) {
    val config by repo.settings.config.collectAsState(initial = null)
    val hub = config
    val base = hub?.baseUrl?.let(Api::normalize)
    val context = LocalContext.current
    val uri = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var signIn by remember { mutableStateOf(false) }
    var connected by remember { mutableStateOf(false) }

    LaunchedEffect(hub) {
        if (hub == null) return@LaunchedEffect
        busy = true
        try {
            WorkoutUploadWorker.resolveToken(repo.settings, hub)
            WorkoutUploadWorker.enqueueMissing(context)
            connected = true
        } catch (e: CancellationException) {
            throw e
        } catch (_: PlannerLoginRequired) {
            signIn = true
        } catch (_: Exception) {
            error = Str.get(R.string.upload_connect_failed)
        } finally {
            busy = false
        }
    }

    AlertDialog(
        onDismissRequest = { if (!busy) close() },
        title = { Text(stringResource(R.string.settings_dashboard_signin)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                when {
                    hub == null || base == null -> Text(stringResource(R.string.upload_connect_to_your_pebble))
                    connected -> Text(stringResource(R.string.upload_workout_sync_is_connected))
                    signIn -> PlannerLogin(busy) { username, password ->
                        scope.launch {
                            busy = true
                            error = null
                            try {
                                PlannerApi(base, repo.settings).login(username, password)
                                WorkoutUploadWorker.resolveToken(repo.settings, hub)
                                WorkoutUploadWorker.enqueueMissing(context)
                                connected = true
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                error = e.message ?: Str.get(R.string.upload_could_not_connect)
                            } finally {
                                busy = false
                            }
                        }
                    }
                    busy -> Text(stringResource(R.string.upload_checking_your_dashboard_session))
                }
                if (base != null) TextButton(onClick = { uri.openUri(base.toString()) }) { Text(stringResource(R.string.upload_open_web_dashboard)) }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = { TextButton(enabled = !busy, onClick = close) { Text(stringResource(R.string.common_close)) } },
    )
}
