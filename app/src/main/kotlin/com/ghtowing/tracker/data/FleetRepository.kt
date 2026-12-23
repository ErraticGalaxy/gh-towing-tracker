package com.ghtowing.tracker.data

import android.content.Context
import com.ghtowing.tracker.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

@Serializable
private data class RelayVesselDto(
  val boat: TugBoat,
  val live: LivePosition? = null,
)

@Serializable
private data class RelayConnectionDto(
  val status: String = "connecting",
  val message: String = "",
)

@Serializable
private data class RelayStateDto(
  val connection: RelayConnectionDto = RelayConnectionDto(),
  val vessels: List<RelayVesselDto> = emptyList(),
)

class FleetRepository(context: Context) {
  private val appContext = context.applicationContext
  private val prefs = appContext.getSharedPreferences("gh_tracker_prefs", Context.MODE_PRIVATE)
  private val fleetFile = File(appContext.filesDir, "gh_fleet.json")
  private val positionsFile = File(appContext.filesDir, "gh_last_positions.json")
  private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  private val okHttp = OkHttpClient.Builder()
    .pingInterval(25, TimeUnit.SECONDS)
    .readTimeout(0, TimeUnit.MILLISECONDS)
    .build()

  private var fleetList: MutableList<TugBoat> = loadAndMigrateFleet().toMutableList()
  private val telemetry = ConcurrentHashMap<String, LivePosition>()

  private val _vessels = MutableStateFlow<List<VesselState>>(emptyList())
  val vessels: StateFlow<List<VesselState>> = _vessels.asStateFlow()

  private val _connection = MutableStateFlow(ConnectionState())
  val connection: StateFlow<ConnectionState> = _connection.asStateFlow()

  private val relayUrl: String = BuildConfig.RELAY_URL.trim().trimEnd('/')
  private val bakedApiKey: String = BuildConfig.AISSTREAM_API_KEY.trim()
  private var apiKey: String = bakedApiKey.ifBlank { prefs.getString(KEY_API_KEY, "") ?: "" }
  private var mode: ConnectionMode =
    if (relayUrl.isNotBlank() || apiKey.isNotBlank()) ConnectionMode.LIVE else ConnectionMode.DEMO

  private var webSocket: WebSocket? = null
  private var reconnectJob: Job? = null
  private var relayJob: Job? = null
  private var demoJob: Job? = null
  private var savePositionsJob: Job? = null

  init {
    loadCachedPositions()
    emitVessels()
    when {
      relayUrl.isNotBlank() -> startRelayPolling()
      mode == ConnectionMode.LIVE -> startLiveAis()
      else -> startDemoMode()
    }
  }

  fun getSavedApiKey(): String = apiKey

  fun updateSettings(newApiKey: String?, targetMode: ConnectionMode): String? {
    if (newApiKey != null) {
      apiKey = newApiKey.trim()
      prefs.edit().putString(KEY_API_KEY, apiKey).apply()
    }
    if (targetMode == ConnectionMode.LIVE && apiKey.isBlank()) {
      return "Please enter your free Open Waters API key (openwaters.io) to connect Live AIS."
    }
    mode = targetMode
    prefs.edit().putString(KEY_MODE, if (mode == ConnectionMode.LIVE) "live" else "demo").apply()

    if (mode == ConnectionMode.LIVE) {
      startLiveAis()
    } else {
      startDemoMode()
    }
    return null
  }

  fun addBoat(name: String, mmsi: String, vesselClass: String, homePort: String): String? {
    val cleanName = name.trim()
    val cleanMmsi = mmsi.filter { it.isDigit() }
    if (cleanName.isBlank() || cleanMmsi.length != 9) {
      return "Boat name and a 9-digit MMSI are required."
    }
    if (fleetList.any { it.mmsi == cleanMmsi }) {
      return "MMSI $cleanMmsi is already in your fleet."
    }
    fleetList.add(
      TugBoat(
        name = cleanName,
        mmsi = cleanMmsi,
        vesselClass = vesselClass.trim().ifBlank { "Harbor Tug" },
        homePort = homePort,
      )
    )
    saveFleet()
    if (relayUrl.isNotBlank()) {
      scope.launch {
        runCatching {
          val payload = buildJsonObject {
            put("name", JsonPrimitive(cleanName))
            put("mmsi", JsonPrimitive(cleanMmsi))
            put("vesselClass", JsonPrimitive(vesselClass.trim().ifBlank { "Harbor Tug" }))
            put("homePort", JsonPrimitive(homePort))
          }.toString()
          val req = Request.Builder()
            .url("$relayUrl/api/fleet")
            .post(payload.toRequestBody("application/json".toMediaType()))
            .build()
          okHttp.newCall(req).execute().close()
        }
      }
    } else if (mode == ConnectionMode.LIVE) {
      startLiveAis()
    } else {
      seedDemoPositions()
    }
    emitVessels()
    return null
  }

