package org.ghumighumi.app

import android.Manifest
import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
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

/** Shared by first start and Settings. Exactly one model-file operation runs at a time. */
@Composable
internal fun ModelSettingsCard() {
    val context = LocalContext.current
    val manager = remember { WorkManager.getInstance(context) }
    val work by remember { manager.getWorkInfosForUniqueWorkFlow(ModelFiles.WORK) }.collectAsState(initial = emptyList())
    val active = work.firstOrNull { !it.state.isFinished }
    val current = active ?: work.lastOrNull()
    val selected = rememberSelectedModel()?.id
    val probe by ModelProbeState.state.collectAsState()
    val probing = probe.stage == ProbeStage.RUNNING || probe.stage == ProbeStage.CANCELLING
    val memory = remember(context) {
        val info = ActivityManager.MemoryInfo()
        (context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(info)
        info.totalMem
    }
    val recommended = remember(memory) { ModelCatalog.recommend(memory) }
    var pendingId by rememberSaveable { mutableStateOf<String?>(null) }
    fun start(id: String, verifyOnly: Boolean = false) {
        if (ModelCatalog.find(id) == null) return
        val builder = OneTimeWorkRequestBuilder<ModelDownloadWorker>()
            .setInputData(workDataOf(ModelCatalog.INPUT_ID to id, ModelCatalog.VERIFY_ONLY to verifyOnly))
            .addTag(ModelCatalog.tag(id))
        if (!verifyOnly) builder.setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
        val request = builder.build()
        manager.enqueueUniqueWork(ModelFiles.WORK, ExistingWorkPolicy.KEEP, request)
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        pendingId?.let { start(it) }; pendingId = null
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.model_choose_title), style = MaterialTheme.typography.titleLarge)
        Text(stringResource(R.string.model_catalog_intro), style = MaterialTheme.typography.bodyMedium)
        Text(if (memory > 0) stringResource(R.string.model_detected_ram, memory / 1_000_000_000.0)
            else stringResource(R.string.model_ram_unknown), style = MaterialTheme.typography.bodyMedium)
        Text(stringResource(R.string.model_ip_notice), style = MaterialTheme.typography.bodySmall)
        SettingsExpandableCard(Icons.Default.Info, R.string.model_how_recommend) {
            Text(stringResource(R.string.model_recommend_disclaimer), style = MaterialTheme.typography.bodySmall)
            Text(stringResource(R.string.model_catalog_privacy), style = MaterialTheme.typography.bodySmall)
        }
        Text(stringResource(R.string.model_gate_detail), style = MaterialTheme.typography.bodyMedium)
        if (selected != null) {
            Text(stringResource(R.string.model_probe_detail), style = MaterialTheme.typography.bodySmall)
            if (probing) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Text(stringResource(R.string.model_probe_running))
                OutlinedButton(enabled = probe.stage == ProbeStage.RUNNING, onClick = {
                    context.startService(Intent(context, ModelProbeService::class.java).setAction(ModelProbeService.CANCEL))
                }) { Text(stringResource(R.string.model_probe_stop)) }
            } else {
                if (probe.modelId == selected && probe.stage == ProbeStage.PASSED) Text(stringResource(R.string.model_probe_passed))
                if (probe.modelId == selected && probe.stage == ProbeStage.FAILED) Text(stringResource(R.string.model_probe_failed), color = MaterialTheme.colorScheme.error)
                if (probe.modelId == selected && probe.stage == ProbeStage.CANCELLED) Text(stringResource(R.string.model_probe_cancelled))
                OutlinedButton(enabled = active == null, onClick = {
                    context.startForegroundService(Intent(context, ModelProbeService::class.java).putExtra(ModelCatalog.INPUT_ID, selected))
                }) { Text(stringResource(R.string.model_probe_button)) }
            }
        }
        // Tier labels group the existing pinned models; selection and the RAM heuristic are unchanged.
        ModelCatalog.models.sortedBy { when (it.id) { "gemma" -> 0; "qwen" -> 1; else -> 2 } }.forEach { model ->
            key(model.id) {
                CatalogModelCard(model = model, recommended = model.id == recommended, selected = model.id == selected,
                    work = current?.takeIf { it.tags.contains(ModelCatalog.tag(model.id)) }, anyActive = active != null || probing,
                    onDownload = {
                        if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                            pendingId = model.id; permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else start(model.id)
                    }, onSelect = { start(model.id, verifyOnly = true) },
                    onCancel = { manager.cancelUniqueWork(ModelFiles.WORK) }, onRemove = {
                        val request = OneTimeWorkRequestBuilder<ModelRemovalWorker>()
                            .setInputData(workDataOf(ModelCatalog.INPUT_ID to model.id))
                            .addTag(ModelCatalog.tag(model.id)).addTag(ModelFiles.REMOVE_TAG).build()
                        manager.enqueueUniqueWork(ModelFiles.WORK, ExistingWorkPolicy.KEEP, request)
                    })
            }
        }
    }
}

