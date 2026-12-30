## Secure HLS Transport

[![JitPack](https://jitpack.io/v/Internet-Innovations-Foundation/Secure-HLS-Transport.svg)](https://jitpack.io/#Internet-Innovations-Foundation/Secure-HLS-Transport)

***Secure HLS Transport*** lets your Android app supply AES-128 keys directly to ExoPlayer. The HLS playlist identifies each key by URI, and your app provides the matching key from its API. AndroidX Media3 handles segment decryption and playback.

The library supports Android API 23 and later. It uses Media3's HTTP loader by default and accepts a custom `DataSource.Factory`.

## Installation

Add JitPack to the repositories in your project's settings file.

***settings.gradle***

```groovy
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
        maven { url 'https://jitpack.io' }
    }
}
```

or ***settings.gradle.kts***

```kotlin
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
        maven { url = uri("https://jitpack.io") }
    }
}
```

Add the dependency to your application module.

***build.gradle***

```groovy
implementation 'com.github.Internet-Innovations-Foundation:Secure-HLS-Transport:1.0.0'
```

or ***build.gradle.kts***

```kotlin
implementation("com.github.Internet-Innovations-Foundation:Secure-HLS-Transport:1.0.0")
```

## Configuration

For a stream that uses one key, obtain the playlist URL, key URI and Base64-encoded key from your API. Pass them to `EncryptedHls` when starting playback.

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

The key URI must match the resolved URI in `#EXT-X-KEY` exactly. For example, if the playlist contains `URI="appkey://stream-42"`, pass `appkey://stream-42` as `keyUri`. The key must decode to 16 bytes. An invalid key can throw `IllegalArgumentException` during source creation.

When both values are present, unknown key URIs fail locally. If either value is null or blank, Media3 uses standard HLS behavior and may fetch keys declared in the playlist.

## Key Rotation

If your stream changes keys during playback, supply a `KeyProvider` that looks up each requested URI. For example, use a map of URI strings to Base64 keys returned by your API.

```kotlin
val source = EncryptedHls.createMediaSource(playlistUrl) { uri ->
    keysByUri[uri]
}
```

Use a unique URI for each new key because Media3 caches keys by URI. The provider can run concurrently on loading threads. Only resolve trusted URIs. Returning null or blank fails the key request.

## Custom Data Sources

To reuse an existing OkHttp client, add `androidx.media3:media3-datasource-okhttp:1.8.0` to the app module and pass its Media3 adapter to the library.

```kotlin
import androidx.media3.datasource.okhttp.OkHttpDataSource

val upstream = OkHttpDataSource.Factory(client)
val source = EncryptedHls.createMediaSource(playlistUrl, keyUri, keyBase64, upstream)
```

For rotating keys, pass the same factory before the provider.

```kotlin
val source = EncryptedHls.createMediaSource(playlistUrl, upstream) { uri ->
    keysByUri[uri]
}
```

## Demo Application

[Exo HLS](demo/src/main/java/dev/securehlstransport/demo/MainActivity.kt) shows how to use ExoPlayer with OkHttp and application-supplied keys. Enter an HTTPS playlist URL and one URI and Base64 key per line, separated by a space. Leave the key field empty for standard HLS. Tap **Play** to start playback.

<details>
<summary>Build and install locally</summary>

Use JDK 17 and Android SDK Platform 36.1. Run these commands from the project root. On Windows, replace `bash gradlew` with `.\gradlew.bat`.

```sh
bash gradlew :library:publishToMavenLocal
bash gradlew :library:assembleRelease :library:lintRelease :demo:assembleDebug
```

For local testing, add `mavenLocal()` to the consuming project's repositories and use version `1.0.0`. The AAR is in `library/build/outputs/aar/` and the APK is in `demo/build/outputs/apk/debug/`. If you distribute the AAR alone, declare `androidx.media3:media3-exoplayer-hls:1.8.0` in the consuming app.

</details>