  fun updateNote(mmsi: String, note: String) {
    val idx = fleetList.indexOfFirst { it.mmsi == mmsi }
    if (idx == -1) return
    val trimmed = note.trim()
    fleetList[idx] = fleetList[idx].copy(note = trimmed)
    saveFleet()
    emitVessels()
    if (relayUrl.isNotBlank()) {
      scope.launch {
        runCatching {
          val payload = buildJsonObject { put("note", JsonPrimitive(trimmed)) }.toString()
          val req = Request.Builder()
            .url("$relayUrl/api/fleet/$mmsi/note")
            .put(payload.toRequestBody("application/json".toMediaType()))
            .build()
          okHttp.newCall(req).execute().close()
        }
      }
    }
  }

  fun updateMaintenanceStatus(mmsi: String, status: MaintStatus) {
    val idx = fleetList.indexOfFirst { it.mmsi == mmsi }
    if (idx == -1) return
    fleetList[idx] = fleetList[idx].copy(
      maintStatus = status.code,
      maintUpdatedMs = System.currentTimeMillis(),
    )
    saveFleet()
    emitVessels()
    if (relayUrl.isNotBlank()) {
      scope.launch {
        runCatching {
          val payload = buildJsonObject { put("maintStatus", JsonPrimitive(status.code)) }.toString()
          val req = Request.Builder()
            .url("$relayUrl/api/fleet/$mmsi/note")
            .put(payload.toRequestBody("application/json".toMediaType()))
            .build()
          okHttp.newCall(req).execute().close()
        }
      }
    }
  }

  fun removeBoat(mmsi: String) {
    fleetList.removeAll { it.mmsi == mmsi }
    telemetry.remove(mmsi)
    saveFleet()
    scheduleSavePositions()
    if (mode == ConnectionMode.LIVE) {
      startLiveAis()
    }
    emitVessels()
  }

  private fun emitVessels() {
    _vessels.value = fleetList.map { boat ->
      VesselState(boat = boat, live = telemetry[boat.mmsi])
    }
  }

  /**
   * Loads saved fleet and automatically migrates when DefaultGhFleet.CATALOG_VERSION increments:
   * - Updates corrected MMSIs for existing boat names
   * - Adds newly discovered G&H tugs
   * - Preserves user maintenance notes and any custom boats added manually
   */
  private fun loadAndMigrateFleet(): List<TugBoat> {
    val savedVersion = prefs.getInt(KEY_CATALOG_VERSION, 0)
    val existing: List<TugBoat> = if (fleetFile.exists()) {
      runCatching { json.decodeFromString<List<TugBoat>>(fleetFile.readText()) }.getOrNull()
        ?: DefaultGhFleet.vessels
    } else {
      prefs.edit().putInt(KEY_CATALOG_VERSION, DefaultGhFleet.CATALOG_VERSION).apply()
      return DefaultGhFleet.vessels
    }

    if (savedVersion >= DefaultGhFleet.CATALOG_VERSION) {
      return existing
    }

    val notesByName = existing.associate { it.name.lowercase() to it.note }
    val defaultNames = DefaultGhFleet.vessels.map { it.name.lowercase() }.toSet()
    val merged = DefaultGhFleet.vessels.map { def ->
      def.copy(note = notesByName[def.name.lowercase()] ?: def.note)
    }.toMutableList()

    // Keep any custom boats the user manually added
    val mergedMmsis = merged.map { it.mmsi }.toMutableSet()
    for (boat in existing) {
      if (boat.name.lowercase() !in defaultNames && boat.mmsi !in mergedMmsis) {
        merged.add(boat)
        mergedMmsis.add(boat.mmsi)
      }
    }

    prefs.edit().putInt(KEY_CATALOG_VERSION, DefaultGhFleet.CATALOG_VERSION).apply()
    runCatching { fleetFile.writeText(json.encodeToString(merged)) }
    return merged
  }

  private fun saveFleet() {
    runCatching {
      fleetFile.writeText(json.encodeToString(fleetList))
    }
  }

  private fun loadCachedPositions() {
    if (!positionsFile.exists()) return
    runCatching {
      val saved = json.decodeFromString<Map<String, LivePosition>>(positionsFile.readText())
      for ((mmsi, pos) in saved) {
        if (pos.source == "live") {
          telemetry[mmsi] = pos.copy(isCached = true)
        }
      }
    }
  }

