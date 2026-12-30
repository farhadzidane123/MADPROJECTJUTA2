package com.dailyplannerum.ui.routing

import android.view.MotionEvent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.XYTileSource
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker

// Campus overview coordinates supplied by the team.
private val landmarkPins = listOf(
    "FSKTM" to GeoPoint(3.1282, 101.6506),
    "UM Arena" to GeoPoint(3.1271, 101.6540),
    "Dewan Tunku Canselor" to GeoPoint(3.1213, 101.6565),
    "UM Library" to GeoPoint(3.1202, 101.6538)
)

@Composable
internal fun CampusLandmarkMap() {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val uriHandler = LocalUriHandler.current
    val map = remember(context) {
        Configuration.getInstance().apply {
            userAgentValue = "DailyPlannerUM (+https://github.com/farhadzidane123/MADPROJECTJUTA2)"
            osmdroidBasePath = context.filesDir.resolve("osmdroid")
            osmdroidTileCache = osmdroidBasePath.resolve("tiles")
        }
        MapView(context).apply {
            setTileSource(XYTileSource(
                "OpenStreetMap", 0, 19, 256, ".png",
                arrayOf("https://tile.openstreetmap.org/")
            ))
            setMultiTouchControls(true)
            setOnTouchListener { view, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> view.parent?.requestDisallowInterceptTouchEvent(true)
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                        view.parent?.requestDisallowInterceptTouchEvent(false)
                }
                false
            }
            controller.setZoom(15.0)
            controller.setCenter(GeoPoint(3.1242, 101.6535))
            landmarkPins.forEach { (name, point) ->
                overlays.add(Marker(this).apply {
                    position = point
                    title = name
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                })
            }
        }
    }
    DisposableEffect(lifecycle, map) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> map.onResume()
                Lifecycle.Event.ON_PAUSE -> map.onPause()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    DisposableEffect(map) {
        onDispose {
            map.onPause()
            map.onDetach()
        }
    }

    Column {
        Text("Campus landmarks")
        AndroidView(factory = { map }, modifier = Modifier.fillMaxWidth().height(280.dp))
        TextButton(onClick = { uriHandler.openUri("https://www.openstreetmap.org/copyright") }) {
            Text("© OpenStreetMap contributors")
        }
        Text("Tap a pin to see its name.")
    }
}
