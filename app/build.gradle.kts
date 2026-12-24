plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "io.github.efimov_r.ultraping"
    buildToolsVersion = "37.0.0"
    compileSdk = 37
    compileSdkMinor = 2

    defaultConfig {
        applicationId = "io.github.efimov_r.ultraping"
        minSdk = 34 // Android 14: shortService без веток под старые версии
        targetSdk = 36 // на 37 локальная сеть только с разрешением ACCESS_LOCAL_NETWORK
        versionCode = 1
        versionName = "0.1"
    }

    buildFeatures {
        compose = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.getByName("debug") // своего ключа пока нет
        }
    }
}

val composeBomVersion = "2026.09.00"
val lifecycleVersion = "2.11.0"
val coroutinesVersion = "1.11.0"

dependencies {
    // Compose
    implementation(platform("androidx.compose:compose-bom:$composeBomVersion"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")
    implementation("androidx.activity:activity-compose:1.13.0")

    // Lifecycle
    implementation("androidx.lifecycle:lifecycle-runtime-compose:$lifecycleVersion")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:$lifecycleVersion")

    // Coroutines
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:$coroutinesVersion")

    // Настройки и последний результат
    implementation("androidx.datastore:datastore-preferences:1.3.0")

    // Проверки по расписанию
    implementation("androidx.work:work-runtime:2.11.0")

    implementation("androidx.core:core-ktx:1.19.1")
}