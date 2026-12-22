#!/usr/bin/env bash
# Downloads the inputs of build_db.py that are not npm packages into $1 (default /tmp/qsrc).
#   quran-json repo (risan): KFGQPC Hafs text (Quranpedia dump) and DigitalKhatt Indo-Pak text
#   mushaf-layout (zonetecde): Madani 15-line page layout with QPC V2 glyph codes (QUL data)
set -euo pipefail
out=${1:-/tmp/qsrc}
mkdir -p "$out/layout"
curl -sL https://codeload.github.com/risan/quran-json/tar.gz/main | tar -xz -C "$out" \
  quran-json-main/data/quranpedia/qpc-hafs.json quran-json-main/data/digitalkhatt/quran.json
seq -f "%03g" 1 604 | xargs -P 16 -I{} curl -sf -o "$out/layout/page-{}.json" \
  "https://raw.githubusercontent.com/zonetecde/mushaf-layout/main/mushaf/page-{}.json"
echo "hafs:    $out/quran-json-main/data/quranpedia/qpc-hafs.json"
echo "indopak: $out/quran-json-main/data/digitalkhatt/quran.json"
echo "layout:  $out/layout ($(ls "$out/layout" | wc -l) pages)"
