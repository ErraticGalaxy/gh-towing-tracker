package com.ghtowing.tracker.ui

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.location.Location
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ghtowing.tracker.BuildConfig
import com.ghtowing.tracker.MainActivity
import com.ghtowing.tracker.R
import com.ghtowing.tracker.data.AppUpdater
import com.ghtowing.tracker.data.ConnectionMode
import com.ghtowing.tracker.data.ConnectionState
import com.ghtowing.tracker.data.FleetRepository
import com.ghtowing.tracker.data.MaintStatus
import com.ghtowing.tracker.data.MapTileStyle
import com.ghtowing.tracker.data.UpdateInfo
import com.ghtowing.tracker.data.UpdateUiState
import com.ghtowing.tracker.data.VesselState
import com.ghtowing.tracker.data.VesselStatusCategory
import com.ghtowing.tracker.ui.theme.AppThemeMode
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class StatusFilter(val label: String) {
  ALL("All"),
  MOORED("Moored"),
  UNDERWAY("Underway"),
  NEEDS_WORK("Needs Work"),
  OFFLINE("No Signal"),
}

enum class DistanceUnit(val key: String, val label: String, val shortUnit: String) {
  MILES("mi", "Miles (mi)", "mi"),
  NAUTICAL_MILES("nm", "Nautical (nm)", "nm");

  companion object {
    fun fromKey(key: String?): DistanceUnit = entries.firstOrNull { it.key == key } ?: MILES
  }
}

enum class NavApp(val key: String, val label: String) {
  GOOGLE_MAPS("gmaps", "Google Maps"),
  WAZE("waze", "Waze");

  companion object {
    fun fromKey(key: String?): NavApp = entries.firstOrNull { it.key == key } ?: GOOGLE_MAPS
  }
}

data class QuickPort(val label: String, val lat: Double, val lon: Double, val zoom: Double)

object QuickPorts {
  val allOverview = QuickPort("All Ports", 29.45, -95.05, 9.5)

  val list = listOf(
    QuickPort("Houston", 29.732, -95.125, 11.5),
    QuickPort("Galveston", 29.318, -94.792, 12.8),
    QuickPort("Texas City", 29.372, -94.885, 13.0),
    QuickPort("Freeport", 28.940, -95.302, 12.8),
    QuickPort("Corpus", 27.822, -97.260, 11.2),
    QuickPort("Brownsville", 25.952, -97.400, 12.8),
  )

  val homePortChoices = listOf(allOverview) + list

  fun findByLabel(label: String?): QuickPort =
    homePortChoices.firstOrNull { it.label == label } ?: allOverview
}

class TrackerViewModel(application: Application) : AndroidViewModel(application) {
  private val prefs = application.getSharedPreferences("gh_tracker_prefs", Context.MODE_PRIVATE)
  private val repository = FleetRepository(application)
  private val updater = AppUpdater(application)

  val vessels: StateFlow<List<VesselState>> = repository.vessels
  val connection: StateFlow<ConnectionState> = repository.connection
  val isPreconfigured: Boolean = BuildConfig.AISSTREAM_API_KEY.isNotBlank()
  val appVersionName: String = BuildConfig.VERSION_NAME

  private val _themeMode = MutableStateFlow(
    AppThemeMode.fromKey(prefs.getString(KEY_THEME, AppThemeMode.BLACK.key))
  )
  val themeMode: StateFlow<AppThemeMode> = _themeMode.asStateFlow()

  private val _defaultHomePort = MutableStateFlow(
    prefs.getString(KEY_HOME_PORT, QuickPorts.allOverview.label) ?: QuickPorts.allOverview.label
  )
  val defaultHomePort: StateFlow<String> = _defaultHomePort.asStateFlow()

  private val _keepScreenAwake = MutableStateFlow(prefs.getBoolean(KEY_KEEP_AWAKE, false))
  val keepScreenAwake: StateFlow<Boolean> = _keepScreenAwake.asStateFlow()

