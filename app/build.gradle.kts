import java.util.Properties
import java.security.MessageDigest

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.hilt)
    alias(libs.plugins.ksp)
}

val localProperties = Properties().apply {
    val localPropertiesFile = rootProject.file("local.properties")
    if (localPropertiesFile.exists()) {
        load(localPropertiesFile.inputStream())
    }
}

val keystorePropertiesFile = listOf(
    rootProject.file("keystore.properties"),
    rootProject.file("../keystore.properties")
).firstOrNull { it.exists() }
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile != null && keystorePropertiesFile.exists()) {
        load(keystorePropertiesFile.inputStream())
    }
}

android {
    namespace = "com.sargam.player"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.sargam.player"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0-beta"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Build config fields for metadata providers
        val lastFmKey = localProperties.getProperty("LASTFM_API_KEY", "")
        val theAudioDbKey = localProperties.getProperty("THEAUDIODB_API_KEY", "")
        val mbContact = localProperties.getProperty("MUSICBRAINZ_CONTACT", "").trim()
        buildConfigField("String", "LASTFM_API_KEY", "\"$lastFmKey\"")
        buildConfigField("String", "THEAUDIODB_API_KEY", "\"$theAudioDbKey\"")
        buildConfigField("String", "MUSICBRAINZ_CONTACT", "\"$mbContact\"")
    }

    signingConfigs {
        create("release") {
            val storeFilePath = keystoreProperties.getProperty("storeFile")?.trim()
            if (!storeFilePath.isNullOrBlank()) {
                storeFile = rootProject.file(storeFilePath)
                storePassword = keystoreProperties.getProperty("storePassword", "")
                keyAlias = keystoreProperties.getProperty("keyAlias", "")
                keyPassword = keystoreProperties.getProperty("keyPassword", "")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            isDebuggable = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = signingConfigs.getByName("release")
        }
        create("releaseLocal") {
            initWith(getByName("release"))
            isMinifyEnabled = true
            isShrinkResources = true
            isDebuggable = false
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += listOf("release")
        }
        debug {
            isMinifyEnabled = false
        }
    }

    applicationVariants.all {
        val variantBuildType = buildType.name
        outputs.all {
            val output = this as? com.android.build.gradle.internal.api.BaseVariantOutputImpl
            if (variantBuildType == "release") {
                output?.outputFileName = "Sargam-v0.1.0-beta.apk"
            } else if (variantBuildType == "releaseLocal") {
                output?.outputFileName = "app-releaseLocal.apk"
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
        freeCompilerArgs = listOf(
            "-opt-in=androidx.compose.material3.ExperimentalMaterial3Api",
            "-opt-in=androidx.compose.foundation.ExperimentalFoundationApi",
            "-opt-in=kotlinx.coroutines.ExperimentalCoroutinesApi"
        )
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }

    sourceSets {
        getByName("androidTest").assets.srcDirs("$projectDir/schemas")
        getByName("test").assets.srcDirs("$projectDir/schemas")
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)

    // Compose BOM & UI
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)
    implementation(libs.androidx.navigation.compose)

    // Hilt Dependency Injection
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.hilt.navigation.compose)

    // Media3 Playback & Session
    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.session)
    implementation(libs.androidx.media3.ui)

    // Room Database
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    // DataStore Preferences
    implementation(libs.androidx.datastore.preferences)

    // Image Loading & Palette
    implementation(libs.coil.compose)
    implementation(libs.coil.svg)
    implementation(libs.androidx.palette.ktx)

    // Blur / Glass
    implementation(libs.haze)
    implementation(libs.haze.materials)

    // Networking & Serialization
    implementation(libs.retrofit)
    implementation(libs.retrofit.kotlinx.serialization)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.newpipe.extractor)

    // WorkManager
    implementation("androidx.work:work-runtime-ktx:2.9.1")

    // JankStats (Performance Metrics for frame timing)
    implementation("androidx.metrics:metrics-performance:1.0.0-beta01")

    // Unit Testing
    testImplementation(libs.junit)
    testImplementation(libs.turbine)
    testImplementation("androidx.work:work-testing:2.9.1")
    testImplementation("androidx.navigation:navigation-testing:2.8.3")
    testImplementation("org.robolectric:robolectric:4.13")
    testImplementation("androidx.test:core:1.6.1")
    testImplementation("androidx.room:room-testing:2.6.1")
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.ui.test.junit4)
    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)
}

gradle.taskGraph.whenReady {
    val hasReleaseBuildTask = allTasks.any { task ->
        task.name in listOf("assembleRelease", "validateSigningRelease", "packageRelease")
    }
    if (hasReleaseBuildTask) {
        val propsFile = keystorePropertiesFile
        if (propsFile == null || !propsFile.exists()) {
            throw GradleException("Release build failed: 'keystore.properties' is missing. Please create keystore.properties (in project root or parent directory) with storeFile, storePassword, keyAlias, and keyPassword.")
        }
        val requiredKeys = listOf("storeFile", "storePassword", "keyAlias", "keyPassword")
        val missingKeys = requiredKeys.filter { keystoreProperties.getProperty(it).isNullOrBlank() }
        if (missingKeys.isNotEmpty()) {
            throw GradleException("Release build failed: '${propsFile.name}' is missing required keys: ${missingKeys.joinToString(", ")}.")
        }
        val storeFilePath = keystoreProperties.getProperty("storeFile").trim()
        if (!rootProject.file(storeFilePath).exists()) {
            throw GradleException("Release build failed: 'storeFile' in keystore.properties does not exist at $storeFilePath.")
        }
    }
}

tasks.matching { it.name == "assembleRelease" }.configureEach {
    doLast {
        val releaseApk = file("${layout.buildDirectory.get().asFile}/outputs/apk/release/Sargam-v0.1.0-beta.apk")
        if (releaseApk.exists()) {
            val md = MessageDigest.getInstance("SHA-256")
            val digest = md.digest(releaseApk.readBytes())
            val hexString = digest.joinToString("") { byte -> "%02x".format(byte) }
            println("==================================================")
            println("Release APK: ${releaseApk.absolutePath}")
            println("SHA-256: $hexString")
            println("==================================================")
        }
    }
}
