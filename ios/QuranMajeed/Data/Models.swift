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
    let text: String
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
    case paper = "Paper", sepia = "Sepia", night = "Night"
    var id: String { rawValue }
}

enum TranslationMode: String, Codable, CaseIterable, Identifiable {
    case english = "English", urdu = "Urdu", both = "Both", none = "Arabic only"
    var id: String { rawValue }
    var showsEnglish: Bool { self == .english || self == .both }
    var showsUrdu: Bool { self == .urdu || self == .both }
}

struct ReaderSettings: Codable, Hashable {
    var theme: ReaderTheme = .paper
    var arabicSize: Double = 26
    var translation: TranslationMode = .both
    var reciterId: String = Reciter.all[0].id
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