@Composable
private fun CatalogModelCard(model: CatalogModel, recommended: Boolean, selected: Boolean, work: WorkInfo?,
                             anyActive: Boolean, onDownload: () -> Unit, onSelect: () -> Unit,
                             onCancel: () -> Unit, onRemove: () -> Unit) {
    val context = LocalContext.current
    val directory = remember(context) { File(context.filesDir, "models") }
    val scope = rememberCoroutineScope()
    val config = model.config
    val active = work?.state in listOf(WorkInfo.State.ENQUEUED, WorkInfo.State.RUNNING, WorkInfo.State.BLOCKED)
    val removing = work?.tags?.contains(ModelFiles.REMOVE_TAG) == true
    var verification by remember { mutableStateOf<ModelFiles.Integrity?>(null) }
    var checking by remember { mutableStateOf(false) }
    var epoch by remember { mutableIntStateOf(0) }
    var confirmRemoval by remember { mutableStateOf(false) }
    LaunchedEffect(work?.id, work?.state, anyActive) { epoch++; verification = null; checking = false }
    val exists = ModelFiles.installed(directory, config).isFile
    val partial = ModelFiles.partial(directory, config).isFile

    if (confirmRemoval) AlertDialog(onDismissRequest = { confirmRemoval = false },
        title = { Text(stringResource(R.string.model_remove_title)) },
        text = { Text(stringResource(R.string.model_remove_warning)) },
        confirmButton = { TextButton(onClick = { confirmRemoval = false; onRemove() }) { Text(stringResource(R.string.model_remove_confirm)) } },
        dismissButton = { TextButton(onClick = { confirmRemoval = false }) { Text(stringResource(R.string.model_remove_cancel)) } })

    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = MaterialTheme.shapes.large) {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Memory, contentDescription = null)
                Text(stringResource(modelTierResource(model.id)), style = MaterialTheme.typography.titleMedium)
            }
            Text(model.title, style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.model_variant_size, model.variant, config.sizeBytes / 1_000_000.0))
            Text(stringResource(R.string.model_languages_unverified), style = MaterialTheme.typography.bodySmall)
            Text(stringResource(R.string.model_hindi_untested), style = MaterialTheme.typography.bodySmall)
            if (recommended) Surface(shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onPrimaryContainer) {
                Text(stringResource(R.string.model_recommended), Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelMedium)
            }
            if (selected) Text(stringResource(R.string.model_selected), color = MaterialTheme.colorScheme.primary)
            if (model.id == "gemma") Text(stringResource(R.string.model_gemma_terms), style = MaterialTheme.typography.bodySmall)
            var advanced by rememberSaveable { mutableStateOf(false) }
            val advancedState = stringResource(if (advanced) R.string.section_expanded else R.string.section_collapsed)
            TextButton(onClick = { advanced = !advanced }, modifier = Modifier.heightIn(min = 48.dp)
                .semantics { stateDescription = advancedState }) {
                Text(stringResource(R.string.model_advanced))
                Icon(if (advanced) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = null)
            }
            if (advanced) {
                var showIntegrity by remember { mutableStateOf(false) }
                TextButton(onClick = { showIntegrity = !showIntegrity }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(if (showIntegrity) R.string.model_hide_integrity else R.string.model_show_integrity))
                }
                if (showIntegrity) {
                    Text(stringResource(R.string.model_hash_label), style = MaterialTheme.typography.labelMedium)
                    SelectionContainer { Text(config.sha256, style = MaterialTheme.typography.bodySmall) }
                }
            }
            when {
                active && removing -> { LinearProgressIndicator(modifier = Modifier.fillMaxWidth()); Text(stringResource(R.string.model_removing)) }
                active -> {
                    val bytes = work?.progress?.getLong("bytes", 0L) ?: 0L
                    LinearProgressIndicator(progress = { (bytes.toFloat() / config.sizeBytes).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
                    Text(stringResource(R.string.model_progress, bytes / 1_000_000.0, config.sizeBytes / 1_000_000.0))
                    OutlinedButton(onClick = onCancel) { Text(stringResource(R.string.model_cancel_download)) }
                }
                else -> {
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
                    if (work?.state == WorkInfo.State.FAILED) Text(stringResource(
                        if (removing) R.string.model_remove_failed else R.string.model_failed), color = MaterialTheme.colorScheme.error)
                    Button(enabled = !anyActive && !checking && !InferencePolicy.TRAVEL_GENERATION_ENABLED,
                        onClick = if (exists) onSelect else onDownload) {
                        Text(stringResource(if (exists) R.string.model_select else R.string.model_download_select))
                    }
                    if (exists) OutlinedButton(enabled = !anyActive && !checking && !InferencePolicy.TRAVEL_GENERATION_ENABLED,
                        onClick = onDownload) { Text(stringResource(R.string.model_repair)) }
                    if (exists) OutlinedButton(enabled = !anyActive && !checking, onClick = {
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
                    if (exists || partial) OutlinedButton(enabled = !anyActive && !checking && !InferencePolicy.TRAVEL_GENERATION_ENABLED,
                        onClick = { confirmRemoval = true }) { Text(stringResource(R.string.model_remove)) }
                }
            }
        }
    }
}
