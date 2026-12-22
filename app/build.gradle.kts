import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

// Sideload-only release signing (TASK-16). Credentials live in the gitignored
// keystore.properties at the repo root and point at ~/.dogfeed/keystore.jks,
// outside the repo. Without the file the release build still assembles — it
// just stays unsigned — so clean checkouts never break.
val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.exists()) {
        keystorePropertiesFile.inputStream().use { load(it) }
    }
}

android {
    namespace = "tz.co.izwebgroup.dogfeed"
    compileSdk = 37
    compileSdkMinor = 1

    defaultConfig {
        applicationId = "tz.co.izwebgroup.dogfeed"
        minSdk = 26
        targetSdk = 36
        versionCode = 2
        versionName = "1.0.0"
        // Swaps the real DogFeedApplication for Hilt's HiltTestApplication in
        // the instrumentation process (T4.3), so tests get the app's Hilt
        // graph without its start-up side effects (seed/worker/alarms).
        testInstrumentationRunner = "tz.co.izwebgroup.dogfeed.DogFeedTestRunner"
    }

    signingConfigs {
        if (keystorePropertiesFile.exists()) {
            create("release") {
                storeFile = file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            if (keystorePropertiesFile.exists()) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        // SeedDataSource gates demo seeding on BuildConfig.DEBUG.
        buildConfig = true
    }

    testOptions {
        unitTests {
            // Robolectric DAO tests need merged resources / AndroidManifest.
            isIncludeAndroidResources = true
        }
    }
}

ksp {
    // Room exports each schema version as JSON here; commit app/schemas/ to the repo.
    arg("room.schemaLocation", "$projectDir/schemas")
    arg("room.incremental", "true")
}

// DAO tests mix SQL strftime('localtime') with java.time; pin the test JVM (and
// the C tz SQLite reads) to UTC so results don't depend on the host timezone.
tasks.withType<Test>().configureEach {
    environment("TZ", "UTC")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.hilt.android)
    implementation(libs.hilt.navigation.compose)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.hilt.work)
    ksp(libs.androidx.hilt.compiler)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.core)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    implementation(libs.androidx.room.paging)
    // History screen collects the paged+filtered history via collectAsLazyPagingItems (T3.3).
    implementation(libs.androidx.paging.compose)
    ksp(libs.androidx.room.compiler)
    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.room.testing)
    testImplementation(libs.androidx.paging.common)
    testImplementation(libs.androidx.arch.core.testing)

    // Instrumentation (T4.3): DAO/migration tests on a real device SQLite and
    // Compose UI tests against the real app graph.
    androidTestImplementation(libs.androidx.test.junit)
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.hilt.android.testing)
    kspAndroidTest(libs.hilt.compiler)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui)
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    androidTestImplementation(libs.kotlinx.coroutines.test)
}
