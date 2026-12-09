# FERRATUS — offline Android music player

This is the first installable foundation for FERRATUS. It includes:
- Native Android app using Kotlin + Jetpack Compose
- Local audio library scan through Android MediaStore
- Playback using AndroidX Media3 / ExoPlayer
- Background media session service for system media controls
- Three permanent areas: Library, Phonograph, Album Cabinet
- No INTERNET permission, accounts, ads, analytics, or remote APIs

## Build on your phone with GitHub Actions

1. Create a GitHub account at https://github.com/signup if needed.
2. Create a **public** repository named `FERRATUS` (public repositories get standard GitHub-hosted Actions minutes on the free plan).
3. Upload the contents of this ZIP to the repository root. Make sure `.github/workflows/android.yml` is included. If the upload screen hides dot-folders, create `.github/workflows` in the GitHub web editor and add the workflow file manually.
4. Open the repository's **Actions** tab and allow workflows if prompted.
5. Open the latest **Build FERRATUS APK** run. When it finishes successfully, open its Artifacts section and download `FERRATUS-debug-apk`.
6. Extract the downloaded artifact ZIP on your phone, tap the APK, and allow installation from that source if Android asks.

## Important
This is version 0.1.0, a functional foundation rather than the finished premium product. The vinyl and cabinet are currently stylized Compose illustrations, not full 3D models. Album artwork extraction, lyrics, playlists, equalizer, persistent queue, and advanced interactions are not implemented yet. The GitHub Actions build is the first actual compiler check; if it fails, share the error log so the project can be corrected.

The app requests permission only to read local audio. It does not request internet access.
