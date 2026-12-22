#!/usr/bin/env python3
"""Builds data/quran.db, the read-only Quran database bundled in both apps.

Inputs:
  --quran-json  dist/ folder of the quran-json npm package (v3.1.2): surah names, translations
  --meta        JSON written by export_meta.mjs (juz, page, rub al-hizb per ayah)
  --hafs        KFGQPC Uthmanic Hafs text (risan/quran-json data/quranpedia/qpc-hafs.json)
  --indopak     Indo-Pak text (risan/quran-json data/digitalkhatt/quran.json, MIT)
  --layout      folder of page-001.json .. page-604.json (Madani 15-line layout, QPC V2 glyphs)
  --ip-words    QUL digital-khatt-indopak.db: Indo-Pak words by QUL word id
  --ip15 --ip16 QUL Indo-Pak layout databases (15 lines Qudratullah, 16 lines Taj Company)
  --ip13        folder of the Open 13-line Mushaf page files (data/taj13, CC BY 4.0)
  --out         output SQLite file

Tables:
  surah(id, name_ar, name_en, meaning_en, meaning_ur, revelation, ayah_count, first_page)
  ayah(id, surah, ayah, juz, page, rub, text, indopak, plain)
      text    = KFGQPC Hafs Uthmanic script (font: UthmanicHafs)
      indopak = Indo-Pak script (font: DigitalKhatt IndoPak)
  translation(lang, surah, ayah, text)
  mushaf_line(page, line, kind, surah)   kind 0 text, 1 surah header, 2 basmala
  mushaf_word(page, line, col, ayah_id, glyph)   one QPC V2 / V4 glyph per row, in reading order
  ip_word(id, ayah_id, text)   Indo-Pak (DigitalKhatt) words by QUL word id
  ip_line(lines, page, line, kind, centered, surah, first_word, last_word)   13/15/16-line Indo-Pak pages
  ayah_fts   FTS4 over plain Arabic + English + Urdu, for search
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


BISMILLAH_INDOPAK = 'بِسْمِ اللّٰهِ الرَّحْمٰنِ الرَّحِيْمِ'


def load_indopak(path):
    """Indo-Pak text keyed by Hafs (surah, ayah).

    The DigitalKhatt Indo-Pak edition counts Al-Fatiha the South Asian way: the basmala is not
    numbered and verse 7 of the Hafs count is split in two. Map it back to the Hafs count so
    every script shares one ayah id.
    """
    with open(path, encoding='utf-8') as f:
        raw = {int(s): [v['text'] for v in vs] for s, vs in json.load(f).items()}
    out = {}
    for s, verses in raw.items():
        if s == 1:
            assert len(verses) == 7
            verses = [BISMILLAH_INDOPAK] + verses[:5] + [verses[5] + ' ' + verses[6]]
        for i, t in enumerate(verses, 1):
            out[(s, i)] = t
    return out


def fix_page(lines):
    """Pages 586 and 590 lack their frame lines in the source: a surah starts at the top
    (header, basmala), its 12 text lines follow, and the next surah's header closes the page."""
    if len(lines) == 12 and all(l['type'] == 'text' for l in lines) \
            and lines[0]['words'][0]['location'].endswith(':1:1'):
        out = [{'line': 1, 'type': 'surah-header'}, {'line': 2, 'type': 'basmala'}]
        out += [dict(l, line=l['line'] + 2) for l in lines]
        out.append({'line': 15, 'type': 'surah-header'})
        return out
    # Page 207 has the header of Yunus at the top although Yunus starts on page 208: in the
    # printed mushaf the header closes page 207.
    if len(lines) == 15 and lines[0]['type'] == 'surah-header' and lines[1]['type'] == 'text' \
            and not lines[1]['words'][0]['location'].endswith(':1:1'):
        return [dict(l, line=l['line'] - 1) for l in lines[1:]] + [dict(lines[0], line=15)]
    return lines


