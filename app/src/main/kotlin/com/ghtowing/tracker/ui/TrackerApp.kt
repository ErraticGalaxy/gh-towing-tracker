package com.ghtowing.tracker.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.DirectionsBoat
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.FitScreen
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.NearMe
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ghtowing.tracker.R
import com.ghtowing.tracker.data.ConnectionHealth
import com.ghtowing.tracker.data.ConnectionMode
import com.ghtowing.tracker.data.MaintStatus
import com.ghtowing.tracker.data.MapTileStyle
import com.ghtowing.tracker.data.PortZones
import com.ghtowing.tracker.data.UpdateInfo
import com.ghtowing.tracker.data.UpdateUiState
import com.ghtowing.tracker.data.VesselState
import com.ghtowing.tracker.data.VesselStatusCategory
import com.ghtowing.tracker.ui.theme.AccentBlueStrong
import com.ghtowing.tracker.ui.theme.AppThemeMode
import com.ghtowing.tracker.ui.theme.MooredGreenDark
import com.ghtowing.tracker.ui.theme.MooredGreenLight
import com.ghtowing.tracker.ui.theme.OfflineGray
import com.ghtowing.tracker.ui.theme.UnderwayAmberDark
import com.ghtowing.tracker.ui.theme.UnderwayAmberLight

@Composable
private fun isDarkPalette(): Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f

@Composable
private fun mooredColor(): Color = if (isDarkPalette()) MooredGreenDark else MooredGreenLight

@Composable
private fun underwayColor(): Color = if (isDarkPalette()) UnderwayAmberDark else UnderwayAmberLight

