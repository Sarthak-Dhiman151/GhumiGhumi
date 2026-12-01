package org.ghumighumi.app

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.util.Locale

@Composable
internal fun VoiceControls(model: ChatViewModel) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val coordinator = remember(context, model) {
        VoiceCoordinator(SherpaVoiceInput(context), SherpaVoiceOutput(context), AndroidVoiceTimer()) { text ->
            // Same emergency and live-fact bypass as typed chat. The LLM is not enabled.
            val decision = ChatRouter.decide(text)
            model.send(text)
            val source = context.getString(R.string.source_local_checks) + ". "
            when (decision) {
                ChatRouter.Decision.EMERGENCY -> VoiceReply(source + context.getString(R.string.emergency_call) + " " +
                    context.getString(R.string.medical_disclaimer), endSession = true)
                ChatRouter.Decision.CHECK_ONLINE -> VoiceReply(source + context.getString(R.string.check_online))
                ChatRouter.Decision.NO_DATA -> VoiceReply(source + context.getString(R.string.dont_know))
            }
        }
    }
    val phase by coordinator.phase.collectAsState()
    val active = phase in listOf(VoicePhase.LISTENING, VoicePhase.THINKING, VoicePhase.SPEAKING)
    fun startIfVisible() {
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            val chosen = GuidePreferences.language(context)
            val actual = if (chosen == "system") context.resources.configuration.locales[0].language else Locale.forLanguageTag(chosen).language
            if (actual == "hi" && chosen != "hi-Latn") coordinator.start("hi-IN") else coordinator.unavailable()
        }
    }
    // Permission results can arrive before ON_RESUME, or after leaving this screen.
    var permissionPending by remember { mutableStateOf(false) }
    var startOnResume by remember { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (permissionPending) {
            permissionPending = false
            if (!granted) coordinator.permissionDenied()
            else if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) startIfVisible()
            else if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) startOnResume = true
        }
    }
    DisposableEffect(lifecycle, coordinator) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> { permissionPending = false; startOnResume = false; coordinator.stop() }
                Lifecycle.Event.ON_RESUME -> if (startOnResume) { startOnResume = false; startIfVisible() }
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose { permissionPending = false; startOnResume = false; lifecycle.removeObserver(observer); coordinator.close() }
    }
    if (!VoicePack.ready(context)) VoiceSetupCard()
    InfoCard(Icons.Default.Mic, stringResource(R.string.voice_title), stringResource(R.string.voice_notice), action = {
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
        Text(stringResource(message), style = MaterialTheme.typography.bodyMedium)
        if (active) {
            OutlinedButton(onClick = { coordinator.stop() }) { Text(stringResource(R.string.voice_stop)) }
        } else {
            Button(onClick = {
                val chosen = GuidePreferences.language(context)
                val actual = if (chosen == "system") context.resources.configuration.locales[0].language else Locale.forLanguageTag(chosen).language
                if (!VoicePack.ready(context) || actual != "hi" || chosen == "hi-Latn") coordinator.unavailable()
                else if (context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) startIfVisible()
                else { permissionPending = true; permission.launch(Manifest.permission.RECORD_AUDIO) }
            }) { Text(stringResource(R.string.voice_start)) }
        }
    })
}
