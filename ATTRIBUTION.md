# Content sources and licences

| Content | Source | Licence / terms | Release status |
|---|---|---|---|
| Arabic text (Uthmani, Hafs) | The Noble Quran Encyclopedia (quranenc.com), via the `quran-json` npm package 3.1.2 | Republishing verbatim with credit is permitted; packaging under CC BY-SA 4.0 | OK, keep credit in the app's About screen |
| Juz, page (604-page Madani), hizb | `quran-meta` npm package 7.1.0 | MIT | OK |
| English translation | Saheeh International, via tanzil.net / `quran-json` | Copyright of the publisher; Tanzil distributes translations for non-commercial use | **Needs a licence or replacement before a paid or ad-supported release** |
| Urdu translation | Abul A'la Maududi, via tanzil.net / `quran-json` | As above | **Same** |
| Recitation audio (development) | everyayah.com per-ayah MP3s, streamed | Free to stream; no stated commercial licence | **Move to the Quran Foundation audio API before release** |
| Amiri Quran font | Google Fonts | SIL Open Font License 1.1 | OK |
| Noto Nastaliq Urdu font | Google Fonts | SIL Open Font License 1.1 | OK |
| Glass blur (Android) | Haze 1.7.3 by Chris Banes | Apache 2.0 | OK |

The Quran Foundation API (text, translations, tafsir, audio) allows commercial use with credit,
a 7-day cache refresh and no rehosting of audio, and its content must not be used to train AI.
It needs client credentials from https://api-docs.quran.foundation. Swapping it in changes
`data/tools/build_db.py` (translations) and `Reciter.ayahUrl` / `Reciter.ayahURL` (audio) only.
