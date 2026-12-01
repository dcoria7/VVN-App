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
 * Mapa nativo con **MapLibre y tiles de OpenStreetMap**, que es lo mismo que ya
 * consume la web con Leaflet. Sin API key, sin cuota, sin facturación.
 *
 * El estilo se declara inline en vez de apuntar a un estilo remoto: así el mapa
 * no depende de un servicio de estilos de terceros que pueda caerse o cambiar.
 *
 * ⚠️ Pendiente antes de publicar: `tile.openstreetmap.org` es infraestructura
 * donada y su política de uso pide no apoyarse en ella para aplicaciones de
 * terceros. La web ya lo hace y esto mantiene la paridad, pero para producción
 * conviene un proveedor propio (MapTiler, Protomaps, un caché propio). Solo se
 * cambia [OSM_STYLE] — ninguna pantalla se toca.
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
 * Reenvía el ciclo de vida del host al `MapView`.
 *
 * `MapView` es una vista de Android clásica: espera `onStart`/`onResume`/
 * `onPause`/`onStop`/`onDestroy` y `onLowMemory`, y Compose no se los manda
 * solo. Antes solo se llamaba `onCreate` y `onDestroy`, así que el renderizador
 * de GL y el descargador de tiles **seguían corriendo con la app en segundo
 * plano**: gasto de batería y de datos por una pantalla que nadie está viendo,
 * y ningún aviso al sistema cuando pide liberar memoria.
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
            // Al salir de la composición hay que bajarlo en orden; `onDestroy`
            // a secas sobre un mapa aún "resumed" deja el renderizador colgado.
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
    // MapLibre exige inicializarse una vez antes de inflar un MapView.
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
                    // Un mapa chico embebido en una lista que hace scroll no debe
                    // robarse el gesto vertical. Ampliar vive en la hoja modal.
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

/** Mapa a pantalla completa, con todos los gestos. Para la hoja modal. */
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
