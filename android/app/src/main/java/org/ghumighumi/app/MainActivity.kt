package org.ghumighumi.app

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.work.*
import java.io.File

private const val DOWNLOAD_WORK = "model-download"

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) { super.attachBaseContext(GuidePreferences.localized(newBase)) }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            var theme by remember { mutableStateOf(GuidePreferences.theme(this)) }
            GuideTheme(theme) {
                GuideApp(onLanguage = { GuidePreferences.saveLanguage(this, it); recreate() },
                    onTheme = { GuidePreferences.saveTheme(this, it); theme = it })
            }
        }
    }
}

private data class Destination(val title: Int, val icon: ImageVector)

@Composable
private fun GuideApp(onLanguage: (String) -> Unit, onTheme: (String) -> Unit) {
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
    var theme by remember { mutableStateOf(GuidePreferences.theme(context)) }
    if (showSetup) {
        ModelSetupScreen(config, currentWork, installed, onDownload = {
            val request = OneTimeWorkRequestBuilder<ModelDownloadWorker>()
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build()
            workManager.enqueueUniqueWork(DOWNLOAD_WORK, ExistingWorkPolicy.KEEP, request)
        }, onContinue = { showSetup = false })
    } else if (showBenchmark && BuildConfig.DEBUG) {
        Column {
            TextButton(onClick = { showBenchmark = false }) { Text(stringResource(R.string.back)) }
            BenchmarkScreen()
        }
    } else {
        val screens = listOf(Destination(R.string.nav_chat, Icons.Default.Chat), Destination(R.string.nav_nearby, Icons.Default.Place),
            Destination(R.string.nav_map, Icons.Default.Map), Destination(R.string.nav_safety, Icons.Default.Security),
            Destination(R.string.nav_settings, Icons.Default.Settings))
        Scaffold(
            topBar = { Surface(color = MaterialTheme.colorScheme.background) {
                Row(Modifier.fillMaxWidth().padding(start = 22.dp, end = 22.dp, top = 18.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                    Text(stringResource(R.string.alpha_badge), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
                }
            } },
            bottomBar = { NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                screens.forEachIndexed { index, destination ->
                    NavigationBarItem(selected = selected == index, onClick = { selected = index },
                        icon = { Icon(destination.icon, contentDescription = null) },
                        label = { Text(stringResource(destination.title), maxLines = 1) }, alwaysShowLabel = true)
                }
            } }
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding)) {
                when (selected) {
                    0 -> ChatScreen()
                    1 -> NearbyScreen()
                    2 -> MapScreen()
                    3 -> SafetyScreen()
                    4 -> SettingsScreen(GuidePreferences.language(context), theme,
                        onLanguage = onLanguage,
                        onTheme = { theme = it; onTheme(it) },
                        onModel = { showSetup = true }, onBenchmark = { showBenchmark = true })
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
        Spacer(Modifier.height(16.dp))
        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
        GuideArtwork()
        Text(stringResource(R.string.setup_title), style = MaterialTheme.typography.headlineMedium)
        Text(stringResource(R.string.model_intro), style = MaterialTheme.typography.bodyMedium)
        if (!config.isValid()) {
            InfoCard(Icons.Default.Info, stringResource(R.string.setup_not_ready), stringResource(R.string.model_not_configured))
        } else {
            Text(stringResource(R.string.model_size, config.sizeBytes / 1_000_000.0), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.model_network), style = MaterialTheme.typography.bodyMedium)
            if (installed) Text(stringResource(R.string.model_installed), style = MaterialTheme.typography.bodyMedium)
            else if (active) {
                val bytes = work?.progress?.getLong("bytes", 0L) ?: 0L
                LinearProgressIndicator(progress = { (bytes.toFloat() / config.sizeBytes).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
                Text(stringResource(R.string.model_progress, bytes / 1_000_000.0, config.sizeBytes / 1_000_000.0), style = MaterialTheme.typography.bodyMedium)
            } else {
                if (work?.state == WorkInfo.State.FAILED) Text(stringResource(R.string.model_failed), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                Button(modifier = Modifier.fillMaxWidth(), onClick = {
                    if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
                        permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    else onDownload()
                }) { Text(stringResource(R.string.model_download)) }
            }
        }
        OutlinedButton(onClick = onContinue, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(if (installed) R.string.continue_app else R.string.skip_setup))
        }
        Spacer(Modifier.height(12.dp))
    }
}
