plugins {
    id("com.android.test")
    id("org.jetbrains.kotlin.android")
}

/*
 * Measures the app the way users get it, and records the profile it ships with.
 *
 * It drives the `benchmark` build type of :app — the release build (R8, not
 * debuggable) under its own package, signed with the debug key — so the numbers
 * are the ones a listener sees, and it installs next to the dev and prod apps.
 *
 *   ./gradlew :benchmark:connectedDevBenchmarkAndroidTest
 *
 * See the README beside this file for what each test is for and how the
 * generated profile gets into the app.
 */
android {
    namespace = "com.music.bitchord.benchmark"
    compileSdk = 37

    defaultConfig {
        // Macrobenchmark runs from API 23; the profile generator needs 28.
        minSdk = 28
        targetSdk = 36
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    targetProjectPath = ":app"
    // The test APK instruments the app under test from outside: it carries no
    // code of the app's own.
    experimentalProperties["android.experimental.self-instrumenting"] = true

    // The same flavours as :app, so each benchmark pairs with its own app.
    flavorDimensions += "env"
    productFlavors {
        create("dev") {
            dimension = "env"
            buildConfigField("String", "TARGET_PACKAGE", "\"com.dev.bitchord.benchmark\"")
        }
        create("prod") {
            dimension = "env"
            buildConfigField("String", "TARGET_PACKAGE", "\"com.music.bitchord.benchmark\"")
        }
    }

    buildTypes {
        // Named after :app's build type, which is what it is paired with.
        create("benchmark") {
            isDebuggable = true
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += listOf("release")
        }
    }

    buildFeatures {
        buildConfig = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

// Only the `benchmark` variants mean anything here.
androidComponents {
    beforeVariants(selector().all()) { variant ->
        variant.enable = variant.buildType == "benchmark"
    }
}

dependencies {
    implementation("androidx.test.ext:junit:1.3.0")
    implementation("androidx.test.uiautomator:uiautomator:2.3.0")
    implementation("androidx.benchmark:benchmark-macro-junit4:1.3.4")
    // SimpleCache and its index database, for CacheOpenCostTest.
    implementation("androidx.media3:media3-exoplayer:1.11.0")
}