@SuppressLint("MissingPermission")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackerApp(vm: TrackerViewModel = viewModel()) {
  val context = LocalContext.current
  val haptics = LocalHapticFeedback.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val colors = MaterialTheme.colorScheme

  var hasLocationPermission by remember {
    mutableStateOf(
      ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
    )
  }

  val locationPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestMultiplePermissions(),
  ) { grants ->
    hasLocationPermission =
      grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
      grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
  }

  val notifPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission(),
  ) { /* handled */ }

  // Ask for Android Location Services cleanly on first launch
  LaunchedEffect(Unit) {
    if (!hasLocationPermission) {
      locationPermissionLauncher.launch(
        arrayOf(
          Manifest.permission.ACCESS_FINE_LOCATION,
          Manifest.permission.ACCESS_COARSE_LOCATION,
        )
      )
    }
  }

  // Listen to device GPS when permission is granted (zero extra dependencies)
  DisposableEffect(hasLocationPermission) {
    if (!hasLocationPermission) return@DisposableEffect onDispose {}
    val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
    val listener = LocationListener { loc ->
      vm.setUserLocation(loc.latitude, loc.longitude)
    }
    runCatching {
      val lastKnown = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
        .mapNotNull { provider -> runCatching { lm?.getLastKnownLocation(provider) }.getOrNull() }
        .maxByOrNull { it.time }
      if (lastKnown != null) {
        vm.setUserLocation(lastKnown.latitude, lastKnown.longitude)
      }
      if (lm?.isProviderEnabled(LocationManager.GPS_PROVIDER) == true) {
        lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 15_000L, 50f, listener)
      }
      if (lm?.isProviderEnabled(LocationManager.NETWORK_PROVIDER) == true) {
        lm.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 30_000L, 100f, listener)
      }
    }
    onDispose {
      runCatching { lm?.removeUpdates(listener) }
    }
  }

  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        vm.onAppResumed()
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  val vessels by vm.vessels.collectAsState()
  val connection by vm.connection.collectAsState()
  val selectedMmsi by vm.selectedMmsi.collectAsState()
  val mapStyle by vm.mapStyle.collectAsState()
  val mapMooredOnly by vm.mapMooredOnly.collectAsState()
  val cameraMove by vm.cameraMove.collectAsState()
  val fitBoundsTrigger by vm.fitBoundsTrigger.collectAsState()
  val resetNorthTrigger by vm.resetNorthTrigger.collectAsState()
  val mapBearing by vm.mapBearing.collectAsState()
  val userLocation by vm.userLocation.collectAsState()
  val searchQuery by vm.searchQuery.collectAsState()
  val statusFilter by vm.statusFilter.collectAsState()
  val portFilter by vm.portFilter.collectAsState()
  val updateState by vm.updateState.collectAsState()
  val themeMode by vm.themeMode.collectAsState()
  val defaultHomePort by vm.defaultHomePort.collectAsState()
  val keepScreenAwake by vm.keepScreenAwake.collectAsState()
  val hapticFeedbackEnabled by vm.hapticFeedbackEnabled.collectAsState()
  val showMapLabels by vm.showMapLabels.collectAsState()
  val defaultMapStyle by vm.defaultMapStyle.collectAsState()
  val distanceUnit by vm.distanceUnit.collectAsState()
  val navApp by vm.navApp.collectAsState()
  val pinnedMmsis by vm.pinnedMmsis.collectAsState()
  val watchedMmsis by vm.watchedMmsis.collectAsState()
  val sortByNearest by vm.sortByNearest.collectAsState()
  val isRefreshing by vm.isRefreshing.collectAsState()

  var activeTab by remember { mutableIntStateOf(0) } // 0 = Map, 1 = Fleet, 2 = Settings
  var showAddBoatDialog by remember { mutableStateOf(false) }
  var mapSearchQuery by remember { mutableStateOf("") }

  val mooredCount = vessels.count { it.category == VesselStatusCategory.MOORED }
  val underwayCount = vessels.count { it.category == VesselStatusCategory.UNDERWAY }
  val offlineCount = vessels.count { it.category == VesselStatusCategory.OFFLINE }
  val needsWorkCount = vessels.count { MaintStatus.fromCode(it.boat.maintStatus) != MaintStatus.CLEAR }
  val freshCount = vessels.count { it.isFreshThisSession }
  val cachedCount = vessels.count { it.live?.isCached == true }
  val selectedVessel = selectedMmsi?.let { mmsi -> vessels.find { it.boat.mmsi == mmsi } }

  val mapVessels = remember(vessels, mapMooredOnly) {
    if (mapMooredOnly) vessels.filter { it.category == VesselStatusCategory.MOORED } else vessels
  }

  fun tapHaptic() {
    if (hapticFeedbackEnabled) {
      haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }
  }

  val pulse = rememberInfiniteTransition(label = "livePulse")
  val pulseAlpha by pulse.animateFloat(
    initialValue = 1f,
    targetValue = 0.35f,
    animationSpec = infiniteRepeatable(tween(1100), RepeatMode.Reverse),
    label = "pulseAlpha",
  )

  Scaffold(
    containerColor = colors.background,
    topBar = {
      TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(
          containerColor = colors.surface,
          titleContentColor = colors.onSurface,
        ),
        title = {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(
              color = Color.White,
              shape = RoundedCornerShape(8.dp),
              border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.5f)),
              modifier = Modifier.size(width = 44.dp, height = 34.dp),
            ) {
              Image(
                painter = painterResource(id = R.drawable.gh_official_logo),
                contentDescription = "G&H Towing Logo",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                  .fillMaxSize()
                  .padding(horizontal = 4.dp, vertical = 2.dp),
              )
            }
            Spacer(Modifier.width(10.dp))
            Column {
              Text(
                text = "G&H Towing Fleet",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
              )
              Row(verticalAlignment = Alignment.CenterVertically) {
                val dotColor = when (connection.health) {
                  ConnectionHealth.CONNECTED -> mooredColor()
                  ConnectionHealth.DEMO -> colors.primary
                  ConnectionHealth.CONNECTING -> underwayColor()
                  ConnectionHealth.ERROR -> Color(0xFFEF4444)
                }
                Box(
                  modifier = Modifier
                    .size(8.dp)
                    .alpha(if (connection.health == ConnectionHealth.CONNECTED) pulseAlpha else 1f)
                    .clip(CircleShape)
                    .background(dotColor),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                  text = if (connection.mode == ConnectionMode.LIVE) {
                    "LIVE • $mooredCount Moored • $underwayCount Moving"
                  } else {
                    "DEMO • $mooredCount Moored • $underwayCount Moving"
                  },
                  fontSize = 11.5.sp,
                  color = colors.onSurfaceVariant,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }
        },
      )
    },
    bottomBar = {
      NavigationBar(containerColor = colors.surface) {
        NavigationBarItem(
          selected = activeTab == 0,
          onClick = { activeTab = 0 },
          icon = { Icon(Icons.Default.Map, contentDescription = "Map") },
          label = { Text("Map") },
        )
        NavigationBarItem(
          selected = activeTab == 1,
          onClick = { activeTab = 1 },
          icon = { Icon(Icons.Default.DirectionsBoat, contentDescription = "Fleet") },
          label = { Text("Fleet (${vessels.size})") },
        )
        NavigationBarItem(
          selected = activeTab == 2,
          onClick = { activeTab = 2 },
          icon = { Icon(Icons.Default.Settings, contentDescription = "Settings") },
          label = { Text("Settings") },
        )
      }
    },
    floatingActionButton = {
      if (activeTab == 1) {
        FloatingActionButton(
          onClick = { showAddBoatDialog = true },
          containerColor = colors.primary,
          contentColor = colors.onPrimary,
        ) {
          Icon(Icons.Default.Add, contentDescription = "Add Tug")
        }
      }
    },
  ) { innerPadding ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding),
    ) {
      // Wireless OTA Update Banner (visible above Map, Fleet, and Settings)
      when (val u = updateState) {
        is UpdateUiState.Available -> {
          Surface(
            color = AccentBlueStrong,
            modifier = Modifier
              .fillMaxWidth()
              .zIndex(11f),
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
              ) {
                Icon(Icons.Default.SystemUpdate, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                  text = "Update v${u.info.versionName} ready",
                  color = Color.White,
                  fontSize = 13.sp,
                  fontWeight = FontWeight.Bold,
                )
              }
              TextButton(onClick = { vm.installUpdate(u.info) }) {
                Text("Install Now", color = Color.White, fontWeight = FontWeight.ExtraBold)
              }
              TextButton(onClick = { vm.dismissUpdateBanner() }) {
                Text("Later", color = Color.White.copy(alpha = 0.85f))
              }
            }
          }
        }
        is UpdateUiState.Downloading -> {
          Surface(color = colors.surface, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
              Text(
                text = "Downloading v${u.info.versionName}... ${(u.progress * 100).toInt()}%",
                fontSize = 12.sp,
                color = colors.primary,
                fontWeight = FontWeight.SemiBold,
              )
              Spacer(Modifier.height(4.dp))
              LinearProgressIndicator(
                progress = { u.progress },
                modifier = Modifier.fillMaxWidth(),
                color = colors.primary,
              )
            }
          }
        }
        else -> Unit
      }

      // Compact Sync Banner: only shown while initially waking up / waiting for first live boats
      if (connection.mode == ConnectionMode.LIVE && vessels.isNotEmpty() && freshCount == 0) {
        Surface(
          color = colors.surface,
          border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.45f)),
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier
            .fillMaxWidth()
            .zIndex(10f)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 12.dp, vertical = 8.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = if (cachedCount > 0) {
                  "Waking up G&H relay • Showing $cachedCount last known"
                } else {
                  "Connecting to 24/7 G&H relay..."
                },
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
              )
            }
            Spacer(Modifier.height(6.dp))
            LinearProgressIndicator(
              modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(999.dp)),
              color = colors.primary,
              trackColor = colors.outline.copy(alpha = 0.45f),
            )
          }
        }
      }

      AnimatedContent(
        targetState = activeTab,
        transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
        modifier = Modifier
          .fillMaxWidth()
          .weight(1f)
          .clipToBounds(),
        label = "tabTransition",
      ) { tab ->
        when (tab) {
          0 -> {
            Box(
              modifier = Modifier
                .fillMaxSize()
                .clipToBounds(),
            ) {
              FleetMapView(
                vessels = mapVessels,
                selectedMmsi = selectedMmsi,
                mapStyle = mapStyle,
                showLabels = showMapLabels,
                initialPort = remember { vm.initialHomePort() },
                hasLocationPermission = hasLocationPermission,
                cameraMove = cameraMove,
                fitBoundsTrigger = fitBoundsTrigger,
                resetNorthTrigger = resetNorthTrigger,
                onSelectVessel = { mmsi -> vm.selectVessel(mmsi, panToVessel = false) },
                onCameraMoveHandled = { vm.clearCameraMove() },
                onBearingChanged = { vm.setMapBearing(it) },
                modifier = Modifier
                  .fillMaxSize()
                  .clipToBounds(),
              )

              // Floating Google Maps-style Search Bar + Port Quick-Jump Chips
              Column(
                modifier = Modifier
                  .align(Alignment.TopStart)
                  .fillMaxWidth()
                  .padding(top = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Surface(
                  color = colors.surface.copy(alpha = 0.94f),
                  shape = RoundedCornerShape(14.dp),
                  border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.8f)),
                  shadowElevation = 4.dp,
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp),
                ) {
                  Column {
                    OutlinedTextField(
                      value = mapSearchQuery,
                      onValueChange = { mapSearchQuery = it },
                      placeholder = { Text("Find a G&H tug on map...", fontSize = 13.5.sp) },
                      leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(19.dp)) },
                      trailingIcon = {
                        if (mapSearchQuery.isNotBlank()) {
                          IconButton(onClick = { mapSearchQuery = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear", modifier = Modifier.size(18.dp))
                          }
                        }
                      },
                      singleLine = true,
                      shape = RoundedCornerShape(14.dp),
                      modifier = Modifier.fillMaxWidth(),
                    )

                    if (mapSearchQuery.isNotBlank()) {
                      val q = mapSearchQuery.trim().lowercase()
                      val matches = vessels.filter {
                        it.boat.name.lowercase().contains(q) || it.boat.mmsi.contains(q)
                      }.take(5)
                      if (matches.isEmpty()) {
                        Text(
                          text = "No matching tugboats",
                          fontSize = 12.5.sp,
                          color = colors.onSurfaceVariant,
                          modifier = Modifier.padding(12.dp),
                        )
                      } else {
                        matches.forEach { match ->
                          Row(
                            modifier = Modifier
                              .fillMaxWidth()
                              .clickable {
                                tapHaptic()
                                mapSearchQuery = ""
                                vm.selectVessel(match.boat.mmsi, panToVessel = true)
                              }
                              .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                          ) {
                            Column(modifier = Modifier.weight(1f)) {
                              Text(match.boat.name, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = colors.onSurface)
                              Text(
                                text = match.live?.displayLocation ?: "${match.boat.homePort} (waiting)",
                                fontSize = 11.5.sp,
                                color = colors.onSurfaceVariant,
                              )
                            }
                            val tagColor = when (match.category) {
                              VesselStatusCategory.MOORED -> mooredColor()
                              VesselStatusCategory.UNDERWAY -> underwayColor()
                              VesselStatusCategory.OFFLINE -> OfflineGray
                            }
                            Text(
                              text = when (match.category) {
                                VesselStatusCategory.MOORED -> "Moored"
                                VesselStatusCategory.UNDERWAY -> "${match.live?.sog ?: 0.0} kn"
                                VesselStatusCategory.OFFLINE -> "Waiting"
                              },
                              fontSize = 11.5.sp,
                              fontWeight = FontWeight.Bold,
                              color = tagColor,
                            )
                          }
                        }
                      }
                    }
                  }
                }

                // Quick-jump port bar
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 10.dp),
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  val green = mooredColor()
                  Surface(
                    onClick = {
                      tapHaptic()
                      vm.toggleMapMooredOnly()
                    },
                    shape = RoundedCornerShape(999.dp),
                    color = if (mapMooredOnly) green else colors.surface.copy(alpha = 0.94f),
                    border = BorderStroke(
                      1.dp,
                      if (mapMooredOnly) green else colors.outline,
                    ),
                  ) {
                    Text(
                      text = if (mapMooredOnly) "Moored Only ($mooredCount)" else "All Tugs",
                      color = if (mapMooredOnly) Color.White else colors.onSurface,
                      fontSize = 12.sp,
                      fontWeight = FontWeight.Bold,
                      modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    )
                  }

                  QuickPorts.list.forEach { port ->
                    Surface(
                      onClick = {
                        tapHaptic()
                        vm.jumpToPort(port)
                      },
                      shape = RoundedCornerShape(999.dp),
                      color = colors.surface.copy(alpha = 0.92f),
                      border = BorderStroke(1.dp, colors.outline),
                    ) {
                      Text(
                        text = port.label,
                        color = colors.onSurface,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                      )
                    }
                  }
                }
              }

              // Bottom-right map controls (Snap North + Satellite/Street + Fit All)
              Column(
                modifier = Modifier
                  .align(Alignment.BottomEnd)
                  .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.End,
              ) {
                val isRotated = mapBearing > 1f && mapBearing < 359f
                SmallFloatingActionButton(
                  onClick = {
                    tapHaptic()
                    vm.triggerResetNorth()
                  },
                  containerColor = if (isRotated) AccentBlueStrong else colors.surface.copy(alpha = 0.96f),
                  contentColor = if (isRotated) Color.White else colors.onSurface,
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Icon(
                      Icons.Default.Navigation,
                      contentDescription = "Face North",
                      modifier = Modifier
                        .size(18.dp)
                        .rotate(-mapBearing),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                      text = "N",
                      fontSize = 12.sp,
                      fontWeight = FontWeight.ExtraBold,
                    )
                  }
                }

                SmallFloatingActionButton(
                  onClick = {
                    val next = if (mapStyle == MapTileStyle.SATELLITE) MapTileStyle.STREET else MapTileStyle.SATELLITE
                    vm.setMapStyle(next)
                  },
                  containerColor = colors.surface.copy(alpha = 0.96f),
                  contentColor = colors.onSurface,
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Icon(Icons.Default.Layers, contentDescription = "Map style", modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                      text = if (mapStyle == MapTileStyle.SATELLITE) "Satellite" else "Street",
                      fontSize = 12.sp,
                      fontWeight = FontWeight.SemiBold,
                    )
                  }
                }

                SmallFloatingActionButton(
                  onClick = {
                    if (!hasLocationPermission) {
                      locationPermissionLauncher.launch(
                        arrayOf(
                          Manifest.permission.ACCESS_FINE_LOCATION,
                          Manifest.permission.ACCESS_COARSE_LOCATION,
                        )
                      )
                    } else {
                      vm.centerOnUser()
                    }
                  },
                  containerColor = colors.surface.copy(alpha = 0.96f),
                  contentColor = if (hasLocationPermission && userLocation != null) colors.primary else colors.onSurface,
                ) {
                  Icon(Icons.Default.MyLocation, contentDescription = "My Location", modifier = Modifier.size(18.dp))
                }

                SmallFloatingActionButton(
                  onClick = { vm.triggerFitFleet() },
                  containerColor = colors.surface.copy(alpha = 0.96f),
                  contentColor = colors.onSurface,
                ) {
                  Icon(Icons.Default.FitScreen, contentDescription = "Fit Fleet", modifier = Modifier.size(18.dp))
                }
              }
            }
          }

          1 -> {
            FleetListScreen(
              vessels = vm.filteredVessels(vessels),
              totalCount = vessels.size,
              mooredCount = mooredCount,
              underwayCount = underwayCount,
              needsWorkCount = needsWorkCount,
              offlineCount = offlineCount,
              userLocation = userLocation,
              distanceUnit = distanceUnit,
              pinnedMmsis = pinnedMmsis,
              sortByNearest = sortByNearest,
              isRefreshing = isRefreshing,
              searchQuery = searchQuery,
              statusFilter = statusFilter,
              portFilter = portFilter,
              onSearchChange = vm::setSearchQuery,
              onStatusChange = vm::setStatusFilter,
              onPortChange = vm::setPortFilter,
              onToggleNearest = {
                tapHaptic()
                vm.toggleSortByNearest()
              },
              onRefresh = vm::refreshFleet,
              onSelectBoat = { mmsi -> vm.selectVessel(mmsi, panToVessel = false) },
              onTogglePin = { mmsi ->
                tapHaptic()
                vm.togglePinBoat(mmsi)
              },
              onNavigateBoat = { vessel ->
                vessel.live?.let { openDirections(context, it.lat, it.lon, navApp) }
              },
            )
          }

          2 -> {
            SettingsScreen(
              connection = connection,
              fleetCount = vessels.size,
              appVersionName = vm.appVersionName,
              themeMode = themeMode,
              defaultHomePort = defaultHomePort,
              keepScreenAwake = keepScreenAwake,
              hapticFeedbackEnabled = hapticFeedbackEnabled,
              showMapLabels = showMapLabels,
              defaultMapStyle = defaultMapStyle,
              distanceUnit = distanceUnit,
              navApp = navApp,
              updateState = updateState,
              onThemeChange = vm::setThemeMode,
              onHomePortChange = vm::setDefaultHomePort,
              onKeepAwakeChange = vm::setKeepScreenAwake,
              onHapticsChange = vm::setHapticFeedbackEnabled,
              onShowLabelsChange = vm::setShowMapLabels,
              onDefaultMapStyleChange = vm::setDefaultMapStyle,
              onDistanceUnitChange = vm::setDistanceUnit,
              onNavAppChange = vm::setNavApp,
              onCheckUpdates = { vm.checkForUpdates(silentIfUpToDate = false) },
              onInstallUpdate = vm::installUpdate,
            )
          }
        }
      }
    }
  }

  // Vessel Detail Bottom Sheet
  if (selectedVessel != null) {
    VesselDetailSheet(
      vessel = selectedVessel,
      userLocation = userLocation,
      distanceUnit = distanceUnit,
      navApp = navApp,
      isPinned = selectedVessel.boat.mmsi in pinnedMmsis,
      isWatched = selectedVessel.boat.mmsi in watchedMmsis,
      onTogglePin = {
        tapHaptic()
        vm.togglePinBoat(selectedVessel.boat.mmsi)
      },
      onToggleWatch = {
        tapHaptic()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
          ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
          notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        vm.toggleWatchBoat(selectedVessel.boat.mmsi)
      },
      onMaintStatusChange = { status ->
        tapHaptic()
        vm.updateMaintenanceStatus(selectedVessel.boat.mmsi, status)
      },
      onDismiss = { vm.selectVessel(null) },
      onShowOnMap = {
        activeTab = 0
        vm.selectVessel(selectedVessel.boat.mmsi, panToVessel = true)
      },
      onSaveNote = { note -> vm.updateNote(selectedVessel.boat.mmsi, note) },
    )
  }

  if (showAddBoatDialog) {
    AddBoatDialog(
      onDismiss = { showAddBoatDialog = false },
      onAdd = { name, mmsi, cls, port ->
        val err = vm.addBoat(name, mmsi, cls, port)
        if (err == null) showAddBoatDialog = false
        err
      },
    )
  }
}

