import groovy.json.JsonSlurper
import java.net.URI
import java.security.MessageDigest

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
        versionCode = 14
        versionName = "0.13.0"

        testInstrumentationRunner = "com.retrocam.app.DeviceCheck"

        // The image recognition brings native code for every processor type. Phones use the ARM ones; the
        // check on the emulator asks for x86_64.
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

    androidResources {
        // The phone reads the model straight from the app, which only works without compression.
        noCompress += "tflite"
    }

    packaging {
        // Compressed native code keeps the APK small enough to pass around.
        jniLibs.useLegacyPackaging = true
    }
}

/**
 * Fetches the model of the recognition, which is too large for the repository. It lies in the release that
 * tools/ai/release.txt names, and only the very file that belongs to recognition.json is accepted.
 */
abstract class FetchRecognition : DefaultTask() {
    @get:InputFile
    abstract val listing: RegularFileProperty

    @get:InputFile
    abstract val release: RegularFileProperty

    /** Keeps the file between builds. */
    @get:Internal
    abstract val store: DirectoryProperty

    @get:OutputDirectory
    abstract val folder: DirectoryProperty

    @TaskAction
    fun fetch() {
        val model = (JsonSlurper().parse(listing.get().asFile) as Map<*, *>)["model"] as Map<*, *>
        val name = model["file"] as String
        val wanted = model["sha256"] as String
        val kept = store.get().asFile.apply { mkdirs() }.resolve("$wanted.tflite")
        if (!kept.exists() || digest(kept) != wanted) {
            val tag = release.get().asFile.readText().trim()
            val address = "https://github.com/Vollzanbel/APP_CAM/releases/download/$tag/$name"
            logger.lifecycle("Fetching $address")
            val part = kept.resolveSibling("$wanted.part")
            URI(address).toURL().openStream().use { from -> part.outputStream().use { from.copyTo(it) } }
            check(digest(part) == wanted) { "$address is not the model that recognition.json describes" }
            check(part.renameTo(kept)) { "$kept cannot be written" }
        }
        val target = folder.get().asFile
        target.deleteRecursively()
        target.mkdirs()
        kept.copyTo(target.resolve(name))
    }

    private fun digest(file: File): String {
        val sum = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { from ->
            val block = ByteArray(1 shl 16)
            while (true) {
                val count = from.read(block)
                if (count < 0) break
                sum.update(block, 0, count)
            }
        }
        return sum.digest().joinToString("") { "%02x".format(it) }
    }
}

androidComponents {
    onVariants { variant ->
        val fetch = tasks.register<FetchRecognition>("fetch${variant.name.replaceFirstChar(Char::uppercase)}Recognition") {
            listing = layout.projectDirectory.file("src/main/assets/recognition.json")
            release = rootProject.layout.projectDirectory.file("tools/ai/release.txt")
            store = rootProject.layout.buildDirectory.dir("recognition")
        }
        variant.sources.assets?.addGeneratedSourceDirectory(fetch, FetchRecognition::folder)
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
    implementation(libs.androidx.camera.video)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.litert)

    testImplementation(libs.junit)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