  private val _hapticFeedbackEnabled = MutableStateFlow(prefs.getBoolean(KEY_HAPTICS, true))
  val hapticFeedbackEnabled: StateFlow<Boolean> = _hapticFeedbackEnabled.asStateFlow()

  private val _showMapLabels = MutableStateFlow(prefs.getBoolean(KEY_SHOW_LABELS, true))
  val showMapLabels: StateFlow<Boolean> = _showMapLabels.asStateFlow()

  private val _defaultMapStyle = MutableStateFlow(
    if (prefs.getString(KEY_DEFAULT_MAP_STYLE, "street") == "satellite") MapTileStyle.SATELLITE
    else MapTileStyle.STREET
  )
  val defaultMapStyle: StateFlow<MapTileStyle> = _defaultMapStyle.asStateFlow()

  private val _distanceUnit = MutableStateFlow(
    DistanceUnit.fromKey(prefs.getString(KEY_DISTANCE_UNIT, DistanceUnit.MILES.key))
  )
  val distanceUnit: StateFlow<DistanceUnit> = _distanceUnit.asStateFlow()

  private val _navApp = MutableStateFlow(
    NavApp.fromKey(prefs.getString(KEY_NAV_APP, NavApp.GOOGLE_MAPS.key))
  )
  val navApp: StateFlow<NavApp> = _navApp.asStateFlow()

  private val _pinnedMmsis = MutableStateFlow<Set<String>>(
    prefs.getStringSet(KEY_PINNED_MMSIS, emptySet())?.toSet() ?: emptySet()
  )
  val pinnedMmsis: StateFlow<Set<String>> = _pinnedMmsis.asStateFlow()

  private val _watchedMmsis = MutableStateFlow<Set<String>>(
    prefs.getStringSet(KEY_WATCHED_MMSIS, emptySet())?.toSet() ?: emptySet()
  )
  val watchedMmsis: StateFlow<Set<String>> = _watchedMmsis.asStateFlow()

  private val prevCategories = mutableMapOf<String, VesselStatusCategory>()

  private val _updateState = MutableStateFlow<UpdateUiState>(UpdateUiState.Idle)
  val updateState: StateFlow<UpdateUiState> = _updateState.asStateFlow()
  private var lastUpdateCheckMs: Long = 0L

  private val _searchQuery = MutableStateFlow("")
  val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

  private val _statusFilter = MutableStateFlow(StatusFilter.ALL)
  val statusFilter: StateFlow<StatusFilter> = _statusFilter.asStateFlow()

  private val _portFilter = MutableStateFlow("All Texas Ports")
  val portFilter: StateFlow<String> = _portFilter.asStateFlow()

  private val _mapMooredOnly = MutableStateFlow(false)
  val mapMooredOnly: StateFlow<Boolean> = _mapMooredOnly.asStateFlow()

  private val _selectedMmsi = MutableStateFlow<String?>(null)
  val selectedMmsi: StateFlow<String?> = _selectedMmsi.asStateFlow()

  private val _mapStyle = MutableStateFlow(_defaultMapStyle.value)
  val mapStyle: StateFlow<MapTileStyle> = _mapStyle.asStateFlow()

  private val _cameraMove = MutableStateFlow<CameraMove?>(null)
  val cameraMove: StateFlow<CameraMove?> = _cameraMove.asStateFlow()

  private val _fitBoundsTrigger = MutableStateFlow(0)
  val fitBoundsTrigger: StateFlow<Int> = _fitBoundsTrigger.asStateFlow()

  private val _resetNorthTrigger = MutableStateFlow(0)
  val resetNorthTrigger: StateFlow<Int> = _resetNorthTrigger.asStateFlow()

  private val _mapBearing = MutableStateFlow(0f)
  val mapBearing: StateFlow<Float> = _mapBearing.asStateFlow()

  private val _userLocation = MutableStateFlow<Pair<Double, Double>?>(null)
  val userLocation: StateFlow<Pair<Double, Double>?> = _userLocation.asStateFlow()

  private val _sortByNearest = MutableStateFlow(false)
  val sortByNearest: StateFlow<Boolean> = _sortByNearest.asStateFlow()

