# Quran Majeed

Native Quran app for Android (Kotlin, Jetpack Compose) and iOS (Swift, SwiftUI).
Phase 1 is the Quran core; prayer times, qibla, tasbih, zakat and duas follow.

## What phase 1 includes

| Feature | Android | iOS |
|---|---|---|
| Splash, then the main hub (Quran Majeed + upcoming sections) | yes | yes |
| Quran home: continue reading, quick surahs, surah list | yes | yes |
| Browse by surah, juz (30) or page (604) | yes | yes |
| Translation reader: Arabic, English, Urdu, per-ayah actions | yes | yes |
| Mushaf reader: swipe pages right to left, tap an ayah for actions | yes | yes |
| Recitation: 4 reciters, follows along, repeat each ayah 1/3/5/7x | yes | yes |
| Bookmarks (folders), notes, last-read position | yes | yes |
| Search: Arabic without vowel marks, English, Urdu, or `2:255` | yes | yes |
| Paper, sepia and night reading themes; Arabic text size | yes | yes |
| Floating glass tab bar, Rub el Hizb pattern, emerald and gold look | yes | yes |
| Works offline (text, translations, search); audio streams | yes | yes |
| Tafsir | not yet: needs Quran Foundation API credentials | not yet |

Design canvas: https://claude.ai/artifact/My3iBavuDS5sdVrZ4aPmbW

| Splash | Hub | Quran home | Translation | Mushaf |
|---|---|---|---|---|
| ![](docs/screenshots/01-splash.jpg) | ![](docs/screenshots/02-hub.jpg) | ![](docs/screenshots/03-quran-home.jpg) | ![](docs/screenshots/05-reader-baqarah.jpg) | ![](docs/screenshots/06-mushaf-p1.jpg) |

Android screenshots are rendered by `./gradlew recordRoborazziDebug` from the real database.

## Layout

```
data/
  bundle/quran.db        Quran text, translations, juz/page/hizb, search index (shared by both apps)
  bundle/fonts/          Amiri Quran and Noto Nastaliq Urdu (SIL Open Font License)
  tools/                 Scripts that rebuild quran.db
android/                 Gradle project, app id app.quranmajeed
ios/                     XcodeGen project (project.yml), bundle id app.quranmajeed
```

## Build

**Android** (JDK 17+, Android SDK with platform 37.2):

```
cd android
./gradlew assembleDebug        # app/build/outputs/apk/debug/app-debug.apk
```

**iOS** (Xcode 16 or later, `brew install xcodegen`):

```
cd ios
xcodegen generate
open QuranMajeed.xcodeproj
```

CI builds both apps on every push (`.github/workflows`). The Android job uploads a debug APK you can install.

## Rebuilding the Quran database

```
npm pack quran-json@3.1.2 quran-meta@7.1.0     # then extract both
node data/tools/export_meta.mjs <quran-meta>/dist/hafs.js /tmp/meta.json
python3 data/tools/build_db.py --quran-json <quran-json>/dist --meta /tmp/meta.json --out data/bundle/quran.db
```

Search normalisation lives in three places that must stay in step:
`data/tools/build_db.py`, `ArabicText.kt` and `ArabicText.swift`.

## Before store release

See [ATTRIBUTION.md](ATTRIBUTION.md). In short: the English and Urdu translations and the
per-ayah audio used during development need licences for a commercial release, and the
plan is to move them to the Quran Foundation API. The Indo-Pak script waits on a font licence.
