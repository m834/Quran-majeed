#!/usr/bin/env python3
"""Builds data/quran.db, the read-only Quran database bundled in both apps.

Inputs:
  --quran-json  dist/ folder of the quran-json npm package (v3.1.2)
  --meta        JSON written by export_meta.mjs (juz, page, rub al-hizb per ayah)
  --out         output SQLite file

Tables:
  surah(id, name_ar, name_en, meaning_en, meaning_ur, revelation, ayah_count, first_page)
  ayah(id, surah, ayah, juz, page, rub, text, plain)
  translation(lang, surah, ayah, text)
  ayah_fts   FTS5 over plain Arabic + English + Urdu, for search
"""
import argparse
import json
import os
import re
import sqlite3

# Arabic marks to drop for search: harakat, Quranic annotation signs, tatweel.
MARKS = re.compile('[\u0610-\u061A\u064B-\u065F\u0670\u06D6-\u06ED\u0640]')
LETTERS = str.maketrans({
    '\u0671': '\u0627',  # alef wasla -> alef
    '\u0623': '\u0627', '\u0625': '\u0627', '\u0622': '\u0627',
    '\u0649': '\u064A',  # alef maqsura -> ya
    '\u0629': '\u0647',  # ta marbuta -> ha
    '\u06CC': '\u064A', '\u06C1': '\u0647',
})


def plain_arabic(text: str) -> str:
    """Arabic without vowel marks and with common letter forms merged, for search."""
    return re.sub(r'\s+', ' ', MARKS.sub('', text).translate(LETTERS)).strip()


def main() -> None:
    p = argparse.ArgumentParser()
    p.add_argument('--quran-json', required=True)
    p.add_argument('--meta', required=True)
    p.add_argument('--out', required=True)
    a = p.parse_args()

    with open(os.path.join(a.quran_json, 'quran_en.json'), encoding='utf-8') as f:
        en = json.load(f)
    with open(os.path.join(a.quran_json, 'quran_ur.json'), encoding='utf-8') as f:
        ur = json.load(f)
    with open(a.meta, encoding='utf-8') as f:
        meta = {(r[1], r[2]): r for r in json.load(f)}

    if os.path.exists(a.out):
        os.remove(a.out)
    db = sqlite3.connect(a.out)
    db.executescript('''
        PRAGMA page_size = 4096;
        CREATE TABLE surah(
          id INTEGER PRIMARY KEY, name_ar TEXT NOT NULL, name_en TEXT NOT NULL,
          meaning_en TEXT NOT NULL, meaning_ur TEXT NOT NULL, revelation TEXT NOT NULL,
          ayah_count INTEGER NOT NULL, first_page INTEGER NOT NULL);
        CREATE TABLE ayah(
          id INTEGER PRIMARY KEY, surah INTEGER NOT NULL, ayah INTEGER NOT NULL,
          juz INTEGER NOT NULL, page INTEGER NOT NULL, rub INTEGER NOT NULL,
          text TEXT NOT NULL, plain TEXT NOT NULL);
        CREATE TABLE translation(
          lang TEXT NOT NULL, surah INTEGER NOT NULL, ayah INTEGER NOT NULL, text TEXT NOT NULL,
          PRIMARY KEY(lang, surah, ayah)) WITHOUT ROWID;
        -- FTS4, not FTS5: Android's built-in SQLite has FTS3/4 on every version, FTS5 is not guaranteed.
        CREATE VIRTUAL TABLE ayah_fts USING fts4(
          plain, en, ur, content="", tokenize=unicode61 "remove_diacritics=1");
        CREATE TABLE info(key TEXT PRIMARY KEY, value TEXT NOT NULL) WITHOUT ROWID;
    ''')

    total = 0
    for s_en, s_ur in zip(en, ur):
        sid = s_en['id']
        assert s_ur['id'] == sid and len(s_en['verses']) == s_en['total_verses']
        db.execute('INSERT INTO surah VALUES(?,?,?,?,?,?,?,?)', (
            sid, s_en['name'], s_en['transliteration'], s_en['translation'], s_ur['translation'],
            s_en['type'], s_en['total_verses'], meta[(sid, 1)][4]))
        for v_en, v_ur in zip(s_en['verses'], s_ur['verses']):
            n = v_en['id']
            m = meta[(sid, n)]
            assert v_ur['text'] == v_en['text']
            plain = plain_arabic(v_en['text'])
            db.execute('INSERT INTO ayah VALUES(?,?,?,?,?,?,?,?)',
                       (m[0], sid, n, m[3], m[4], m[5], v_en['text'], plain))
            db.execute('INSERT INTO translation VALUES(?,?,?,?)', ('en', sid, n, v_en['translation']))
            db.execute('INSERT INTO translation VALUES(?,?,?,?)', ('ur', sid, n, v_ur['translation']))
            db.execute('INSERT INTO ayah_fts(rowid, plain, en, ur) VALUES(?,?,?,?)',
                       (m[0], plain, v_en['translation'], plain_arabic(v_ur['translation'])))
            total += 1
    assert total == 6236, total

    db.executemany('INSERT INTO info VALUES(?,?)', [
        ('schema', '1'),
        ('arabic', 'Uthmani text, The Noble Quran Encyclopedia (quranenc.com), via quran-json 3.1.2'),
        ('en', 'Saheeh International, via tanzil.net / quran-json 3.1.2'),
        ('ur', "Abul A'la Maududi, via tanzil.net / quran-json 3.1.2"),
        ('meta', 'Juz, page and hizb from quran-meta 7.1.0 (MIT)'),
    ])
    db.execute("INSERT INTO ayah_fts(ayah_fts) VALUES('optimize')")
    db.commit()
    db.execute('VACUUM')
    db.close()
    print('ayahs', total, 'size', os.path.getsize(a.out))


if __name__ == '__main__':
    main()