private fun openDirections(context: Context, lat: Double, lon: Double, navApp: NavApp) {
  if (navApp == NavApp.WAZE) {
    val wazeIntent = Intent(Intent.ACTION_VIEW, Uri.parse("waze://?ll=$lat,$lon&navigate=yes")).apply {
      setPackage("com.waze")
    }
    val wazeWeb = Intent(Intent.ACTION_VIEW, Uri.parse("https://waze.com/ul?ll=$lat,$lon&navigate=yes"))
    runCatching { context.startActivity(wazeIntent) }
      .onFailure { context.startActivity(wazeWeb) }
    return
  }

  val navUri = Uri.parse("google.navigation:q=$lat,$lon")
  val navIntent = Intent(Intent.ACTION_VIEW, navUri).apply {
    setPackage("com.google.android.apps.maps")
  }
  val webFallback = Intent(
    Intent.ACTION_VIEW,
    Uri.parse("https://www.google.com/maps/dir/?api=1&destination=$lat,$lon"),
  )
  runCatching { context.startActivity(navIntent) }
    .onFailure { context.startActivity(webFallback) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FleetListScreen(
  vessels: List<VesselState>,
  totalCount: Int,
  mooredCount: Int,
  underwayCount: Int,
  needsWorkCount: Int,
  offlineCount: Int,
  userLocation: Pair<Double, Double>?,
  distanceUnit: DistanceUnit,
  pinnedMmsis: Set<String>,
  sortByNearest: Boolean,
  isRefreshing: Boolean,
  searchQuery: String,
  statusFilter: StatusFilter,
  portFilter: String,
  onSearchChange: (String) -> Unit,
  onStatusChange: (StatusFilter) -> Unit,
  onPortChange: (String) -> Unit,
  onToggleNearest: () -> Unit,
  onRefresh: () -> Unit,
  onSelectBoat: (String) -> Unit,
  onTogglePin: (String) -> Unit,
  onNavigateBoat: (VesselState) -> Unit,
) {
  val colors = MaterialTheme.colorScheme
  var portMenuExpanded by remember { mutableStateOf(false) }

  Column(modifier = Modifier.fillMaxSize()) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .background(colors.surface)
        .padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      OutlinedTextField(
        value = searchQuery,
        onValueChange = onSearchChange,
        placeholder = { Text("Search tug name, MMSI, or note...") },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Box {
          OutlinedButton(
            onClick = { portMenuExpanded = true },
            shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
          ) {
            Icon(Icons.Default.FilterList, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(portFilter, fontSize = 12.5.sp)
          }
          DropdownMenu(
            expanded = portMenuExpanded,
            onDismissRequest = { portMenuExpanded = false },
          ) {
            PortZones.allNames.forEach { port ->
              DropdownMenuItem(
                text = { Text(port) },
                onClick = {
                  onPortChange(port)
                  portMenuExpanded = false
                },
              )
            }
          }
        }
        Text(
          text = "${vessels.size} of $totalCount shown",
          fontSize = 12.sp,
          color = colors.onSurfaceVariant,
        )
      }

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        if (userLocation != null) {
          FilterChip(
            selected = sortByNearest,
            onClick = onToggleNearest,
            leadingIcon = { Icon(Icons.Default.NearMe, contentDescription = null, modifier = Modifier.size(14.dp)) },
            colors = FilterChipDefaults.filterChipColors(
              selectedContainerColor = mooredColor(),
              selectedLabelColor = Color.White,
              selectedLeadingIconColor = Color.White,
            ),
            label = { Text("Nearest", fontSize = 12.sp) },
          )
        }
        StatusFilter.entries.forEach { f ->
          val count = when (f) {
            StatusFilter.ALL -> totalCount
            StatusFilter.MOORED -> mooredCount
            StatusFilter.UNDERWAY -> underwayCount
            StatusFilter.NEEDS_WORK -> needsWorkCount
            StatusFilter.OFFLINE -> offlineCount
          }
          FilterChip(
            selected = statusFilter == f,
            onClick = { onStatusChange(f) },
            colors = FilterChipDefaults.filterChipColors(
              selectedContainerColor = AccentBlueStrong,
              selectedLabelColor = Color.White,
            ),
            label = { Text("${f.label} ($count)", fontSize = 12.sp) },
          )
        }
      }
    }

    HorizontalDivider(color = colors.outline.copy(alpha = 0.5f))

    PullToRefreshBox(
      isRefreshing = isRefreshing,
      onRefresh = onRefresh,
      modifier = Modifier.fillMaxSize(),
    ) {
      if (vessels.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          Text("No G&H tugboats match your filters.", color = colors.onSurfaceVariant)
        }
      } else {
        LazyColumn(
          modifier = Modifier.fillMaxSize(),
          contentPadding = PaddingValues(12.dp, 10.dp, 12.dp, 88.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          items(vessels, key = { it.boat.mmsi }) { vessel ->
            VesselListCard(
              vessel = vessel,
              userLocation = userLocation,
              distanceUnit = distanceUnit,
              isPinned = vessel.boat.mmsi in pinnedMmsis,
              onClick = { onSelectBoat(vessel.boat.mmsi) },
              onTogglePin = { onTogglePin(vessel.boat.mmsi) },
              onNavigate = { onNavigateBoat(vessel) },
              modifier = Modifier.animateItem(),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun VesselListCard(
  vessel: VesselState,
  userLocation: Pair<Double, Double>?,
  distanceUnit: DistanceUnit,
  isPinned: Boolean,
  onClick: () -> Unit,
  onTogglePin: () -> Unit,
  onNavigate: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = MaterialTheme.colorScheme
  val livePos = vessel.live
  val (pillColor, pillText) = when {
    livePos?.isCached == true -> {
      val ago = formatAgo(livePos.lastSeenMs)
      OfflineGray to "Last Known • $ago"
    }
    vessel.category == VesselStatusCategory.MOORED -> {
      val dur = formatDuration(vessel.live?.stationarySinceMs)
      mooredColor() to if (dur.isNotEmpty()) "Moored $dur" else "Moored"
    }
    vessel.category == VesselStatusCategory.UNDERWAY -> {
      underwayColor() to "${vessel.live?.sog ?: 0.0} kn"
    }
    else -> OfflineGray to "Waiting for Ping"
  }

  Card(
    modifier = modifier
      .fillMaxWidth()
      .animateContentSize()
      .clickable(onClick = onClick),
    colors = CardDefaults.cardColors(containerColor = colors.surface),
    border = BorderStroke(
      1.dp,
      if (isPinned) UnderwayAmberDark.copy(alpha = 0.65f) else colors.outline.copy(alpha = 0.65f),
    ),
    shape = RoundedCornerShape(12.dp),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(start = 6.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(onClick = onTogglePin, modifier = Modifier.size(36.dp)) {
        Icon(
          imageVector = if (isPinned) Icons.Default.Star else Icons.Default.StarBorder,
          contentDescription = if (isPinned) "Unpin tug" else "Pin tug",
          tint = if (isPinned) UnderwayAmberDark else colors.onSurfaceVariant.copy(alpha = 0.6f),
          modifier = Modifier.size(20.dp),
        )
      }
      Spacer(Modifier.width(2.dp))
      Column(modifier = Modifier.weight(1f)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = vessel.boat.name,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = colors.onSurface,
          )
          Surface(
            color = pillColor.copy(alpha = 0.16f),
            shape = RoundedCornerShape(999.dp),
          ) {
            Text(
              text = pillText,
              color = pillColor,
              fontSize = 11.5.sp,
              fontWeight = FontWeight.Bold,
              modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
            )
          }
        }

        Spacer(Modifier.height(4.dp))
        val distText = formatDistance(userLocation, vessel.live?.lat, vessel.live?.lon, distanceUnit)
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = buildString {
              append(vessel.live?.displayLocation ?: "${vessel.boat.homePort} (home)")
              if (distText != null) append(" • $distText")
            },
            fontSize = 12.5.sp,
            color = colors.onSurfaceVariant,
          )
          Text(
            text = vessel.boat.vesselClass,
            fontSize = 12.sp,
            color = colors.onSurfaceVariant,
          )
        }

        val maint = MaintStatus.fromCode(vessel.boat.maintStatus)
        if (maint != MaintStatus.CLEAR) {
          val mColor = when (maint) {
            MaintStatus.NEEDS_SERVICE -> Color(0xFFEF4444)
            MaintStatus.WAITING_PARTS -> UnderwayAmberDark
            MaintStatus.IN_PROGRESS -> AccentBlueStrong
            MaintStatus.CLEAR -> mooredColor()
          }
          Spacer(Modifier.height(5.dp))
          Surface(
            color = mColor.copy(alpha = 0.16f),
            shape = RoundedCornerShape(6.dp),
          ) {
            Text(
              text = maint.label.uppercase(),
              color = mColor,
              fontSize = 10.5.sp,
              fontWeight = FontWeight.ExtraBold,
              modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
            )
          }
        }

        if (vessel.boat.note.isNotBlank()) {
          Spacer(Modifier.height(6.dp))
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
              .fillMaxWidth()
              .background(colors.primary.copy(alpha = 0.12f), RoundedCornerShape(6.dp))
              .padding(horizontal = 8.dp, vertical = 4.dp),
          ) {
            Icon(
              Icons.Default.Build,
              contentDescription = null,
              tint = colors.primary,
              modifier = Modifier.size(13.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
              text = vessel.boat.note,
              fontSize = 12.sp,
              color = colors.primary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }

      if (vessel.live != null) {
        Spacer(Modifier.width(4.dp))
        IconButton(onClick = onNavigate) {
          Icon(
            Icons.Default.Directions,
            contentDescription = "Directions to dock",
            tint = colors.primary,
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VesselDetailSheet(
  vessel: VesselState,
  userLocation: Pair<Double, Double>?,
  distanceUnit: DistanceUnit,
  navApp: NavApp,
  isPinned: Boolean,
  isWatched: Boolean,
  onTogglePin: () -> Unit,
  onToggleWatch: () -> Unit,
  onMaintStatusChange: (MaintStatus) -> Unit,
  onDismiss: () -> Unit,
  onShowOnMap: () -> Unit,
  onSaveNote: (String) -> Unit,
) {
  val context = LocalContext.current
  val colors = MaterialTheme.colorScheme
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var noteDraft by remember(vessel.boat.mmsi, vessel.boat.note) { mutableStateOf(vessel.boat.note) }
  var savedFeedback by remember { mutableStateOf(false) }
  var copiedFeedback by remember { mutableStateOf(false) }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = colors.surface,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 18.dp, vertical = 6.dp)
        .verticalScroll(rememberScrollState()),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(vessel.boat.name, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = colors.onSurface)
          Text(
            text = "${vessel.boat.vesselClass} • ${vessel.boat.owner} • MMSI ${vessel.boat.mmsi}",
            fontSize = 12.sp,
            color = colors.onSurfaceVariant,
          )
        }
        Row {
          IconButton(onClick = onToggleWatch) {
            Icon(
              imageVector = if (isWatched) Icons.Default.NotificationsActive else Icons.Default.Notifications,
              contentDescription = if (isWatched) "Stop watching" else "Notify when moored",
              tint = if (isWatched) colors.primary else colors.onSurfaceVariant,
            )
          }
          IconButton(onClick = onTogglePin) {
            Icon(
              imageVector = if (isPinned) Icons.Default.Star else Icons.Default.StarBorder,
              contentDescription = if (isPinned) "Unpin tug" else "Pin tug",
              tint = if (isPinned) UnderwayAmberDark else colors.onSurfaceVariant,
            )
          }
        }
      }

      val (bannerColor, bannerText) = when {
        vessel.live?.isCached == true -> {
          val ago = formatAgo(vessel.live.lastSeenMs)
          underwayColor() to "LAST KNOWN LOCATION (seen $ago) — Waiting for fresh AIS ping. Moored tugs update every ~3 min; verify before heading out."
        }
        vessel.category == VesselStatusCategory.MOORED -> {
          val dur = formatDuration(vessel.live?.stationarySinceMs)
          mooredColor() to if (dur.isNotEmpty()) {
            "MOORED / STATIONARY ($dur) — Good window to board"
          } else {
            "MOORED / STATIONARY — Good window to board"
          }
        }
        vessel.category == VesselStatusCategory.UNDERWAY ->
          underwayColor() to "UNDERWAY — Moving at ${vessel.live?.sog ?: 0.0} knots"
        else ->
          OfflineGray to "WAITING FOR AIS PING — Moored tugs broadcast every ~3 minutes"
      }

      Box(
        modifier = Modifier
          .fillMaxWidth()
          .background(bannerColor.copy(alpha = 0.14f), RoundedCornerShape(10.dp))
          .border(1.dp, bannerColor.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
          .padding(11.dp),
      ) {
        Text(bannerText, color = bannerColor, fontWeight = FontWeight.Bold, fontSize = 13.sp)
      }

      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        val distText = formatDistance(userLocation, vessel.live?.lat, vessel.live?.lon, distanceUnit)
        DetailField(
          label = "Dock / Area",
          value = buildString {
            append(vessel.live?.displayLocation ?: "${vessel.boat.homePort} (home)")
            if (distText != null) append(" ($distText)")
          },
          modifier = Modifier.weight(1f),
        )
        DetailField(
          label = "Speed / Heading",
          value = vessel.live?.let { "${it.sog} kn / ${it.heading}°" } ?: "—",
          modifier = Modifier.weight(1f),
        )
      }

      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        DetailField(
          label = "Coordinates",
          value = vessel.live?.let { "%.5f, %.5f".format(it.lat, it.lon) } ?: "—",
          mono = true,
          modifier = Modifier.weight(1f),
        )
        DetailField(
          label = "Last AIS Ping",
          value = vessel.live?.let { "${formatAgo(it.lastSeenMs)} (${it.source})" } ?: "Never",
          modifier = Modifier.weight(1f),
        )
      }

      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (vessel.live != null) {
          Button(
            onClick = { openDirections(context, vessel.live.lat, vessel.live.lon, navApp) },
            modifier = Modifier.weight(1f),
          ) {
            Icon(Icons.Default.Directions, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(if (navApp == NavApp.WAZE) "Waze" else "Directions")
          }
        }

        OutlinedButton(
          onClick = onShowOnMap,
          modifier = Modifier.weight(1f),
        ) {
          Icon(Icons.Default.Map, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text("Show on Map")
        }
      }

      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (vessel.live != null) {
          OutlinedButton(
            onClick = {
              val coords = "%.5f, %.5f".format(vessel.live.lat, vessel.live.lon)
              val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
              cm.setPrimaryClip(ClipData.newPlainText("Coordinates", coords))
              copiedFeedback = true
            },
            modifier = Modifier.weight(1f),
          ) {
            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(if (copiedFeedback) "Copied!" else "Copy Coords")
          }
        }

        OutlinedButton(
          onClick = {
            val url = "https://www.marinetraffic.com/en/ais/details/ships/mmsi:${vessel.boat.mmsi}"
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
          },
          modifier = Modifier.weight(1f),
        ) {
          Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(6.dp))
          Text("MarineTraffic")
        }
      }

      HorizontalDivider(color = colors.outline.copy(alpha = 0.6f))

      Text("Maintenance Status (Shared)", fontSize = 12.sp, color = colors.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
      val currentMaint = MaintStatus.fromCode(vessel.boat.maintStatus)
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        MaintStatus.entries.forEach { st ->
          val chipColor = when (st) {
            MaintStatus.CLEAR -> mooredColor()
            MaintStatus.NEEDS_SERVICE -> Color(0xFFEF4444)
            MaintStatus.WAITING_PARTS -> UnderwayAmberDark
            MaintStatus.IN_PROGRESS -> AccentBlueStrong
          }
          FilterChip(
            selected = currentMaint == st,
            onClick = { onMaintStatusChange(st) },
            colors = FilterChipDefaults.filterChipColors(
              selectedContainerColor = chipColor,
              selectedLabelColor = Color.White,
            ),
            label = { Text(st.label, fontSize = 12.sp) },
          )
        }
      }

      Text("Maintenance Note", fontSize = 12.sp, color = colors.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedTextField(
          value = noteDraft,
          onValueChange = {
            noteDraft = it
            savedFeedback = false
          },
          placeholder = { Text("e.g., Port generator service due...") },
          singleLine = true,
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier.weight(1f),
        )
        Button(
          onClick = {
            onSaveNote(noteDraft)
            savedFeedback = true
          },
        ) {
          Text(if (savedFeedback) "Saved" else "Save")
        }
      }

      Spacer(Modifier.height(24.dp))
    }
  }
}

@Composable
private fun DetailField(
  label: String,
  value: String,
  mono: Boolean = false,
  modifier: Modifier = Modifier,
) {
  val colors = MaterialTheme.colorScheme
  Column(modifier = modifier) {
    Text(label.uppercase(), fontSize = 10.5.sp, color = colors.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
    Spacer(Modifier.height(2.dp))
    Text(
      text = value,
      fontSize = 13.5.sp,
      fontWeight = FontWeight.SemiBold,
      color = colors.onSurface,
      fontFamily = if (mono) FontFamily.Monospace else FontFamily.Default,
    )
  }
}

@Composable
private fun SettingsScreen(
  connection: com.ghtowing.tracker.data.ConnectionState,
  fleetCount: Int,
  appVersionName: String,
  themeMode: AppThemeMode,
  defaultHomePort: String,
  keepScreenAwake: Boolean,
  hapticFeedbackEnabled: Boolean,
  showMapLabels: Boolean,
  defaultMapStyle: MapTileStyle,
  distanceUnit: DistanceUnit,
  navApp: NavApp,
  updateState: UpdateUiState,
  onThemeChange: (AppThemeMode) -> Unit,
  onHomePortChange: (String) -> Unit,
  onKeepAwakeChange: (Boolean) -> Unit,
  onHapticsChange: (Boolean) -> Unit,
  onShowLabelsChange: (Boolean) -> Unit,
  onDefaultMapStyleChange: (MapTileStyle) -> Unit,
  onDistanceUnitChange: (DistanceUnit) -> Unit,
  onNavAppChange: (NavApp) -> Unit,
  onCheckUpdates: () -> Unit,
  onInstallUpdate: (UpdateInfo) -> Unit,
) {
  val colors = MaterialTheme.colorScheme
  var homePortExpanded by remember { mutableStateOf(false) }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState())
      .padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    // Appearance / Theme Switcher Card
    Card(
      colors = CardDefaults.cardColors(containerColor = colors.surface),
      border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.7f)),
      shape = RoundedCornerShape(12.dp),
    ) {
      Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Appearance", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = colors.onSurface)
        Text(
          text = "Black (dark mode) for night shifts, Light for bright sunlight on the docks, or follow System.",
          fontSize = 12.5.sp,
          color = colors.onSurfaceVariant,
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          AppThemeMode.entries.forEach { mode ->
            val selected = themeMode == mode
            FilterChip(
              selected = selected,
              onClick = { onThemeChange(mode) },
              leadingIcon = {
                when (mode) {
                  AppThemeMode.BLACK -> Icon(Icons.Default.DarkMode, contentDescription = null, modifier = Modifier.size(16.dp))
                  AppThemeMode.LIGHT -> Icon(Icons.Default.LightMode, contentDescription = null, modifier = Modifier.size(16.dp))
                  AppThemeMode.SYSTEM -> null
                }
              },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = AccentBlueStrong,
                selectedLabelColor = Color.White,
                selectedLeadingIconColor = Color.White,
              ),
              label = { Text(mode.label, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold) },
              modifier = Modifier.weight(1f),
            )
          }
        }
      }
    }

    // Map & Display Preferences Card
    Card(
      colors = CardDefaults.cardColors(containerColor = colors.surface),
      border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.7f)),
      shape = RoundedCornerShape(12.dp),
    ) {
      Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Map & Display", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = colors.onSurface)

        // Default Home Port on launch
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Default Home Port", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
            Text("Map opens centered here", fontSize = 12.sp, color = colors.onSurfaceVariant)
          }
          Box {
            OutlinedButton(onClick = { homePortExpanded = true }) {
              Text(defaultHomePort, fontSize = 12.5.sp)
            }
            DropdownMenu(
              expanded = homePortExpanded,
              onDismissRequest = { homePortExpanded = false },
            ) {
              QuickPorts.homePortChoices.forEach { port ->
                DropdownMenuItem(
                  text = { Text(port.label) },
                  onClick = {
                    onHomePortChange(port.label)
                    homePortExpanded = false
                  },
                )
              }
            }
          }
        }

        // Default Map Style (Street vs Satellite)
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text("Default Map", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = colors.onSurface, modifier = Modifier.weight(1f))
          FilterChip(
            selected = defaultMapStyle == MapTileStyle.STREET,
            onClick = { onDefaultMapStyleChange(MapTileStyle.STREET) },
            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = AccentBlueStrong, selectedLabelColor = Color.White),
            label = { Text("Street", fontSize = 12.sp) },
          )
          FilterChip(
            selected = defaultMapStyle == MapTileStyle.SATELLITE,
            onClick = { onDefaultMapStyleChange(MapTileStyle.SATELLITE) },
            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = AccentBlueStrong, selectedLabelColor = Color.White),
            label = { Text("Satellite", fontSize = 12.sp) },
          )
        }

        // Show Boat Labels Toggle
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Show Tug Names on Map", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
            Text("Turn off for cleaner view when zoomed out", fontSize = 12.sp, color = colors.onSurfaceVariant)
          }
          Switch(checked = showMapLabels, onCheckedChange = onShowLabelsChange)
        }

        // Keep Screen Awake Toggle
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Keep Screen Awake", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
            Text("Prevents phone locking while mounted in truck", fontSize = 12.sp, color = colors.onSurfaceVariant)
          }
          Switch(checked = keepScreenAwake, onCheckedChange = onKeepAwakeChange)
        }

        // Haptic Feedback Toggle
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Haptic Feedback", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
            Text("Subtle vibration on map & fleet taps", fontSize = 12.sp, color = colors.onSurfaceVariant)
          }
          Switch(checked = hapticFeedbackEnabled, onCheckedChange = onHapticsChange)
        }
      }
    }

    // Navigation & Units Card
    Card(
      colors = CardDefaults.cardColors(containerColor = colors.surface),
      border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.7f)),
      shape = RoundedCornerShape(12.dp),
    ) {
      Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Navigation & Units", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = colors.onSurface)

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text("Distance", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = colors.onSurface, modifier = Modifier.weight(1f))
          DistanceUnit.entries.forEach { u ->
            FilterChip(
              selected = distanceUnit == u,
              onClick = { onDistanceUnitChange(u) },
              colors = FilterChipDefaults.filterChipColors(selectedContainerColor = AccentBlueStrong, selectedLabelColor = Color.White),
              label = { Text(u.label, fontSize = 12.sp) },
            )
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text("Directions App", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = colors.onSurface, modifier = Modifier.weight(1f))
          NavApp.entries.forEach { app ->
            FilterChip(
              selected = navApp == app,
              onClick = { onNavAppChange(app) },
              colors = FilterChipDefaults.filterChipColors(selectedContainerColor = AccentBlueStrong, selectedLabelColor = Color.White),
              label = { Text(app.label, fontSize = 12.sp) },
            )
          }
        }
      }
    }

    // Live AIS Feed Status Card (read-only, locked)
    Card(
      colors = CardDefaults.cardColors(containerColor = colors.surface),
      border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.7f)),
      shape = RoundedCornerShape(12.dp),
    ) {
      Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Live AIS Feed Status", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = colors.onSurface)
        Text(connection.message, fontSize = 13.sp, color = colors.onSurfaceVariant)
        Text("Tracking $fleetCount G&H Towing tugboats.", fontSize = 12.sp, color = colors.primary)
        Text(
          text = "Locked to G&H Towing live feed (v$appVersionName).",
          fontSize = 12.sp,
          color = mooredColor(),
          fontWeight = FontWeight.SemiBold,
        )
      }
    }

    // Wireless Over-the-Air (OTA) App Updates Card (URL locked so coworkers can't break it)
    Card(
      colors = CardDefaults.cardColors(containerColor = colors.surface),
      border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.7f)),
      shape = RoundedCornerShape(12.dp),
    ) {
      Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("App Updates (v$appVersionName)", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = colors.onSurface)
        Text(
          text = "Checks automatically whenever you reopen the app.",
          fontSize = 13.sp,
          color = colors.onSurfaceVariant,
        )

        when (updateState) {
          is UpdateUiState.Checking ->
            Text("Checking for updates...", fontSize = 12.5.sp, color = colors.primary)
          is UpdateUiState.UpToDate ->
            Text(updateState.message, fontSize = 12.5.sp, color = mooredColor())
          is UpdateUiState.Error ->
            Text(updateState.message, fontSize = 12.5.sp, color = Color(0xFFEF4444))
          is UpdateUiState.Available -> {
            Text(
              text = "New version v${updateState.info.versionName} is ready to install!",
              fontSize = 13.sp,
              color = mooredColor(),
              fontWeight = FontWeight.Bold,
            )
            Button(
              onClick = { onInstallUpdate(updateState.info) },
              modifier = Modifier.fillMaxWidth(),
            ) {
              Icon(Icons.Default.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text("Download & Install v${updateState.info.versionName}")
            }
          }
          is UpdateUiState.Downloading -> {
            Text(
              text = "Downloading update... ${(updateState.progress * 100).toInt()}%",
              fontSize = 12.5.sp,
              color = colors.primary,
            )
            LinearProgressIndicator(
              progress = { updateState.progress },
              modifier = Modifier.fillMaxWidth(),
              color = colors.primary,
            )
          }
          UpdateUiState.Idle -> Unit
        }

        Button(
          onClick = onCheckUpdates,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text("Check for Updates")
        }
      }
    }
  }
}

