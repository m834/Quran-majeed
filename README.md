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
| Quran scripts: Uthmani, Indo-Pak, exact 15-line Madani Mushaf, Mushaf with tajweed colours | yes | yes (not yet run on a device) |
| Recitation: 4 reciters, follows along, repeat each ayah 1/3/5/7x | yes | yes |
| Bookmarks (folders), notes, last-read position | yes | yes |
| Search: Arabic without vowel marks, English, Urdu, or `2:255` | yes | yes |
| Indo-Pak mushaf pages with 13, 15 or 16 lines; Book (swipe) or Scroll (top to bottom) reading | yes | yes (not yet run on a device) |
| Auto-scroll in the reader, auto page turn in the mushaf, speed 1 to 10 | yes | yes (not yet run on a device) |
| Reading tracking: daily goal (minutes, pages or ayahs), streaks, 17-week calendar, khatm plan | yes | yes (not yet run on a device) |
| Local reminders: daily reading, keep my streak, Friday Al-Kahf | yes | yes (not yet run on a device) |
| Hifz: daily sabaq, sabqi and manzil with spaced revision; loop listening; hide and first-letter recall | yes | yes (not yet run on a device) |
| Hifz self-tests: continue the ayah, what comes next, put in order, which surah | yes | yes (not yet run on a device) |
| Six app colours (emerald, royal blue, maroon, teal, amethyst, charcoal) | yes | yes |
| Reading backgrounds: paper, sepia, mint, night, midnight; Arabic text size | yes | yes |
| Floating glass tab bar, Rub el Hizb pattern, emerald and gold look | yes | yes |
| Works offline (text, translations, search); audio streams | yes | yes |
| Tafsir | not yet: needs Quran Foundation API credentials | not yet |

Design canvas: https://claude.ai/artifact/My3iBavuDS5sdVrZ4aPmbW

| Splash | Hub | Quran home | Translation | Mushaf |
|---|---|---|---|---|
| ![](docs/screenshots/01-splash.jpg) | ![](docs/screenshots/02-hub.jpg) | ![](docs/screenshots/03-quran-home.jpg) | ![](docs/screenshots/05-reader-baqarah.jpg) | ![](docs/screenshots/06-mushaf-p1.jpg) |

| Indo-Pak | Mushaf (exact page) | Mushaf Tajweed | Tajweed, night |
|---|---|---|---|
| ![](docs/screenshots/09-reader-indopak-kursi.jpg) | ![](docs/screenshots/10-mushaf-exact-p3.jpg) | ![](docs/screenshots/13-mushaf-tajweed-p3.jpg) | ![](docs/screenshots/14-mushaf-tajweed-p50-night.jpg) |

| Indo-Pak 13 lines | Scroll mode | Progress | Hifz | Practise | Self-test |
|---|---|---|---|---|---|
| ![](docs/screenshots/23-indopak-13-lines.jpg) | ![](docs/screenshots/27-indopak-scroll-mode.jpg) | ![](docs/screenshots/30-progress.jpg) | ![](docs/screenshots/32-hifz.jpg) | ![](docs/screenshots/33-hifz-session.jpg) | ![](docs/screenshots/34-test-next.jpg) |

Android screenshots are rendered by `./gradlew recordRoborazziDebug` from the real database.

## Layout

```
data/
  bundle/quran.db        Quran text, translations, juz/page/hizb, search index (shared by both apps)
  bundle/fonts/          KFGQPC Uthmanic Hafs, DigitalKhatt Indo-Pak, Noto Nastaliq Urdu
  tools/                 Scripts that rebuild quran.db
android/                 Gradle project, app id app.quranmajeed
ios/                     XcodeGen project (project.yml), bundle id com.codehustlers.sabaq, shown as "Sabaq"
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
data/tools/fetch_sources.sh /tmp/qsrc            # Hafs + Indo-Pak text, page layouts (it prints the paths)
python3 data/tools/build_db.py --quran-json <quran-json>/dist --meta /tmp/meta.json \
  --hafs /tmp/qsrc/quran-json-main/data/quranpedia/qpc-hafs.json \
  --indopak /tmp/qsrc/quran-json-main/data/digitalkhatt/quran.json \
  --layout /tmp/qsrc/layout --ip-words <ip-words> --ip13 <ip13> --ip15 <ip15> --ip16 <ip16> \
  --out data/bundle/quran.db
```

Search normalisation lives in three places that must stay in step:
`data/tools/build_db.py`, `ArabicText.kt` and `ArabicText.swift`.

## Before store release

See [ATTRIBUTION.md](ATTRIBUTION.md). In short: the English and Urdu translations and the
per-ayah audio used during development need licences for a commercial release, and the
plan is to move them to the Quran Foundation API, along with the mushaf page layout.

## Quran scripts

Uthmani and Indo-Pak ship in the app (fonts about 240 KB and 480 KB). The Mushaf and Mushaf
Tajweed scripts draw each page with the King Fahd Complex font made for that page, so lines
break exactly as in the printed Madani mushaf. Those fonts (25 to 300 KB a page) download the
first time a page is opened and stay on the device. Screenshot tests for these pages need a
folder of page fonts named `v2_p3.ttf`, `v4_p3.ttf`, ... in `QCF_DIR`.
