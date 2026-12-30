plugins {
    id("com.android.application")
    kotlin("android")
}

android {
    buildFeatures { viewBinding = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    namespace = "dev.securehlstransport.demo"
    compileSdk { version = release(36) { minorApiLevel = 1 } }
    defaultConfig {
        minSdk = 23
        targetSdk = 36
        versionCode = 1
        versionName = providers.gradleProperty("releaseVersion").get()
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(project(":library"))
    implementation("androidx.media3:media3-datasource-okhttp:1.8.0")
}

