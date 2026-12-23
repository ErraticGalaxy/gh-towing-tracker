package com.ghtowing.tracker.data

import kotlinx.serialization.Serializable
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

enum class MaintStatus(val code: String, val label: String) {
  CLEAR("CLEAR", "Clear"),
  NEEDS_SERVICE("NEEDS_SERVICE", "Needs Service"),
  WAITING_PARTS("WAITING_PARTS", "Waiting Parts"),
  IN_PROGRESS("IN_PROGRESS", "In Progress");

  companion object {
    fun fromCode(code: String?): MaintStatus = entries.firstOrNull { it.code == code } ?: CLEAR
  }
}

@Serializable
data class TrailPoint(
  val lat: Double,
  val lon: Double,
  val ts: Long = 0L,
)

@Serializable
data class TugBoat(
  val name: String,
  val mmsi: String,
  val imo: String = "",
  val vesselClass: String = "Harbor Tug",
  val owner: String = "G&H Towing",
  val homePort: String = "Houston Ship Channel",
  val note: String = "",
  val maintStatus: String = "CLEAR",
  val maintUpdatedMs: Long = 0L,
)

@Serializable
data class LivePosition(
  val lat: Double,
  val lon: Double,
  val sog: Double,
  val cog: Int,
  val heading: Int,
  val navStatus: String,
  val isStationary: Boolean,
  val stationarySinceMs: Long?,
  val portZone: String,
  val dockZone: String = "",
  val trail: List<TrailPoint> = emptyList(),
  val lastSeenMs: Long,
  val source: String, // "live" or "demo"
  val isCached: Boolean = false, // true = loaded from last-known disk cache, waiting for fresh ping
) {
  val displayLocation: String
    get() = dockZone.ifBlank { portZone }
}

enum class VesselStatusCategory {
  MOORED,
  UNDERWAY,
  OFFLINE,
}

data class VesselState(
  val boat: TugBoat,
  val live: LivePosition? = null,
) {
  val category: VesselStatusCategory
    get() = when {
      live == null -> VesselStatusCategory.OFFLINE
      live.isStationary -> VesselStatusCategory.MOORED
      else -> VesselStatusCategory.UNDERWAY
    }

  val isFreshThisSession: Boolean
    get() = live != null && !live.isCached
}

enum class ConnectionMode {
  DEMO,
  LIVE,
}

enum class ConnectionHealth {
  DEMO,
  CONNECTING,
  CONNECTED,
  ERROR,
}

data class ConnectionState(
  val mode: ConnectionMode = ConnectionMode.DEMO,
  val health: ConnectionHealth = ConnectionHealth.DEMO,
  val message: String = "Connecting to live AIS...",
  val hasApiKey: Boolean = false,
)

enum class MapTileStyle(val label: String) {
  SATELLITE("Satellite"),
  STREET("Street"),
}

object PortZones {
  data class Zone(val name: String, val lat: Double, val lon: Double, val radiusKm: Double)

  val allNames = listOf(
    "All Texas Ports",
    "Houston Ship Channel",
    "Galveston",
    "Texas City",
    "Freeport",
    "Corpus Christi",
    "Brownsville",
    "Sabine / Port Arthur",
    "Gulf Coast / Offshore",
  )

  private val zones = listOf(
    Zone("Houston Ship Channel", 29.732, -95.085, 32.0),
    Zone("Texas City", 29.373, -94.892, 12.0),
    Zone("Galveston", 29.312, -94.795, 13.0),
    Zone("Freeport", 28.942, -95.302, 18.0),
    Zone("Corpus Christi", 27.815, -97.385, 28.0),
    Zone("Brownsville", 25.952, -97.395, 25.0),
    Zone("Sabine / Port Arthur", 29.855, -93.925, 25.0),
  )

  fun detect(lat: Double, lon: Double): String {
    var best: String? = null
    var minDist = Double.MAX_VALUE
    for (z in zones) {
      val d = haversineKm(lat, lon, z.lat, z.lon)
      if (d <= z.radiusKm && d < minDist) {
        minDist = d
        best = z.name
      }
    }
    return best ?: "Gulf Coast / Offshore"
  }

  private fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    val r = 6371.0
    val dLat = Math.toRadians(lat2 - lat1)
    val dLon = Math.toRadians(lon2 - lon1)
    val a = sin(dLat / 2).pow(2) +
      cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
    return r * 2 * atan2(sqrt(a), sqrt(1 - a))
  }
}

object DefaultGhFleet {
  const val CATALOG_VERSION = 2

