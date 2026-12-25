plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.retrocam.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.retrocam.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 11
        versionName = "0.10.0"

        testInstrumentationRunner = "com.retrocam.app.DeviceCheck"

        // The image recognition brings about 10 MB of native code per processor type. Phones use the ARM
        // ones; the check on the emulator asks for x86_64.
        ndk {
            abiFilters += providers.gradleProperty("retrocam.abis").getOrElse("arm64-v8a,armeabi-v7a").split(",")
        }
    }

    buildTypes {
        release {
            // The key every version was signed with, so the phone accepts the new one as an update.
            signingConfig = signingConfigs.getByName("debug")
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    // The check on the emulator runs the same build as the phones.
    testBuildType = "release"

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
    }

    packaging {
        // Compressed native code keeps the APK small enough to pass around.
        jniLibs.useLegacyPackaging = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)

    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.mlkit.image.labeling)

    testImplementation(libs.junit)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
