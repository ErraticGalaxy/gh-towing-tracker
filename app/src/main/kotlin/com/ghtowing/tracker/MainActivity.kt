package com.ghtowing.tracker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ghtowing.tracker.ui.BrandedSplashScreen
import com.ghtowing.tracker.ui.TrackerApp
import com.ghtowing.tracker.ui.TrackerViewModel
import com.ghtowing.tracker.ui.theme.GHTowingTrackerTheme
import kotlinx.coroutines.delay
import org.osmdroid.config.Configuration
import java.io.File

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)

    // Configure OSMDroid tile cache & user agent
    Configuration.getInstance().apply {
      userAgentValue = packageName
      osmdroidBasePath = File(cacheDir, "osmdroid")
      osmdroidTileCache = File(cacheDir, "osmdroid/tiles")
    }

    enableEdgeToEdge()
    setContent {
      val vm: TrackerViewModel = viewModel()
      val themeMode by vm.themeMode.collectAsState()
      var showSplash by rememberSaveable { mutableStateOf(true) }

      LaunchedEffect(Unit) {
        if (showSplash) {
          delay(1500)
          showSplash = false
        }
      }

      GHTowingTrackerTheme(themeMode = themeMode) {
        Surface(
          modifier = Modifier.fillMaxSize(),
          color = MaterialTheme.colorScheme.background,
        ) {
          Box(modifier = Modifier.fillMaxSize()) {
            TrackerApp(vm = vm)
            AnimatedVisibility(
              visible = showSplash,
              exit = fadeOut(animationSpec = tween(420)),
            ) {
              BrandedSplashScreen()
            }
          }
        }
      }
    }
  }
}
