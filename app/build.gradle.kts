plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// Fixed signing key so every build can update the previous one. CI restores it from the
// BEATLAB_KEYSTORE_B64 secret; local builds without it fall back to the debug key.
val beatlabKeystore: String? = System.getenv("BEATLAB_KEYSTORE")
val beatlabKeystorePassword: String = System.getenv("BEATLAB_KEYSTORE_PASSWORD") ?: "beatlab-sideload"

android {
    namespace = "com.beatlab.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.beatlab.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 5
        versionName = "0.1.4"

        externalNativeBuild {
            cmake {
                arguments += listOf("-DANDROID_STL=c++_shared")
                cppFlags += listOf("-std=c++17", "-O2")
            }
        }
        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a")
        }
    }

    signingConfigs {
        if (beatlabKeystore != null) {
            create("beatlab") {
                storeFile = file(beatlabKeystore)
                storePassword = beatlabKeystorePassword
                keyAlias = "beatlab"
                keyPassword = beatlabKeystorePassword
            }
        }
    }

    buildTypes {
        debug {
            if (beatlabKeystore != null) signingConfig = signingConfigs.getByName("beatlab")
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = if (beatlabKeystore != null) signingConfigs.getByName("beatlab") else signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
        prefab = true
    }
    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.22.1"
        }
    }
    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.oboe)
    debugImplementation(libs.androidx.compose.ui.tooling)
    testImplementation(libs.junit)
}
