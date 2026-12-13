plugins {
  id("com.android.application")
  id("org.jetbrains.kotlin.android")
}
val releaseSigningConfigured = listOf(
  "PARMIC_KEYSTORE_PATH", "PARMIC_KEYSTORE_PASSWORD",
  "PARMIC_KEY_ALIAS", "PARMIC_KEY_PASSWORD"
).all { !System.getenv(it).isNullOrBlank() }

android {
  if (releaseSigningConfigured) {
    signingConfigs {
      create("parmicRelease") {
        storeFile = file(System.getenv("PARMIC_KEYSTORE_PATH"))
        storePassword = System.getenv("PARMIC_KEYSTORE_PASSWORD")
        keyAlias = System.getenv("PARMIC_KEY_ALIAS")
        keyPassword = System.getenv("PARMIC_KEY_PASSWORD")
      }
    }
    buildTypes.getByName("release").signingConfig = signingConfigs.getByName("parmicRelease")
  }
  namespace = "cz.parma.fit"
  compileSdk = 36
  defaultConfig {
    applicationId = "cz.parma.fit"
    minSdk = 28
    targetSdk = 35
    versionCode = 5
    versionName = "0.5"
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