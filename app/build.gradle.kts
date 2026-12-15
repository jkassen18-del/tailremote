plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.jkassen.tailremote"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.jkassen.tailremote"
        minSdk = 26
        targetSdk = 35
        versionCode = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()
        versionName = "1.0.${System.getenv("GITHUB_RUN_NUMBER") ?: "0"}"
    }

    signingConfigs {
        create("release") {
            storeFile = file("tailremote.jks")
            storePassword = "tailremote"
            keyAlias = "tailremote"
            keyPassword = "tailremote"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true }
    packaging {
        resources { excludes += setOf("META-INF/*.kotlin_module", "META-INF/versions/**") }
    }
}

dependencies {
    implementation("dev.mobile:dadb:2.0.0")
    implementation("androidx.core:core-ktx") {
        version { strictly("1.15.0") }
    }
    implementation("androidx.core:core") {
        version { strictly("1.15.0") }
    }
    implementation("androidx.mediarouter:mediarouter") {
        version { strictly("1.8.1") }
    }
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation(platform("androidx.compose:compose-bom:2024.10.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")
    // Cast 23.0.0 pulls MediaRouter 1.9.0-beta01, which requires AGP 9.1 / compile SDK 37.
    // Keep the current AGP 8.7.3 / compile SDK 35 toolchain on the compatible 22.3.1 line.
    implementation("com.google.android.gms:play-services-cast-framework:22.3.1")
    testImplementation("junit:junit:4.13.2")
}
