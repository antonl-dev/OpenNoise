<div align="center">
  <img src="fastlane/metadata/android/en-US/images/icon.png" width="128" alt="OpenNoise Icon" />
  <h1>OpenNoise</h1>
  <p>An open-source (GPL-3.0) music genre discovery app for <strong>Android</strong> and <strong>iOS (Beta)</strong>, inspired by <a href="https://everynoise.com">Every Noise at Once</a>.</p>
</div>

## Screenshot
<div align="center">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/1_opennoise.png" width="280" alt="OpenNoise Screenshot" />
</div>

## Features
- **Interactive 120fps Genre Map:** Smooth pinch-to-zoom, fling inertia, parabolic fly-over animations, and pan across 5,453 genres with zero label flicker.
- **Instant Search & Played History:** Search any micro-genre or revisit recently played genres via the compact history pill strip.
- **30-Second Audio Previews:** Streams 30s clips via public iTunes Search and Deezer APIs with album artwork and multi-track skip (`←` / `→`)—zero backend server required.
- **Time Travel (Era Filter):** Filter previews by decade (`70s` through `2020s`).
- **Offline Nearby Genres & Saved Favorites:** Discover sonically neighboring genres offline and bookmark favorites locally.
- **Music App Deep Links:** Open any genre directly in **Spotify**, **YouTube Music** (including custom-package clients), **Apple Music**, **SoundCloud**, **Deezer**, **Tidal**, or **Bandcamp**.
- **Themes:** Supports **System**, **Dark (OLED)**, and **Light** modes.

## Install

### Android
#### Obtainium (Recommended for Auto-Updates)
1. Install [Obtainium](https://obtainium.im/).
2. Tap **Add App** and paste:
   ```
   https://github.com/antonl-dev/OpenNoise
   ```
   *(Or import [`obtainium.json`](obtainium.json) directly in Obtainium.)*

#### Direct APK
Download the latest signed `app-release.apk` from [GitHub Releases](https://github.com/antonl-dev/OpenNoise/releases).

### iOS (Beta)
> [!NOTE]
> iOS support is currently in **Beta** — built with Kotlin Multiplatform + native SwiftUI and distributed as an unsigned `.ipa` for sideloading. Real-device testing has been limited, so bug reports are welcome.

1. Download `OpenNoise.ipa` from [GitHub Releases](https://github.com/antonl-dev/OpenNoise/releases).
2. Sideload it using **AltStore**, **SideStore**, **Sideloadly**, or **TrollStore**.

## Tech Stack
- **Shared Core:** Kotlin Multiplatform (`:shared` — genre dataset, 2D map & 3D globe state, audio preview fetching, local persistence)
- **Android:** Jetpack Compose (Material 3) + `Media3` (`ExoPlayer`)
- **iOS (Beta):** Native SwiftUI (`iosApp/`) + `AVFoundation`
- **Static Analysis:** `detekt` (`config/detekt/detekt.yml`) & `swiftlint`
- **License:** [GNU General Public License v3.0](LICENSE)

## Data Attribution
Genre coordinates and colors are sourced from the open-source [EveryNoise-Watch](https://github.com/AyrtonB/EveryNoise-Watch) archive of Glenn McDonald's *Every Noise at Once*. OpenNoise is an independent community project and is not affiliated with Spotify or Every Noise at Once.

## Building
### Android
```bash
./gradlew assembleDebug
# Or for signed release:
./gradlew assembleRelease
```

### iOS (macOS + Xcode)
Open `iosApp/iosApp.xcodeproj` in Xcode, or build an unsigned `OpenNoise.ipa` from the terminal (see also [`.github/workflows/ios-ipa.yml`](.github/workflows/ios-ipa.yml)):
```bash
# 1. Build the Kotlin/Native shared.framework for arm64 iOS
./gradlew :shared:linkReleaseFrameworkIosArm64

# 2. Build the unsigned .app (using -target avoids requiring a connected device/simulator runtime)
xcodebuild -project iosApp/iosApp.xcodeproj \
  -target iosApp \
  -configuration Release \
  -sdk iphoneos \
  SYMROOT="$PWD/build/iosOut" \
  CODE_SIGN_IDENTITY="" CODE_SIGNING_REQUIRED=NO CODE_SIGNING_ALLOWED=NO \
  build

# 3. Package into OpenNoise.ipa
rm -rf build/Payload OpenNoise.ipa
mkdir -p build/Payload
cp -R build/iosOut/Release-iphoneos/OpenNoise.app build/Payload/
(cd build && zip -r -y ../OpenNoise.ipa Payload)
```
