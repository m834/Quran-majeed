import Foundation
import SQLite3

/// Read-only access to the bundled Quran database (data/bundle/quran.db), opened in place
/// from the app bundle. Queries are small and indexed, so they run synchronously.
final class QuranDatabase {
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

    func ayah(surah: Int, ayah: Int) -> Ayah? { ayahs(where: "a.surah = ? AND a.ayah = ?", [surah, ayah]).first }

    /// Full-text search over Arabic (marks ignored), English and Urdu, plus "2:255" style references.
    func search(_ raw: String, limit: Int = 100) -> [SearchHit] {
        let q = raw.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !q.isEmpty else { return [] }
        if let m = q.wholeMatch(of: #/(\d{1,3})\s*[:.]\s*(\d{1,3})/#), let s = Int(m.1), let a = Int(m.2) {
            guard (1...114).contains(s), let hit = ayah(surah: s, ayah: a) else { return [] }
            return [SearchHit(ayah: hit, surahName: surah(s).nameEn)]
        }
        let terms = ArabicText.normalize(q).split(separator: " ").map { "\"" + $0.replacingOccurrences(of: "\"", with: "") + "\"*" }
        guard !terms.isEmpty else { return [] }
        let sql = Self.ayahSelect.replacingOccurrences(of: "FROM ayah a", with: "FROM ayah_fts f JOIN ayah a ON a.id = f.rowid")
            + " WHERE ayah_fts MATCH ? ORDER BY a.id LIMIT \(limit)"
        return query(sql, [terms.joined(separator: " ")], row: Self.toAyah).map { SearchHit(ayah: $0, surahName: surah($0.surah).nameEn) }
    }

    // MARK: - Internals

    private static let ayahSelect = """
        SELECT a.id, a.surah, a.ayah, a.juz, a.page, a.text, en.text, ur.text
        FROM ayah a
        JOIN translation en ON en.lang = 'en' AND en.surah = a.surah AND en.ayah = a.ayah
        JOIN translation ur ON ur.lang = 'ur' AND ur.surah = a.surah AND ur.ayah = a.ayah
        """

    private static func toAyah(_ s: Statement) -> Ayah {
        Ayah(id: s.int(0), surah: s.int(1), ayah: s.int(2), juz: s.int(3), page: s.int(4),
             text: s.text(5), en: s.text(6), ur: s.text(7))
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
