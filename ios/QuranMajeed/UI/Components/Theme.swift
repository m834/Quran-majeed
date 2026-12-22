import SwiftUI

/// "Paper and ink": warm paper, deep emerald for actions, gold only for ornaments.
enum Palette {
    static let paper = Color(hex: 0xF6F1E7)
    static let page = Color(hex: 0xFFFDF8)
    static let ink = Color(hex: 0x1C1B18)
    static let inkSoft = Color(hex: 0x3A3833)
    static let muted = Color(hex: 0x6B665C)
    static let emerald = Color(hex: 0x1E5B45)
    static let emeraldDark = Color(hex: 0x17493A)
    static let emeraldTint = Color(hex: 0xE3EDE6)
    static let emeraldOnDark = Color(hex: 0xD9E8DF)
    static let gold = Color(hex: 0xA8822E)
    static let goldLight = Color(hex: 0xD6B870)
    static let cream = Color(hex: 0xF1DFAE)
    static let line = Color(hex: 0xE4DCCC)
    static let sand = Color(hex: 0xECE4D4)
    static let border = Color(hex: 0xD6CCB8)
}

/// Colours of the reading surface, which the reader can switch.
struct ReaderColors {
    let background, page, ink, muted, gold, highlight, line: Color

    static func of(_ theme: ReaderTheme) -> ReaderColors {
        switch theme {
        case .paper:
            ReaderColors(background: Palette.paper, page: Palette.page, ink: Palette.ink, muted: Palette.muted,
                         gold: Color(hex: 0xB8963F), highlight: Palette.emerald.opacity(0.12), line: Palette.line)
        case .sepia:
            ReaderColors(background: Color(hex: 0xEADFC8), page: Color(hex: 0xF4EAD5), ink: Color(hex: 0x2B2116),
                         muted: Color(hex: 0x65573F), gold: Color(hex: 0x9C7A30), highlight: Palette.emerald.opacity(0.14),
                         line: Color(hex: 0xD8C8A6))
        case .night:
            ReaderColors(background: Color(hex: 0x101412), page: Color(hex: 0x161B18), ink: Color(hex: 0xE9E4D8),
                         muted: Color(hex: 0xA7A194), gold: Color(hex: 0xB89A55), highlight: Color(hex: 0x78C8A0).opacity(0.16),
                         line: Color(hex: 0x2A332E))
        }
    }
}

enum AppFont {
    /// KFGQPC Hafs Uthmanic script; also used for Arabic titles.
    static func quran(_ size: CGFloat) -> Font { .custom("KFGQPCHAFSUthmanicScript-Regula", size: size) }
    static func indopak(_ size: CGFloat) -> Font { .custom("DigitalKhattIndoPakRegular", size: size) }
    static func forScript(_ script: QuranScript, _ size: CGFloat) -> Font { script == .indopak ? indopak(size) : quran(size) }
    static func urdu(_ size: CGFloat) -> Font { .custom("NotoNastaliqUrdu-Regular", size: size) }
}

extension Color {
    init(hex: UInt32) {
        self.init(.sRGB,
                  red: Double((hex >> 16) & 0xFF) / 255,
                  green: Double((hex >> 8) & 0xFF) / 255,
                  blue: Double(hex & 0xFF) / 255,
                  opacity: 1)
    }
}

/// Space to leave under scrolling content so the floating bar never covers the last item.
let tabBarClearance: CGFloat = 112
