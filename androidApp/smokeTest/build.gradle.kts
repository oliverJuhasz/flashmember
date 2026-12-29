plugins {
    alias(libs.plugins.android.test)
}

// Tries the finished app on a phone or emulator: the same release build that is offered for download.
// It runs in a process of its own, so that it can close the app the way Android does.
android {
    namespace = "flashmember.smoketest"
    compileSdk {
        version = release(libs.versions.android.compileSdk.asProvider().get().toInt()) {
            minorApiLevel = libs.versions.android.compileSdk.minor.get().toInt()
        }
    }
    targetProjectPath = ":androidApp"
    experimentalProperties["android.experimental.self-instrumenting"] = true

    defaultConfig {
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        create("release") {
            signingConfig = signingConfigs["debug"]
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

androidComponents {
    beforeVariants { it.enable = it.buildType == "release" }
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    implementation(libs.androidx.test.runner)
    implementation(libs.androidx.test.junit)
    implementation(libs.androidx.uiautomator)
}
