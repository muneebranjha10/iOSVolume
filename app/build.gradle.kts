plugins { id("com.android.application") }
android {
    namespace = "com.s23hype.iosvolume"
    compileSdk { version = release(36) }
    defaultConfig { applicationId = "com.s23hype.iosvolume"; minSdk = 35; targetSdk = 36; versionCode = 102; versionName = "1.1.6" }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    buildTypes { debug { isMinifyEnabled = false } }
}
dependencies { compileOnly("io.github.libxposed:api:102.0.0") }