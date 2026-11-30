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
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel

@Composable
internal fun ChatScreen(model: ChatViewModel = viewModel()) {
    val context = LocalContext.current
    val turns by model.turns.collectAsState()
    var question by rememberSaveable { mutableStateOf("") }
    val scroll = rememberScrollState()
    LaunchedEffect(turns.size) { if (turns.isNotEmpty()) scroll.animateScrollTo(scroll.maxValue) }
    Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        JourneyHero()
        InfoCard(Icons.Default.AutoAwesome, stringResource(R.string.chat_welcome), stringResource(R.string.chat_unavailable))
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
                        Text(stringResource(R.string.source_local_checks), Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            style = MaterialTheme.typography.labelMedium)
                    }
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
                    TextButton(enabled = !turn.flagged, onClick = {
                        model.flag(turn.id) {
                            val prefs = context.getSharedPreferences("feedback_counts", 0)
                            prefs.edit().putInt("unhelpful", prefs.getInt("unhelpful", 0) + 1).apply()
                        }
                    }) {
                        Icon(Icons.Default.Flag, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(if (turn.flagged) R.string.feedback_saved else R.string.flag_answer))
                    }
                }
            }
        }
        VoiceControls(model)
        Card(shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.chat_question), style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(value = question, onValueChange = { question = it.take(2000) },
                    label = { Text(stringResource(R.string.chat_question)) },
                    modifier = Modifier.fillMaxWidth(), maxLines = 4, shape = MaterialTheme.shapes.medium)
                Button(onClick = { model.send(question); question = "" }, enabled = question.isNotBlank(), modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.Send, contentDescription = null)
                    Spacer(Modifier.width(8.dp)); Text(stringResource(R.string.chat_send))
                }
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}
