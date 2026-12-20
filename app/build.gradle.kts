plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "dev.nova.ubuntumobile"
    compileSdk = 34

    defaultConfig {
        applicationId = "dev.nova.ubuntumobile"
        minSdk = 26
        targetSdk = 34
        versionCode = 2
        versionName = "2.0.0"
        ndk { abiFilters += "arm64-v8a" }
    }

    // Один и тот же ключ для всех сборок, чтобы обновления ставились поверх без потери Ubuntu.
    signingConfigs {
        create("fixed") {
            storeFile = rootProject.file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }
    buildTypes {
        debug { signingConfig = signingConfigs.getByName("fixed") }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    packaging {
        jniLibs {
            // proot запускается как файл из папки нативных библиотек
            useLegacyPackaging = true
            keepDebugSymbols += "**/*.so"
        }
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1,DEPENDENCIES,LICENSE*,NOTICE*}"
    }
}

dependencies {
    implementation("org.apache.commons:commons-compress:1.26.2")
}
