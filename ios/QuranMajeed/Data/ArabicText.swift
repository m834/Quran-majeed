import Foundation

/// Search normalisation. Must match plain_arabic() in data/tools/build_db.py and ArabicText.kt on Android.
enum ArabicText {
    private static let letters: [Character: Character] = [
        "\u{0671}": "\u{0627}", "\u{0623}": "\u{0627}", "\u{0625}": "\u{0627}", "\u{0622}": "\u{0627}",
        "\u{0649}": "\u{064A}", "\u{0629}": "\u{0647}", "\u{06CC}": "\u{064A}", "\u{06C1}": "\u{0647}",
    ]

    private static func isMark(_ s: Unicode.Scalar) -> Bool {
        switch s.value {
        case 0x0610...0x061A, 0x064B...0x065F, 0x0670, 0x06D6...0x06ED, 0x0640: return true
        default: return false
        }
    }

    static func normalize(_ text: String) -> String {
        var scalars = String.UnicodeScalarView()
        for s in text.unicodeScalars where !isMark(s) { scalars.append(s) }
        let mapped = String(String(scalars).map { letters[$0] ?? $0 })
        return mapped.split(whereSeparator: { $0.isWhitespace }).joined(separator: " ")
    }

    private static let digits: [Character] = ["٠", "١", "٢", "٣", "٤", "٥", "٦", "٧", "٨", "٩"]

    /// 12 -> "١٢", for ayah end markers.
    static func arabicNumber(_ n: Int) -> String {
        String(String(n).compactMap { $0.wholeNumberValue.map { digits[$0] } })
    }
}
