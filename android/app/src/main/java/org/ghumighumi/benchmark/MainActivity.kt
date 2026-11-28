// Display the benchmark and launch Android's local model file picker.
package org.ghumighumi.benchmark

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val model: BenchmarkViewModel = viewModel()
            val result by model.result.collectAsState()
            val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
                if (uri != null && BenchmarkState.state.value.stage != Stage.RUNNING) {
                    val intent = Intent(this, BenchmarkService::class.java).apply {
                        data = uri
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    startForegroundService(intent)
                }
            }
            MaterialTheme {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineSmall)
                    Text(stringResource(R.string.warning))
                    Button(onClick = { picker.launch(arrayOf("*/*")) }, enabled = result.stage != Stage.RUNNING) {
                        Text(stringResource(R.string.choose_model))
                    }
                    when (result.stage) {
                        Stage.IDLE -> Text(stringResource(R.string.idle))
                        Stage.RUNNING -> {
                            Text(stringResource(R.string.running))
                            if (result.answer.isNotEmpty()) Text(result.answer)
                        }
                        Stage.ERROR -> Text(stringResource(R.string.error))
                        Stage.COMPLETE -> {
                            Text(stringResource(R.string.answer_heading))
                            Text(result.answer)
                            Text(stringResource(R.string.first_token, result.firstMs / 1000.0))
                            Text(stringResource(R.string.speed, result.tokensPerSecond, result.tokenCount))
                            Text(stringResource(R.string.memory, result.peakPssKb / 1024.0))
                        }
                    }
                }
            }
        }
    }
}
