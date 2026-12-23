import Foundation
import SQLite3

/// Read-only access to the bundled Quran database (data/bundle/quran.db), opened in place
/// from the app bundle. Queries are small and indexed, so they run synchronously.
final class QuranDatabase {
    static let shared = QuranDatabase()
    static let pageCount = 604

    private var db: OpaquePointer?
    private(set) lazy var surahs: [Surah] = loadSurahs()

    init() {
        guard let url = Bundle.main.url(forResource: "quran", withExtension: "db") else {
            fatalError("quran.db missing from the app bundle")
        }
        let flags = SQLITE_OPEN_READONLY | SQLITE_OPEN_NOMUTEX
        if sqlite3_open_v2("file:\(url.path)?immutable=1", &db, flags | SQLITE_OPEN_URI, nil) != SQLITE_OK {
            fatalError("Could not open quran.db")
        }
    }

    deinit { sqlite3_close(db) }

    func surah(_ id: Int) -> Surah { surahs[id - 1] }

    func juzStarts() -> [JuzStart] {
        query("SELECT juz, surah, ayah, page FROM ayah WHERE id IN (SELECT MIN(id) FROM ayah GROUP BY juz) ORDER BY juz") { s in
            JuzStart(juz: s.int(0), surah: s.int(1), ayah: s.int(2), page: s.int(3))
        }
    }

    func ayahs(surah: Int) -> [Ayah] { ayahs(where: "a.surah = ?", [surah]) }

    func ayahs(page: Int) -> [Ayah] { ayahs(where: "a.page = ?", [page]) }

    func ayah(id: Int) -> Ayah? { ayahs(where: "a.id = ?", [id]).first }

    func ayahs(between first: Int, and last: Int) -> [Ayah] { ayahs(where: "a.id BETWEEN ? AND ?", [first, last]) }

    func ayah(surah: Int, ayah: Int) -> Ayah? { ayahs(where: "a.surah = ? AND a.ayah = ?", [surah, ayah]).first }

    /// Full-text search over Arabic (marks ignored), English and Urdu, plus "2:255" style references.
    func search(_ raw: String, limit: Int = 100) -> [SearchHit] {
        let q = raw.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !q.isEmpty else { return [] }
        if let m = q.wholeMatch(of: #/(\d{1,3})\s*[:.]\s*(\d{1,3})/#), let s = Int(m.1), let a = Int(m.2) {
            guard (1...114).contains(s), let hit = ayah(surah: s, ayah: a) else { return [] }
            return [SearchHit(ayah: hit, surahName: surah(s).nameEn)]
        }
        let terms = ArabicText.normalize(q).split(separator: " ").map { "\"" + $0.replacingOccurrences(of: "\"", with: "") + "*\"" }
        guard !terms.isEmpty else { return [] }
        let sql = Self.ayahSelect.replacingOccurrences(of: "FROM ayah a", with: "FROM ayah_fts f JOIN ayah a ON a.id = f.rowid")
            + " WHERE ayah_fts MATCH ? ORDER BY a.id LIMIT \(limit)"
        return query(sql, [terms.joined(separator: " ")], row: Self.toAyah).map { SearchHit(ayah: $0, surahName: surah($0.surah).nameEn) }
    }

    /// The 15-line layout of a mushaf page, with the glyph codes of that page's font.
    func mushafPage(_ page: Int) -> MushafPageLayout {
        let glyphs = Dictionary(grouping: query("""
            SELECT w.line, w.col, w.glyph, w.ayah_id, a.surah, a.ayah FROM mushaf_word w
            JOIN ayah a ON a.id = w.ayah_id WHERE w.page = ? ORDER BY w.line, w.col
            """, [page]) { s in (s.int(0), MushafGlyph(col: s.int(1), glyph: s.text(2), ayahId: s.int(3), surah: s.int(4), ayah: s.int(5))) },
            by: { $0.0 }).mapValues { $0.map(\.1) }
        let lines = query("SELECT line, kind, surah FROM mushaf_line WHERE page = ? ORDER BY line", [page]) { s in
            MushafLine(line: s.int(0), kind: MushafLineKind(rawValue: s.int(1)) ?? .text, surah: s.int(2), glyphs: glyphs[s.int(0)] ?? [])
        }
        return MushafPageLayout(page: page, lines: lines)
    }

    /// The ayahs on a page of a layout (0 = Madani), including one that only starts or ends there.
    func ayahsOnPage(lines: Int, page: Int) -> [Ayah] {
        if lines == 0 { return ayahs(page: page) }
        return ayahs(where: """
            a.id IN (SELECT DISTINCT w.ayah_id FROM ip_word w WHERE w.id BETWEEN
              (SELECT MIN(first_word) FROM ip_line WHERE lines = ? AND page = ? AND first_word > 0) AND
              (SELECT MAX(last_word) FROM ip_line WHERE lines = ? AND page = ?))
            """, [lines, page, lines, page])
    }

    /// Pages of an Indo-Pak layout (13: 847, 15: 610, 16: 548), or of the Madani mushaf for 0.
    func pageCount(lines: Int) -> Int {
        lines == 0 ? Self.pageCount : (query("SELECT MAX(page) FROM ip_line WHERE lines = ?", [lines]) { $0.int(0) }.first ?? 1)
    }

