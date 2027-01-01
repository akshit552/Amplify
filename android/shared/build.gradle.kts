plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.amplify.shared"
    compileSdk = 36

    defaultConfig {
        minSdk = 23
        consumerProguardFiles("consumer-rules.pro")
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    api(platform("androidx.compose:compose-bom:2025.04.01"))
    api("androidx.compose.ui:ui")
    api("androidx.compose.ui:ui-graphics")
    api("androidx.compose.ui:ui-tooling-preview")
    api("androidx.compose.foundation:foundation")
    api("androidx.compose.material3:material3")
    api("androidx.compose.material:material-icons-extended")
    api("androidx.core:core-ktx:1.16.0")
    api("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    api("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    api("androidx.activity:activity-compose:1.10.1")
    api("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.1")
    api("com.squareup.okhttp3:okhttp:4.12.0")
    api("io.coil-kt:coil-compose:2.7.0")
    api("com.google.zxing:core:3.5.3")
    api("androidx.browser:browser:1.8.0")
    api("androidx.webkit:webkit:1.13.0")
    testImplementation("junit:junit:4.13.2")
}
