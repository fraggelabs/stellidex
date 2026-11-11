plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "com.stellidex.core.sensors"
    compileSdk {
        version = release(37)
    }
    defaultConfig {
        minSdk = 33
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    implementation(libs.kotlinx.coroutines.android)
    // Fused Orientation Provider: telefonens riktning med felmått.
    implementation(libs.play.services.location)
    testImplementation(libs.junit)
}
