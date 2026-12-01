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
import androidx.compose.ui.Alignment
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.work.*
import java.io.File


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
    val work by remember { workManager.getWorkInfosForUniqueWorkFlow(ModelFiles.WORK) }.collectAsState(initial = emptyList())
    val currentWork = work.firstOrNull { !it.state.isFinished } ?: work.lastOrNull()
    val installed = config.isValid() && File(context.filesDir, "models/${config.sha256}.gguf").let {
        it.isFile && it.length() == config.sizeBytes
    }
    val voiceSetupSeen = remember { context.getSharedPreferences("guide_settings", 0).getBoolean("voice_setup_seen", false) }
    var showSetup by rememberSaveable { mutableStateOf(!installed || !voiceSetupSeen) }
    var selected by rememberSaveable { mutableIntStateOf(0) }
    var showBenchmark by rememberSaveable { mutableStateOf(false) }
    var theme by remember { mutableStateOf(GuidePreferences.theme(context)) }
    if (showSetup) {
        ModelSetupScreen(config, currentWork, installed, onDownload = {
            val request = OneTimeWorkRequestBuilder<ModelDownloadWorker>()
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build()
            workManager.enqueueUniqueWork(ModelFiles.WORK, ExistingWorkPolicy.KEEP, request)
        }, onCancel = { workManager.cancelUniqueWork(ModelFiles.WORK) }, onContinue = {
            context.getSharedPreferences("guide_settings", 0).edit().putBoolean("voice_setup_seen", true).apply()
            showSetup = false
        })
    } else if (showBenchmark && BuildConfig.DEBUG) {
        Column {
            TextButton(onClick = { showBenchmark = false }) { Text(stringResource(R.string.back)) }
            BenchmarkScreen()
        }
    } else {
        val screens = listOf(Destination(R.string.nav_chat, Icons.Default.Chat), Destination(R.string.nav_nearby, Icons.Default.Place),
            Destination(R.string.nav_map, Icons.Default.Map), Destination(R.string.nav_safety, Icons.Default.Security),
            Destination(R.string.nav_settings, Icons.Default.Settings))
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp
            Scaffold(
                topBar = { GuideTopBar(onSettings = { selected = 4 }) },
                bottomBar = {
                    if (!useRail) NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                        screens.forEachIndexed { index, destination ->
                            NavigationBarItem(selected = selected == index, onClick = { selected = index },
                                icon = { Icon(destination.icon, contentDescription = null) },
                                label = { Text(stringResource(destination.title), maxLines = 1) },
                                alwaysShowLabel = false)
                        }
                    }
                }
            ) { padding ->
                Row(Modifier.fillMaxSize().padding(padding)) {
                    if (useRail) NavigationRail(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                        screens.forEachIndexed { index, destination ->
                            NavigationRailItem(selected = selected == index, onClick = { selected = index },
                                icon = { Icon(destination.icon, contentDescription = null) },
                                label = { Text(stringResource(destination.title), maxLines = 1) })
                        }
                    }
                    Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.TopCenter) {
                        Box(Modifier.widthIn(max = 840.dp).fillMaxWidth().fillMaxHeight()) {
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
        }
    }
}

@Composable
private fun GuideTopBar(onSettings: (() -> Unit)? = null) {
    Surface(color = MaterialTheme.colorScheme.surface) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary) {
                    Icon(Icons.Default.Explore, contentDescription = null, modifier = Modifier.padding(10.dp))
                }
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.brand_subtitle), style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (onSettings != null) IconButton(onClick = onSettings) {
                Icon(Icons.Default.Settings, contentDescription = stringResource(R.string.nav_settings))
            }
            Spacer(Modifier.width(8.dp))
            Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer) {
                Text(stringResource(R.string.alpha_badge), Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun ModelSetupScreen(config: ModelConfig, work: WorkInfo?, installed: Boolean,
                             onDownload: () -> Unit, onCancel: () -> Unit, onContinue: () -> Unit) {
    val context = LocalContext.current
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { onDownload() }
    val requestDownload = {
        if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        else onDownload()
    }
    val active = work?.state == WorkInfo.State.RUNNING || work?.state == WorkInfo.State.ENQUEUED || work?.state == WorkInfo.State.BLOCKED
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Spacer(Modifier.height(16.dp))
        GuideTopBar()
        GuideArtwork()
        Text(stringResource(R.string.illustration_note), style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(stringResource(R.string.setup_title), style = MaterialTheme.typography.headlineMedium)
        Text(stringResource(R.string.model_intro), style = MaterialTheme.typography.bodyMedium)
        VoiceSetupCard()
        if (!config.isValid()) {
            InfoCard(Icons.Default.Info, stringResource(R.string.setup_not_ready), stringResource(R.string.model_not_configured))
        } else {
            Text(stringResource(R.string.model_size, config.sizeBytes / 1_000_000.0), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.model_network), style = MaterialTheme.typography.bodyMedium)
            if (active && work?.tags?.contains(ModelFiles.REMOVE_TAG) == true) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                Text(stringResource(R.string.model_removing), style = MaterialTheme.typography.bodyMedium)
            } else if (active) {
                val bytes = work?.progress?.getLong("bytes", 0L) ?: 0L
                LinearProgressIndicator(progress = { (bytes.toFloat() / config.sizeBytes).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
                Text(stringResource(R.string.model_progress, bytes / 1_000_000.0, config.sizeBytes / 1_000_000.0), style = MaterialTheme.typography.bodyMedium)
                OutlinedButton(onClick = onCancel) { Text(stringResource(R.string.model_cancel_download)) }
            } else if (installed) {
                Text(stringResource(R.string.model_installed), style = MaterialTheme.typography.bodyMedium)
                OutlinedButton(onClick = requestDownload) { Text(stringResource(R.string.model_repair)) }
            } else {
                if (work?.state == WorkInfo.State.FAILED) Text(stringResource(R.string.model_failed), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                Button(modifier = Modifier.fillMaxWidth(), onClick = requestDownload) { Text(stringResource(R.string.model_download)) }
            }
        }
        OutlinedButton(onClick = onContinue, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(if (installed) R.string.continue_app else R.string.skip_setup))
        }
        Spacer(Modifier.height(12.dp))
    }
}
