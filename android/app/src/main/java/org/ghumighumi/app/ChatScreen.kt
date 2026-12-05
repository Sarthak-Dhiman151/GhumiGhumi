package org.ghumighumi.app

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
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
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.collect

@Composable
internal fun ChatScreen(onOpenSettings: () -> Unit = {}, onOpenPacks: () -> Unit = {}, model: ChatViewModel = viewModel()) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val connection = remember(context) { AlphaChatConnection(context) }
    val turns by model.turns.collectAsState()
    val alphaResult by AlphaChatState.state.collectAsState()
    var alphaEnabled by rememberSaveable { mutableStateOf(false) }
    var showConsent by rememberSaveable { mutableStateOf(false) }
    var showChatOptions by rememberSaveable { mutableStateOf(false) }
    var voiceActive by remember { mutableStateOf(false) }
    var voiceOpen by remember { mutableStateOf(false) }
    var question by rememberSaveable { mutableStateOf("") }
    val selected = rememberSelectedModel()
    val generating = alphaResult.stage in listOf(AlphaStage.LOADING, AlphaStage.GENERATING, AlphaStage.STOPPING)
    val ready = alphaEnabled && connection.service != null && selected != null
    val scroll = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var followLatest by remember { mutableStateOf(true) }
    suspend fun scrollToLatest() {
        if (turns.isNotEmpty()) {
            // The warning occupies item 0; conversation turns begin at item 1.
            if (scroll.layoutInfo.visibleItemsInfo.lastOrNull()?.key != turns.last().id) {
                scroll.scrollToItem(turns.lastIndex + 1)
            }
            scroll.scrollBy(scroll.layoutInfo.visibleItemsInfo.lastOrNull()?.size?.toFloat() ?: 0f)
        }
    }
    LaunchedEffect(scroll) {
        snapshotFlow { scroll.isScrollInProgress }.collect { scrolling ->
            if (!scrolling) {
                val info = scroll.layoutInfo
                val last = info.visibleItemsInfo.lastOrNull()
                if (last != null) followLatest = isAtLatest(info.totalItemsCount, last.index,
                    last.offset, last.size, info.viewportEndOffset)
            }
        }
    }
    LaunchedEffect(alphaResult) { model.applyAlpha(alphaResult) }
    LaunchedEffect(connection.failed) { if (connection.failed) model.connectionLost() }
    LaunchedEffect(turns.size, turns.lastOrNull()?.generated, turns.lastOrNull()?.stage) {
        if (followLatest && !scroll.isScrollInProgress) scrollToLatest()
    }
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
        text = { Text(stringResource(R.string.alpha_chat_warning), Modifier.verticalScroll(rememberScrollState())) },
        confirmButton = { TextButton(onClick = { showConsent = false; alphaEnabled = true }) { Text(stringResource(R.string.alpha_chat_accept)) } },
        dismissButton = { TextButton(onClick = { showConsent = false }) { Text(stringResource(R.string.alpha_chat_cancel)) } },
    )
    if (showChatOptions) AlertDialog(
        onDismissRequest = { showChatOptions = false },
        title = { Text(stringResource(R.string.chat_options)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val status = when {
                    !alphaEnabled -> stringResource(R.string.chat_unavailable)
                    selected == null -> stringResource(R.string.alpha_chat_no_model)
                    connection.failed -> stringResource(R.string.alpha_chat_connection_error)
                    connection.service == null -> stringResource(R.string.alpha_chat_connecting)
                    else -> stringResource(R.string.alpha_chat_model_selected, selected.title)
                }
                Text(status)
                if (alphaEnabled) Text(stringResource(R.string.alpha_chat_warning))
                if (BuildConfig.DEBUG) TextButton(onClick = {
                    showChatOptions = false
                    if (alphaEnabled) alphaEnabled = false else showConsent = true
                }) { Text(stringResource(if (alphaEnabled) R.string.alpha_chat_disable else R.string.alpha_chat_enable)) }
                if (connection.failed && alphaEnabled) TextButton(onClick = {
                    showChatOptions = false; connection.disconnect(); connection.connect()
                }) { Text(stringResource(R.string.chat_retry_connection)) }
            }
        },
        confirmButton = { TextButton(onClick = { showChatOptions = false }) { Text(stringResource(R.string.close_details)) } },
    )
    if (voiceOpen) VoiceControls(model, canStart = !generating && (!alphaEnabled || ready),
        modelRepliesEnabled = alphaEnabled, generating = generating,
        onActive = { voiceActive = it }, onClose = { voiceOpen = false },
        onOpenModels = { voiceOpen = false; onOpenSettings() }, respond = ::respondVoice)
    Column(Modifier.fillMaxSize().imePadding()) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(if (alphaEnabled) R.string.home_mode_model else R.string.home_mode_local),
                    modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextButton(onClick = { showChatOptions = true }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.chat_options))
                }
            }
            if (alphaEnabled) Text(stringResource(R.string.chat_warning_short), style = MaterialTheme.typography.bodySmall)
        }
        LazyColumn(state = scroll, modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item(key = "warning") {
                val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
                val amber = if (dark) Color(0xFF553A00) else Color(0xFFFFE6A5)
                val onAmber = if (dark) Color(0xFFFFDEA0) else Color(0xFF3B2700)
                Surface(shape = MaterialTheme.shapes.medium, color = amber, contentColor = onAmber) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                            Icon(Icons.Default.WarningAmber, contentDescription = null)
                            Text(stringResource(R.string.chat_unavailable), style = MaterialTheme.typography.bodyMedium)
                        }
                        if (alphaEnabled) Text(stringResource(R.string.chat_warning_short), style = MaterialTheme.typography.bodySmall)
                        Button(onClick = onOpenPacks, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                            Text(stringResource(R.string.download_region_pack))
                        }
                        Text(stringResource(R.string.packs_description), style = MaterialTheme.typography.bodySmall)
                        if (BuildConfig.DEBUG && !alphaEnabled) TextButton(onClick = { showConsent = true },
                            modifier = Modifier.heightIn(min = 48.dp),
                            colors = ButtonDefaults.textButtonColors(contentColor = onAmber)) {
                            Text(stringResource(R.string.alpha_chat_enable))
                        }
                    }
                }
            }
            if (turns.isEmpty()) item(key = "empty") {
                Column(Modifier.fillMaxWidth().heightIn(min = 360.dp).padding(vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Text(stringResource(R.string.home_title), style = MaterialTheme.typography.headlineMedium,
                        modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.home_subtitle), style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(32.dp))
                    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(184.dp)) {
                        Box(contentAlignment = Alignment.Center) {
                            FilledIconButton(onClick = { voiceOpen = true }, modifier = Modifier.size(120.dp)) {
                                Icon(Icons.Default.Mic, contentDescription = stringResource(R.string.home_tap_voice),
                                    modifier = Modifier.size(48.dp))
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(stringResource(R.string.home_tap_voice), style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(24.dp))
                    Text(stringResource(R.string.home_driver_note), style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    listOf(R.string.example_kasol, R.string.example_hospital, R.string.example_driving).forEach { example ->
                        val prompt = stringResource(example)
                        AssistChip(onClick = { question = prompt }, label = { Text(prompt) },
                            modifier = Modifier.heightIn(min = 48.dp))
                    }
                }
            }
            items(turns, key = { it.id }) { turn ->
                Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Surface(modifier = Modifier.fillMaxWidth(.9f).align(Alignment.End), shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.primaryContainer) {
                        Text(turn.question, Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium)
                    }
                    Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        val source = if (turn.modelName == null) stringResource(R.string.source_local_checks)
                            else stringResource(R.string.alpha_chat_source, turn.modelName)
                        Text(source, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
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
        if (!followLatest && turns.isNotEmpty()) {
            TextButton(onClick = { followLatest = true; scope.launch { scrollToLatest() } },
                modifier = Modifier.align(Alignment.End).padding(horizontal = 12.dp)) {
                Text(stringResource(R.string.chat_jump_latest))
            }
        }
        val bypass = ChatRouter.decide(question) != ChatRouter.Decision.NO_DATA
        Surface(tonalElevation = 3.dp) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(value = question, onValueChange = { question = it.take(2000) },
                    label = { Text(stringResource(R.string.chat_question)) },
                    placeholder = { Text(stringResource(R.string.chat_placeholder)) },
                    modifier = Modifier.weight(1f), maxLines = 4, shape = MaterialTheme.shapes.large)
                if (question.isBlank() && !generating) {
                    FilledIconButton(onClick = { voiceOpen = true }, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Default.Mic, contentDescription = stringResource(R.string.voice_title))
                    }
                } else if (generating && !bypass) {
                    IconButton(modifier = Modifier.size(48.dp), enabled = alphaResult.stage != AlphaStage.STOPPING,
                        onClick = { connection.service?.cancel(alphaResult.id) }) {
                        Icon(Icons.Default.Stop, contentDescription = stringResource(R.string.alpha_chat_stop))
                    }
                } else {
                    IconButton(modifier = Modifier.size(48.dp), onClick = {
                        followLatest = true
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
