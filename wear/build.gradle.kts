plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.example.recstatus"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        // The Data Layer needs the same applicationId and signing key as the phone app.
        applicationId = "com.example.recstatus"
        minSdk = 36
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    sourceSets {
        getByName("main") { kotlin.directories.add("../shared") }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.wear.ongoing)
    implementation(libs.play.services.wearable)
    testImplementation(libs.junit)
}