  private fun scheduleSavePositions() {
    savePositionsJob?.cancel()
    savePositionsJob = scope.launch {
      delay(2500)
      runCatching {
        val snapshot = telemetry.entries
          .filter { it.value.source == "live" }
          .associate { it.key to it.value }
        positionsFile.writeText(json.encodeToString(snapshot))
      }
    }
  }

  // ============================================================================
  // 24/7 Cloud Relay Client (instant load on open, shared notes, unlimited crew)
  // ============================================================================
  suspend fun refreshNow() {
    if (relayUrl.isBlank()) return
    val result = runCatching {
      val req = Request.Builder().url("$relayUrl/api/state").build()
      okHttp.newCall(req).execute().use { resp ->
        if (!resp.isSuccessful) error("Relay HTTP ${resp.code}")
        val body = resp.body?.string().orEmpty()
        json.decodeFromString<RelayStateDto>(body)
      }
    }
    result.onSuccess { state ->
      if (state.vessels.isNotEmpty()) {
        fleetList = state.vessels.map { it.boat }.toMutableList()
        for (v in state.vessels) {
          val live = v.live
          if (live != null) telemetry[v.boat.mmsi] = live.copy(isCached = false)
        }
        emitVessels()
        scheduleSavePositions()
      }
      _connection.value = ConnectionState(
        mode = ConnectionMode.LIVE,
        health = if (state.connection.status == "connected") ConnectionHealth.CONNECTED else ConnectionHealth.CONNECTING,
        message = state.connection.message.ifBlank { "24/7 Relay Live" },
        hasApiKey = true,
      )
    }
  }

  private fun stopRelayPolling() {
    relayJob?.cancel()
    relayJob = null
  }

