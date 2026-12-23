package com.ghtowing.tracker.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.ghtowing.tracker.data.MapTileStyle
import com.ghtowing.tracker.data.VesselState
import com.ghtowing.tracker.data.VesselStatusCategory
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.util.MapTileIndex
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import kotlin.math.roundToInt

data class CameraMove(
  val lat: Double,
  val lon: Double,
  val zoom: Double = 14.5,
  val id: Long = System.nanoTime(),
)

private val EsriSatelliteTileSource = object : OnlineTileSourceBase(
  "EsriWorldImagery",
  0,
  19,
  256,
  ".jpg",
  arrayOf("https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/"),
) {
  override fun getTileURLString(pMapTileIndex: Long): String {
    val zoom = MapTileIndex.getZoom(pMapTileIndex)
    val x = MapTileIndex.getX(pMapTileIndex)
    val y = MapTileIndex.getY(pMapTileIndex)
    return "$baseUrl$zoom/$y/$x"
  }
}

private data class MarkerVisualKey(
  val name: String,
  val category: VesselStatusCategory,
  val headingBucket: Int, // bucketed to 10 degrees to avoid unnecessary bitmap churn
  val isSelected: Boolean,
  val isCached: Boolean,
)

@Composable
fun FleetMapView(
  vessels: List<VesselState>,
  selectedMmsi: String?,
  mapStyle: MapTileStyle,
  cameraMove: CameraMove?,
  fitBoundsTrigger: Int,
  onSelectVessel: (String) -> Unit,
  onCameraMoveHandled: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val mapView = remember {
    MapView(context).apply {
      clipToOutline = true
      clipChildren = true
      setMultiTouchControls(true)
      isTilesScaledToDpi = true
      controller.setZoom(9.5)
      controller.setCenter(GeoPoint(29.45, -95.05)) // Houston / Galveston Bay
    }
  }

  // Persistent markers & visual cache so panning/zooming stays 60fps with zero flicker
  val markerMap = remember { mutableMapOf<String, Marker>() }
  val markerKeyMap = remember { mutableMapOf<String, MarkerVisualKey>() }
  val iconCache = remember { mutableMapOf<MarkerVisualKey, BitmapDrawable>() }

  DisposableEffect(mapView) {
    mapView.onResume()
    onDispose {
      mapView.onPause()
    }
  }

  LaunchedEffect(mapStyle) {
    val source = when (mapStyle) {
      MapTileStyle.SATELLITE -> EsriSatelliteTileSource
      MapTileStyle.STREET -> TileSourceFactory.MAPNIK
    }
    if (mapView.tileProvider.tileSource.name() != source.name()) {
      mapView.setTileSource(source)
    }
  }

  LaunchedEffect(cameraMove) {
    if (cameraMove != null) {
      mapView.controller.animateTo(
        GeoPoint(cameraMove.lat, cameraMove.lon),
        cameraMove.zoom,
        550L,
      )
      onCameraMoveHandled()
    }
  }

  LaunchedEffect(fitBoundsTrigger) {
    if (fitBoundsTrigger > 0) {
      val pts = vessels.mapNotNull { v -> v.live?.let { GeoPoint(it.lat, it.lon) } }
      if (pts.isNotEmpty()) {
        val box = BoundingBox.fromGeoPointsSafe(pts)
        mapView.post {
          mapView.zoomToBoundingBox(box.increaseByScale(1.25f), true, 72)
        }
      }
    }
  }

  AndroidView(
    factory = { mapView },
    modifier = modifier,
    update = { mv ->
      val activeMmsis = HashSet<String>(vessels.size)
      var needsInvalidate = false

      for (vessel in vessels) {
        val live = vessel.live ?: continue
        val mmsi = vessel.boat.mmsi
        activeMmsis.add(mmsi)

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
        )

        val existing = markerMap[mmsi]
        if (existing == null) {
          val drawable = iconCache.getOrPut(visualKey) {
            createTugMarkerDrawable(context, visualKey)
          }
          val marker = Marker(mv).apply {
            position = GeoPoint(live.lat, live.lon)
            title = vessel.boat.name
            setAnchor(0.18f, 0.5f)
            icon = drawable
            setOnMarkerClickListener { _, _ ->
              onSelectVessel(mmsi)
              true
            }
          }
          markerMap[mmsi] = marker
          markerKeyMap[mmsi] = visualKey
          mv.overlays.add(marker)
          needsInvalidate = true
        } else {
          val curPos = existing.position
          if (curPos.latitude != live.lat || curPos.longitude != live.lon) {
            existing.position = GeoPoint(live.lat, live.lon)
            needsInvalidate = true
          }
          if (markerKeyMap[mmsi] != visualKey) {
            val drawable = iconCache.getOrPut(visualKey) {
              createTugMarkerDrawable(context, visualKey)
            }
            existing.icon = drawable
            markerKeyMap[mmsi] = visualKey
            needsInvalidate = true
          }
        }
      }

      // Remove markers for filtered-out or removed vessels
      val toRemove = markerMap.keys.filter { it !in activeMmsis }
      if (toRemove.isNotEmpty()) {
        for (mmsi in toRemove) {
          markerMap.remove(mmsi)?.let { mv.overlays.remove(it) }
          markerKeyMap.remove(mmsi)
        }
        needsInvalidate = true
      }

      if (needsInvalidate) {
        mv.invalidate()
      }
    },
  )
}

private fun createTugMarkerDrawable(
  context: Context,
  key: MarkerVisualKey,
): BitmapDrawable {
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

  val totalW = (iconSize + gap + pillWidth + 4 * density).toInt()
  val totalH = maxOf(iconSize, pillHeight.toInt() + (4 * density).toInt())

  val bitmap = Bitmap.createBitmap(totalW, totalH, Bitmap.Config.ARGB_8888)
  val canvas = Canvas(bitmap)
  val cx = iconSize / 2f
  val cy = totalH / 2f

  val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.FILL
    color = when {
      key.isCached -> Color.parseColor("#64748B") // slate-gray for last-known (awaiting fresh ping)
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

  // Name pill
  val pillLeft = iconSize + gap
  val pillTop = cy - pillHeight / 2f
  val pillRect = RectF(pillLeft, pillTop, pillLeft + pillWidth, pillTop + pillHeight)
  val pillBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = if (key.isSelected) Color.parseColor("#0284C7") else Color.argb(228, 11, 18, 32)
  }
  val pillBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.STROKE
    strokeWidth = (if (key.isSelected) 1.5f else 1f) * density
    color = if (key.isSelected) Color.WHITE else Color.argb(130, 148, 163, 184)
  }
  canvas.drawRoundRect(pillRect, 6 * density, 6 * density, pillBg)
  canvas.drawRoundRect(pillRect, 6 * density, 6 * density, pillBorder)

  val textY = cy - (textPaint.descent() + textPaint.ascent()) / 2f
  canvas.drawText(key.name, pillLeft + padH, textY, textPaint)

  return BitmapDrawable(context.resources, bitmap)
}
