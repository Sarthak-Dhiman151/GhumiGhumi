package org.ghumighumi.app

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel

@Composable
internal fun ChatScreen(onOpenSettings: () -> Unit = {}, model: ChatViewModel = viewModel()) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val connection = remember(context) { AlphaChatConnection(context) }
    val turns by model.turns.collectAsState()
    val alphaResult by AlphaChatState.state.collectAsState()
    var alphaEnabled by rememberSaveable { mutableStateOf(false) }
    var showConsent by rememberSaveable { mutableStateOf(false) }
    var voiceActive by remember { mutableStateOf(false) }
    var voiceOpen by remember { mutableStateOf(false) }
    var question by rememberSaveable { mutableStateOf("") }
    val selected = rememberSelectedModel()
    val generating = alphaResult.stage in listOf(AlphaStage.LOADING, AlphaStage.GENERATING, AlphaStage.STOPPING)
    val ready = alphaEnabled && connection.service != null && selected != null
    val scroll = rememberScrollState()
    LaunchedEffect(alphaResult) { model.applyAlpha(alphaResult) }
    LaunchedEffect(connection.failed) { if (connection.failed) model.connectionLost() }
    LaunchedEffect(turns.lastOrNull()?.generated, turns.size) { if (turns.isNotEmpty()) scroll.scrollTo(scroll.maxValue) }
    DisposableEffect(alphaEnabled, lifecycle, connection) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> if (alphaEnabled) connection.connect()
                Lifecycle.Event.ON_STOP -> { connection.disconnect(); model.connectionLost() }
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        if (alphaEnabled && lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) connection.connect()
        onDispose { lifecycle.removeObserver(observer); connection.disconnect(); model.connectionLost() }
    }
    fun respondVoice(text: String, complete: (VoiceReply?) -> Unit): () -> Unit {
        val decision = ChatRouter.decide(text)
        if (decision != ChatRouter.Decision.NO_DATA || !alphaEnabled) {
            if (decision == ChatRouter.Decision.EMERGENCY && generating) connection.service?.cancel(alphaResult.id)
            model.send(text)
            val source = context.getString(R.string.source_local_checks) + ". "
            complete(when (decision) {
                ChatRouter.Decision.EMERGENCY -> VoiceReply(source + context.getString(R.string.emergency_call) + " " + context.getString(R.string.medical_disclaimer), true)
                ChatRouter.Decision.CHECK_ONLINE -> VoiceReply(source + context.getString(R.string.check_online))
                ChatRouter.Decision.NO_DATA -> VoiceReply(source + context.getString(R.string.dont_know))
            })
            return {}
        }
        val service = connection.service
        if (selected == null || service == null || generating) { complete(null); return {} }
        val id = model.sendAlpha(text, selected, service::submit) { result ->
            complete(result?.let { VoiceReply(context.getString(R.string.alpha_voice_prefix) + " " + it) })
        } ?: run { complete(null); return {} }
        return { model.abandonVoice(id); service.cancel(id) }
    }
    if (showConsent) AlertDialog(
        onDismissRequest = { showConsent = false },
        title = { Text(stringResource(R.string.alpha_chat_title)) },
        text = { Text(stringResource(R.string.alpha_chat_warning)) },
        confirmButton = { TextButton(onClick = { showConsent = false; alphaEnabled = true }) { Text(stringResource(R.string.alpha_chat_accept)) } },
        dismissButton = { TextButton(onClick = { showConsent = false }) { Text(stringResource(R.string.alpha_chat_cancel)) } },
    )
    if (voiceOpen) VoiceControls(model, canStart = !generating && (!alphaEnabled || ready),
        onActive = { voiceActive = it }, onClose = { voiceOpen = false },
        onOpenModels = { voiceOpen = false; onOpenSettings() }, respond = ::respondVoice)
    Column(Modifier.fillMaxSize().imePadding()) {
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text(stringResource(if (alphaEnabled) R.string.alpha_chat_title else R.string.chat_welcome),
                    style = MaterialTheme.typography.titleSmall)
                val status = when {
                    !alphaEnabled -> stringResource(R.string.chat_unavailable)
                    selected == null -> stringResource(R.string.alpha_chat_no_model)
                    connection.failed -> stringResource(R.string.alpha_chat_connection_error)
                    connection.service == null -> stringResource(R.string.alpha_chat_connecting)
                    else -> stringResource(R.string.alpha_chat_model_selected, selected.title)
                }
                Text(status, style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (BuildConfig.DEBUG) TextButton(onClick = {
                        if (alphaEnabled) alphaEnabled = false else showConsent = true
                    }) { Text(stringResource(if (alphaEnabled) R.string.alpha_chat_disable else R.string.alpha_chat_enable)) }
                    TextButton(onClick = onOpenSettings) { Text(stringResource(R.string.voice_open_models)) }
                    if (connection.failed && alphaEnabled) TextButton(onClick = { connection.disconnect(); connection.connect() }) {
                        Text(stringResource(R.string.chat_retry_connection))
                    }
                }
                if (alphaEnabled) Text(stringResource(R.string.alpha_chat_warning), style = MaterialTheme.typography.bodySmall)
            }
        }
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll).padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (turns.isEmpty()) Text(stringResource(R.string.chat_empty_hint), style = MaterialTheme.typography.bodyMedium)
        turns.forEach { turn ->
            Surface(modifier = Modifier.fillMaxWidth(.9f).align(Alignment.End), shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.primaryContainer) {
                Text(turn.question, Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium)
            }
            Card(shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer) {
                        val source = if (turn.modelName == null) stringResource(R.string.source_local_checks)
                            else stringResource(R.string.alpha_chat_source, turn.modelName)
                        Text(source, Modifier.padding(horizontal = 12.dp, vertical = 6.dp), style = MaterialTheme.typography.labelMedium)
                    }
                    if (turn.modelName != null) {
                        if (turn.generated.isNotEmpty()) Text(turn.generated, style = MaterialTheme.typography.bodyMedium)
                        when (turn.stage) {
                            AlphaStage.LOADING -> Text(stringResource(R.string.alpha_chat_loading))
                            AlphaStage.GENERATING -> if (turn.generated.isEmpty()) Text(stringResource(R.string.alpha_chat_generating))
                            AlphaStage.STOPPING -> Text(stringResource(R.string.alpha_chat_stopping))
                            AlphaStage.CANCELLED -> Text(stringResource(R.string.alpha_chat_stopped))
                            AlphaStage.FAILED -> Text(stringResource(alphaFailureString(turn.failure)), color = MaterialTheme.colorScheme.error)
                            else -> Unit
                        }
                        if (turn.stage in listOf(AlphaStage.LOADING, AlphaStage.GENERATING)) {
                            OutlinedButton(onClick = { connection.service?.cancel(turn.id) }) { Text(stringResource(R.string.alpha_chat_stop)) }
                        }
                    } else {
                        val answer = when (turn.decision) {
                            ChatRouter.Decision.EMERGENCY -> R.string.emergency_call
                            ChatRouter.Decision.CHECK_ONLINE -> R.string.check_online
                            ChatRouter.Decision.NO_DATA -> R.string.dont_know
                        }
                        Text(stringResource(answer), style = MaterialTheme.typography.bodyMedium)
                        if (turn.decision == ChatRouter.Decision.EMERGENCY) {
                            Text(stringResource(R.string.medical_disclaimer), style = MaterialTheme.typography.bodyMedium)
                            OutlinedButton(onClick = { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:112"))) }) {
                                Text(stringResource(R.string.open_dialer))
                            }
                        }
                    }
                    TextButton(enabled = !turn.flagged, onClick = {
                        model.flag(turn.id) {
                            val prefs = context.getSharedPreferences("feedback_counts", 0)
                            prefs.edit().putInt("unhelpful", prefs.getInt("unhelpful", 0) + 1).apply()
                        }
                    }) {
                        Icon(Icons.Default.Flag, contentDescription = null)
                        Spacer(Modifier.width(8.dp)); Text(stringResource(if (turn.flagged) R.string.feedback_saved else R.string.flag_answer))
                    }
                }
            }
        }
        }
        val bypass = ChatRouter.decide(question) != ChatRouter.Decision.NO_DATA
        Surface(tonalElevation = 3.dp) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(value = question, onValueChange = { question = it.take(2000) },
                    label = { Text(stringResource(R.string.chat_question)) },
                    modifier = Modifier.weight(1f), maxLines = 4, shape = MaterialTheme.shapes.large)
                if (question.isBlank() && !generating) {
                    IconButton(onClick = { voiceOpen = true }) {
                        Icon(Icons.Default.Mic, contentDescription = stringResource(R.string.voice_title))
                    }
                } else if (generating && !bypass) {
                    IconButton(enabled = alphaResult.stage != AlphaStage.STOPPING,
                        onClick = { connection.service?.cancel(alphaResult.id) }) {
                        Icon(Icons.Default.Stop, contentDescription = stringResource(R.string.alpha_chat_stop))
                    }
                } else {
                    IconButton(onClick = {
                        val service = connection.service
                        if (bypass || !alphaEnabled) {
                            if (bypass && generating) service?.cancel(alphaResult.id)
                            model.send(question); question = ""
                        } else if (selected != null && service != null) {
                            model.sendAlpha(question, selected, service::submit); question = ""
                        }
                    }, enabled = question.isNotBlank() && !voiceActive && (bypass || (!generating && (!alphaEnabled || ready)))) {
                        Icon(Icons.Default.Send, contentDescription = stringResource(R.string.chat_send))
                    }
                }
            }
        }
    }
}

internal fun alphaFailureString(failure: AlphaFailure?): Int = when (failure) {
    AlphaFailure.MISSING_MODEL -> R.string.alpha_failure_missing
    AlphaFailure.INVALID_MODEL -> R.string.alpha_failure_invalid
    AlphaFailure.MODEL_CHANGED -> R.string.alpha_failure_changed
    AlphaFailure.MEMORY -> R.string.alpha_failure_memory
    AlphaFailure.RUNTIME -> R.string.alpha_failure_runtime
    AlphaFailure.MODEL_LOAD -> R.string.alpha_failure_load
    AlphaFailure.TEMPLATE -> R.string.alpha_failure_template
    AlphaFailure.CONTEXT -> R.string.alpha_failure_context
    AlphaFailure.GENERATION, null -> R.string.alpha_chat_failed
}
