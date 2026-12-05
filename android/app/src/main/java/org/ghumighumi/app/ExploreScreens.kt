package org.ghumighumi.app

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

@Composable
internal fun NearbyScreen() {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        SectionTitle(stringResource(R.string.nav_nearby), stringResource(R.string.nearby_subtitle))
        GuideArtwork()
        Text(stringResource(R.string.illustration_note), style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        InfoCard(Icons.Default.Place, stringResource(R.string.no_places_title), stringResource(R.string.nearby_unavailable))
    }
}

@Composable
internal fun SafetyScreen() {
    val context = LocalContext.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        SectionTitle(stringResource(R.string.nav_safety), stringResource(R.string.safety_subtitle))
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
            Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Icons.Default.Emergency, contentDescription = null)
                Text(stringResource(R.string.emergency_title), style = MaterialTheme.typography.titleLarge)
                Text(stringResource(R.string.emergency_call), style = MaterialTheme.typography.bodyMedium)
                Button(onClick = { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:112"))) }) { Text(stringResource(R.string.open_dialer)) }
            }
        }
        InfoCard(Icons.Default.VerifiedUser, stringResource(R.string.safety_notes_title), stringResource(R.string.safety_unavailable))
        Text(stringResource(R.string.medical_disclaimer), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
internal fun SettingsScreen(language: String, theme: String, onLanguage: (String) -> Unit, onTheme: (String) -> Unit,
                            onBenchmark: () -> Unit, onNavigate: (Int) -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize()) {
        SettingsQuickNavigation(onNavigate)
        TabRow(selectedTabIndex = tab, modifier = Modifier.fillMaxWidth()) {
            listOf(R.string.settings_models_tab, R.string.settings_app_tab, R.string.settings_info_tab).forEachIndexed { index, title ->
                Tab(selected = tab == index, onClick = { tab = index }, text = { Text(stringResource(title)) })
            }
        }
        val scroll = key(tab) { rememberScrollState() }
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            when (tab) {
                0 -> {
                    SettingsExpandableCard(Icons.Default.Layers, R.string.packs_coming_title) {
                        Text(stringResource(R.string.packs_description), style = MaterialTheme.typography.bodyMedium)
                        listOf(R.string.region_kullu, R.string.region_shimla, R.string.region_rishikesh).forEach { region ->
                            Text(stringResource(R.string.region_coming_soon, stringResource(region)),
                                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                        }
                        Text(stringResource(R.string.region_size_unknown), style = MaterialTheme.typography.bodySmall)
                    }
                    ModelSettingsCard()
                    VoiceSetupCard()
                }
                1 -> {
                    Card(shape = MaterialTheme.shapes.large, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Default.Language, contentDescription = null)
                                Text(stringResource(R.string.language_title), style = MaterialTheme.typography.titleMedium)
                            }
                            SettingsRadioGroup(language, listOf("system" to R.string.option_system, "en" to R.string.option_english,
                                "hi" to R.string.option_hindi, "hi-Latn" to R.string.option_hinglish), onLanguage)
                            HorizontalDivider()
                            Text(stringResource(R.string.theme_title), style = MaterialTheme.typography.titleMedium)
                            SettingsRadioGroup(theme, listOf("system" to R.string.option_system, "light" to R.string.option_light,
                                "dark" to R.string.option_dark), onTheme)
                        }
                    }
                }
                else -> {
                    InfoCard(Icons.Default.Lock, stringResource(R.string.privacy_title), stringResource(R.string.privacy_description))
                    InfoCard(Icons.Default.Info, stringResource(R.string.credits_title), stringResource(R.string.attribution))
                    if (BuildConfig.DEBUG) OutlinedButton(onClick = onBenchmark) { Text(stringResource(R.string.open_benchmark)) }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingsQuickNavigation(onNavigate: (Int) -> Unit) {
    val destinations = listOf(
        Triple(0, R.string.nav_chat, Icons.Default.Chat),
        Triple(1, R.string.nav_nearby, Icons.Default.Place),
        Triple(2, R.string.nav_map, Icons.Default.Map),
        Triple(3, R.string.nav_safety, Icons.Default.Security),
    )
    FlowRow(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(0.dp)) {
        destinations.forEach { (index, label, icon) ->
            TextButton(onClick = { onNavigate(index) }, modifier = Modifier.heightIn(min = 48.dp),
                contentPadding = PaddingValues(horizontal = 8.dp)) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(stringResource(label))
            }
        }
    }
}

@Composable
private fun SettingsRadioGroup(selected: String, options: List<Pair<String, Int>>, onSelect: (String) -> Unit) {
    Column(Modifier.selectableGroup()) {
        options.forEach { (value, title) ->
            Row(Modifier.fillMaxWidth().selectable(selected = selected == value, role = Role.RadioButton,
                onClick = { onSelect(value) }).heightIn(min = 48.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                RadioButton(selected = selected == value, onClick = null)
                Text(stringResource(title), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
