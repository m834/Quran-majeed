// Exports per-ayah juz, rub al-hizb and Madani (604-page) page numbers from the
// quran-meta package (MIT, https://www.npmjs.com/package/quran-meta).
// Usage: node export_meta.mjs <path-to-quran-meta/dist/hafs.js> <out.json>
const [,, lib, out] = process.argv;
const m = await import(lib);
const fs = await import('node:fs');
const rows = [];
for (let id = 1; id <= 6236; id++) {
  const [surah, ayah] = m.findSurahAyahByAyahId(id);
  rows.push([id, surah, ayah, m.findJuzByAyahId(id), m.findPageByAyahId(id), m.findRubAlHizbByAyahId(id)]);
}
fs.writeFileSync(out, JSON.stringify(rows));
console.log('ayahs', rows.length);
