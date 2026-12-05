package org.ghumighumi.app

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

/** Indicates Android's validated network status, not whether a particular service works. */
@Composable
private fun rememberValidatedNetwork(): Boolean {
    val context = LocalContext.current
    val manager = remember(context) { context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager }
    fun isOnline(): Boolean = try {
        manager.getNetworkCapabilities(manager.activeNetwork)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
    } catch (_: SecurityException) { false }
    var online by remember(manager) { mutableStateOf(isOnline()) }
    DisposableEffect(manager) {
        val handler = Handler(Looper.getMainLooper())
        var registered = false
        var disposed = false
        fun refresh() { handler.post { if (!disposed) online = isOnline() } }
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) = refresh()
            override fun onLost(network: Network) = refresh()
            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) = refresh()
        }
        try { manager.registerDefaultNetworkCallback(callback); registered = true; refresh() }
        catch (_: SecurityException) { online = false }
        onDispose { disposed = true; if (registered) manager.unregisterNetworkCallback(callback) }
    }
    return online
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ChatStatusStrip() {
    val online = rememberValidatedNetwork()
    val selected = rememberSelectedModel()
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, contentColor = MaterialTheme.colorScheme.onSurface) {
        FlowRow(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)) {
            StatusChip(stringResource(if (online) R.string.status_online else R.string.status_offline))
            // Region pack installation is not implemented: never invent a pack name or date.
            StatusChip(stringResource(R.string.status_no_pack))
            StatusChip(if (selected == null) stringResource(R.string.status_no_tier)
                else stringResource(R.string.status_tier, stringResource(modelTierResource(selected.id))))
        }
    }
}


@Composable
private fun StatusChip(label: String) {
    Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurface) {
        Text(label, Modifier.padding(horizontal = 8.dp, vertical = 4.dp), style = MaterialTheme.typography.labelSmall)
    }
}
