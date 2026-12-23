package com.ghtowing.tracker.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import com.ghtowing.tracker.R
import com.ghtowing.tracker.data.MapTileStyle
import com.ghtowing.tracker.data.VesselState
import com.ghtowing.tracker.data.VesselStatusCategory
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.BitmapDescriptor
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.android.gms.maps.model.MapStyleOptions
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapType
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.rememberCameraPositionState
import kotlin.math.roundToInt

data class CameraMove(
  val lat: Double,
  val lon: Double,
  val zoom: Double = 14.5,
  val id: Long = System.nanoTime(),
)

private data class MarkerVisualKey(
  val name: String,
  val category: VesselStatusCategory,
  val headingBucket: Int,
  val isSelected: Boolean,
  val isCached: Boolean,
  val showLabel: Boolean,
)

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

  val iconCache = remember { mutableMapOf<MarkerVisualKey, BitmapDescriptor>() }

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

  GoogleMap(
    modifier = modifier,
    cameraPositionState = cameraPositionState,
    properties = mapProperties,
    uiSettings = uiSettings,
  ) {
    for (vessel in vessels) {
      val live = vessel.live ?: continue
      val mmsi = vessel.boat.mmsi
      val headingBucket = if (vessel.category == VesselStatusCategory.UNDERWAY) {
        ((live.heading / 10.0).roundToInt() * 10) % 360
      } else {
        0
      }
      val visualKey = MarkerVisualKey(
        name = vessel.boat.name,
        category = vessel.category,
        headingBucket = headingBucket,
        isSelected = mmsi == selectedMmsi,
        isCached = live.isCached,
        showLabel = showLabels,
      )
      val descriptor = iconCache.getOrPut(visualKey) {
        BitmapDescriptorFactory.fromBitmap(createTugMarkerBitmap(context, visualKey))
      }

      val markerState = remember(mmsi) { MarkerState(position = LatLng(live.lat, live.lon)) }
      markerState.position = LatLng(live.lat, live.lon)

      Marker(
        state = markerState,
        icon = descriptor,
        anchor = if (showLabels) Offset(0.16f, 0.5f) else Offset(0.5f, 0.5f),
        onClick = {
          onSelectVessel(mmsi)
          true
        },
      )
    }
  }
}

private fun createTugMarkerBitmap(
  context: Context,
  key: MarkerVisualKey,
): Bitmap {
  val density = context.resources.displayMetrics.density
  val iconSize = (24 * density).toInt()
  val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = Color.WHITE
    textSize = 11.5f * density
    typeface = Typeface.DEFAULT_BOLD
  }
  val textWidth = textPaint.measureText(key.name)
  val padH = 7 * density
  val padV = 3.5f * density
  val pillWidth = textWidth + padH * 2
  val pillHeight = textPaint.textSize + padV * 2
  val gap = 5 * density

  val totalW = if (key.showLabel) {
    (iconSize + gap + pillWidth + 4 * density).toInt()
  } else {
    iconSize + (4 * density).toInt()
  }
  val totalH = maxOf(iconSize, pillHeight.toInt() + (4 * density).toInt())

  val bitmap = Bitmap.createBitmap(totalW, totalH, Bitmap.Config.ARGB_8888)
  val canvas = Canvas(bitmap)
  val cx = if (key.showLabel) iconSize / 2f else totalW / 2f
  val cy = totalH / 2f

  val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.FILL
    color = when {
      key.isCached -> Color.parseColor("#64748B")
      key.category == VesselStatusCategory.MOORED -> Color.parseColor("#22C55E")
      key.category == VesselStatusCategory.UNDERWAY -> Color.parseColor("#F59E0B")
      else -> Color.parseColor("#64748B")
    }
  }
  val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.STROKE
    strokeWidth = (if (key.isSelected) 2.6f else 1.5f) * density
    color = if (key.isSelected) Color.WHITE else Color.parseColor("#0B1220")
  }

  if (key.category == VesselStatusCategory.UNDERWAY) {
    canvas.save()
    canvas.rotate(key.headingBucket.toFloat(), cx, cy)
    val r = iconSize * 0.44f
    val path = Path().apply {
      moveTo(cx, cy - r)
      lineTo(cx + r * 0.8f, cy + r * 0.85f)
      lineTo(cx, cy + r * 0.4f)
      lineTo(cx - r * 0.8f, cy + r * 0.85f)
      close()
    }
    canvas.drawPath(path, fillPaint)
    canvas.drawPath(path, strokePaint)
    canvas.restore()
  } else {
    val r = iconSize * 0.39f
    canvas.drawCircle(cx, cy, r, fillPaint)
    canvas.drawCircle(cx, cy, r, strokePaint)
    val innerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.parseColor("#052E16")
    }
    canvas.drawCircle(cx, cy, r * 0.34f, innerPaint)
  }

  // Name pill (optional via Settings)
  if (key.showLabel) {
    val pillLeft = iconSize + gap
    val pillTop = cy - pillHeight / 2f
    val pillRect = RectF(pillLeft, pillTop, pillLeft + pillWidth, pillTop + pillHeight)
    val pillBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = if (key.isSelected) Color.parseColor("#0284C7") else Color.argb(232, 10, 12, 16)
    }
    val pillBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.STROKE
      strokeWidth = (if (key.isSelected) 1.5f else 1f) * density
      color = if (key.isSelected) Color.WHITE else Color.argb(140, 148, 163, 184)
    }
    canvas.drawRoundRect(pillRect, 6 * density, 6 * density, pillBg)
    canvas.drawRoundRect(pillRect, 6 * density, 6 * density, pillBorder)

    val textY = cy - (textPaint.descent() + textPaint.ascent()) / 2f
    canvas.drawText(key.name, pillLeft + padH, textY, textPaint)
  }

  return bitmap
}
