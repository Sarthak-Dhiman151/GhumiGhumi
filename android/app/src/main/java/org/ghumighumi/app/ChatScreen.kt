package org.ghumighumi.app

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Until packs and model integration are ready, only fixed safety-first answers are shown. */
@Composable
internal fun ChatScreen() {
    var question by rememberSaveable { mutableStateOf("") }
    var decision by remember { mutableStateOf<ChatRouter.Decision?>(null) }
    Text(stringResource(R.string.chat_unavailable), fontSize = 16.sp)
    OutlinedTextField(value = question, onValueChange = { question = it },
        label = { Text(stringResource(R.string.chat_question), fontSize = 16.sp) },
        modifier = Modifier.fillMaxWidth(), maxLines = 4)
    Button(onClick = { decision = ChatRouter.decide(question); question = "" }, enabled = question.isNotBlank()) {
        Text(stringResource(R.string.chat_send), fontSize = 16.sp)
    }
    decision?.let {
        HorizontalDivider()
        Text(stringResource(R.string.source_local_checks), fontSize = 16.sp)
        when (it) {
            ChatRouter.Decision.EMERGENCY -> {
                Text(stringResource(R.string.emergency_call), fontSize = 16.sp)
                Text(stringResource(R.string.medical_disclaimer), fontSize = 16.sp)
            }
            ChatRouter.Decision.CHECK_ONLINE -> Text(stringResource(R.string.check_online), fontSize = 16.sp)
            ChatRouter.Decision.NO_DATA -> Text(stringResource(R.string.dont_know), fontSize = 16.sp)
        }
    }
}
