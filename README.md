<div align="center">
  <img src="fastlane/metadata/android/en-US/images/icon.png" width="128" alt="OpenNoise Icon" />
  <h1>OpenNoise</h1>
  <p>An open-source (GPL-3.0) Android music genre discovery app inspired by <a href="https://everynoise.com">Every Noise at Once</a>.</p>
</div>

## Screenshots
| Map & Mini-Player | History Pills | Settings |
| :---: | :---: | :---: |
| <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/1_map_player.png" width="240" alt="Map and Mini-Player" /> | <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/2_history_pills.png" width="240" alt="History Pills" /> | <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/3_settings.png" width="240" alt="Settings" /> |

## Features
- **Interactive 120fps Genre Map:** Smooth pinch-to-zoom, fling inertia, parabolic fly-over animations, and pan across 5,453 genres with zero label flicker.
- **Instant Search & Played History:** Search any micro-genre or revisit recently played genres via the compact history pill strip.
- **30-Second Audio Previews:** Streams 30s clips via public iTunes Search and Deezer APIs with album artwork and multi-track skip (`←` / `→`)—zero backend server required.
- **Time Travel (Era Filter):** Filter previews by decade (`70s` through `2020s`).
- **Offline Nearby Genres & Saved Favorites:** Discover sonically neighboring genres offline and bookmark favorites locally.
- **Music App Deep Links:** Open any genre directly in **Spotify**, **YouTube Music** (including custom-package clients), **Apple Music**, **SoundCloud**, **Deezer**, **Tidal**, or **Bandcamp**.
- **Themes:** Supports **System**, **Dark (OLED)**, and **Light** modes.

## Install

### Obtainium (Recommended for Auto-Updates)
1. Install [Obtainium](https://obtainium.im/).
2. Tap **Add App** and paste:
   ```
   https://github.com/antonl-dev/OpenNoise
   ```
   *(Or import [`obtainium.json`](obtainium.json) directly in Obtainium.)*

### Direct APK
Download the latest signed `app-release.apk` from [GitHub Releases](https://github.com/antonl-dev/OpenNoise/releases).

## Tech Stack
- **Language:** Kotlin
- **UI:** Jetpack Compose (Material 3) + custom `Canvas` scatter-plot renderer
- **Audio:** Android `Media3` (`ExoPlayer`)
- **Static Analysis:** `detekt` (`config/detekt/detekt.yml`)
- **License:** [GNU General Public License v3.0](LICENSE)

## Data Attribution
Genre coordinates and colors are sourced from the open-source [EveryNoise-Watch](https://github.com/AyrtonB/EveryNoise-Watch) archive of Glenn McDonald's *Every Noise at Once*. OpenNoise is an independent community project and is not affiliated with Spotify or Every Noise at Once.

## Building
```bash
./gradlew assembleDebug
# Or for signed release:
./gradlew assembleRelease
```
