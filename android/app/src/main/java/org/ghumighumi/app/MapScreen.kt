package org.ghumighumi.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Map
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import org.maplibre.android.MapLibre
import org.maplibre.android.annotations.MarkerOptions
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapView

private const val MAP_STYLE = "https://tiles.openfreemap.org/styles/liberty"
private enum class MapStatus { LOADING, READY, FAILED }

/** Explicit opt-in per visit: never create a MapView or request remote tiles before consent. */
@Composable
internal fun MapScreen() {
    val context = LocalContext.current
    val store = remember { SavedPinsStore(context) }
    var pins by remember { mutableStateOf(runCatching { store.read() }) }
    var selected by remember { mutableStateOf<LatLng?>(null) }
    var pinName by remember { mutableStateOf("") }
    var online by remember { mutableStateOf(false) }
    var attempt by remember { mutableIntStateOf(0) }
    var status by remember { mutableStateOf(MapStatus.LOADING) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        SectionTitle(stringResource(R.string.nav_map), stringResource(R.string.map_subtitle))
        Text(stringResource(R.string.map_offline_unavailable), style = MaterialTheme.typography.bodyMedium)
        if (!online) {
            GuideArtwork()
            Text(stringResource(R.string.illustration_note), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            InfoCard(Icons.Default.Map, stringResource(R.string.online_map_title), stringResource(R.string.online_map_privacy), action = {
                Button(onClick = { status = MapStatus.LOADING; online = true }) { Text(stringResource(R.string.open_online_map)) }
            })
        } else {
            key(attempt) {
                OnlineMap(Modifier.fillMaxWidth().height(420.dp).clip(MaterialTheme.shapes.large), pins = pins.getOrDefault(emptyList()),
                    onPicked = { selected = it; pinName = "" },
                    onLoaded = { status = MapStatus.READY }, onError = { status = MapStatus.FAILED })
            }
            Text(stringResource(R.string.map_attribution), style = MaterialTheme.typography.bodyMedium)
            Text(stringResource(R.string.map_pin_hint), style = MaterialTheme.typography.bodyMedium)
            selected?.let { point ->
                Card {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.map_pin_coordinates, point.latitude, point.longitude), style = MaterialTheme.typography.bodyMedium)
                        OutlinedTextField(value = pinName, onValueChange = { pinName = it.take(120) },
                            label = { Text(stringResource(R.string.map_pin_name)) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                        Button(enabled = pinName.isNotBlank() && pins.isSuccess && pins.getOrDefault(emptyList()).size < SavedPinsStore.MAX_PINS,
                            onClick = {
                                pins = runCatching { store.add(pinName, point.latitude, point.longitude) }
                                if (pins.isSuccess) { selected = null; pinName = "" }
                            }) { Text(stringResource(R.string.map_save_pin)) }
                    }
                }
            }
            when (status) {
                MapStatus.LOADING -> { LinearProgressIndicator(Modifier.fillMaxWidth()); Text(stringResource(R.string.map_loading)) }
                MapStatus.FAILED -> {
                    Text(stringResource(R.string.map_failed), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                    OutlinedButton(onClick = { status = MapStatus.LOADING; attempt++ }) { Text(stringResource(R.string.map_retry)) }
                }
                MapStatus.READY -> Text(stringResource(R.string.map_online_label), style = MaterialTheme.typography.bodyMedium)
            }
            OutlinedButton(onClick = { online = false; selected = null }) { Text(stringResource(R.string.close_online_map)) }
        }
        Text(stringResource(R.string.map_saved_title), style = MaterialTheme.typography.titleLarge)
        Text(stringResource(R.string.map_saved_notice), style = MaterialTheme.typography.bodyMedium)
        if (pins.isFailure) Text(stringResource(R.string.map_saved_error), color = MaterialTheme.colorScheme.error)
        else if (pins.getOrThrow().isEmpty()) Text(stringResource(R.string.map_no_saved), style = MaterialTheme.typography.bodyMedium)
        else pins.getOrThrow().forEach { pin ->
            Card {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    Text(pin.name, style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.map_pin_coordinates, pin.latitude, pin.longitude), style = MaterialTheme.typography.bodyMedium)
                    TextButton(onClick = { pins = runCatching { store.delete(pin.id) } }) { Text(stringResource(R.string.map_delete_pin)) }
                }
            }
        }
    }
}

@Composable
private fun OnlineMap(modifier: Modifier, pins: List<SavedPin>, onPicked: (LatLng) -> Unit, onLoaded: () -> Unit, onError: () -> Unit) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val latestLoaded by rememberUpdatedState(onLoaded)
    val latestError by rememberUpdatedState(onError)
    val latestPicked by rememberUpdatedState(onPicked)
    var readyMap by remember { mutableStateOf<MapLibreMap?>(null) }
    val mapView = remember {
        MapLibre.getInstance(context.applicationContext)
        MapView(context).apply {
            onCreate(null)
            addOnDidFinishLoadingMapListener { latestLoaded() }
            addOnDidFailLoadingMapListener { _ -> latestError() }
            getMapAsync { map ->
                // World overview only: no GPS or precise user location is passed to the provider.
                map.cameraPosition = CameraPosition.Builder().target(LatLng(0.0, 0.0)).zoom(1.0).build()
                map.addOnMapClickListener { point -> latestPicked(point); true }
                map.setStyle(MAP_STYLE) { readyMap = map }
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
    // Render only when the pin list or the loaded map changes, not on unrelated recompositions.
    LaunchedEffect(readyMap, pins) { readyMap?.let { renderPins(it, pins) } }
    AndroidView(factory = { mapView }, modifier = modifier)
}

private fun renderPins(map: MapLibreMap, pins: List<SavedPin>) {
    map.clear()
    pins.forEach { map.addMarker(MarkerOptions().position(LatLng(it.latitude, it.longitude)).title(it.name)) }
}
