package org.ghumighumi.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Map
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapView

private const val MAP_STYLE = "https://tiles.openfreemap.org/styles/liberty"
private enum class MapStatus { LOADING, READY, FAILED }

/** Explicit opt-in per visit: never create a MapView or request remote tiles before consent. */
@Composable
internal fun MapScreen() {
    var online by remember { mutableStateOf(false) }
    var attempt by remember { mutableIntStateOf(0) }
    var status by remember { mutableStateOf(MapStatus.LOADING) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        SectionTitle(stringResource(R.string.nav_map), stringResource(R.string.map_subtitle))
        Text(stringResource(R.string.map_offline_unavailable), style = MaterialTheme.typography.bodyMedium)
        if (!online) {
            GuideArtwork()
            InfoCard(Icons.Default.Map, stringResource(R.string.online_map_title), stringResource(R.string.online_map_privacy), action = {
                Button(onClick = { status = MapStatus.LOADING; online = true }) { Text(stringResource(R.string.open_online_map)) }
            })
        } else {
            key(attempt) {
                OnlineMap(Modifier.fillMaxWidth().height(420.dp), onLoaded = { status = MapStatus.READY },
                    onError = { status = MapStatus.FAILED })
            }
            Text(stringResource(R.string.map_attribution), style = MaterialTheme.typography.bodyMedium)
            when (status) {
                MapStatus.LOADING -> { LinearProgressIndicator(Modifier.fillMaxWidth()); Text(stringResource(R.string.map_loading)) }
                MapStatus.FAILED -> {
                    Text(stringResource(R.string.map_failed), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                    OutlinedButton(onClick = { status = MapStatus.LOADING; attempt++ }) { Text(stringResource(R.string.map_retry)) }
                }
                MapStatus.READY -> Text(stringResource(R.string.map_online_label), style = MaterialTheme.typography.bodyMedium)
            }
            OutlinedButton(onClick = { online = false }) { Text(stringResource(R.string.close_online_map)) }
        }
    }
}

@Composable
private fun OnlineMap(modifier: Modifier, onLoaded: () -> Unit, onError: () -> Unit) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val latestLoaded by rememberUpdatedState(onLoaded)
    val latestError by rememberUpdatedState(onError)
    val mapView = remember {
        MapLibre.getInstance(context.applicationContext)
        MapView(context).apply {
            onCreate(null)
            addOnDidFinishLoadingMapListener { latestLoaded() }
            addOnDidFailLoadingMapListener { _ -> latestError() }
            getMapAsync { map ->
                // World overview only: no GPS or precise user location is passed to the provider.
                map.cameraPosition = CameraPosition.Builder().target(LatLng(0.0, 0.0)).zoom(1.0).build()
                map.setStyle(MAP_STYLE)
            }
        }
    }
    DisposableEffect(lifecycle, mapView) {
        var started = false
        var resumed = false
        var destroyed = false
        fun destroy() {
            if (resumed) { mapView.onPause(); resumed = false }
            if (started) { mapView.onStop(); started = false }
            if (!destroyed) { mapView.onDestroy(); destroyed = true }
        }
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> if (!started && !destroyed) { mapView.onStart(); started = true }
                Lifecycle.Event.ON_RESUME -> if (!resumed && !destroyed) { mapView.onResume(); resumed = true }
                Lifecycle.Event.ON_PAUSE -> if (resumed) { mapView.onPause(); resumed = false }
                Lifecycle.Event.ON_STOP -> if (started) { mapView.onStop(); started = false }
                Lifecycle.Event.ON_DESTROY -> destroy()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer); destroy() }
    }
    AndroidView(factory = { mapView }, modifier = modifier)
}
