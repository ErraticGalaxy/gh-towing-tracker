package com.ghtowing.tracker.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ghtowing.tracker.BuildConfig
import com.ghtowing.tracker.data.AppUpdater
import com.ghtowing.tracker.data.ConnectionMode
import com.ghtowing.tracker.data.ConnectionState
import com.ghtowing.tracker.data.FleetRepository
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
  OFFLINE("No Signal"),
}

data class QuickPort(val label: String, val lat: Double, val lon: Double, val zoom: Double)

object QuickPorts {
  val list = listOf(
    QuickPort("Houston", 29.732, -95.125, 11.5),
    QuickPort("Galveston", 29.318, -94.792, 12.8),
    QuickPort("Texas City", 29.372, -94.885, 13.0),
    QuickPort("Freeport", 28.940, -95.302, 12.8),
    QuickPort("Corpus", 27.822, -97.260, 11.2),
    QuickPort("Brownsville", 25.952, -97.400, 12.8),
  )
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
    AppThemeMode.fromKey(prefs.getString("app_theme_mode", AppThemeMode.BLACK.key))
  )
  val themeMode: StateFlow<AppThemeMode> = _themeMode.asStateFlow()

  private val _updateState = MutableStateFlow<UpdateUiState>(UpdateUiState.Idle)
  val updateState: StateFlow<UpdateUiState> = _updateState.asStateFlow()
  private var lastUpdateCheckMs: Long = 0L

  init {
    if (updater.getUpdateUrl().isNotBlank()) {
      checkForUpdates(silentIfUpToDate = true, retryOnce = true)
    }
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

  fun setThemeMode(mode: AppThemeMode) {
    _themeMode.value = mode
    prefs.edit().putString("app_theme_mode", mode.key).apply()
  }

  fun getUpdateUrl(): String = updater.getUpdateUrl()

  fun saveUpdateUrl(url: String) {
    updater.saveUpdateUrl(url)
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

  private val _mapStyle = MutableStateFlow(MapTileStyle.STREET)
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

  fun getSavedApiKey(): String = repository.getSavedApiKey()

  fun saveSettings(apiKey: String?, mode: ConnectionMode): String? =
    repository.updateSettings(apiKey, mode)

  fun addBoat(name: String, mmsi: String, vesselClass: String, homePort: String): String? =
    repository.addBoat(name, mmsi, vesselClass, homePort)

  fun updateNote(mmsi: String, note: String) {
    repository.updateNote(mmsi, note)
  }

  fun removeBoat(mmsi: String) {
    if (_selectedMmsi.value == mmsi) _selectedMmsi.value = null
    repository.removeBoat(mmsi)
  }

  fun filteredVessels(list: List<VesselState>): List<VesselState> {
    val q = _searchQuery.value.trim().lowercase()
    val status = _statusFilter.value
    val port = _portFilter.value

    return list
      .filter { v ->
        val matchesStatus = when (status) {
          StatusFilter.ALL -> true
          StatusFilter.MOORED -> v.category == VesselStatusCategory.MOORED
          StatusFilter.UNDERWAY -> v.category == VesselStatusCategory.UNDERWAY
          StatusFilter.OFFLINE -> v.category == VesselStatusCategory.OFFLINE
        }
        val vesselPort = v.live?.portZone ?: v.boat.homePort
        val matchesPort = port == "All Texas Ports" || vesselPort == port
        val matchesQuery = q.isEmpty() ||
          v.boat.name.lowercase().contains(q) ||
          v.boat.mmsi.contains(q) ||
          v.boat.vesselClass.lowercase().contains(q) ||
          vesselPort.lowercase().contains(q) ||
          v.boat.note.lowercase().contains(q)

        matchesStatus && matchesPort && matchesQuery
      }
      .sortedWith(
        compareBy<VesselState> {
          when (it.category) {
            VesselStatusCategory.MOORED -> 0
            VesselStatusCategory.UNDERWAY -> 1
            VesselStatusCategory.OFFLINE -> 2
          }
        }.thenBy { it.boat.name }
      )
  }

  override fun onCleared() {
    super.onCleared()
    repository.shutdown()
  }
}
