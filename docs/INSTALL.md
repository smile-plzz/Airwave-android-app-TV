# Install, build and test

## Install on a TV

Airwave needs Android TV or Google TV with Android 8.0 or newer.

1. Download `Airwave-<version>.apk` from [Releases](https://github.com/smile-plzz/Airwave-android-app-TV/releases/latest).
2. Copy it to the TV with a USB drive or a file-transfer app and open it, or use ADB:

   ```
   adb connect <tv-ip-address>
   adb install -r Airwave-<version>.apk
   ```
3. Allow installs from unknown sources if the TV asks.

The first launch downloads the channel list, about 5 MB. Later launches work from the saved copy.

## Remote control

| Button | While browsing | While watching |
| --- | --- | --- |
| OK | Open | Show or hide controls |
| Hold OK | Channel options | Channel options |
| Up / Down | Move | Open the channel list |
| Left / Right | Move; Left reaches the menu | Seek if the stream allows it, otherwise show controls |
| Channel +/- | Jump a page in lists | Next or previous channel |
| Back | Previous screen | Close the overlay, then leave the player |

## Build

You need JDK 17 or newer and the Android SDK. Gradle downloads the rest.

```
./gradlew assembleDebug          # debug build, installs beside the release
./gradlew testDebugUnitTest      # unit tests
./gradlew lintRelease
./gradlew assembleRelease
```

For a signed release, create `keystore.properties` in the project root. Git ignores it.

```
storeFile=/path/to/release.jks
storePassword=...
keyAlias=...
keyPassword=...
```
