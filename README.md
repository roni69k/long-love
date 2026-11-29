# LongLove

💗 Long Love — A private, real-time photo-sharing app that brings loved ones closer through home screen widgets. Share little moments, stay connected, and make distance feel smaller.

Includes:
- **Native Android App (`app/`)** — Kotlin, Jetpack Compose, CameraX, Jetpack Glance home-screen widget, and Firebase (Auth, Firestore, Storage, FCM), compatible down to **Android 6.0 (`minSdk = 23`)**.
- **Web Preview & SQLite Server (`web/`)** — Interactive browser version with Liquid Aurora neon glassmorphism, user registration/sign-in, unique 6-character invite codes, mutual pairing, and live SSE photo widget sync backed by **SQLite (`node:sqlite`)**.
- **Firebase Backend (`firebase/`)** — Firestore & Storage security rules plus `onMomentCreated` Cloud Function for instant widget push updates.

## Features Implemented
- **Home-Screen Photo Widget (`LongLoveWidget`)**: Built with Jetpack Glance (`2x2`+ resizable), displaying the latest photo, sender name, relative timestamp, optional caption, tap-to-open, and a manual refresh button.
- **Auto-Updating Widget Sync**:
  - **Instant Push**: `LongLoveMessagingService` receives high-priority FCM `new_moment` data messages when a friend posts, caches the scaled bitmap locally (`WidgetStorage`), and refreshes the Glance widget immediately.
  - **Background Fallback**: `WidgetSyncWorker` (WorkManager) refreshes periodically every 30 minutes and on-demand.
  - **Live App Sync**: Opening the app updates the widget automatically from the real-time Firestore listener.
- **Camera & Photo Composer**: CameraX viewfinder with front/back camera flip, flash toggle, gallery photo picker fallback, caption input, and JPEG compression before upload.
- **Friend / Partner Pairing**: Every account gets a unique 6-character invite code (`FriendsSheet`) to link with your partner or close friends.
- **1-Tap Widget Pinning**: Tap the Add-to-Home-Screen icon in the top bar to pin the widget directly from inside the app.

## Project Structure
- `app/src/main/java/com/longlove/app/MainActivity.kt` — Entry point and runtime notification permission flow
- `app/src/main/java/com/longlove/app/data/FirebaseRepository.kt` — Firebase Auth, invite-code pairing, Storage upload, and Firestore moment queries
- `app/src/main/java/com/longlove/app/widget/LongLoveWidget.kt` — Jetpack Glance home-screen widget UI & refresh action
- `app/src/main/java/com/longlove/app/sync/` — `WidgetStorage`, `WidgetUpdater`, `WidgetSyncWorker`, and `LongLoveMessagingService`
- `app/src/main/java/com/longlove/app/ui/screens/` — `AuthScreen`, `HomeScreen` (camera + history), and `FriendsSheet`
- `firebase/` — `firestore.rules`, `storage.rules`, and `functions/index.js` (`onMomentCreated` FCM trigger)

## Setup Instructions

### 1. Create a Firebase Project
1. Go to [Firebase Console](https://console.firebase.google.com/) and create a project.
2. Add an Android app with package name **`com.longlove.app`**.
3. Download **`google-services.json`** and place it at:
   `app/google-services.json` (next to `app/google-services.json.example`).
4. Enable in Firebase Console:
   - **Authentication** -> Sign-in method -> **Email/Password**
   - **Cloud Firestore** -> Create database
   - **Storage** -> Enable Firebase Storage

### 2. Deploy Firestore/Storage Rules & Push Cloud Function
To make home-screen widgets update automatically in the background when a friend sends a photo:
```bash
cd firebase
firebase deploy --only firestore:rules,storage
cd functions
npm install
cd ..
firebase deploy --only functions
```
*(Note: Cloud Functions require the Firebase Blaze pay-as-you-go plan, which includes a generous free tier. Without the Cloud Function deployed, widgets still refresh periodically via WorkManager and immediately when opening the app or tapping the widget's refresh button.)*

### 3. Open & Run in Android Studio
1. Install **Android Studio** (with Android SDK API 36/37 and JDK 17+).
2. Open the `d:\Antigravity IDE\long love` folder in Android Studio.
3. Wait for Gradle Sync to download dependencies and generate the Gradle wrapper.
4. Run on a physical Android phone (recommended for testing CameraX + FCM + Home Screen Widget) or an Android emulator.
5. Long-press your home screen -> **Widgets** -> **LongLove Photo** (or tap the pin-widget icon in the app's top bar).

