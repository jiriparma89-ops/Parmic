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
    versionCode = (findProperty("parmicVersionCode") as String?)?.toIntOrNull() ?: 5
    versionName = (findProperty("parmicVersionName") as String?) ?: "0.5"
    manifestPlaceholders["appLabel"] = "Parma Fit"
  }
  val signingFile = System.getenv("PARMIC_SIGNING_STORE")
  val signingAlias = System.getenv("PARMIC_SIGNING_ALIAS")
  val signingStorePassword = System.getenv("PARMIC_SIGNING_STORE_PASSWORD")
  val signingKeyPassword = System.getenv("PARMIC_SIGNING_KEY_PASSWORD")
  val canSign = !signingFile.isNullOrBlank() && !signingAlias.isNullOrBlank() &&
    !signingStorePassword.isNullOrBlank() && !signingKeyPassword.isNullOrBlank()
  if (canSign) {
    signingConfigs {
      create("parmicRelease") {
        storeFile = file(signingFile!!)
        storePassword = signingStorePassword
        keyAlias = signingAlias
        keyPassword = signingKeyPassword
      }
    }
  }
  buildTypes {
    getByName("release") {
      if (canSign) signingConfig = signingConfigs.getByName("parmicRelease")
    }
    create("preview") {
      initWith(getByName("debug"))
      applicationIdSuffix = ".preview"
      versionNameSuffix = "-preview"
      manifestPlaceholders["appLabel"] = "Parma Fit Preview"
      matchingFallbacks += listOf("debug")
      if (canSign) signingConfig = signingConfigs.getByName("parmicRelease")
    }
  }
  compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
  kotlinOptions { jvmTarget = "17" }
}
dependencies {
  testImplementation("junit:junit:4.13.2")
  testImplementation("org.json:json:20250107")
  implementation("androidx.activity:activity-ktx:1.10.1")
  implementation("androidx.core:core:1.16.0")
  implementation("androidx.health.connect:connect-client:1.1.0")
  implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.9.0")
  implementation("com.google.mlkit:text-recognition:16.0.1")
  implementation("com.google.mlkit:image-labeling:17.0.9")
  implementation("com.google.android.gms:play-services-code-scanner:16.1.0")
}
