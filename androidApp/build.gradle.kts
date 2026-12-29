plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
}

android {
    namespace = "flashmember.android"
    compileSdk {
        version = release(libs.versions.android.compileSdk.asProvider().get().toInt()) {
            minorApiLevel = libs.versions.android.compileSdk.minor.get().toInt()
        }
    }

    defaultConfig {
        // Test builds have an id of their own. The key below is public, so an app from the Play Store, signed
        // with a secret key, could never replace them. This way the two can be on a phone together.
        applicationId = "io.github.oliverjuhasz.flashmember.test"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        // Every GitHub build counts up, so that it installs over the one before.
        versionCode = System.getenv("GITHUB_RUN_NUMBER")?.toInt() ?: 1
        versionName = "1.0"
    }

    signingConfigs {
        // One fixed key for every test build, so that a newer one installs over an older one and keeps
        // its data. It is public on purpose and protects nothing: the Play Store gets a secret key.
        create("testBuilds") {
            storeFile = file("test-builds.jks")
            storePassword = "flashmember"
            keyAlias = "test-builds"
            keyPassword = "flashmember"
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs["testBuilds"]
        }
        release {
            signingConfig = signingConfigs["testBuilds"]
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }

    buildFeatures {
        compose = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    implementation(project(":ui"))
    implementation(libs.androidx.activity.compose)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.androidx.work.runtime)
}