  private val _isRefreshing = MutableStateFlow(false)
  val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

  init {
    ensureNotificationChannel()
    if (updater.getUpdateUrl().isNotBlank()) {
      checkForUpdates(silentIfUpToDate = true, retryOnce = true)
    }
    // Watch for watched boats transitioning from UNDERWAY -> MOORED
    viewModelScope.launch {
      vessels.collect { list ->
        val watched = _watchedMmsis.value
        for (v in list) {
          val mmsi = v.boat.mmsi
          val prev = prevCategories[mmsi]
          val cur = v.category
          if (mmsi in watched && prev == VesselStatusCategory.UNDERWAY && cur == VesselStatusCategory.MOORED) {
            fireMooredNotification(v)
            toggleWatchBoat(mmsi)
          }
          prevCategories[mmsi] = cur
        }
      }
    }
  }

  private fun ensureNotificationChannel() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val nm = getApplication<Application>().getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
      val channel = NotificationChannel(
        CHANNEL_MOORED,
        "Tugboat Moored Alerts",
        NotificationManager.IMPORTANCE_HIGH,
      ).apply {
        description = "Alerts when a watched G&H tugboat ties up at a dock"
      }
      nm?.createNotificationChannel(channel)
    }
  }

  private fun fireMooredNotification(vessel: VesselState) {
    runCatching {
      val app = getApplication<Application>()
      val nm = app.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
      val loc = vessel.live?.displayLocation ?: vessel.boat.homePort
      val openIntent = Intent(app, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
      }
      val pi = PendingIntent.getActivity(
        app,
        vessel.boat.mmsi.hashCode(),
        openIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )
      val notif = NotificationCompat.Builder(app, CHANNEL_MOORED)
        .setSmallIcon(R.mipmap.ic_launcher)
        .setContentTitle("${vessel.boat.name} just moored!")
        .setContentText("Tied up at $loc — tap to open & get directions.")
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setAutoCancel(true)
        .setContentIntent(pi)
        .build()
      nm.notify(vessel.boat.mmsi.hashCode(), notif)
    }
  }

  fun initialHomePort(): QuickPort = QuickPorts.findByLabel(_defaultHomePort.value)

  fun setThemeMode(mode: AppThemeMode) {
    _themeMode.value = mode
    prefs.edit().putString(KEY_THEME, mode.key).apply()
  }

  fun setDefaultHomePort(portLabel: String) {
    _defaultHomePort.value = portLabel
    prefs.edit().putString(KEY_HOME_PORT, portLabel).apply()
    val port = QuickPorts.findByLabel(portLabel)
    _cameraMove.value = CameraMove(port.lat, port.lon, port.zoom)
  }

  fun setKeepScreenAwake(enabled: Boolean) {
    _keepScreenAwake.value = enabled
    prefs.edit().putBoolean(KEY_KEEP_AWAKE, enabled).apply()
  }

  fun setHapticFeedbackEnabled(enabled: Boolean) {
    _hapticFeedbackEnabled.value = enabled
    prefs.edit().putBoolean(KEY_HAPTICS, enabled).apply()
  }

  fun setShowMapLabels(show: Boolean) {
    _showMapLabels.value = show
    prefs.edit().putBoolean(KEY_SHOW_LABELS, show).apply()
  }

  fun setDefaultMapStyle(style: MapTileStyle) {
    _defaultMapStyle.value = style
    _mapStyle.value = style
    prefs.edit().putString(KEY_DEFAULT_MAP_STYLE, if (style == MapTileStyle.SATELLITE) "satellite" else "street").apply()
  }

  fun setDistanceUnit(unit: DistanceUnit) {
    _distanceUnit.value = unit
    prefs.edit().putString(KEY_DISTANCE_UNIT, unit.key).apply()
  }

  fun setNavApp(app: NavApp) {
    _navApp.value = app
    prefs.edit().putString(KEY_NAV_APP, app.key).apply()
  }

  fun togglePinBoat(mmsi: String) {
    val next = _pinnedMmsis.value.toMutableSet()
    if (!next.add(mmsi)) next.remove(mmsi)
    _pinnedMmsis.value = next
    prefs.edit().putStringSet(KEY_PINNED_MMSIS, next).apply()
  }

  fun toggleWatchBoat(mmsi: String) {
    val next = _watchedMmsis.value.toMutableSet()
    if (!next.add(mmsi)) next.remove(mmsi)
    _watchedMmsis.value = next
    prefs.edit().putStringSet(KEY_WATCHED_MMSIS, next).apply()
  }

  fun updateMaintenanceStatus(mmsi: String, status: MaintStatus) {
    repository.updateMaintenanceStatus(mmsi, status)
  }

  fun onAppResumed() {
    val now = System.currentTimeMillis()
    val current = _updateState.value
    if (current is UpdateUiState.Downloading || current is UpdateUiState.Checking) return
    if (now - lastUpdateCheckMs < 30_000L) return
    if (updater.getUpdateUrl().isNotBlank()) {
      checkForUpdates(silentIfUpToDate = true, retryOnce = false)
    }
  }

  fun checkForUpdates(silentIfUpToDate: Boolean = false, retryOnce: Boolean = false) {
    lastUpdateCheckMs = System.currentTimeMillis()
    viewModelScope.launch {
      if (!silentIfUpToDate) {
        _updateState.value = UpdateUiState.Checking
      }
      var result = updater.checkForUpdate()
      if (result.isFailure && retryOnce) {
        delay(2500)
        result = updater.checkForUpdate()
      }
      _updateState.value = result.fold(
        onSuccess = { info ->
          when {
            info != null -> UpdateUiState.Available(info)
            silentIfUpToDate -> UpdateUiState.Idle
            else -> UpdateUiState.UpToDate("You're on the latest version (v$appVersionName).")
          }
        },
        onFailure = { err ->
          if (silentIfUpToDate) UpdateUiState.Idle
          else UpdateUiState.Error(err.message ?: "Update check failed.")
        },
      )
    }
  }

  fun installUpdate(info: UpdateInfo) {
    viewModelScope.launch {
      _updateState.value = UpdateUiState.Downloading(info, 0f)
      val result = updater.downloadAndInstall(info) { progress ->
        _updateState.value = UpdateUiState.Downloading(info, progress)
      }
      if (result.isFailure) {
        _updateState.value = UpdateUiState.Error(
          result.exceptionOrNull()?.message ?: "Failed to download update."
        )
      } else {
        _updateState.value = UpdateUiState.Available(info)
      }
    }
  }

  fun dismissUpdateBanner() {
    _updateState.value = UpdateUiState.Idle
  }

  fun setSearchQuery(q: String) {
    _searchQuery.value = q
  }

  fun setStatusFilter(filter: StatusFilter) {
    _statusFilter.value = filter
  }

  fun setPortFilter(port: String) {
    _portFilter.value = port
  }

  fun toggleMapMooredOnly() {
    _mapMooredOnly.value = !_mapMooredOnly.value
  }

  fun jumpToPort(port: QuickPort) {
    _cameraMove.value = CameraMove(port.lat, port.lon, port.zoom)
  }

  fun selectVessel(mmsi: String?, panToVessel: Boolean = false) {
    _selectedMmsi.value = mmsi
    if (panToVessel && mmsi != null) {
      val v = vessels.value.find { it.boat.mmsi == mmsi }
      v?.live?.let {
        _cameraMove.value = CameraMove(it.lat, it.lon, 15.0)
      }
    }
  }

  fun clearCameraMove() {
    _cameraMove.value = null
  }

  fun triggerFitFleet() {
    _fitBoundsTrigger.value += 1
  }

  fun triggerResetNorth() {
    _resetNorthTrigger.value += 1
  }

  fun setMapBearing(bearing: Float) {
    _mapBearing.value = bearing
  }

  fun setUserLocation(lat: Double, lon: Double) {
    _userLocation.value = lat to lon
  }

  fun centerOnUser() {
    val loc = _userLocation.value ?: return
    _cameraMove.value = CameraMove(loc.first, loc.second, 13.5)
  }

  fun setMapStyle(style: MapTileStyle) {
    _mapStyle.value = style
  }

  fun addBoat(name: String, mmsi: String, vesselClass: String, homePort: String): String? =
    repository.addBoat(name, mmsi, vesselClass, homePort)

  fun updateNote(mmsi: String, note: String) {
    repository.updateNote(mmsi, note)
  }

  fun toggleSortByNearest() {
    _sortByNearest.value = !_sortByNearest.value
  }

  fun refreshFleet() {
    viewModelScope.launch {
      _isRefreshing.value = true
      repository.refreshNow()
      delay(350)
      _isRefreshing.value = false
    }
  }

  fun filteredVessels(list: List<VesselState>): List<VesselState> {
    val q = _searchQuery.value.trim().lowercase()
    val status = _statusFilter.value
    val port = _portFilter.value
    val pinned = _pinnedMmsis.value
    val nearest = _sortByNearest.value
    val uLoc = _userLocation.value

    val filtered = list.filter { v ->
      val matchesStatus = when (status) {
        StatusFilter.ALL -> true
        StatusFilter.MOORED -> v.category == VesselStatusCategory.MOORED
        StatusFilter.UNDERWAY -> v.category == VesselStatusCategory.UNDERWAY
        StatusFilter.NEEDS_WORK -> MaintStatus.fromCode(v.boat.maintStatus) != MaintStatus.CLEAR
        StatusFilter.OFFLINE -> v.category == VesselStatusCategory.OFFLINE
      }
      val vesselPort = v.live?.portZone ?: v.boat.homePort
      val vesselDock = v.live?.displayLocation ?: vesselPort
      val matchesPort = port == "All Texas Ports" || vesselPort == port
      val matchesQuery = q.isEmpty() ||
        v.boat.name.lowercase().contains(q) ||
        v.boat.mmsi.contains(q) ||
        v.boat.vesselClass.lowercase().contains(q) ||
        vesselPort.lowercase().contains(q) ||
        vesselDock.lowercase().contains(q) ||
        v.boat.note.lowercase().contains(q)

      matchesStatus && matchesPort && matchesQuery
    }

    return if (nearest && uLoc != null) {
      filtered.sortedWith(
        compareBy<VesselState> { if (it.boat.mmsi in pinned) 0 else 1 }
          .thenBy { v ->
            val l = v.live ?: return@thenBy Float.MAX_VALUE
            val res = FloatArray(1)
            Location.distanceBetween(uLoc.first, uLoc.second, l.lat, l.lon, res)
            res[0]
          }
          .thenBy { it.boat.name }
      )
    } else {
      filtered.sortedWith(
        compareBy<VesselState> { if (it.boat.mmsi in pinned) 0 else 1 }
          .thenBy {
            when (it.category) {
              VesselStatusCategory.MOORED -> 0
              VesselStatusCategory.UNDERWAY -> 1
              VesselStatusCategory.OFFLINE -> 2
            }
          }
          .thenBy { it.boat.name }
      )
    }
  }

  override fun onCleared() {
    super.onCleared()
    repository.shutdown()
  }

  companion object {
    private const val KEY_THEME = "app_theme_mode"
    private const val KEY_HOME_PORT = "default_home_port"
    private const val KEY_KEEP_AWAKE = "keep_screen_awake"
    private const val KEY_HAPTICS = "haptic_feedback_enabled"
    private const val KEY_SHOW_LABELS = "show_map_labels"
    private const val KEY_DEFAULT_MAP_STYLE = "default_map_style"
    private const val KEY_DISTANCE_UNIT = "distance_unit"
    private const val KEY_NAV_APP = "nav_app"
    private const val KEY_PINNED_MMSIS = "pinned_mmsis"
    private const val KEY_WATCHED_MMSIS = "watched_mmsis"
    private const val CHANNEL_MOORED = "gh_moored_alerts"
  }
}