@Composable
private fun AddBoatDialog(
  onDismiss: () -> Unit,
  onAdd: (name: String, mmsi: String, cls: String, port: String) -> String?,
) {
  var name by remember { mutableStateOf("") }
  var mmsi by remember { mutableStateOf("") }
  var cls by remember { mutableStateOf("Z-Tech 30-80") }
  var port by remember { mutableStateOf("Houston Ship Channel") }
  var error by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surface,
    title = { Text("Add G&H Tugboat") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text("Tug Name") },
          singleLine = true,
        )
        OutlinedTextField(
          value = mmsi,
          onValueChange = { mmsi = it.filter { c -> c.isDigit() }.take(9) },
          label = { Text("9-digit MMSI") },
          singleLine = true,
        )
        OutlinedTextField(
          value = cls,
          onValueChange = { cls = it },
          label = { Text("Vessel Class") },
          singleLine = true,
        )
        OutlinedTextField(
          value = port,
          onValueChange = { port = it },
          label = { Text("Home Port") },
          singleLine = true,
        )
        if (error != null) {
          Text(error!!, color = Color(0xFFEF4444), fontSize = 12.sp)
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          error = onAdd(name, mmsi, cls, port)
        },
      ) {
        Text("Add Tug")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Cancel")
      }
    },
  )
}

