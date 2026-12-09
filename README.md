# Gallery Expressive

**This redesign was made using AI agents.**

<img alt="Gallery Expressive app icon" src="graphics/icon.webp" width="120" />

Gallery Expressive is an unofficial Android fork of [Fossify Gallery](https://github.com/FossifyOrg/Gallery), redesigned with Jetpack Compose and Material 3 Expressive. It works offline and is ad-free.

**[Download the APK from GitHub Releases](https://github.com/ch7amada/Gallery-Expressive/releases/latest)** · Requires Android 8.0 or later.

Download the `.apk` from the release assets and open it on your device. Gallery Expressive uses `io.github.ch7amada.galleryexpressive` and can be installed alongside Fossify Gallery.

To build a debug APK with JDK 21 and Android SDK Platform 37 installed, run `./gradlew :app:assembleFossDebug`. Find the APK in `app/build/outputs/apk/foss/debug/`.

## Features

- **Browse** photos and videos by folder or in one grid. Search, sort, filter, and mark favorites.
- **Immich integration** lets you browse and search photos and videos from your self-hosted Immich server, play videos, and save originals to your device. Sign in under **Settings → Immich server** to show the **Immich** tab.
- **Edit** photos with cropping, rotation, resizing, drawing, and filters.
- **Protect** hidden items or the app with a PIN, pattern, or fingerprint.
- **Recover** deleted photos and videos from the recycle bin.
- **Customize** the gallery with light and dark modes, system colors, and curated palettes.

## Screenshots

Captured on the Android emulator from the Gallery Expressive debug build. Sample photos are from Unsplash via [Lorem Picsum](https://picsum.photos/).

| All media | Folders | Photo editor | Settings |
| --- | --- | --- | --- |
| ![Photo and video grid](graphics/screenshots/all-media.png) | ![Folder grid](graphics/screenshots/folders.png) | ![Photo editor with editing tools](graphics/screenshots/editor.png) | ![Settings with theme and color palette controls](graphics/screenshots/settings.png) |

## Upstream and license

The original app is maintained by Fossify. Gallery Expressive is licensed under GPL-3.0. [Fossify Gallery source](https://github.com/FossifyOrg/Gallery) · [License](LICENSE)
