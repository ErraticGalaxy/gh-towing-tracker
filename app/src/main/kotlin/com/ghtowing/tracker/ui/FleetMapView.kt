package com.ghtowing.tracker.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ghtowing.tracker.R
import com.ghtowing.tracker.data.MapTileStyle
import com.ghtowing.tracker.data.VesselState
import com.ghtowing.tracker.data.VesselStatusCategory
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.android.gms.maps.model.MapStyleOptions
import com.google.maps.android.clustering.ClusterItem
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapType
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.MapsComposeExperimentalApi
import com.google.maps.android.compose.Polyline
import com.google.maps.android.compose.clustering.Clustering
import com.google.maps.android.compose.rememberCameraPositionState
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

data class CameraMove(
  val lat: Double,
  val lon: Double,
  val zoom: Double = 14.5,
  val id: Long = System.nanoTime(),
)

private data class TugClusterItem(
  val mmsi: String,
  val name: String,
  val latLng: LatLng,
  val category: VesselStatusCategory,
  val headingBucket: Int,
  val isSelected: Boolean,
  val isCached: Boolean,
) : ClusterItem {
  override fun getPosition(): LatLng = latLng
  override fun getTitle(): String = name
  override fun getSnippet(): String = mmsi
  override fun getZIndex(): Float = if (isSelected) 2f else 1f
}

@OptIn(MapsComposeExperimentalApi::class)
@Composable
fun FleetMapView(
  vessels: List<VesselState>,
  selectedMmsi: String?,
  mapStyle: MapTileStyle,
  showLabels: Boolean,
  initialPort: QuickPort,
  hasLocationPermission: Boolean,
  cameraMove: CameraMove?,
  fitBoundsTrigger: Int,
  resetNorthTrigger: Int,
  onSelectVessel: (String) -> Unit,
  onCameraMoveHandled: () -> Unit,
  onBearingChanged: (Float) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val isDarkTheme = MaterialTheme.colorScheme.background.luminance() < 0.5f

  val darkStyleOptions = remember(context) {
    runCatching { MapStyleOptions.loadRawResourceStyle(context, R.raw.map_style_dark) }.getOrNull()
  }

  val cameraPositionState = rememberCameraPositionState {
    position = CameraPosition.fromLatLngZoom(
      LatLng(initialPort.lat, initialPort.lon),
      initialPort.zoom.toFloat(),
    )
  }

  LaunchedEffect(cameraPositionState.position.bearing) {
    onBearingChanged(cameraPositionState.position.bearing)
  }

  LaunchedEffect(resetNorthTrigger) {
    if (resetNorthTrigger > 0) {
      val cur = cameraPositionState.position
      val northPos = CameraPosition.Builder(cur)
        .bearing(0f)
        .tilt(0f)
        .build()
      cameraPositionState.animate(CameraUpdateFactory.newCameraPosition(northPos), 350)
    }
  }

  LaunchedEffect(cameraMove) {
    if (cameraMove != null) {
      cameraPositionState.animate(
        update = CameraUpdateFactory.newLatLngZoom(
          LatLng(cameraMove.lat, cameraMove.lon),
          cameraMove.zoom.toFloat(),
        ),
        durationMs = 550,
      )
      onCameraMoveHandled()
    }
  }

  LaunchedEffect(fitBoundsTrigger) {
    if (fitBoundsTrigger > 0) {
      val pts = vessels.mapNotNull { v -> v.live?.let { LatLng(it.lat, it.lon) } }
      if (pts.size == 1) {
        cameraPositionState.animate(CameraUpdateFactory.newLatLngZoom(pts.first(), 13f), 550)
      } else if (pts.size > 1) {
        val builder = LatLngBounds.Builder()
        pts.forEach { builder.include(it) }
        runCatching {
          cameraPositionState.animate(
            CameraUpdateFactory.newLatLngBounds(builder.build(), 120),
            600,
          )
        }
      }
    }
  }

  val mapProperties = remember(mapStyle, isDarkTheme, hasLocationPermission) {
    MapProperties(
      mapType = when (mapStyle) {
        MapTileStyle.STREET -> MapType.NORMAL
        MapTileStyle.SATELLITE -> MapType.HYBRID
      },
      mapStyleOptions = if (mapStyle == MapTileStyle.STREET && isDarkTheme) darkStyleOptions else null,
      isMyLocationEnabled = hasLocationPermission,
    )
  }

  val uiSettings = remember {
    MapUiSettings(
      zoomControlsEnabled = false,
      compassEnabled = false,
      mapToolbarEnabled = false,
      myLocationButtonEnabled = false,
    )
  }

  val clusterItems = remember(vessels, selectedMmsi) {
    vessels.mapNotNull { v ->
      val live = v.live ?: return@mapNotNull null
      val headingBucket = if (v.category == VesselStatusCategory.UNDERWAY) {
        ((live.heading / 10.0).roundToInt() * 10) % 360
      } else {
        0
      }
      TugClusterItem(
        mmsi = v.boat.mmsi,
        name = v.boat.name,
        latLng = LatLng(live.lat, live.lon),
        category = v.category,
        headingBucket = headingBucket,
        isSelected = v.boat.mmsi == selectedMmsi,
        isCached = live.isCached,
      )
    }
  }

  GoogleMap(
    modifier = modifier,
    cameraPositionState = cameraPositionState,
    properties = mapProperties,
    uiSettings = uiSettings,
  ) {
    // Live breadcrumb track trails (last 60 min) for moving boats and selected boat
    for (vessel in vessels) {
      val live = vessel.live ?: continue
      val showTrail = vessel.boat.mmsi == selectedMmsi || vessel.category == VesselStatusCategory.UNDERWAY
      if (!showTrail || live.trail.size < 2) continue
      val points = remember(live.trail) { live.trail.map { LatLng(it.lat, it.lon) } }
      Polyline(
        points = points,
        color = if (vessel.boat.mmsi == selectedMmsi) {
          Color(0xFF38BDF8)
        } else {
          Color(0x99F59E0B)
        },
        width = if (vessel.boat.mmsi == selectedMmsi) 9f else 6f,
      )
    }

    Clustering(
      items = clusterItems,
      onClusterClick = { cluster ->
        val builder = LatLngBounds.Builder()
        cluster.items.forEach { builder.include(it.position) }
        val nextZoom = (cameraPositionState.position.zoom + 2.5f).coerceAtMost(17.5f)
        scope.launch {
          runCatching {
            cameraPositionState.animate(
              CameraUpdateFactory.newLatLngZoom(cluster.position, nextZoom),
              450,
            )
          }
        }
        true
      },
      onClusterItemClick = { item ->
        onSelectVessel(item.mmsi)
        true
      },
      clusterContent = { cluster ->
        val hasMoving = cluster.items.any { !it.isCached && it.category == VesselStatusCategory.UNDERWAY }
        val hasMoored = cluster.items.any { !it.isCached && it.category == VesselStatusCategory.MOORED }
        val badgeColor = when {
          hasMoored && !hasMoving -> Color(0xFF22C55E)
          hasMoving -> Color(0xFFF59E0B)
          else -> Color(0xFF0284C7)
        }
        Box(
          modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(badgeColor.copy(alpha = 0.25f))
            .padding(4.dp)
            .clip(CircleShape)
            .background(badgeColor)
            .border(2.dp, Color.White, CircleShape),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = cluster.size.toString(),
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.ExtraBold,
          )
        }
      },
      clusterItemContent = { item ->
        TugMarkerComposable(item = item, showLabel = showLabels)
      },
    )
  }
}

