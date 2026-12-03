import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "io.github.aolifer.newyeardaydream"
    compileSdk = 35

    // Релизная подпись: путь к ключу и пароли лежат в keystore.properties в корне проекта.
    // Сам файл и ключ — вне репозитория; без файла релизная сборка выходит неподписанной.
    val releaseSigning = Properties().apply {
        val properties = rootProject.file("keystore.properties")
        if (properties.isFile) properties.inputStream().use(::load)
    }

    defaultConfig {
        applicationId = "io.github.aolifer.newyeardaydream"
        minSdk = 21
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
    }

    signingConfigs {
        create("release") {
            if (releaseSigning.getProperty("storeFile") != null) {
                storeFile = rootProject.file(releaseSigning.getProperty("storeFile"))
                storePassword = releaseSigning.getProperty("storePassword")
                keyAlias = releaseSigning.getProperty("keyAlias")
                keyPassword = releaseSigning.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
}

dependencies {
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
}
