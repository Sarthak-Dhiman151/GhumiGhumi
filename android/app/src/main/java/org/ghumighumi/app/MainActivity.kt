package org.ghumighumi.app

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.isSystemInDarkTheme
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
import kotlinx.coroutines.launch


class MainActivity : ComponentActivity() {
    private val refreshController by lazy { DisplayRefreshController(this) }
    override fun onResume() { super.onResume(); refreshController.resume() }
    override fun onPause() { refreshController.pause(); super.onPause() }
    override fun attachBaseContext(newBase: Context) { super.attachBaseContext(GuidePreferences.localized(newBase)) }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            var theme by remember { mutableStateOf(GuidePreferences.theme(this)) }
            val dark = useDarkTheme(theme, isSystemInDarkTheme())
            GuideTheme(theme) {
                GuideSystemBars(window, dark)
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    // Android 15 enforces edge-to-edge: keep every screen and drawer clear of
                    // system bars and display cutouts, including landscape side cutouts.
                    // Consume these insets here so nested Scaffold/onboarding padding does not
                    // apply them twice. Leave IME insets to the chat composer.
                    Box(Modifier.fillMaxSize().windowInsetsPadding(
                        WindowInsets.systemBars.union(WindowInsets.displayCutout)
                    )) {
                        GuideApp(onLanguage = { GuidePreferences.saveLanguage(this@MainActivity, it); recreate() },
                            onTheme = { GuidePreferences.saveTheme(this@MainActivity, it); theme = it })
                    }
                }
            }
        }
    }
}

private data class Destination(val title: Int, val icon: ImageVector)

@Composable
private fun GuideApp(onLanguage: (String) -> Unit, onTheme: (String) -> Unit) {
    val context = LocalContext.current
    val voiceSetupSeen = remember { context.getSharedPreferences("guide_settings", 0).getBoolean("voice_setup_seen", false) }
    var showSetup by rememberSaveable { mutableStateOf(!voiceSetupSeen) }
    val introSeen = remember { context.getSharedPreferences("guide_settings", 0).getBoolean("intro_seen", false) }
    // Existing installs that already completed setup do not see a new first-run tour.
    var showIntro by rememberSaveable { mutableStateOf(!introSeen && !voiceSetupSeen) }
    var selected by rememberSaveable { mutableIntStateOf(0) }
    var showBenchmark by rememberSaveable { mutableStateOf(false) }
    var theme by remember { mutableStateOf(GuidePreferences.theme(context)) }
    var showEmergency by rememberSaveable { mutableStateOf(false) }
    if (showEmergency) EmergencyDialog(onDismiss = { showEmergency = false })
    if (showIntro) {
        Column(Modifier.fillMaxSize()) {
            EmergencyTopBar(onEmergency = { showEmergency = true })
            Box(Modifier.weight(1f)) {
                OnboardingScreen(onComplete = {
                    context.getSharedPreferences("guide_settings", 0).edit().putBoolean("intro_seen", true).apply()
                    showIntro = false
                })
            }
        }
    } else if (showSetup) {
        Column(Modifier.fillMaxSize()) {
            EmergencyTopBar(onEmergency = { showEmergency = true })
            Box(Modifier.weight(1f)) {
                ModelSetupScreen(onContinue = {
                    context.getSharedPreferences("guide_settings", 0).edit().putBoolean("voice_setup_seen", true).apply()
                    showSetup = false
                })
            }
        }
    } else if (showBenchmark && BuildConfig.DEBUG) {
        Column {
            EmergencyTopBar(onEmergency = { showEmergency = true })
            TextButton(onClick = { showBenchmark = false }) { Text(stringResource(R.string.back)) }
            BenchmarkScreen()
        }
    } else {
        val screens = listOf(Destination(R.string.nav_chat, Icons.Default.Chat), Destination(R.string.nav_nearby, Icons.Default.Place),
            Destination(R.string.nav_map, Icons.Default.Map), Destination(R.string.nav_safety, Icons.Default.Security),
            Destination(R.string.nav_settings, Icons.Default.Settings))
        val drawer = rememberDrawerState(DrawerValue.Closed)
        val scope = rememberCoroutineScope()
        BackHandler(enabled = selected != 0 && !drawer.isOpen) { selected = 0 }
        ModalNavigationDrawer(drawerState = drawer, drawerContent = {
            ModalDrawerSheet {
                Column(Modifier.widthIn(max = 360.dp).fillMaxHeight().verticalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 16.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.app_name), Modifier.weight(1f).padding(start = 16.dp),
                            style = MaterialTheme.typography.titleLarge)
                        IconButton(onClick = { scope.launch { drawer.close() } }, modifier = Modifier.size(56.dp)) {
                            Icon(Icons.Default.Close, contentDescription = stringResource(R.string.close_navigation))
                        }
                    }
                    Text(stringResource(R.string.alpha_badge), Modifier.padding(horizontal = 16.dp),
                        style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.height(8.dp))
                    EmergencyButton(onClick = { showEmergency = true })
                    Spacer(Modifier.height(8.dp))
                    screens.forEachIndexed { index, destination ->
                        NavigationDrawerItem(label = { Text(stringResource(destination.title)) },
                            selected = selected == index, icon = { Icon(destination.icon, contentDescription = null) },
                            onClick = { selected = index; scope.launch { drawer.close() } })
                    }
                }
            }
        }) {
            Scaffold(topBar = {
                Column {
                    HomeTopBar(title = screens[selected].title, onMenu = { scope.launch { drawer.open() } },
                        onEmergency = { showEmergency = true })
                    ChatStatusStrip()
                }
            }) { padding ->
                Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
                    Box(Modifier.widthIn(max = 840.dp).fillMaxWidth().fillMaxHeight()) {
                        when (selected) {
                            0 -> ChatScreen(onOpenSettings = { selected = 4 }, onOpenPacks = { selected = 4 })
                            1 -> NearbyScreen()
                            2 -> MapScreen()
                            3 -> SafetyScreen()
                            4 -> SettingsScreen(GuidePreferences.language(context), theme,
                                onLanguage = onLanguage,
                                onTheme = { theme = it; onTheme(it) },
                                onBenchmark = { showBenchmark = true }, onNavigate = { selected = it })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeTopBar(title: Int, onMenu: () -> Unit, onEmergency: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surface) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onMenu, modifier = Modifier.size(56.dp)) {
                Icon(Icons.Default.Menu, contentDescription = stringResource(R.string.open_navigation))
            }
            Text(stringResource(title), modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, maxLines = 2)
            AlphaChip()
            Spacer(Modifier.width(4.dp))
            EmergencyButton(onClick = onEmergency)
        }
    }
}

@Composable
private fun GuideTopBar() {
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
private fun ModelSetupScreen(onContinue: () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Spacer(Modifier.height(16.dp))
        GuideTopBar()
        Text(stringResource(R.string.setup_title), style = MaterialTheme.typography.headlineMedium)
        Text(stringResource(R.string.setup_optional), style = MaterialTheme.typography.bodyMedium)
        OutlinedButton(onClick = onContinue, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.skip_setup))
        }
        ModelSettingsCard()
        VoiceSetupCard()
        OutlinedButton(onClick = onContinue, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.continue_app))
        }
        Spacer(Modifier.height(12.dp))
    }
}