def load_layout(db, folder):
    kinds = {'text': 0, 'surah-header': 1, 'basmala': 2}
    words = 0
    for page in range(1, 605):
        with open(os.path.join(folder, 'page-%03d.json' % page), encoding='utf-8') as f:
            data = json.load(f)
        assert data['page'] == page
        lines = fix_page(data['lines'])
        assert 1 <= len(lines) <= 15
        surah = 0
        for line in lines:
            kind = kinds[line['type']]
            col = 0
            if kind == 0:
                for w in line['words']:
                    s, v, _ = map(int, w['location'].split(':'))
                    aid = db.execute('SELECT id FROM ayah WHERE surah=? AND ayah=?', (s, v)).fetchone()[0]
                    surah = s
                    # The last word of an ayah carries the ayah-number glyph after a space.
                    for g in w['qpcV2'].split():
                        db.execute('INSERT INTO mushaf_word VALUES(?,?,?,?,?)', (page, line['line'], col, aid, g))
                        col += 1
                        words += 1
            elif kind == 2:
                pass
            db.execute('INSERT INTO mushaf_line VALUES(?,?,?,?)', (page, line['line'], kind, surah))
    db.execute('CREATE INDEX mushaf_word_ayah ON mushaf_word(ayah_id)')
    # Header and basmala lines belong to the surah of the next text line, which can be on the
    # next page. (The source labels a header at the foot of a page with the previous surah.)
    db.execute("""UPDATE mushaf_line SET surah = (SELECT a.surah FROM mushaf_word w JOIN ayah a ON a.id = w.ayah_id
                  WHERE w.page * 100 + w.line > mushaf_line.page * 100 + mushaf_line.line
                  ORDER BY w.page, w.line LIMIT 1) WHERE kind IN (1, 2)""")
    headers = db.execute('SELECT COUNT(DISTINCT surah) FROM mushaf_line WHERE kind = 1').fetchone()[0]
    basmalas = db.execute('SELECT COUNT(DISTINCT surah) FROM mushaf_line WHERE kind = 2').fetchone()[0]
    assert headers == 114 and basmalas == 112, (headers, basmalas)
    bad = db.execute('SELECT COUNT(*) FROM mushaf_line WHERE surah IS NULL OR surah = 0').fetchone()[0]
    assert bad == 0, bad
    # Every ayah must be laid out, and the meta page of each ayah must be where its first word is.
    n = db.execute('SELECT COUNT(DISTINCT ayah_id) FROM mushaf_word').fetchone()[0]
    assert n == 6236, n
    mismatch = db.execute("""SELECT COUNT(*) FROM ayah a WHERE a.page !=
        (SELECT MIN(page) FROM mushaf_word w WHERE w.ayah_id = a.id)""").fetchone()[0]
    print('layout glyphs', words, 'page mismatches vs quran-meta', mismatch)


def load_indopak_layouts(db, words_db, qul_layouts, taj13):
    """Indo-Pak pages of 13, 15 and 16 lines. Words are QUL word ids into ip_word."""
    db.executescript('''
        CREATE TABLE ip_word(id INTEGER PRIMARY KEY, ayah_id INTEGER NOT NULL, text TEXT NOT NULL);
        CREATE TABLE ip_line(
          lines INTEGER NOT NULL, page INTEGER NOT NULL, line INTEGER NOT NULL, kind INTEGER NOT NULL,
          centered INTEGER NOT NULL, surah INTEGER NOT NULL, first_word INTEGER NOT NULL, last_word INTEGER NOT NULL,
          PRIMARY KEY(lines, page, line)) WITHOUT ROWID;
    ''')
    src = sqlite3.connect(words_db)
    ids = {}
    for wid, loc, s, v, text in src.execute('SELECT id, location, surah, ayah, text FROM words ORDER BY id'):
        aid = db.execute('SELECT id FROM ayah WHERE surah=? AND ayah=?', (s, v)).fetchone()[0]
        # U+202E (right-to-left override) wraps an inline ayah number in Al-Fatiha; the font draws it without.
        db.execute('INSERT INTO ip_word VALUES(?,?,?)', (wid, aid, text.replace('\u202e', '')))
        ids[loc] = wid
    assert len(ids) == 83668, len(ids)
    kinds = {'ayah': 0, 'surah_name': 1, 'basmallah': 2}
    for lines, path in qul_layouts.items():
        lay = sqlite3.connect(path)
        for page, line, typ, centered, first, last, surah in lay.execute('SELECT * FROM pages'):
            db.execute('INSERT INTO ip_line VALUES(?,?,?,?,?,?,?,?)', (
                lines, page, line, kinds[typ], int(centered or 0), int(surah or 0), int(first or 0), int(last or 0)))
    for f in sorted(os.listdir(taj13)):
        with open(os.path.join(taj13, f), encoding='utf-8') as fh:
            data = json.load(fh)
        for l in data['lines']:
            wids = [ids[w['loc']] for w in l['words']]
            db.execute('INSERT INTO ip_line VALUES(?,?,?,?,?,?,?,?)', (
                13, data['page'], l['line'], kinds[l['type']], int(l['centered']), int(l['surah'] or 0),
                min(wids) if wids else 0, max(wids) if wids else 0))
    # Header and basmala lines take the surah of the next word, which can be on the next page.
    db.execute("""UPDATE ip_line SET surah = (SELECT w.ayah_id FROM ip_line n JOIN ip_word w ON w.id = n.first_word
                  WHERE n.lines = ip_line.lines AND n.first_word > 0 AND n.page * 100 + n.line > ip_line.page * 100 + ip_line.line
                  ORDER BY n.page, n.line LIMIT 1) WHERE kind IN (1, 2)""")
    db.execute('UPDATE ip_line SET surah = (SELECT surah FROM ayah WHERE id = ip_line.surah) WHERE kind IN (1, 2)')
    for lines in (13, 15, 16):
        pages, words = db.execute('SELECT MAX(page), SUM(CASE WHEN first_word > 0 THEN last_word - first_word + 1 END) '
                                  'FROM ip_line WHERE lines = ?', (lines,)).fetchone()
        heads = db.execute('SELECT COUNT(DISTINCT surah) FROM ip_line WHERE lines = ? AND kind = 1', (lines,)).fetchone()[0]
        print(f'indo-pak {lines} lines: {pages} pages, {words} words, {heads} surah headers')
        assert heads == 114


