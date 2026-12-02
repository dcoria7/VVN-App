package com.clicklocal.vvn.android.map

import android.view.ViewGroup
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.viewinterop.AndroidView
import org.maplibre.android.MapLibre
import org.maplibre.android.annotations.MarkerOptions
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style

/**
 * Native map using MapLibre and OpenStreetMap tiles, matching Leaflet on the website. An
 * inline style removes the remote style dependency. Before release, review the tile usage
 * policy for `tile.openstreetmap.org` and switch to a provider such as MapTiler, Protomaps
 * or a managed cache if needed. The provider is configured in [OSM_STYLE].
 */
private const val OSM_STYLE = """
{
  "version": 8,
  "sources": {
    "osm": {
      "type": "raster",
      "tiles": ["https://tile.openstreetmap.org/{z}/{x}/{y}.png"],
      "tileSize": 256,
      "maxzoom": 19,
      "attribution": "© OpenStreetMap"
    }
  },
  "layers": [
    { "id": "osm", "type": "raster", "source": "osm" }
  ]
}
"""

/**
 * Forward the host lifecycle and memory callbacks to the platform `MapView`. Compose does
 * not forward them automatically. With only `onCreate` and `onDestroy`, the GL renderer and
 * tile downloads kept running in the background and the map never received `onLowMemory`.
 */
@Composable
private fun BindMapLifecycle(mapView: MapView) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            // Pause and stop the map before destroying it. Destroying a resumed map can
            // leave its renderer hanging.
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) mapView.onPause()
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) mapView.onStop()
        }
    }
}

@Composable
fun VenueMap(
    lat: Double,
    lng: Double,
    label: String,
    modifier: Modifier = Modifier,
    zoom: Double = 16.5,
    onLocationSelected: ((Double, Double) -> Unit)? = null,
) {
    val selectedCallback = androidx.compose.runtime.rememberUpdatedState(onLocationSelected)
    val context = androidx.compose.ui.platform.LocalContext.current
    // Initialize MapLibre before creating the first MapView.
    remember { MapLibre.getInstance(context) }
    var mapView by remember { mutableStateOf<MapView?>(null) }
    mapView?.let { BindMapLifecycle(it) }

    AndroidView(
        modifier = modifier
            .fillMaxSize()
            .semantics { contentDescription = "Mapa con la ubicación de $label" },
        factory = { ctx ->
            MapView(ctx).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                )
                onCreate(null)
                mapView = this
                getMapAsync { map ->
                    map.setStyle(Style.Builder().fromJson(OSM_STYLE)) {
                        map.cameraPosition = CameraPosition.Builder()
                            .target(LatLng(lat, lng))
                            .zoom(zoom)
                            .build()
                        map.addMarker(
                            MarkerOptions()
                                .position(LatLng(lat, lng))
                                .title(label),
                        )
                    }
                    // The small map must let users scroll the containing list vertically.
                    // Full-size interaction belongs in the sheet.
                    map.addOnMapClickListener { point ->
                        if(selectedCallback.value != null) {
                            map.clear(); map.addMarker(MarkerOptions().position(point).title(label))
                            selectedCallback.value?.invoke(point.latitude,point.longitude); true
                        } else false
                    }
                    map.uiSettings.isScrollGesturesEnabled = onLocationSelected != null
                    map.uiSettings.isRotateGesturesEnabled = false
                    map.uiSettings.isTiltGesturesEnabled = false
                    map.uiSettings.isAttributionEnabled = true
                    map.uiSettings.isLogoEnabled = false
                }
            }
        },
        update = { },
        onRelease = {
            mapView = null
            it.onDestroy()
        },
    )
}

/** Full-screen map with all gestures enabled, used in the modal sheet. */
@Composable
fun VenueMapFull(
    lat: Double,
    lng: Double,
    label: String,
    modifier: Modifier = Modifier,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    remember { MapLibre.getInstance(context) }
    var mapView by remember { mutableStateOf<MapView?>(null) }
    mapView?.let { BindMapLifecycle(it) }
    AndroidView(
        modifier = modifier
            .fillMaxSize()
            .semantics { contentDescription = "Mapa ampliado de $label" },
        factory = { ctx ->
            MapView(ctx).apply {
                onCreate(null)
                mapView = this
                getMapAsync { map ->
                    map.setStyle(Style.Builder().fromJson(OSM_STYLE)) {
                        map.cameraPosition = CameraPosition.Builder()
                            .target(LatLng(lat, lng))
                            .zoom(17.0)
                            .build()
                        map.addMarker(MarkerOptions().position(LatLng(lat, lng)).title(label))
                    }
                    map.uiSettings.isLogoEnabled = false
                }
            }
        },
        onRelease = { it.onDestroy() },
    )
}
