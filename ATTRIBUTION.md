# Content sources and licences

| Content | Source | Licence / terms | Release status |
|---|---|---|---|
| Arabic text, Uthmani script | King Fahd Complex (KFGQPC) Hafs text, from the Quranpedia.net dump via risan/quran-json | Quranpedia: free to use inside apps; republishing the dataset needs credit and the dump version | OK, credit KFGQPC and Quranpedia in About |
| Arabic text, Indo-Pak script | DigitalKhatt Indo-Pak edition, via risan/quran-json | MIT | OK |
| Mushaf page layout (15 lines, 604 pages) and QPC V2 glyph codes | Quranic Universal Library (Tarteel / Quran Foundation) data, mirrored by zonetecde/mushaf-layout | The mirror states no licence; the same data is served by the Quran Foundation API (`code_v2`, `line_number`) | **Regenerate from the Quran Foundation API before release** (same data, licensed) |
| Indo-Pak 13-line page layout (847 pages) | Open 13-line Mushaf, Mikroserv (github.com/owaismai/open-13-line-mushaf) | Data CC BY 4.0, code MIT | Credit shown in the app's About screen |
| Indo-Pak 15-line (Qudratullah, 610 pages) and 16-line (Taj Company, 548 pages) page layouts, Indo-Pak word text | Quranic Universal Library (Tarteel / Quran Foundation), mushaf-layout 11 and 12 and quran-script 565, via the AxeemHaider/hafiz-quran mirror | Licence not stated by the mirror | **Confirm with QUL / Tarteel before release**; credit QUL and the Taj Company |
| Mushaf page fonts (QPC V2, V4 tajweed) | King Fahd Complex fonts as hosted by Quran.com / Quran Foundation; downloaded by the app per page, not bundled | KFGQPC: free to use, copy and distribute; no selling or modifying the font | OK; confirm with the Quran Foundation that apps may fetch from its host |
| KFGQPC Uthmanic Hafs font (bundled) | King Fahd Complex, v18 | Free to use, copy and distribute unmodified; not for sale | OK, keep the file unmodified |
| DigitalKhatt Indo-Pak font (bundled) | Amine Anane / Tarteel | SIL Open Font License 1.1 | OK |
| Juz, page (604-page Madani), hizb | `quran-meta` npm package 7.1.0 | MIT | OK |
| English translation | Saheeh International, via tanzil.net / `quran-json` | Copyright of the publisher; Tanzil distributes translations for non-commercial use | **Needs a licence or replacement before a paid or ad-supported release** |
| Urdu translation | Abul A'la Maududi, via tanzil.net / `quran-json` | As above | **Same** |
| Recitation audio (development) | everyayah.com per-ayah MP3s, streamed | Free to stream; no stated commercial licence | **Move to the Quran Foundation audio API before release** |
| Noto Nastaliq Urdu font | Google Fonts | SIL Open Font License 1.1 | OK |
| Glass blur (Android) | Haze 1.7.3 by Chris Banes | Apache 2.0 | OK |

The Quran Foundation API (text, translations, tafsir, audio) allows commercial use with credit,
a 7-day cache refresh and no rehosting of audio, and its content must not be used to train AI.
It needs client credentials from https://api-docs.quran.foundation. Swapping it in changes
`data/tools/build_db.py` (translations) and `Reciter.ayahUrl` / `Reciter.ayahURL` (audio) only.
