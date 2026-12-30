# Secure HLS Transport

[![JitPack](https://jitpack.io/v/Internet-Innovations-Foundation/Secure-HLS-Transport.svg)](https://jitpack.io/#Internet-Innovations-Foundation/Secure-HLS-Transport)

Play AES-128 HLS on Android API 23+ with keys supplied by your application. The app maps a resolved HLS key URI to a Base64-encoded 16-byte key. Media3 handles segment decryption and playback.

## Install

Add JitPack to the existing repositories in `settings.gradle.kts`:

```kotlin
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
        maven { url = uri("https://jitpack.io") }
    }
}
```

Use the published Git tag as the version. For tag `1.0.0`, add this entry to the corresponding sections in `gradle/libs.versions.toml`:

```toml
[versions]
secureHlsTransport = "1.0.0"

[libraries]
secureHlsTransport = { module = "com.github.Internet-Innovations-Foundation:Secure-HLS-Transport", version.ref = "secureHlsTransport" }
```

In `app/build.gradle.kts`:

```kotlin
dependencies {
    implementation(libs.secureHlsTransport)
}
```

Without a version catalog, use this dependency instead:

```kotlin
implementation("com.github.Internet-Innovations-Foundation:Secure-HLS-Transport:1.0.0")
```

The Maven publication exposes Media3 ExoPlayer HLS and the OkHttp data source adapter transitively. See the [version catalog](gradle/libs.versions.toml) for the versions used to build this project.

## Play a stream with one key

Obtain the playlist URL, resolved key URI and Base64 key from your API. For example, a playlist entry with `URI="appkey://stream-42"` matches the exact string `appkey://stream-42`. Resolve relative key references against the media playlist URL.

```kotlin
import dev.securehlstransport.EncryptedHls

val source = EncryptedHls.createMediaSource(
    playlistUrl = playlistUrl,
    keyUri = keyUri,
    keyBase64 = keyBase64
)
player.setMediaSource(source)
player.prepare()
player.play()
```

With both parameters supplied, a malformed key throws `IllegalArgumentException` during source creation. An unexpected URI fails locally during loading.

**If either parameter is null or blank**, Media3 uses standard HLS loading and can fetch keys from the playlist. Validate both fields before calling this overload when your app must provide every key.

## Rotate keys

Use a distinct URI for each key because Media3 may cache keys by URI. Supply a thread-safe lookup scoped to the current stream. The callback runs on loading threads and requests can overlap.

```kotlin
val source = EncryptedHls.createMediaSource(playlistUrl) { uri ->
    keysByUri[uri]
}
```

Return null or blank for unknown URIs. Missing and invalid keys surface as playback load errors. Only resolve trusted URIs.

## Use an existing HTTP client or proxy

By default the library uses Media3's HTTP data source. Pass a factory to route playlists and segments through the same client as your application. When a provider is supplied, the library resolves HLS AES-128 keys in memory.

```kotlin
import androidx.media3.datasource.okhttp.OkHttpDataSource

val upstream = OkHttpDataSource.Factory(client)
val source = EncryptedHls.createMediaSource(playlistUrl, upstream) { uri ->
    keysByUri[uri]
}
```

For a single key use `EncryptedHls.createMediaSource(playlistUrl, keyUri, keyBase64, upstream)`.

## Run the demo

[Exo HLS](demo/src/main/java/dev/securehlstransport/demo/MainActivity.kt) uses the local library module. Run `:demo` from Android Studio or connect an Android device and run `bash gradlew :demo:installDebug`. On Windows use `.\gradlew.bat` in place of `bash gradlew`.

1. Enter an HTTPS playlist URL.
2. Leave the key field empty for standard HLS. For one key, enter a URI and its Base64 value separated by a space. For rotation, enter one pair per line. Duplicate URIs and keys that decode to a length other than 16 bytes are rejected.
3. Tap **Play**. The demo displays the playback state and the selected or requested key URI. Video appears when the stream has a video track. Audio-only streams play without a picture.
4. Tap **Stop** to stop playback. Leaving the activity releases the player. Tap **Play** again after returning.

## Build and test locally

Use JDK 17 and Android SDK Platform 36.1. The release version defaults to the value in [gradle.properties](gradle.properties). JitPack passes the Git tag as `releaseVersion` in [jitpack.yml](jitpack.yml).

```sh
bash gradlew :library:assembleRelease :library:lintRelease :demo:assembleDebug :demo:lintDebug
bash gradlew :library:publishToMavenLocal
```

For local integration, add `mavenLocal()` before JitPack in the consuming project's repositories and use the same version as the local publication. Remove that repository when verifying the remote artifact.

- Library AAR: `library/build/outputs/aar/library-release.aar`
- Demo APK: `demo/build/outputs/apk/debug/demo-debug.apk`

A standalone AAR omits Maven dependency metadata. When using the file directly, declare the Media3 HLS module and the OkHttp adapter in the app using the versions in the catalog.
