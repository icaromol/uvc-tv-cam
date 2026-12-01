plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val releaseKeystore = file(System.getenv("UVC_KEYSTORE") ?: "/keystore/release.jks")

android {
    namespace = "io.github.icaromol.uvctvcam"
    compileSdk = 34

    defaultConfig {
        applicationId = "io.github.icaromol.uvctvcam"
        minSdk = 30
        targetSdk = 34
        versionCode = 100
        versionName = "0.1.0"
    }

    signingConfigs {
        if (releaseKeystore.exists()) create("release") {
            storeFile = releaseKeystore
            storePassword = System.getenv("UVC_KEYSTORE_PASSWORD")
            keyAlias = System.getenv("UVC_KEY_ALIAS")
            keyPassword = System.getenv("UVC_KEYSTORE_PASSWORD")
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.findByName("release")
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    packaging {
        resources.excludes += setOf(
            "/META-INF/{AL2.0,LGPL2.1}",
            "/META-INF/INDEX.LIST",
            "/META-INF/io.netty.versions.properties",
        )
    }
}

kotlin {
    jvmToolchain(17)
    compilerOptions { allWarningsAsErrors = true }
}

dependencies {
    implementation("io.ktor:ktor-server-core:3.6.2")
    implementation("io.ktor:ktor-server-cio:3.6.2")
    implementation("io.ktor:ktor-server-auth:3.6.2")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")
    testImplementation("junit:junit:4.13.2")
}
