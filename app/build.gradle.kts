import java.util.Properties

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.compose.compiler)
  alias(libs.plugins.kotlin.serialization)
}

val localProps = Properties().apply {
  val file = rootProject.file("local.properties")
  if (file.exists()) {
    file.inputStream().use { load(it) }
  }
}
val bakedAisKey = (localProps.getProperty("AISSTREAM_API_KEY") ?: "")
  .trim()
  .replace("\\", "\\\\")
  .replace("\"", "\\\"")
val bakedUpdateUrl = (localProps.getProperty("UPDATE_URL") ?: "")
  .trim()
  .replace("\\", "\\\\")
  .replace("\"", "\\\"")
val bakedMapsKey = (localProps.getProperty("MAPS_API_KEY") ?: "").trim()
val bakedRelayUrl = (localProps.getProperty("RELAY_URL") ?: "")
  .trim()
  .trimEnd('/')
  .replace("\\", "\\\\")
  .replace("\"", "\\\"")

android {
  namespace = "com.ghtowing.tracker"
  compileSdk = 36
  defaultConfig {
    applicationId = "com.ghtowing.tracker"
    minSdk = 26
    targetSdk = 36
    versionCode = 11
    versionName = "0.11-alpha"
    buildConfigField("String", "AISSTREAM_API_KEY", "\"$bakedAisKey\"")
    buildConfigField("String", "UPDATE_URL", "\"$bakedUpdateUrl\"")
    buildConfigField("String", "RELAY_URL", "\"$bakedRelayUrl\"")
    manifestPlaceholders["MAPS_API_KEY"] = bakedMapsKey
  }

  buildTypes {
    release {
      isMinifyEnabled = false
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
    }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
  }
  buildFeatures {
    compose = true
    aidl = false
    buildConfig = true
    shaders = false
  }

  packaging {
    resources {
      excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
  }
}

kotlin {
  jvmToolchain(17)
}

dependencies {
  val composeBom = platform(libs.androidx.compose.bom)
  implementation(composeBom)

  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.activity.compose)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.viewmodel.compose)

  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.material.icons.extended)
  debugImplementation(libs.androidx.compose.ui.tooling)

  implementation(libs.kotlinx.serialization.json)
  implementation(libs.okhttp)
  implementation(libs.maps.compose)
  implementation(libs.maps.compose.utils)
  implementation(libs.play.services.maps)

  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
}
