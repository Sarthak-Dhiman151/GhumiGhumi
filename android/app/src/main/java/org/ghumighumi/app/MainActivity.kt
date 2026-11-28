package org.ghumighumi.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.work.*
import java.io.File

private const val DOWNLOAD_WORK = "model-download"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme(colorScheme = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) { GuideApp() } }
    }
}

@Composable
private fun GuideApp() {
    val context = LocalContext.current
    val config = remember { ModelConfig.fromBuild() }
    val workManager = remember { WorkManager.getInstance(context) }
    val work by remember { workManager.getWorkInfosForUniqueWorkFlow(DOWNLOAD_WORK) }.collectAsState(initial = emptyList())
    val currentWork = work.firstOrNull { !it.state.isFinished } ?: work.lastOrNull()
    val installed = config.isValid() && File(context.filesDir, "models/${config.sha256}.gguf").let {
        it.isFile && it.length() == config.sizeBytes
    }
    var showSetup by rememberSaveable { mutableStateOf(!installed) }
    var selected by rememberSaveable { mutableIntStateOf(0) }
    var showBenchmark by rememberSaveable { mutableStateOf(false) }
    if (showSetup) {
        ModelSetupScreen(config, currentWork, installed, onDownload = {
            val request = OneTimeWorkRequestBuilder<ModelDownloadWorker>()
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            workManager.enqueueUniqueWork(DOWNLOAD_WORK, ExistingWorkPolicy.KEEP, request)
        }, onContinue = { showSetup = false })
    } else if (showBenchmark && BuildConfig.DEBUG) {
        Column {
            TextButton(onClick = { showBenchmark = false }) { Text(stringResource(R.string.back), fontSize = 16.sp) }
            BenchmarkScreen()
        }
    } else {
        val screens = listOf(R.string.nav_chat, R.string.nav_nearby, R.string.nav_map, R.string.nav_safety, R.string.nav_settings)
        Scaffold(bottomBar = {
            NavigationBar {
                screens.forEachIndexed { index, title ->
                    NavigationBarItem(selected = selected == index, onClick = { selected = index },
                        icon = { Text(stringResource(title), fontSize = 16.sp, maxLines = 1) }, label = null,
                        alwaysShowLabel = false)
                }
            }
        }) { padding ->
            Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(stringResource(screens[selected]), style = MaterialTheme.typography.headlineSmall)
                when (selected) {
                    0 -> ChatScreen()
                    1 -> Text(stringResource(R.string.nearby_unavailable), fontSize = 16.sp)
                    2 -> Text(stringResource(R.string.map_unavailable), fontSize = 16.sp)
                    3 -> {
                        Text(stringResource(R.string.safety_unavailable), fontSize = 16.sp)
                        Text(stringResource(R.string.emergency_call), fontSize = 16.sp)
                        Text(stringResource(R.string.medical_disclaimer), fontSize = 16.sp)
                    }
                    4 -> {
                        Text(stringResource(R.string.settings_unavailable), fontSize = 16.sp)
                        Text(stringResource(R.string.attribution), fontSize = 16.sp)
                        OutlinedButton(onClick = { showSetup = true }) { Text(stringResource(R.string.model_settings)) }
                        if (BuildConfig.DEBUG) OutlinedButton(onClick = { showBenchmark = true }) { Text(stringResource(R.string.open_benchmark)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModelSetupScreen(config: ModelConfig, work: WorkInfo?, installed: Boolean,
                             onDownload: () -> Unit, onContinue: () -> Unit) {
    val context = LocalContext.current
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { onDownload() }
    val active = work?.state == WorkInfo.State.RUNNING || work?.state == WorkInfo.State.ENQUEUED || work?.state == WorkInfo.State.BLOCKED
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium)
        Text(stringResource(R.string.model_intro), fontSize = 16.sp)
        if (!config.isValid()) {
            Text(stringResource(R.string.model_not_configured), fontSize = 16.sp)
        } else {
            Text(stringResource(R.string.model_size, config.sizeBytes / 1_000_000.0), fontSize = 16.sp)
            Text(stringResource(R.string.model_network), fontSize = 16.sp)
            if (installed) Text(stringResource(R.string.model_installed), fontSize = 16.sp)
            else if (active) {
                val bytes = work?.progress?.getLong("bytes", 0L) ?: 0L
                LinearProgressIndicator(progress = { (bytes.toFloat() / config.sizeBytes).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
                Text(stringResource(R.string.model_progress, bytes / 1_000_000.0, config.sizeBytes / 1_000_000.0), fontSize = 16.sp)
            } else {
                if (work?.state == WorkInfo.State.FAILED) Text(stringResource(R.string.model_failed), fontSize = 16.sp)
                Button(onClick = {
                    if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                        permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else onDownload()
                }) { Text(stringResource(R.string.model_download), fontSize = 16.sp) }
            }
        }
        OutlinedButton(onClick = onContinue) {
            Text(stringResource(if (installed) R.string.continue_app else R.string.skip_setup), fontSize = 16.sp)
        }
    }
}
