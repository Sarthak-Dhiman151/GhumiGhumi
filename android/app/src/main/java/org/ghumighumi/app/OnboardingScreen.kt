package org.ghumighumi.app

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

private data class IntroPage(val eyebrow: Int, val title: Int, val detail: Int, val icon: ImageVector)

/** A skippable introduction only. Completing it always leads to optional in-app model setup. */
@Composable
internal fun OnboardingScreen(onComplete: () -> Unit) {
    val pages = listOf(
        IntroPage(R.string.intro_welcome_label, R.string.intro_welcome_title, R.string.intro_welcome_detail, Icons.Default.Explore),
        IntroPage(R.string.intro_offline_label, R.string.intro_offline_title, R.string.intro_offline_detail, Icons.Default.PhoneAndroid),
        IntroPage(R.string.intro_safety_label, R.string.intro_safety_title, R.string.intro_safety_detail, Icons.Default.WarningAmber),
        IntroPage(R.string.intro_privacy_label, R.string.intro_privacy_title, R.string.intro_privacy_detail, Icons.Default.Lock),
    )
    var page by rememberSaveable { mutableIntStateOf(0) }
    BackHandler(enabled = page > 0) { page-- }
    val item = pages[page.coerceIn(0, pages.lastIndex)]
    val progressLabel = stringResource(R.string.intro_progress, page + 1, pages.size)
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().safeDrawingPadding().widthIn(max = 720.dp).padding(horizontal = 24.dp)) {
            Row(Modifier.fillMaxWidth().heightIn(min = 64.dp), verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.width(48.dp))
                Row(Modifier.weight(1f).semantics {
                    contentDescription = progressLabel
                }, horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    pages.indices.forEach { index ->
                        Box(Modifier.padding(horizontal = 3.dp).width(if (index == page) 40.dp else 16.dp)
                            .height(4.dp).background(if (index == page) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(50)))
                    }
                }
                TextButton(onClick = onComplete) { Text(stringResource(R.string.intro_skip)) }
            }
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Surface(Modifier.size(148.dp), shape = RoundedCornerShape(40.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(item.icon, contentDescription = null, modifier = Modifier.size(68.dp))
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(item.eyebrow), style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary, textAlign = TextAlign.Center)
                    Text(stringResource(item.title), style = MaterialTheme.typography.headlineMedium,
                        textAlign = TextAlign.Center)
                    Text(stringResource(item.detail), style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                }
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically) {
                if (page > 0) {
                    OutlinedIconButton(onClick = { page-- }, modifier = Modifier.size(56.dp)) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                }
                Button(onClick = { if (page == pages.lastIndex) onComplete() else page++ },
                    modifier = Modifier.weight(1f).heightIn(min = 56.dp)) {
                    Text(stringResource(if (page == 0) R.string.intro_start else if (page == pages.lastIndex)
                        R.string.intro_setup else R.string.intro_next))
                    Spacer(Modifier.width(8.dp))
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null)
                }
            }
        }
    }
}
