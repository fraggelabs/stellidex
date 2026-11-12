// Tar fram appens Baseline Profile och mäter kallstarten (körs på en ansluten telefon/emulator).
//
//   Profil:     gradlew :app:generateBaselineProfile
//   Mätning:    gradlew :baselineprofile:connectedBenchmarkReleaseAndroidTest
//
// Med flera enheter anslutna: välj en med ANDROID_SERIAL=<id>.
plugins {
    alias(libs.plugins.android.test)
    alias(libs.plugins.baselineprofile)
}

android {
    namespace = "com.stellidex.baselineprofile"
    compileSdk {
        version = release(37)
    }
    defaultConfig {
        minSdk = 33
        targetSdk = 37
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    targetProjectPath = ":app"
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

baselineProfile {
    useConnectedDevices = true
}

dependencies {
    implementation(libs.androidx.test.ext.junit)
    implementation(libs.androidx.test.uiautomator)
    implementation(libs.androidx.benchmark.macro.junit4)
}