private fun formatDistance(
  userLoc: Pair<Double, Double>?,
  lat: Double?,
  lon: Double?,
  unit: DistanceUnit,
): String? {
  if (userLoc == null || lat == null || lon == null) return null
  val results = FloatArray(1)
  Location.distanceBetween(userLoc.first, userLoc.second, lat, lon, results)
  val value = when (unit) {
    DistanceUnit.MILES -> results[0] / 1609.344f
    DistanceUnit.NAUTICAL_MILES -> results[0] / 1852.0f
  }
  return if (value < 10f) "%.1f %s".format(value, unit.shortUnit) else "${value.toInt()} ${unit.shortUnit}"
}

private fun formatDuration(sinceMs: Long?): String {
  if (sinceMs == null) return ""
  val mins = ((System.currentTimeMillis() - sinceMs).coerceAtLeast(0L)) / 60_000L
  if (mins < 1) return "<1m"
  if (mins < 60) return "${mins}m"
  val hrs = mins / 60
  val rem = mins % 60
  if (hrs < 24) return "${hrs}h ${rem}m"
  return "${hrs / 24}d ${hrs % 24}h"
}

private fun formatAgo(lastSeenMs: Long): String {
  val sec = ((System.currentTimeMillis() - lastSeenMs).coerceAtLeast(0L)) / 1000L
  if (sec < 15) return "Just now"
  if (sec < 60) return "${sec}s ago"
  val mins = sec / 60
  if (mins < 60) return "${mins}m ago"
  return "${mins / 60}h ago"
}
