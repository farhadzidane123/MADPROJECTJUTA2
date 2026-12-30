package com.dailyplannerum.ui.routing

import android.graphics.Color as AndroidColor
import android.graphics.drawable.GradientDrawable
import android.view.MotionEvent
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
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
import kotlin.math.roundToInt

private val BorderSubtle = Color(0xFF233B57)
private val CyanAccent = Color(0xFF29B6F6)
private val TextPrimary = Color(0xFFEAF2FA)
private val TextSecondary = Color(0xFF91A7C0)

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
        val density = context.resources.displayMetrics.density
        val pinSizePx = (18f * density).roundToInt()
        val strokePx = (2.5f * density).roundToInt()
        val pinDrawable = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setSize(pinSizePx, pinSizePx)
            setColor(AndroidColor.parseColor("#0288D1"))
            setStroke(strokePx, AndroidColor.WHITE)
        }

        MapView(context).apply {
            setTileSource(XYTileSource(
                "OpenStreetMap", 0, 19, 256, ".png",
                arrayOf("https://tile.openstreetmap.org/")
            ))
            isTilesScaledToDpi = true
            setMultiTouchControls(true)
            setOnTouchListener { view, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> view.parent?.requestDisallowInterceptTouchEvent(true)
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                        view.parent?.requestDisallowInterceptTouchEvent(false)
                }
                false
            }
            controller.setZoom(15.6)
            controller.setCenter(GeoPoint(3.1242, 101.6535))
            landmarkPins.forEach { (name, point) ->
                overlays.add(Marker(this).apply {
                    position = point
                    title = name
                    icon = pinDrawable
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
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

    val mapShape = RoundedCornerShape(12.dp)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Map,
                contentDescription = null,
                tint = CyanAccent,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = "Campus landmarks",
                color = TextPrimary,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(250.dp)
                .clip(mapShape)
                .border(1.dp, BorderSubtle, mapShape)
        ) {
            AndroidView(
                factory = { map },
                modifier = Modifier.fillMaxSize()
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Tap a pin to see its name.",
                color = TextSecondary,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "© OpenStreetMap contributors",
                color = CyanAccent,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { uriHandler.openUri("https://www.openstreetmap.org/copyright") }
                    .padding(horizontal = 4.dp, vertical = 2.dp)
            )
        }
    }
}
