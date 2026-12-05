package org.ghumighumi.app

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.work.*

/** Explicit opt-in; no speech model is downloaded until the button is pressed. */
@Composable
internal fun VoiceSetupCard() {
    val context = LocalContext.current
    val manager = remember { WorkManager.getInstance(context) }
    val work by remember { manager.getWorkInfosForUniqueWorkFlow(VoicePack.WORK) }.collectAsState(initial = emptyList())
    val current = work.firstOrNull { !it.state.isFinished } ?: work.lastOrNull()
    val active = current?.state in listOf(WorkInfo.State.ENQUEUED, WorkInfo.State.RUNNING, WorkInfo.State.BLOCKED)
    val installed = remember(current?.state) { VoicePack.ready(context) }
    Card(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Download, contentDescription = null)
                Text(stringResource(R.string.voice_download_title), style = MaterialTheme.typography.titleMedium)
            }
            Text(stringResource(R.string.voice_size_privacy, VoicePack.totalBytes / 1_000_000.0),
                style = MaterialTheme.typography.bodyMedium)
            Text(stringResource(R.string.voice_license_notice), style = MaterialTheme.typography.bodySmall)
            when {
                installed -> Text(stringResource(R.string.voice_download_ready))
                active -> {
                    val bytes = current?.progress?.getLong("bytes", 0L) ?: 0L
                    LinearProgressIndicator(progress = { (bytes.toFloat() / VoicePack.totalBytes).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
                    Text(stringResource(R.string.voice_download_progress, bytes / 1_000_000.0, VoicePack.totalBytes / 1_000_000.0))
                    OutlinedButton(onClick = { manager.cancelUniqueWork(VoicePack.WORK) }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.voice_download_cancel))
                    }
                }
                else -> {
                    if (current?.state == WorkInfo.State.FAILED) Text(stringResource(R.string.voice_download_failed), color = MaterialTheme.colorScheme.error)
                    Button(onClick = {
                        val request = OneTimeWorkRequestBuilder<VoicePackWorker>()
                            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build()
                        manager.enqueueUniqueWork(VoicePack.WORK, ExistingWorkPolicy.KEEP, request)
                    }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.voice_download_button)) }
                }
            }
            Text(stringResource(R.string.voice_download_detail), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
