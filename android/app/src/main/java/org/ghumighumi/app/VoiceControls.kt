package org.ghumighumi.app

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.work.WorkManager

/** Voice mode has its own presentation; closing it stops microphone, output and pending inference. */
@Composable
internal fun VoiceControls(model: ChatViewModel, canStart: Boolean, modelRepliesEnabled: Boolean, generating: Boolean,
                           onActive: (Boolean) -> Unit,
                           onClose: () -> Unit, onOpenModels: () -> Unit,
                           respond: (String, (VoiceReply?) -> Unit) -> (() -> Unit)) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val currentRespond by rememberUpdatedState(respond)
    val coordinator = remember(context, model) {
        VoiceCoordinator(SherpaVoiceInput(context), SherpaVoiceOutput(context), AndroidVoiceTimer()) { text, complete ->
            currentRespond(text, complete)
        }
    }
    val phase by coordinator.phase.collectAsState()
    val active = phase in listOf(VoicePhase.LISTENING, VoicePhase.THINKING, VoicePhase.SPEAKING)
    val workManager = remember { WorkManager.getInstance(context) }
    val voiceWork by remember { workManager.getWorkInfosForUniqueWorkFlow(VoicePack.WORK) }.collectAsState(initial = emptyList())
    val ready = remember(voiceWork, context) { VoicePack.ready(context) }
    val gate = remember { VoicePermissionGate() }
    var autoStarted by remember { mutableStateOf(false) }
    var showEmergency by remember { mutableStateOf(false) }
    LaunchedEffect(active) { onActive(active) }
    fun startIfVisible() {
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) coordinator.start("hi-IN")
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        when (gate.result(granted, lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))) {
            VoicePermissionGate.Action.START -> startIfVisible()
            VoicePermissionGate.Action.DENIED -> coordinator.permissionDenied()
            VoicePermissionGate.Action.NONE -> Unit
        }
    }
    fun requestStart() {
        if (!ready || !canStart) return
        if (context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) startIfVisible()
        else { gate.requested(); permission.launch(Manifest.permission.RECORD_AUDIO) }
    }
    // Tapping either voice entry is the user's explicit request to start.
    LaunchedEffect(canStart, ready) {
        if (!autoStarted && canStart && ready && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            autoStarted = true; requestStart()
        }
    }
    DisposableEffect(lifecycle, coordinator) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> coordinator.stop()
                Lifecycle.Event.ON_RESUME -> if (gate.resumed() == VoicePermissionGate.Action.START) startIfVisible()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose { gate.close(); lifecycle.removeObserver(observer); coordinator.close(); onActive(false) }
    }
    val message = when (phase) {
        VoicePhase.IDLE -> R.string.voice_idle
        VoicePhase.LISTENING -> R.string.voice_listening
        VoicePhase.THINKING -> R.string.voice_waiting
        VoicePhase.SPEAKING -> R.string.voice_speaking
        VoicePhase.UNAVAILABLE -> R.string.voice_unavailable
        VoicePhase.PERMISSION_DENIED -> R.string.voice_permission_denied
        VoicePhase.ERROR -> R.string.voice_error
        VoicePhase.FINISHED -> R.string.voice_finished
    }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            if (showEmergency) EmergencyDialog(onDismiss = { showEmergency = false })
            Column(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.voice_title), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                    EmergencyButton(onClick = { coordinator.stop(); showEmergency = true })
                    IconButton(onClick = onClose, modifier = Modifier.size(48.dp)) { Icon(Icons.Default.Close, contentDescription = stringResource(R.string.voice_close)) }
                }
                Spacer(Modifier.height(16.dp))
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(168.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        val scale = if (phase == VoicePhase.LISTENING) {
                            val transition = rememberInfiniteTransition(label = "listening")
                            val pulse by transition.animateFloat(initialValue = 0.9f, targetValue = 1.12f,
                                animationSpec = infiniteRepeatable(tween(750), RepeatMode.Reverse), label = "pulse")
                            pulse
                        } else 1f
                        Icon(if (phase == VoicePhase.SPEAKING) Icons.Default.GraphicEq else Icons.Default.Mic,
                            contentDescription = null, modifier = Modifier.size(64.dp).scale(scale),
                            tint = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                }
                Text(stringResource(message), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.voice_modal_notice), style = MaterialTheme.typography.bodyMedium)
                Text(stringResource(if (modelRepliesEnabled) R.string.voice_mode_model else R.string.voice_mode_local),
                    style = MaterialTheme.typography.bodyMedium)
                if (!ready) VoiceSetupCard()
                if (!canStart) {
                    Text(stringResource(if (generating) R.string.voice_wait_generation else R.string.voice_model_needed),
                        style = MaterialTheme.typography.bodyMedium)
                    if (!generating) OutlinedButton(onClick = onOpenModels) { Text(stringResource(R.string.voice_open_models)) }
                }
                if (active) {
                    Button(onClick = { coordinator.stop() }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Icon(Icons.Default.Stop, contentDescription = null); Spacer(Modifier.width(8.dp)); Text(stringResource(R.string.voice_stop))
                    }
                } else {
                    Button(enabled = ready && canStart, onClick = { autoStarted = true; requestStart() }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Icon(Icons.Default.Mic, contentDescription = null); Spacer(Modifier.width(8.dp)); Text(stringResource(R.string.voice_start))
                    }
                }
            }
        }
    }
}
