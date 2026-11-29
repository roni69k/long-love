# LongLove 💖

<div align="center">

<img width="100%" src="https://capsule-render.vercel.app/api?type=waving&color=0:ff477e,100:ffb6c1&height=220&section=header&text=Long%20Love&fontSize=75&fontColor=ffffff&animation=fadeIn&fontAlignY=38&desc=Little%20moments.%20Endless%20love.&descAlignY=60"/>

<img src="https://readme-typing-svg.demolab.com?font=Poppins&weight=600&size=22&pause=1000&color=FF477E&center=true&vCenter=true&width=450&lines=Distance+means+nothing;Stay+connected+with+your+love;Every+little+moment+matters" />

<br/>

![Status](https://img.shields.io/badge/STATUS-IN_DEVELOPMENT-FF477E?style=for-the-badge)
![Platform](https://img.shields.io/badge/PLATFORM-MOBILE-FF85A1?style=for-the-badge)
![License](https://img.shields.io/badge/LICENSE-PROPRIETARY-292129?style=for-the-badge)


[About](#-about) •
[Features](#-features) •
[Roadmap](#-roadmap) •
[License](#-license)

</div>

---

## 💗 About

**Long Love** is a private photo-sharing application
designed for couples and loved ones.

Share your everyday moments directly to your
partner's home screen, no matter the distance.

> No followers. No public feeds. Just love.

---

## ✨ Features

| Feature | Description |
| :--- | :--- |
| 📸 Live Photos | Share spontaneous moments |
| 💌 Love Widget | Photos on your home screen |
| 💑 Couple Mode | Your own private space |
| 🔥 Love Streaks | Stay connected every day |
| 💬 Reactions | Express your emotions |
| 🖼️ Memories | Revisit beautiful moments |
| 💝 Love Notes | Send private messages |
| 📅 Anniversary | Celebrate your milestones |
| 🌙 Dark Mode | A beautiful night experience |

All features are currently planned or in development.

---

## 🛠️ Proposed Tech Stack

<div align="center">

<img src="https://skillicons.dev/icons?i=react,ts,firebase,androidstudio,git,github,figma,vscode&perline=8"/>

</div>

---

## 📱 App Preview

<div align="center">

### Coming Soon...

*Something beautiful is being built.*

</div>


## 📊 Repository Activity

<div align="center">

![Last Commit](https://img.shields.io/github/last-commit/roni69k/long-love?style=for-the-badge&color=ff477e)

![Repo Size](https://img.shields.io/github/repo-size/roni69k/long-love?style=for-the-badge&color=ff85a1)

![Stars](https://img.shields.io/github/stars/roni69k/long-love?style=for-the-badge&color=ff477e)

</div>

---

## 🔐 License

Copyright © 2026 Long Love.
All rights reserved.

Unauthorized use, reproduction or distribution
of the original source code is prohibited.

---

<div align="center">

### 💗 Made for hearts that belong together.

**LONG LOVE © 2026**

Made with ❤️ in India.

<img width="100%" src="https://capsule-render.vercel.app/api?type=waving&color=0:ff477e,100:ffb6c1&height=120&section=footer"/>

</div>

## Download on Android
1. Go to [**Releases**](https://github.com/roni69k/long-love/releases) and download the latest `LongLove-1.1.3.apk`.
2. Open the `.apk` on your Android phone (allow *Install unknown apps* if prompted).
3. Sign in or register using **Google** or **Email & Password**, share your 6-character invite code, and pin the **LongLove Photo** home-screen widget.

## Features
- **Home-Screen Photo Widget (`LongLoveWidget`)**: Built with Jetpack Glance (`2x2`+ resizable), displaying the latest photo, sender name, relative timestamp, caption, tap-to-open, and manual refresh.
- **Velvet Rose & Coral Glass UI**: Translucent glass cards with animated ambient aura lighting (`NeonBackdrop`) across the app and widget.
- **Google Sign-In & Email/Password Auth**: One-tap Google authentication via Android Credential Manager alongside Email/Password sign-up, sign-in, and password reset.
- **Profiles & Circle Controls**: Change your display name/profile picture and mutually unfriend anyone from your connected circle.
- **CameraX & Photo Composer**: Front/back camera toggle, flash toggle, gallery picker fallback, captions, and JPEG compression before upload.
- **Unique 6-Character Invite Codes**: Register an account, get your unique 6-character code, and pair with your partner or close friends.
- **Auto-Updating Widget Sync**:
  - **Instant Push**: `LongLoveMessagingService` receives high-priority FCM `new_moment` data payloads and updates the Glance widget immediately in the background.
  - **Background Fallback**: `WidgetSyncWorker` (WorkManager) syncs periodically.
- **Wide Android Compatibility**: Supports Android 10 (`minSdk = 29`) through Android 16+ (`targetSdk = 36`, `compileSdk = 37`).

## Project Structure
- `app/` — Native Android app (Kotlin, Jetpack Compose, CameraX, Jetpack Glance, Firebase, Release Signing)
- `firebase/` — Firestore security rules, Storage rules, and `onMomentCreated` Cloud Function for instant FCM widget pushes
- `.github/workflows/android-release.yml` — Automated signed APK-only GitHub Releases workflow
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
Publish the included Firestore rules when installing this release; they enable
secure pairing, mutual unfriend, profile editing, and the fast widget inbox. For
instant background updates while the app is closed, the project must also use
Firebase Blaze and deploy the included Cloud Function:
```bash
npx firebase-tools deploy --only firestore:rules,functions
```
Without the function, Android's periodic background fallback can take 15 minutes
or longer depending on the phone's battery restrictions.
