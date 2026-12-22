# PitchPulse — Football Scores, Lineups & Analysis (Android)

Native Android app (`Kotlin + Jetpack Compose + Material 3`, `minSdk 26`, `targetSdk 35`) tracking **7 competitions**:
- English Premier League (`EPL`)
- La Liga (`LAL`)
- Bundesliga (`BUN`)
- Ligue 1 (`L1`)
- UEFA Champions League (`UCL`) — 36-team league-phase zones
- Indian Super League (`ISL`) — pre-verified GOAL API ID `cmr77dvry008arx06q35z3h2m`
- Saudi Pro League / Roshn Saudi League (`SPL`)

## Features
- **Instant Demo Mode** bundled directly in the app (no key needed on first launch)
- **Live GOAL API v1** integration (`https://api.goal-api.com/v1`, free 1,000 req/day Bearer token entered in **Settings** and encrypted with `EncryptedSharedPreferences`)
- **Offline-first Room caching** with adaptive TTL (immutable finished matches, batched daily fetching, `X-RateLimit-*` quota meter, automatic cached fallback on offline/429)
- **Interactive Pitch Lineups** (`Canvas` formation renderer + player detail bottom sheet + bench)
- **Match Analysis**: win probability bar (API prediction or form/H2H model), last-5 form pills, H2H history, computed tactical insights, and side-by-side stat bars
- **Standings & Favorites**: league tables with UCL/ISL/domestic zone indicators, top scorers (with graceful note for ISL), and pinned clubs/leagues

## Build the `.apk`

### From Terminal (JDK 17/21 + Android SDK 35 + Gradle 8.8)
```bash
cd PitchPulse
gradle testDebugUnitTest
gradle assembleDebug
```
Output APK:
```
app/build/outputs/apk/debug/app-debug.apk
```

### From Android Studio
1. Open the `PitchPulse` folder in Android Studio (Koala / Ladybug or newer).
2. Let Gradle sync (`dl.google.com`, `repo.maven.apache.org`, `plugins.gradle.org`).
3. Click **Build → Build Bundle(s) / APK(s) → Build APK(s)**.

## Connect Live Data (Optional)
1. Sign up for a free key at [goal-api.com](https://goal-api.com/) (no card required, 1,000 REST requests/day).
2. Install and open **PitchPulse** → **Settings** → paste your `gapi_...` key → tap **Save & Test Connection**.
3. Pull to refresh on **Matches** or **Leagues**.
