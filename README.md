# LongLove for Android

💗 **LongLove** is a native Android Locket-style photo widget app built with **Kotlin**, **Jetpack Compose**, **CameraX**, **Jetpack Glance**, and **Firebase** — compatible with **Android 7.0 (API 24) and newer**.

Snap live photos and send them straight to your partner's or close friends' Android home-screen widget over the internet.

## Download on Android
1. Go to [**Releases**](https://github.com/roni69k/long-love/releases) and download the latest `LongLove-1.1.1.apk`.
2. Open the `.apk` on your Android phone (allow *Install unknown apps* if prompted).
3. Sign in or register using **Google** or **Email & Password**, share your 6-character invite code, and pin the **LongLove Photo** home-screen widget.

## Features
- **Home-Screen Photo Widget (`LongLoveWidget`)**: Built with Jetpack Glance (`2x2`+ resizable), displaying the latest photo, sender name, relative timestamp, caption, tap-to-open, and manual refresh.
- **Velvet Rose & Coral Glass UI**: Translucent glass cards with animated ambient aura lighting (`NeonBackdrop`) across the app and widget.
- **Google Sign-In & Email/Password Auth**: One-tap Google authentication via Android Credential Manager alongside Email/Password sign-up, sign-in, and password reset.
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

## Connecting Multi-Phone Cloud Sync (100% Free Firebase Spark Plan)
LongLove stores compressed photos directly inside **Cloud Firestore**, so it works on Firebase's **100% free Spark plan** (no Firebase Storage, no Cloud Functions, and no credit card required!):
1. Create a project in [Firebase Console](https://console.firebase.google.com/) and register Android package **`com.longlove.app`** (add your app's **SHA-1** certificate fingerprint for Google Sign-In).
2. Enable **Authentication -> Sign-in method -> Email/Password** AND **Google**.
3. Download `google-services.json` and place it at `app/google-services.json` (see [app/google-services.json.example](app/google-services.json.example)) — or set `GOOGLE_SERVICES_JSON_BASE64` in GitHub Repository Secrets for CI releases.
4. Create **Cloud Firestore Database** (Production mode) and publish [firebase/firestore.rules](firebase/firestore.rules) in the **Rules** tab.
5. Build with Android Studio or Gradle:
   ```bash
   ./gradlew assembleRelease
   ```
*(Optional: if you later upgrade to Firebase Blaze, you can also deploy `firebase/functions` for instant background FCM pushes.)*