def main() -> None:
    p = argparse.ArgumentParser()
    p.add_argument('--quran-json', required=True)
    p.add_argument('--meta', required=True)
    p.add_argument('--hafs', required=True)
    p.add_argument('--indopak', required=True)
    p.add_argument('--layout', required=True)
    p.add_argument('--ip-words', required=True)
    p.add_argument('--ip15', required=True)
    p.add_argument('--ip16', required=True)
    p.add_argument('--ip13', required=True)
    p.add_argument('--out', required=True)
    a = p.parse_args()

    with open(os.path.join(a.quran_json, 'quran_en.json'), encoding='utf-8') as f:
        en = json.load(f)
    with open(os.path.join(a.quran_json, 'quran_ur.json'), encoding='utf-8') as f:
        ur = json.load(f)
    with open(a.meta, encoding='utf-8') as f:
        meta = {(r[1], r[2]): r for r in json.load(f)}

    with open(a.hafs, encoding='utf-8') as f:
        hafs = {(int(s), v['verse']): v['text'] for s, vs in json.load(f).items() for v in vs}
    indopak = load_indopak(a.indopak)
    assert len(hafs) == len(indopak) == 6236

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
          text TEXT NOT NULL, indopak TEXT NOT NULL, plain TEXT NOT NULL);
        CREATE TABLE mushaf_line(
          page INTEGER NOT NULL, line INTEGER NOT NULL, kind INTEGER NOT NULL, surah INTEGER NOT NULL,
          PRIMARY KEY(page, line)) WITHOUT ROWID;
        CREATE TABLE mushaf_word(
          page INTEGER NOT NULL, line INTEGER NOT NULL, col INTEGER NOT NULL,
          ayah_id INTEGER NOT NULL, glyph TEXT NOT NULL,
          PRIMARY KEY(page, line, col)) WITHOUT ROWID;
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
            text = hafs[(sid, n)]
            plain = plain_arabic(text)
            db.execute('INSERT INTO ayah VALUES(?,?,?,?,?,?,?,?,?)',
                       (m[0], sid, n, m[3], m[4], m[5], text, indopak[(sid, n)], plain))
            db.execute('INSERT INTO translation VALUES(?,?,?,?)', ('en', sid, n, v_en['translation']))
            db.execute('INSERT INTO translation VALUES(?,?,?,?)', ('ur', sid, n, v_ur['translation']))
            db.execute('INSERT INTO ayah_fts(rowid, plain, en, ur) VALUES(?,?,?,?)',
                       (m[0], plain, v_en['translation'], plain_arabic(v_ur['translation'])))
            total += 1
    assert total == 6236, total
    load_layout(db, a.layout)
    load_indopak_layouts(db, a.ip_words, {15: a.ip15, 16: a.ip16}, a.ip13)

    db.executemany('INSERT INTO info VALUES(?,?)', [
        ('schema', '1'),
        ('arabic', 'KFGQPC Uthmanic Hafs text, via Quranpedia.net dump (risan/quran-json)'),
        ('indopak', 'Indo-Pak text, DigitalKhatt (MIT), via risan/quran-json'),
        ('layout', 'Madani 15-line page layout with QPC V2 glyph codes (Quran Foundation / QUL data)'),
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
