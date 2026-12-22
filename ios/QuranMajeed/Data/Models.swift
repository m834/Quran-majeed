import Foundation

struct Surah: Identifiable, Hashable {
    let id: Int
    let nameAr: String
    let nameEn: String
    let meaningEn: String
    let meaningUr: String
    let revelation: String
    let ayahCount: Int
    let firstPage: Int

    var revelationLabel: String { revelation == "meccan" ? "Meccan" : "Medinan" }
}

struct Ayah: Identifiable, Hashable {
    let id: Int
    let surah: Int
    let ayah: Int
    let juz: Int
    let page: Int
    /// KFGQPC Hafs Uthmanic script.
    let text: String
    /// Indo-Pak script (DigitalKhatt).
    let indopak: String
    let en: String
    let ur: String

    var ref: String { "\(surah):\(ayah)" }
}

struct JuzStart: Identifiable, Hashable {
    let juz: Int
    let surah: Int
    let ayah: Int
    let page: Int
    var id: Int { juz }
}

struct SearchHit: Identifiable, Hashable {
    let ayah: Ayah
    let surahName: String
    var id: Int { ayah.id }
}

struct Bookmark: Codable, Hashable, Identifiable {
    let surah: Int
    let ayah: Int
    var folder: String
    let createdAt: Date
    var id: String { "\(surah):\(ayah)" }
}

struct Note: Codable, Hashable, Identifiable {
    let surah: Int
    let ayah: Int
    var text: String
    var updatedAt: Date
    var id: String { "\(surah):\(ayah)" }
}

struct LastRead: Codable, Hashable {
    let surah: Int
    let ayah: Int
    let page: Int
}

enum ReaderTheme: String, Codable, CaseIterable, Identifiable {
    case paper = "Paper", sepia = "Sepia", mint = "Mint", night = "Night", midnight = "Midnight"
    var id: String { rawValue }
    var isDark: Bool { self == .night || self == .midnight }
}

/// The app's colour: actions, cards and highlights. Gold ornaments adapt to each.
enum AppAccent: String, Codable, CaseIterable, Identifiable {
    case emerald = "Emerald", royal = "Royal blue", maroon = "Maroon", teal = "Teal", amethyst = "Amethyst", charcoal = "Charcoal"
    var id: String { rawValue }
}

enum TranslationMode: String, Codable, CaseIterable, Identifiable {
    case english = "English", urdu = "Urdu", both = "Both", none = "Arabic only"
    var id: String { rawValue }
    var showsEnglish: Bool { self == .english || self == .both }
    var showsUrdu: Bool { self == .urdu || self == .both }
}

/// How the Quran text is drawn. Uthmani and Indo-Pak use bundled fonts; the two mushaf scripts
/// use the King Fahd Complex page fonts (one per page), downloaded as pages are opened.
enum QuranScript: String, Codable, CaseIterable, Identifiable {
    case uthmani = "Uthmani", indopak = "Indo-Pak", mushaf = "Mushaf", tajweed = "Mushaf Tajweed"
    var id: String { rawValue }
    var pageFontKind: PageFontKind? {
        switch self {
        case .mushaf: .plain
        case .tajweed: .tajweed
        default: nil
        }
    }
}

struct ReaderSettings: Codable, Hashable {
    var theme: ReaderTheme = .paper
    var arabicSize: Double = 26
    var translation: TranslationMode = .both
    var reciterId: String = Reciter.all[0].id
    var script: QuranScript = .uthmani
    var accent: AppAccent = .emerald
    /// Indo-Pak mushaf pages: 13, 15 or 16 lines, or 0 for flowing text.
    var indopakLines: Int = 15
    /// Auto-scroll speed, 1 (slow) to 10 (fast).
    var scrollSpeed: Int = 3
    /// Mushaf pages: false = Book (swipe sideways page by page), true = Scroll (pages run top to bottom).
    var pageScroll: Bool = false

    init() {}

    /// Settings saved by older versions lack newer keys; fall back to defaults for them.
    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        theme = try c.decodeIfPresent(ReaderTheme.self, forKey: .theme) ?? .paper
        arabicSize = try c.decodeIfPresent(Double.self, forKey: .arabicSize) ?? 26
        translation = try c.decodeIfPresent(TranslationMode.self, forKey: .translation) ?? .both
        reciterId = try c.decodeIfPresent(String.self, forKey: .reciterId) ?? Reciter.all[0].id
        script = try c.decodeIfPresent(QuranScript.self, forKey: .script) ?? .uthmani
        accent = try c.decodeIfPresent(AppAccent.self, forKey: .accent) ?? .emerald
        indopakLines = try c.decodeIfPresent(Int.self, forKey: .indopakLines) ?? 15
        scrollSpeed = try c.decodeIfPresent(Int.self, forKey: .scrollSpeed) ?? 3
        pageScroll = try c.decodeIfPresent(Bool.self, forKey: .pageScroll) ?? false
    }
}

/// One glyph of a 15-line mushaf page: a word, or the ayah-number sign after the last word.
struct MushafGlyph: Hashable, Identifiable {
    let col: Int
    let glyph: String
    let ayahId: Int
    let surah: Int
    let ayah: Int
    var id: Int { col }
}

enum MushafLineKind: Int { case text = 0, surahHeader = 1, basmala = 2 }

struct MushafLine: Identifiable {
    let line: Int
    let kind: MushafLineKind
    let surah: Int
    let glyphs: [MushafGlyph]
    var id: Int { line }
}

/// A word of an Indo-Pak page (DigitalKhatt text), or the ayah sign after an ayah.
struct IpWord: Hashable, Identifiable {
    let id: Int
    let text: String
    let ayahId: Int
}

struct IpLine: Identifiable {
    let line: Int
    let kind: MushafLineKind
    let centered: Bool
    let surah: Int
    let words: [IpWord]
    var id: Int { line }
}

/// A page of an Indo-Pak mushaf with 13, 15 or 16 lines, as laid out by the Quranic Universal Library.
struct IpPageLayout {
    let lines: Int
    let page: Int
    let rows: [IpLine]
}

struct MushafPageLayout {
    let page: Int
    let lines: [MushafLine]
}

/// Reciters and where their per-ayah recordings stream from.
/// Development source: everyayah.com per-ayah MP3s. Before store release this moves to the
/// Quran Foundation audio API; only `ayahURL` changes.
struct Reciter: Identifiable, Hashable {
    let id: String
    let name: String
    let folder: String

    func ayahURL(surah: Int, ayah: Int) -> URL {
        URL(string: String(format: "https://everyayah.com/data/%@/%03d%03d.mp3", folder, surah, ayah))!
    }

    static let all: [Reciter] = [
        Reciter(id: "alafasy", name: "Mishary Rashid Alafasy", folder: "Alafasy_128kbps"),
        Reciter(id: "husary", name: "Mahmoud Khalil Al-Husary", folder: "Husary_128kbps"),
        Reciter(id: "abdulbasit", name: "Abdul Basit (Murattal)", folder: "Abdul_Basit_Murattal_192kbps"),
        Reciter(id: "sudais", name: "Abdur-Rahman As-Sudais", folder: "Abdurrahmaan_As-Sudais_192kbps"),
    ]

    static func byId(_ id: String) -> Reciter { all.first { $0.id == id } ?? all[0] }
}