  private fun startRelayPolling() {
    stopLiveAis()
    stopDemoMode()
    stopRelayPolling()

    _connection.value = ConnectionState(
      mode = ConnectionMode.LIVE,
      health = ConnectionHealth.CONNECTING,
      message = "Connecting to 24/7 G&H Relay...",
      hasApiKey = true,
    )

    relayJob = scope.launch {
      while (isActive) {
        val result = runCatching {
          val req = Request.Builder().url("$relayUrl/api/state").build()
          okHttp.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("Relay HTTP ${resp.code}")
            val body = resp.body?.string().orEmpty()
            json.decodeFromString<RelayStateDto>(body)
          }
        }

        result.fold(
          onSuccess = { state ->
            if (state.vessels.isNotEmpty()) {
              fleetList = state.vessels.map { it.boat }.toMutableList()
              for (v in state.vessels) {
                val live = v.live
                if (live != null) {
                  telemetry[v.boat.mmsi] = live.copy(isCached = false)
                }
              }
              emitVessels()
              scheduleSavePositions()
            }
            val health = when (state.connection.status) {
              "connected" -> ConnectionHealth.CONNECTED
              "error" -> ConnectionHealth.ERROR
              else -> ConnectionHealth.CONNECTING
            }
            _connection.value = ConnectionState(
              mode = ConnectionMode.LIVE,
              health = health,
              message = state.connection.message.ifBlank { "24/7 Relay Live" },
              hasApiKey = true,
            )
          },
          onFailure = { err ->
            _connection.value = ConnectionState(
              mode = ConnectionMode.LIVE,
              health = ConnectionHealth.ERROR,
              message = "Relay unreachable (${err.message ?: "network"}) — retrying...",
              hasApiKey = true,
            )
          },
        )
        delay(10_000)
      }
    }
  }

  // ============================================================================
  // Live Open Waters AIS WebSocket (direct from Android device — no server needed!)
  // ============================================================================
  private fun stopLiveAis() {
    reconnectJob?.cancel()
    reconnectJob = null
    webSocket?.close(1000, "Switching mode")
    webSocket = null
  }

  private fun startLiveAis() {
    stopDemoMode()
    stopLiveAis()

    val mmsis = fleetList.map { it.mmsi }.filter { it.length == 9 }.take(50)
    if (mmsis.isEmpty()) {
      _connection.value = ConnectionState(
        mode = ConnectionMode.LIVE,
        health = ConnectionHealth.ERROR,
        message = "No valid MMSI numbers in your fleet list.",
        hasApiKey = apiKey.isNotBlank(),
      )
      return
    }

    _connection.value = ConnectionState(
      mode = ConnectionMode.LIVE,
      health = ConnectionHealth.CONNECTING,
      message = "Connecting to Open Waters AIS for ${mmsis.size} G&H tugs...",
      hasApiKey = true,
    )

    val request = Request.Builder()
      .url("wss://ais.openwaters.io/v0/stream")
      .build()

    webSocket = okHttp.newWebSocket(
      request,
      object : WebSocketListener() {
        override fun onOpen(webSocket: WebSocket, response: Response) {
          val subPayload = buildJsonObject {
            put("APIKey", JsonPrimitive(apiKey))
            put(
              "BoundingBoxes",
              buildJsonArray {
                add(
                  buildJsonArray {
                    add(buildJsonArray { add(JsonPrimitive(25.2)); add(JsonPrimitive(-98.5)) })
                    add(buildJsonArray { add(JsonPrimitive(30.5)); add(JsonPrimitive(-93.0)) })
                  }
                )
              },
            )
            put(
              "FiltersShipMMSI",
              JsonArray(mmsis.map { JsonPrimitive(it) }),
            )
            put(
              "FilterMessageTypes",
              JsonArray(
                listOf(
                  JsonPrimitive("PositionReport"),
                  JsonPrimitive("StandardClassBPositionReport"),
                  JsonPrimitive("ExtendedClassBPositionReport"),
                )
              ),
            )
          }
          webSocket.send(subPayload.toString())
          _connection.value = ConnectionState(
            mode = ConnectionMode.LIVE,
            health = ConnectionHealth.CONNECTED,
            message = "Live AIS connected — listening for ${mmsis.size} G&H tugs",
            hasApiKey = true,
          )
        }

        override fun onMessage(webSocket: WebSocket, text: String) {
          parseAisMessage(text)
        }

        override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
          parseAisMessage(bytes.utf8())
        }

        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
          if (mode != ConnectionMode.LIVE) return
          _connection.value = ConnectionState(
            mode = ConnectionMode.LIVE,
            health = ConnectionHealth.ERROR,
            message = "AIS stream disconnected (${t.message ?: "network error"}) — retrying...",
            hasApiKey = true,
          )
          scheduleReconnect()
        }

        override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
          if (mode != ConnectionMode.LIVE) return
          _connection.value = ConnectionState(
            mode = ConnectionMode.LIVE,
            health = ConnectionHealth.CONNECTING,
            message = "AIS stream closed — reconnecting...",
            hasApiKey = true,
          )
          scheduleReconnect()
        }
      },
    )
  }

  private fun scheduleReconnect() {
    reconnectJob?.cancel()
    reconnectJob = scope.launch {
      delay(5000)
      if (mode == ConnectionMode.LIVE) {
        startLiveAis()
      }
    }
  }

  private fun parseAisMessage(raw: String) {
    runCatching {
      val root = json.parseToJsonElement(raw).jsonObject
      val errorMsg = root["error"]?.jsonPrimitive?.content
      if (errorMsg != null) {
        _connection.value = ConnectionState(
          mode = ConnectionMode.LIVE,
          health = ConnectionHealth.ERROR,
          message = "AIS error: $errorMsg",
          hasApiKey = true,
        )
        return
      }

      val meta = root["MetaData"]?.jsonObject ?: return
      val mmsi = meta["MMSI"]?.jsonPrimitive?.content?.trim() ?: return
      if (fleetList.none { it.mmsi == mmsi }) return

      val messageObj = root["Message"]?.jsonObject ?: return
      val report: JsonObject = messageObj["PositionReport"]?.jsonObject
        ?: messageObj["StandardClassBPositionReport"]?.jsonObject
        ?: messageObj["ExtendedClassBPositionReport"]?.jsonObject
        ?: return

      val lat = report["Latitude"]?.jsonPrimitive?.doubleOrNull
        ?: meta["latitude"]?.jsonPrimitive?.doubleOrNull ?: return
      val lon = report["Longitude"]?.jsonPrimitive?.doubleOrNull
        ?: meta["longitude"]?.jsonPrimitive?.doubleOrNull ?: return
      if (abs(lat) > 90.0 || abs(lon) > 180.0) return

      val sog = report["Sog"]?.jsonPrimitive?.doubleOrNull ?: 0.0
      val cog = report["Cog"]?.jsonPrimitive?.doubleOrNull?.roundToInt() ?: 0
      val rawHeading = report["TrueHeading"]?.jsonPrimitive?.intOrNull ?: 511
      val heading = if (rawHeading in 0..360) rawHeading else cog
      val navCode = report["NavigationalStatus"]?.jsonPrimitive?.intOrNull ?: 15
      val isStationary = sog < 0.5 || navCode == 5 || navCode == 1
      val now = System.currentTimeMillis()
      val prev = telemetry[mmsi]

      val navLabel = when (navCode) {
        0 -> "Underway (Engine)"
        1 -> "At Anchor"
        5 -> "Moored"
        else -> if (isStationary) "Moored / Stationary" else "Underway"
      }

      telemetry[mmsi] = LivePosition(
        lat = lat,
        lon = lon,
        sog = (sog * 10.0).roundToInt() / 10.0,
        cog = cog,
        heading = heading,
        navStatus = navLabel,
        isStationary = isStationary,
        stationarySinceMs = if (isStationary) prev?.stationarySinceMs ?: now else null,
        portZone = PortZones.detect(lat, lon),
        lastSeenMs = now,
        source = "live",
        isCached = false,
      )
      emitVessels()
      scheduleSavePositions()
    }
  }

  // ============================================================================
  // Demo Mode Simulation (fallback only if no API key)
  // ============================================================================
  private fun stopDemoMode() {
    demoJob?.cancel()
    demoJob = null
  }

  private fun startDemoMode() {
    stopLiveAis()
    stopDemoMode()
    seedDemoPositions()
    emitVessels()

    _connection.value = ConnectionState(
      mode = ConnectionMode.DEMO,
      health = ConnectionHealth.DEMO,
      message = "Demo Mode active.",
      hasApiKey = apiKey.isNotBlank(),
    )

    demoJob = scope.launch {
      while (isActive && mode == ConnectionMode.DEMO) {
        delay(5000)
        val now = System.currentTimeMillis()
        var changed = false
        for (boat in fleetList) {
          val cur = telemetry[boat.mmsi] ?: continue
          if (cur.isStationary) continue
          val rad = Math.toRadians(cur.heading.toDouble())
          val step = 0.00045
          val nextLat = cur.lat + cos(rad) * step
          val nextLon = cur.lon + sin(rad) * step
          val nextHeading = (cur.heading + if (Random.nextBoolean()) 2 else -2 + 360) % 360
          telemetry[boat.mmsi] = cur.copy(
            lat = nextLat,
            lon = nextLon,
            heading = nextHeading,
            cog = nextHeading,
            portZone = PortZones.detect(nextLat, nextLon),
            lastSeenMs = now,
          )
          changed = true
        }
        if (changed) emitVessels()
      }
    }
  }

  private fun seedDemoPositions() {
    telemetry.clear()
    val now = System.currentTimeMillis()
    val anchors = mapOf(
      "Houston Ship Channel" to listOf(29.7485 to -95.2652, 29.7308 to -95.1502, 29.6835 to -94.9855),
      "Galveston" to listOf(29.3138 to -94.8012, 29.3195 to -94.7824),
      "Texas City" to listOf(29.3735 to -94.8932),
      "Freeport" to listOf(28.9438 to -95.3082),
      "Corpus Christi" to listOf(27.8165 to -97.4025),
      "Brownsville" to listOf(25.9518 to -97.4015),
    )

    fleetList.forEachIndexed { idx, boat ->
      val spots = anchors[boat.homePort] ?: anchors.getValue("Houston Ship Channel")
      val (baseLat, baseLon) = spots[idx % spots.size]
      val lat = baseLat + ((idx % 5) - 2) * 0.0022
      val lon = baseLon + (((idx * 3) % 5) - 2) * 0.0028
      val isStationary = idx % 3 != 0
      val sog = if (isStationary) 0.0 else ((35 + (idx % 6) * 11) / 10.0)
      val heading = (idx * 47) % 360
      val stationaryMins = if (isStationary) 25L + ((idx * 37L) % 420L) else 0L

      telemetry[boat.mmsi] = LivePosition(
        lat = lat,
        lon = lon,
        sog = sog,
        cog = heading,
        heading = heading,
        navStatus = if (isStationary) "Moored" else "Underway (Engine)",
        isStationary = isStationary,
        stationarySinceMs = if (isStationary) now - stationaryMins * 60_000L else null,
        portZone = PortZones.detect(lat, lon),
        lastSeenMs = now - (idx % 4) * 15_000L,
        source = "demo",
        isCached = false,
      )
    }
  }

  fun shutdown() {
    stopRelayPolling()
    stopDemoMode()
    stopLiveAis()
  }

  companion object {
    private const val KEY_API_KEY = "aisstream_api_key"
    private const val KEY_MODE = "connection_mode"
    private const val KEY_CATALOG_VERSION = "fleet_catalog_version"
  }
}
