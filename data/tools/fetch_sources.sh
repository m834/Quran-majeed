#!/usr/bin/env bash
# Downloads the inputs of build_db.py that are not npm packages into $1 (default /tmp/qsrc).
#   quran-json repo (risan): KFGQPC Hafs text (Quranpedia dump) and DigitalKhatt Indo-Pak text
#   mushaf-layout (zonetecde): Madani 15-line page layout with QPC V2 glyph codes (QUL data)
#   hafiz-quran (AxeemHaider) sandbox: QUL Indo-Pak word text and the 15 and 16 line Indo-Pak layouts
#   open-13-line-mushaf (owaismai): 13-line Indo-Pak layout (data CC BY 4.0)
set -euo pipefail
out=${1:-/tmp/qsrc}
mkdir -p "$out/layout"
curl -sL https://codeload.github.com/risan/quran-json/tar.gz/main | tar -xz -C "$out" \
  quran-json-main/data/quranpedia/qpc-hafs.json quran-json-main/data/digitalkhatt/quran.json
seq -f "%03g" 1 604 | xargs -P 16 -I{} curl -sf -o "$out/layout/page-{}.json" \
  "https://raw.githubusercontent.com/zonetecde/mushaf-layout/main/mushaf/page-{}.json"
mkdir -p "$out/qul" "$out/o13"
curl -sL https://codeload.github.com/AxeemHaider/hafiz-quran/tar.gz/HEAD | tar -xz -C "$out/qul" --wildcards \
  '*/sandbox/qul/scripts/digital-khatt-indopak.db' '*/sandbox/qul/layouts/qudratullah-indopak-15-lines.db' \
  '*/sandbox/qul/layouts/taj-indopak-16-lines.db'
curl -sL https://codeload.github.com/owaismai/open-13-line-mushaf/tar.gz/HEAD | tar -xz -C "$out/o13" --wildcards '*/data/taj13'
q=$(echo "$out"/qul/*/sandbox/qul)
echo "ip-words: $q/scripts/digital-khatt-indopak.db"
echo "ip15:     $q/layouts/qudratullah-indopak-15-lines.db"
echo "ip16:     $q/layouts/taj-indopak-16-lines.db"
echo "ip13:     $(echo "$out"/o13/*/data/taj13)"
echo "hafs:    $out/quran-json-main/data/quranpedia/qpc-hafs.json"
echo "indopak: $out/quran-json-main/data/digitalkhatt/quran.json"
echo "layout:  $out/layout ($(ls "$out/layout" | wc -l) pages)"