    /// The page of a layout (0 = Madani) on which an ayah starts.
    func page(lines: Int, ayahId: Int) -> Int {
        let sql = lines == 0 ? "SELECT page FROM ayah WHERE id = ?"
            : "SELECT MIN(page) FROM ip_line WHERE lines = \(lines) AND first_word > 0 AND last_word >= (SELECT MIN(id) FROM ip_word WHERE ayah_id = ?)"
        return max(1, query(sql, [ayahId]) { $0.int(0) }.first ?? 1)
    }

    /// The first ayah that starts on a page of a layout (0 = Madani).
    func firstAyah(lines: Int, page: Int) -> Ayah? {
        if lines == 0 { return ayahs(page: page).first }
        let id = query("""
            SELECT w.ayah_id FROM ip_line l JOIN ip_word w ON w.id = l.first_word
            WHERE l.lines = ? AND l.page = ? AND l.first_word > 0 ORDER BY l.line LIMIT 1
            """, [lines, page]) { $0.int(0) }.first
        return id.flatMap { ayah(id: $0) }
    }

    func indoPakPage(lines: Int, page: Int) -> IpPageLayout {
        let rows = query("SELECT line, kind, centered, surah, first_word, last_word FROM ip_line WHERE lines = ? AND page = ? ORDER BY line",
                         [lines, page]) { s in (s.int(0), s.int(1), s.int(2), s.int(3), s.int(4), s.int(5)) }
        let first = rows.filter { $0.4 > 0 }.map { $0.4 }.min() ?? 0
        let last = rows.map { $0.5 }.max() ?? 0
        var words: [Int: IpWord] = [:]
        for w in query("SELECT id, ayah_id, text FROM ip_word WHERE id BETWEEN ? AND ?", [first, last], row: { s in
            IpWord(id: s.int(0), text: s.text(2), ayahId: s.int(1)) }) { words[w.id] = w }
        return IpPageLayout(lines: lines, page: page, rows: rows.map { r in
            IpLine(line: r.0, kind: MushafLineKind(rawValue: r.1) ?? .text, centered: r.2 == 1, surah: r.3,
                   words: r.4 > 0 ? (r.4...r.5).compactMap { words[$0] } : [])
        })
    }

    /// The page glyphs of each ayah of a surah, keyed by ayah id: (page, glyph) in reading order.
    func mushafGlyphs(surah: Int) -> [Int: [(page: Int, glyph: String)]] {
        let rows = query("""
            SELECT w.ayah_id, w.page, w.glyph FROM mushaf_word w JOIN ayah a ON a.id = w.ayah_id
            WHERE a.surah = ? ORDER BY w.page, w.line, w.col
            """, [surah]) { s in (s.int(0), s.int(1), s.text(2)) }
        var out: [Int: [(page: Int, glyph: String)]] = [:]
        for r in rows { out[r.0, default: []].append((page: r.1, glyph: r.2)) }
        return out
    }

    // MARK: - Internals

    private static let ayahSelect = """
        SELECT a.id, a.surah, a.ayah, a.juz, a.page, a.text, a.indopak, en.text, ur.text
        FROM ayah a
        JOIN translation en ON en.lang = 'en' AND en.surah = a.surah AND en.ayah = a.ayah
        JOIN translation ur ON ur.lang = 'ur' AND ur.surah = a.surah AND ur.ayah = a.ayah
        """

    private static func toAyah(_ s: Statement) -> Ayah {
        Ayah(id: s.int(0), surah: s.int(1), ayah: s.int(2), juz: s.int(3), page: s.int(4),
             text: s.text(5), indopak: s.text(6), en: s.text(7), ur: s.text(8))
    }

    private func ayahs(where clause: String, _ args: [Any]) -> [Ayah] {
        query(Self.ayahSelect + " WHERE \(clause) ORDER BY a.id", args, row: Self.toAyah)
    }

    private func loadSurahs() -> [Surah] {
        query("SELECT id, name_ar, name_en, meaning_en, meaning_ur, revelation, ayah_count, first_page FROM surah ORDER BY id") { s in
            Surah(id: s.int(0), nameAr: s.text(1), nameEn: s.text(2), meaningEn: s.text(3), meaningUr: s.text(4),
                  revelation: s.text(5), ayahCount: s.int(6), firstPage: s.int(7))
        }
    }

    struct Statement {
        let handle: OpaquePointer
        func int(_ i: Int32) -> Int { Int(sqlite3_column_int64(handle, i)) }
        func text(_ i: Int32) -> String { sqlite3_column_text(handle, i).map { String(cString: $0) } ?? "" }
    }

    private static let transient = unsafeBitCast(-1, to: sqlite3_destructor_type.self)

    private func query<T>(_ sql: String, _ args: [Any] = [], row: (Statement) -> T) -> [T] {
        var stmt: OpaquePointer?
        guard sqlite3_prepare_v2(db, sql, -1, &stmt, nil) == SQLITE_OK, let stmt else { return [] }
        defer { sqlite3_finalize(stmt) }
        for (i, arg) in args.enumerated() {
            let idx = Int32(i + 1)
            switch arg {
            case let v as Int: sqlite3_bind_int64(stmt, idx, Int64(v))
            case let v as String: sqlite3_bind_text(stmt, idx, v, -1, Self.transient)
            default: break
            }
        }
        var out: [T] = []
        let s = Statement(handle: stmt)
        while sqlite3_step(stmt) == SQLITE_ROW { out.append(row(s)) }
        return out
    }
}
