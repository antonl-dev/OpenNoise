# OpenNoise

An open-source (GPL-3.0) Android music genre discovery app inspired by [Every Noise at Once](https://everynoise.com).

## Features
- **Interactive 2D Genre Map:** Smooth, GPU-accelerated pinch-to-zoom and pan across 5,400+ genres rendered on Jetpack Compose `Canvas` with viewport culling.
- **Instant Fuzzy Search & Random Jump:** Quickly locate any micro-genre or jump to a random genre for serendipitous discovery.
- **30-Second Audio Previews:** Streams 30-second previews via the public iTunes Search API using Android `Media3` (`ExoPlayer`)—zero backend server required.
- **Deep Links:** Open any genre directly in **Spotify** or **YouTube Music**.
- **100% Offline Map:** Genre coordinates and colors are bundled directly in the app.

## Tech Stack
- **Language:** Kotlin
- **UI:** Jetpack Compose (Material 3) + custom `Canvas` scatter-plot renderer
- **Audio:** Android `Media3` (`ExoPlayer`)
- **Networking:** `Ktor` (client-side iTunes Search API for previews)
- **License:** [GNU General Public License v3.0](LICENSE)

## Data Attribution
Genre coordinates and colors are sourced from the open-source [EveryNoise-Watch](https://github.com/AyrtonB/EveryNoise-Watch) archive of Glenn McDonald's *Every Noise at Once*. OpenNoise is an independent community project and is not affiliated with Spotify or Every Noise at Once.

## Building
```bash
./gradlew assembleDebug
```
