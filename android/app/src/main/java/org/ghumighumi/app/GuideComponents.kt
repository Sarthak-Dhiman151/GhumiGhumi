package org.ghumighumi.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** Shared visual language: tonal grouping without implying that unavailable data exists. */
@Composable
internal fun InfoCard(icon: ImageVector, title: String, detail: String, modifier: Modifier = Modifier,
                      action: (@Composable () -> Unit)? = null) {
    Card(modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Row(Modifier.padding(20.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer) {
                Icon(icon, contentDescription = null, modifier = Modifier.padding(12.dp))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                action?.invoke()
            }
        }
    }
}

@Composable
internal fun SectionTitle(title: String, detail: String) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.headlineMedium)
        Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** A single editorial moment for the start of chat, not a map or live conditions. */
@Composable
internal fun JourneyHero() {
    Card(shape = RoundedCornerShape(32.dp), colors = CardDefaults.cardColors(
        containerColor = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer)) {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Explore, contentDescription = null, modifier = Modifier.size(20.dp))
                Text(stringResource(R.string.hero_eyebrow), style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold)
            }
            Text(stringResource(R.string.chat_title), style = MaterialTheme.typography.headlineMedium)
            Text(stringResource(R.string.chat_subtitle), style = MaterialTheme.typography.bodyMedium)
            GuideArtwork(Modifier.fillMaxWidth())
            Text(stringResource(R.string.hero_regions), style = MaterialTheme.typography.labelMedium)
            Text(stringResource(R.string.illustration_note), style = MaterialTheme.typography.bodySmall)
        }
    }
}