@Composable
private fun TugMarkerComposable(
  item: TugClusterItem,
  showLabel: Boolean,
) {
  val fillColor = when {
    item.isCached -> Color(0xFF64748B)
    item.category == VesselStatusCategory.MOORED -> Color(0xFF22C55E)
    item.category == VesselStatusCategory.UNDERWAY -> Color(0xFFF59E0B)
    else -> Color(0xFF64748B)
  }
  val strokeColor = if (item.isSelected) Color.White else Color(0xFF0B1220)

  Row(verticalAlignment = Alignment.CenterVertically) {
    Canvas(modifier = Modifier.size(22.dp)) {
      val cx = size.width / 2f
      val cy = size.height / 2f
      if (item.category == VesselStatusCategory.UNDERWAY) {
        rotate(degrees = item.headingBucket.toFloat()) {
          val r = size.minDimension * 0.44f
          val path = Path().apply {
            moveTo(cx, cy - r)
            lineTo(cx + r * 0.8f, cy + r * 0.85f)
            lineTo(cx, cy + r * 0.4f)
            lineTo(cx - r * 0.8f, cy + r * 0.85f)
            close()
          }
          drawPath(path, color = fillColor)
          drawPath(path, color = strokeColor, style = Stroke(width = if (item.isSelected) 2.5.dp.toPx() else 1.5.dp.toPx()))
        }
      } else {
        val r = size.minDimension * 0.38f
        drawCircle(color = fillColor, radius = r)
        drawCircle(color = strokeColor, radius = r, style = Stroke(width = if (item.isSelected) 2.5.dp.toPx() else 1.5.dp.toPx()))
        drawCircle(color = Color(0xFF052E16), radius = r * 0.34f)
      }
    }

    if (showLabel) {
      Spacer(Modifier.width(4.dp))
      Surface(
        color = if (item.isSelected) Color(0xFF0284C7) else Color(0xE80A0C10),
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(
          width = if (item.isSelected) 1.5.dp else 1.dp,
          color = if (item.isSelected) Color.White else Color(0x8C94A3B8),
        ),
      ) {
        Text(
          text = item.name,
          color = Color.White,
          fontSize = 11.sp,
          fontWeight = FontWeight.Bold,
          modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
      }
    }
  }
}
