package org.ghumighumi.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.work.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.net.URI

/** The app supports one configured model; do not imply a model catalogue or live inference. */
@Composable
internal fun ModelSettingsCard(onSetup: () -> Unit) {
    val context = LocalContext.current
    val config = remember { ModelConfig.fromBuild() }
    val manager = remember { WorkManager.getInstance(context) }
    val work by remember { manager.getWorkInfosForUniqueWorkFlow(ModelFiles.WORK) }.collectAsState(initial = emptyList())
    val item = work.firstOrNull { !it.state.isFinished } ?: work.lastOrNull()
    val active = item?.state in listOf(WorkInfo.State.ENQUEUED, WorkInfo.State.RUNNING, WorkInfo.State.BLOCKED)
    val removing = item?.tags?.contains(ModelFiles.REMOVE_TAG) == true
    val directory = remember(context) { File(context.filesDir, "models") }
    val scope = rememberCoroutineScope()
    var verification by remember { mutableStateOf<ModelFiles.Integrity?>(null) }
    var checking by remember { mutableStateOf(false) }
    var epoch by remember { mutableIntStateOf(0) }
    var confirmRemoval by remember { mutableStateOf(false) }
    LaunchedEffect(item?.id, item?.state) { epoch++; verification = null; checking = false }
    val exists = config.isValid() && ModelFiles.installed(directory, config).isFile
    val partial = config.isValid() && ModelFiles.partial(directory, config).isFile

    if (confirmRemoval) AlertDialog(
        onDismissRequest = { confirmRemoval = false },
        title = { Text(stringResource(R.string.model_remove_title)) },
        text = { Text(stringResource(R.string.model_remove_warning)) },
        confirmButton = {
            TextButton(onClick = {
                confirmRemoval = false
                val request = OneTimeWorkRequestBuilder<ModelRemovalWorker>().addTag(ModelFiles.REMOVE_TAG).build()
                manager.enqueueUniqueWork(ModelFiles.WORK, ExistingWorkPolicy.KEEP, request)
            }) { Text(stringResource(R.string.model_remove_confirm)) }
        },
        dismissButton = { TextButton(onClick = { confirmRemoval = false }) { Text(stringResource(R.string.model_remove_cancel)) } },
    )

    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = MaterialTheme.shapes.large) {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.model_settings), style = MaterialTheme.typography.titleLarge)
            Text(stringResource(R.string.model_gate_detail), style = MaterialTheme.typography.bodyMedium)
            if (!config.isValid()) {
                Text(stringResource(R.string.model_not_configured), style = MaterialTheme.typography.bodyMedium)
                OutlinedButton(onClick = onSetup) { Text(stringResource(R.string.model_open_setup)) }
            } else {
                val name = remember(config.url) { URI(config.url).path.substringAfterLast('/') }
                Text(stringResource(R.string.model_file_name, name), style = MaterialTheme.typography.bodyMedium)
                Text(stringResource(R.string.model_size, config.sizeBytes / 1_000_000.0), style = MaterialTheme.typography.bodyMedium)
                Text(stringResource(R.string.model_source_detail), style = MaterialTheme.typography.bodyMedium)
                Text(stringResource(R.string.model_hash_label), style = MaterialTheme.typography.titleSmall)
                SelectionContainer { Text(config.sha256, style = MaterialTheme.typography.bodySmall) }
                if (active && removing) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Text(stringResource(R.string.model_removing))
                } else if (active) {
                    val bytes = item?.progress?.getLong("bytes", 0L) ?: 0L
                    LinearProgressIndicator(progress = { (bytes.toFloat() / config.sizeBytes).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
                    Text(stringResource(R.string.model_progress, bytes / 1_000_000.0, config.sizeBytes / 1_000_000.0))
                    OutlinedButton(onClick = { manager.cancelUniqueWork(ModelFiles.WORK) }) { Text(stringResource(R.string.model_cancel_download)) }
                } else {
                    val status = when {
                        checking -> R.string.model_verifying
                        verification == ModelFiles.Integrity.VERIFIED -> R.string.model_verified
                        verification == ModelFiles.Integrity.INVALID -> R.string.model_invalid
                        verification == ModelFiles.Integrity.UNREADABLE -> R.string.model_unreadable
                        exists -> R.string.model_present_unverified
                        partial -> R.string.model_partial
                        else -> R.string.model_missing
                    }
                    Text(stringResource(status), style = MaterialTheme.typography.bodyMedium)
                    if (item?.state == WorkInfo.State.FAILED) Text(stringResource(
                        if (removing) R.string.model_remove_failed else R.string.model_failed), color = MaterialTheme.colorScheme.error)
                    OutlinedButton(onClick = onSetup) { Text(stringResource(R.string.model_open_setup)) }
                    if (exists) OutlinedButton(enabled = !checking, onClick = {
                        val request = epoch; checking = true; verification = null
                        scope.launch {
                            val result = withContext(Dispatchers.IO) {
                                ModelFiles.mutex.withLock {
                                    val job = currentCoroutineContext()
                                    ModelFiles.verify(ModelFiles.installed(directory, config), config.sizeBytes, config.sha256) { job.ensureActive() }
                                }
                            }
                            if (epoch == request) { verification = result; checking = false }
                        }
                    }) { Text(stringResource(R.string.model_verify)) }
                    if (exists || partial) OutlinedButton(enabled = !checking && !InferencePolicy.TRAVEL_GENERATION_ENABLED,
                        onClick = { confirmRemoval = true }) { Text(stringResource(R.string.model_remove)) }
                }
            }
            Text(stringResource(R.string.model_fixed_limits), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
