# LongLove for Android

💗 **LongLove** is a native Android Locket-style photo widget app built with **Kotlin**, **Jetpack Compose**, **CameraX**, **Jetpack Glance**, and **Firebase** — compatible with **Android 7.0 (API 24) and newer**.

Snap live photos and send them straight to your partner's or close friends' Android home-screen widget.

## Download on Android
1. Go to [**Releases**](https://github.com/roni69k/long-love/releases) and download the latest `LongLove-1.0.apk`.
2. Open the `.apk` on your Android phone (allow *Install unknown apps* if prompted).
3. Tap **Try on Phone Now (Offline Demo Mode)** to test the Liquid Aurora moving-lights UI, CameraX, and the **LongLove Photo** home-screen widget right away — or connect your own Firebase project for multi-phone live sync.

## Features
- **Home-Screen Photo Widget (`LongLoveWidget`)**: Built with Jetpack Glance (`2x2`+ resizable), displaying the latest photo, sender name, relative timestamp, caption, tap-to-open, and manual refresh.
- **Liquid Aurora Neon Glass UI**: Translucent glass cards with animated moving neon lights (`NeonBackdrop`) across the app and widget.
- **CameraX & Photo Composer**: Front/back camera toggle, flash toggle, gallery picker fallback, captions, and JPEG compression before upload.
- **Unique 6-Character Invite Codes**: Register an account, get your unique 6-character code, and pair with your partner or close friends.
- **Auto-Updating Widget Sync**:
  - **Instant Push**: `LongLoveMessagingService` receives high-priority FCM `new_moment` data payloads and updates the Glance widget immediately in the background.
  - **Background Fallback**: `WidgetSyncWorker` (WorkManager) syncs periodically.
- **Wide Android Compatibility**: Supports Android 7.0 (`minSdk = 24`) up to Android 16+ (`targetSdk = 36`, `compileSdk = 37`).

## Project Structure
- `app/` — Native Android app (Kotlin, Jetpack Compose, CameraX, Jetpack Glance, Firebase, Release Signing)
- `firebase/` — Firestore security rules, Storage rules, and `onMomentCreated` Cloud Function for instant FCM widget pushes
- `.github/workflows/android-release.yml` — Automated Android APK & Play Store `.aab` GitHub Releases workflow
- `PRIVACY_POLICY.md` & `LICENSE` — Privacy Policy (for Google Play Console) and MIT License
- `web/` — Optional standalone browser preview / SQLite prototype

## Connecting Multi-Phone Cloud Sync (Firebase)
To sync photos across two separate Android phones:
1. Create a project in [Firebase Console](https://console.firebase.google.com/) and register Android package **`com.longlove.app`**.
2. Download `google-services.json` and place it at `app/google-services.json` (see [app/google-services.json.example](app/google-services.json.example)).
3. Enable **Authentication (Email/Password)**, **Cloud Firestore**, and **Firebase Storage**.
4. Deploy the rules and push Cloud Function:
   ```bash
   cd firebase
   firebase deploy --only firestore:rules,storage
   cd functions && npm install && cd ..
   firebase deploy --only functions
   ```
5. Build with Android Studio or Gradle:
   ```bash
   ./gradlew assembleDebug
   ```
