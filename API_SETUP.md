# YouTube Data API v3 Setup & Security Guide

MusicFlow uses the **official YouTube Data API v3** for video, channel, and playlist discovery, and the **official YouTube IFrame Player API** for in-app embedded playback.

> **Offline Music First:** MusicFlow launches and plays all local audio files (MP3, M4A, AAC, FLAC, WAV) offline even if no YouTube API key is configured.

## 1. Create a Free YouTube Data API v3 Key
1. Open [Google Cloud Console](https://console.cloud.google.com/).
2. Create a new project (e.g., `MusicFlow-Android`) or select an existing project.
3. Navigate to **APIs & Services → Library**, search for **YouTube Data API v3**, and click **Enable**.
4. Navigate to **APIs & Services → Credentials** and click **Create Credentials → API key**.
5. Restrict the key to **YouTube Data API v3** and (recommended) your Android package name `com.musicflow.app` + SHA-1 fingerprint.

## 2. Local Configuration (Android Studio)
1. Copy `local.properties.template` to `local.properties` in the project root.
2. Add your key:
   ```properties
   YOUTUBE_API_KEY=YOUR_REAL_API_KEY
   ```
3. `local.properties` is ignored by Git (`.gitignore`).

## 3. GitHub Secrets Configuration (Cloud APK Builds)
1. Open your GitHub repository → **Settings → Secrets and variables → Actions**.
2. Click **New repository secret**.
3. Name: `YOUTUBE_API_KEY` | Value: your YouTube Data API v3 key.
4. Click **Add secret**. `.github/workflows/build-apk.yml` automatically injects it into `BuildConfig.YOUTUBE_API_KEY`.

## 4. In-App Override (Optional)
If you build without a GitHub Secret, you can still add your personal YouTube Data API v3 key inside **Settings → YouTube Data API v3 Configuration** (stored locally on your device via DataStore).

## 5. Quota Management & Security Limitations
- MusicFlow caches API responses in Room SQLite (6 hours default, 12 hours in Data Saver mode), deduplicates in-flight requests, and handles `QUOTA_EXCEEDED` gracefully.
- **Security limitation:** Any API key compiled into a distributed Android APK can potentially be extracted by reverse-engineering the binary. Never commit real keys to Git, always apply API + Android app restrictions in Google Cloud Console, and for large public Google Play releases, route API traffic through a lightweight backend proxy server.
