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
                            onModel: () -> Unit, onBenchmark: () -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 12.dp)) {
            SectionTitle(stringResource(R.string.nav_settings), stringResource(R.string.settings_subtitle))
        }
        ScrollableTabRow(selectedTabIndex = tab, edgePadding = 12.dp) {
            listOf(R.string.settings_models_tab, R.string.settings_app_tab, R.string.settings_info_tab).forEachIndexed { index, title ->
                Tab(selected = tab == index, onClick = { tab = index }, text = { Text(stringResource(title), maxLines = 1) })
            }
        }
        val scroll = key(tab) { rememberScrollState() }
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            when (tab) {
                0 -> {
                    ModelSettingsCard(onSetup = onModel)
                    VoiceSetupCard()
                    InfoCard(Icons.Default.Layers, stringResource(R.string.packs_title), stringResource(R.string.packs_description))
                    listOf(R.string.region_kullu, R.string.region_shimla, R.string.region_rishikesh).forEach { region ->
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                            Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(stringResource(region), style = MaterialTheme.typography.titleMedium)
                                Text(stringResource(R.string.not_available), style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
                1 -> {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(stringResource(R.string.language_title), style = MaterialTheme.typography.titleMedium)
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
