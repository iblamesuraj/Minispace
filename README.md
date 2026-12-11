# MiniSpace

MiniSpace is a native Android app for creating and managing a personal mini-widget dashboard. It is built with Kotlin, Jetpack Compose, Room, DataStore, Jetpack Glance and Media3.

## Features

- Add, remove, reorder and resize persistent dashboard cards for YouTube, local video, music, gallery, browser, clock, notes and installed-app shortcuts.
- Create either digital or analog clocks; write and edit notes; open installed apps; search and browse websites in the in-app browser.
- Pick local videos, audio and photos through Android's Storage Access Framework. Read grants are persisted so selected files remain available after restarting the app. If a file is moved, deleted or becomes inaccessible, select it again.
- Play local video in the in-app Media3 player and selected audio with play/pause, previous/next, track title and seek progress. YouTube links are opened through Android's supported YouTube/web handler; MiniSpace does not simulate continuous YouTube playback in a launcher widget.
- Add multiple resizable MiniSpace widgets to the launcher. Each instance is mapped by its Android AppWidget ID to a saved dashboard card. Local-video instances show a generated thumbnail, filename and a play action that opens Media3 in MiniSpace.
- Choose Original, Fit, Fill or Crop independently for each local-video card. The Glance widget recalculates its preview for the launcher's current width/height, preserves source aspect ratio, and uses fit or non-distorting crop behavior. This preference and each video URI are stored with that dashboard card.
- Switch dark/light appearance and choose a dashboard background.
- Set a selected local video as an optional muted live wallpaper; Android controls preview and confirmation.

## Android widget limitations

The Android launcher owns home-screen placement, grid alignment and resize handles. Applications cannot freely position or overlap widgets outside the launcher's grid. Home-screen widgets show a title/summary and open the selected card in MiniSpace. Local-video widgets additionally show a thumbnail and play action; video playback itself happens in the app because continuous playback is not supported inside ordinary home-screen widgets. Photo browsing, music controls and editing are also handled in MiniSpace.

The Storage Access Framework grants access to the files the user selects, so MiniSpace does not request broad storage permissions.

## Build a debug APK on GitHub

The `Build MiniSpace APK` workflow builds on pushes to `main` and can also be started manually:

1. Open the repository's **Actions** tab.
2. Select **Build MiniSpace APK**, then **Run workflow**.
3. Open the completed run and download the **MiniSpace-APK** artifact.

The workflow provisions JDK 17, Gradle 8.9 and Android SDK platform/build tools 35, then runs `assembleDebug`.

## Install on an Android phone

1. Download the `MiniSpace-APK` artifact from the Actions run and extract it if the download is a ZIP.
2. Open `app-debug.apk` in the phone's Downloads app or file manager.
3. If prompted, allow that app to install unknown apps, return to the APK and confirm installation.
4. Launch MiniSpace and add dashboard cards. To place one on the home screen, tap **Add to home**, approve the launcher's prompt, then choose which card that widget instance should represent. You can also add more MiniSpace instances from the launcher's Widgets picker.

## Project

- `app/`: native Android application, Glance home widget, video wallpaper service and launcher icon resources.
- `.github/workflows/build-apk.yml`: cloud debug-APK build and artifact upload.

The launcher icon is an adaptive vector asset in the supplied logo's midnight-blue and neon-cyan/violet visual style.
