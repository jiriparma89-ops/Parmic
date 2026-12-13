plugins {
  id("com.android.application")
  id("org.jetbrains.kotlin.android")
}
android {
  namespace = "cz.parma.fit"
  compileSdk = 36
  defaultConfig {
    applicationId = "cz.parma.fit"
    minSdk = 28
    targetSdk = 35
    versionCode = 5
    versionName = "0.5"
    manifestPlaceholders["appLabel"] = "Parma Fit"
  }
  buildTypes {
    create("preview") {
      initWith(getByName("debug"))
      applicationIdSuffix = ".preview"
      versionNameSuffix = "-preview"
      manifestPlaceholders["appLabel"] = "Parma Fit Preview"
      matchingFallbacks += listOf("debug")
    }
  }
  compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
  kotlinOptions { jvmTarget = "17" }
}
dependencies {
  implementation("androidx.activity:activity-ktx:1.10.1")
  implementation("androidx.health.connect:connect-client:1.1.0")
  implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.9.0")
  implementation("com.google.mlkit:text-recognition:16.0.1")
}