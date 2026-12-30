plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    `maven-publish`
}

android {
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    namespace = "dev.securehlstransport"
    compileSdk { version = release(36) { minorApiLevel = 1 } }
    defaultConfig { minSdk = 23 }
    publishing {
        singleVariant("release") { withSourcesJar() }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    api(libs.media3.exoplayer.hls)
    api(libs.media3.datasource.okhttp)
}

afterEvaluate {
    publishing.publications.create<MavenPublication>("release") {
        from(components["release"])
        groupId = "com.github.Internet-Innovations-Foundation"
        artifactId = rootProject.name
        version = providers.gradleProperty("releaseVersion").get()
    }
}

