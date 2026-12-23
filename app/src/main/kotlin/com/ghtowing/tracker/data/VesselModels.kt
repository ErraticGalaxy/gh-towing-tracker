package com.ghtowing.tracker.data

import kotlinx.serialization.Serializable
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

@Serializable
data class TugBoat(
  val name: String,
  val mmsi: String,
  val imo: String = "",
  val vesselClass: String = "Harbor Tug",
  val owner: String = "G&H Towing",
  val homePort: String = "Houston Ship Channel",
  val note: String = "",
)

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
  val lastSeenMs: Long,
  val source: String, // "live" or "demo"
)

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
  val message: String = "Demo Mode — add your free AISstream.io API key in Settings for live tracking.",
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
  val vessels: List<TugBoat> = listOf(
    TugBoat("Thor", "367300350", "9350551", "Z-Tech 30-75", "Suderman & Young", "Houston Ship Channel"),
    TugBoat("Wesley A", "367325130", "9097628", "Z-Tech 30-75", "Bay-Houston Towing", "Houston Ship Channel"),
    TugBoat("Evelena", "367378960", "9424376", "Z-Tech 30-75", "Suderman & Young", "Houston Ship Channel"),
    TugBoat("Lamar", "367388340", "9585065", "Z-Tech 30-75", "Bay-Houston Towing", "Freeport"),
    TugBoat("Lexie M", "367364760", "9420681", "Z-Tech 30-75", "Bay-Houston Towing", "Houston Ship Channel"),
    TugBoat("Hunter M", "367402050", "9457311", "Z-Tech 30-75", "Bay-Houston Towing", "Galveston"),
    TugBoat("Chloe K", "367597180", "9660956", "Z-Tech 24-60", "Bay-Houston Towing", "Galveston"),
    TugBoat("Zeus", "367597190", "9660968", "Z-Tech 24-60", "Suderman & Young", "Houston Ship Channel"),
    TugBoat("Triton", "367719570", "9794159", "Z-Tech 24-60", "Suderman & Young", "Corpus Christi"),
    TugBoat("Oceanus", "367719590", "9794173", "Z-Tech 24-60", "Suderman & Young", "Houston Ship Channel"),
    TugBoat("Zyana K", "367719610", "9794185", "Z-Tech 24-60", "Bay-Houston Towing", "Texas City"),
    TugBoat("David B", "367719630", "9794197", "Z-Tech 24-60", "Bay-Houston Towing", "Houston Ship Channel"),
    TugBoat("Poseidon", "367719650", "9794200", "Z-Tech 24-60", "Suderman & Young", "Corpus Christi"),
    TugBoat("Laura B", "367719660", "9794214", "Z-Tech 24-60", "Bay-Houston Towing", "Galveston"),
    TugBoat("H Douglas M", "367708150", "9794161", "Z-Tech 24-60", "Bay-Houston Towing", "Galveston"),
    TugBoat("Neptune", "367715930", "9794173", "Z-Tech 24-60", "Suderman & Young", "Houston Ship Channel"),
    TugBoat("Mark E. Kuebler", "368058110", "9866110", "Z-Tech 30-80", "Bay-Houston Towing", "Houston Ship Channel"),
    TugBoat("Apollo", "368093130", "9885582", "Z-Tech 30-80", "Suderman & Young", "Freeport"),
    TugBoat("Mazu", "368110070", "9892470", "Z-Tech 30-80", "Suderman & Young", "Houston Ship Channel"),
    TugBoat("Mercury", "368130590", "9905083", "Z-Tech 30-80", "Suderman & Young", "Corpus Christi"),
    TugBoat("George M", "368130610", "9905095", "Z-Tech 30-80", "Bay-Houston Towing", "Houston Ship Channel"),
    TugBoat("Hayden Grace", "368266590", "9975002", "Z-Tech 30-80", "Bay-Houston Towing", "Houston Ship Channel"),
    TugBoat("Leighton K", "368283350", "9985590", "Z-Tech 30-80", "Bay-Houston Towing", "Texas City"),
    TugBoat("Artemis", "368357030", "1054618", "RApport 3000", "Suderman & Young", "Houston Ship Channel"),
    TugBoat("Saturn", "368467590", "1171612", "RApport 3000", "Suderman & Young", "Corpus Christi"),
    TugBoat("Barbara G", "368483180", "1184059", "RApport 3000", "Bay-Houston Towing", "Freeport"),
    TugBoat("Houston", "367302380", "", "Harbor Tug", "G&H Towing", "Houston Ship Channel"),
    TugBoat("Jupiter", "366921780", "8835138", "Harbor Tug", "Suderman & Young", "Brownsville"),
  )
}