  // 38 verified G&H Towing / Bay-Houston / Suderman & Young tugboats (within 50 MMSI limit)
  val vessels: List<TugBoat> = listOf(
    // Z-Tech 30-75
    TugBoat("Thor", "367300350", "9350551", "Z-Tech 30-75", "Suderman & Young", "Houston Ship Channel"),
    TugBoat("Wesley A", "367325130", "9097628", "Z-Tech 30-75", "Bay-Houston Towing", "Houston Ship Channel"),
    TugBoat("Evelena", "367378960", "9424376", "Z-Tech 30-75", "Suderman & Young", "Houston Ship Channel"),
    TugBoat("Lamar", "367388340", "9585065", "Z-Tech 30-75", "Bay-Houston Towing", "Freeport"),
    TugBoat("Lexie M", "367364760", "9420681", "Z-Tech 30-75", "Bay-Houston Towing", "Houston Ship Channel"),
    TugBoat("Hunter M", "367402050", "9457311", "Z-Tech 30-75", "Bay-Houston Towing", "Galveston"),

    // Z-Tech 24-60 (verified VesselFinder / MagicPort MMSIs)
    TugBoat("Chloe K", "367581490", "9660956", "Z-Tech 24-60", "Bay-Houston Towing", "Galveston"),
    TugBoat("Zeus", "367596750", "9660968", "Z-Tech 24-60", "Suderman & Young", "Houston Ship Channel"),
    TugBoat("Triton", "367694730", "9792395", "Z-Tech 24-60", "Suderman & Young", "Galveston"),
    TugBoat("H Douglas M", "367708150", "9794161", "Z-Tech 24-60", "Bay-Houston Towing", "Galveston"),
    TugBoat("Neptune", "367715930", "9794173", "Z-Tech 24-60", "Suderman & Young", "Galveston"),
    TugBoat("Zyana K", "367719610", "9794185", "Z-Tech 24-60", "Bay-Houston Towing", "Texas City"),
    TugBoat("David B", "367730910", "9794197", "Z-Tech 24-60", "Bay-Houston Towing", "Houston Ship Channel"),
    TugBoat("Oceanus", "367735750", "9794202", "Z-Tech 24-60", "Suderman & Young", "Houston Ship Channel"),
    TugBoat("Laura B", "367748030", "9794214", "Z-Tech 24-60", "Bay-Houston Towing", "Galveston"),
    TugBoat("Poseidon", "367754480", "9794226", "Z-Tech 24-60", "Suderman & Young", "Corpus Christi"),

    // Z-Tech 30-80 / 30-85
    TugBoat("Mark E. Kuebler", "368058110", "9866110", "Z-Tech 30-80", "Bay-Houston Towing", "Houston Ship Channel"),
    TugBoat("Ted C. Litton", "368067890", "9869289", "Z-Tech 30-80", "Suderman & Young", "Houston Ship Channel"),
    TugBoat("Apollo", "368093130", "9885582", "Z-Tech 30-80", "Suderman & Young", "Freeport"),
    TugBoat("Cooper K", "368106830", "9890252", "Z-Tech 30-80", "Bay-Houston Towing", "Galveston"),
    TugBoat("Mazu", "368110070", "9892470", "Z-Tech 30-80", "Suderman & Young", "Galveston"),
    TugBoat("Cecil M", "368124590", "9901855", "Z-Tech 30-80", "Bay-Houston Towing", "Houston Ship Channel"),
    TugBoat("Gemini", "368130570", "9905071", "Z-Tech 30-80", "Suderman & Young", "Houston Ship Channel"),
    TugBoat("Mercury", "368130590", "9905083", "Z-Tech 30-80", "Suderman & Young", "Corpus Christi"),
    TugBoat("George M", "368130610", "9905095", "Z-Tech 30-80", "Bay-Houston Towing", "Galveston"),
    TugBoat("Artemis", "368357030", "1054618", "Z-Tech 30-85", "Suderman & Young", "Houston Ship Channel"),

    // RApport 2600 / 3000 Escort Tugs
    TugBoat("Hayden Grace", "368266590", "9975002", "RApport 2600", "Bay-Houston Towing", "Houston Ship Channel"),
    TugBoat("Leighton K", "368283350", "9985590", "RApport 2600", "Bay-Houston Towing", "Texas City"),
    TugBoat("May Louise", "368338770", "1035155", "RApport 2600", "Bay-Houston Towing", "Galveston"),
    TugBoat("Saturn", "368467590", "1171612", "RApport 3000", "Suderman & Young", "Corpus Christi"),
    TugBoat("Barbara G", "368483180", "1184059", "RApport 3000", "Bay-Houston Towing", "Freeport"),

    // Conventional / Harbor Tugs
    TugBoat("Harris II", "366921740", "9132143", "Harbor Tug", "Bay-Houston Towing", "Galveston"),
    TugBoat("Jupiter", "366921780", "8835138", "Harbor Tug", "Suderman & Young", "Brownsville"),
    TugBoat("Matthew K", "366921830", "8962474", "Harbor Tug", "Bay-Houston Towing", "Galveston"),
    TugBoat("Philip K", "366921840", "7502344", "Harbor Tug", "Bay-Houston Towing", "Galveston"),
    TugBoat("William M", "367019240", "8835140", "Harbor Tug", "Bay-Houston Towing", "Galveston"),
    TugBoat("Houston", "367302380", "", "Harbor Tug", "G&H Towing", "Houston Ship Channel"),
    TugBoat("Andrew K", "367490790", "8835126", "Harbor Tug", "Bay-Houston Towing", "Galveston"),
  )
}
