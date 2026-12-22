import Observation
import SwiftUI

/// The colours an `AppAccent` sets. "emerald" names the accent role, whatever its hue.
struct AccentColors: Equatable {
    let primary, dark, tint, onDark, gold, goldLight, cream: Color

    private init(_ p: UInt32, _ d: UInt32, _ t: UInt32, _ o: UInt32, _ g: UInt32, _ gl: UInt32, _ c: UInt32) {
        primary = Color(hex: p); dark = Color(hex: d); tint = Color(hex: t); onDark = Color(hex: o)
        gold = Color(hex: g); goldLight = Color(hex: gl); cream = Color(hex: c)
    }

    static func of(_ accent: AppAccent) -> AccentColors {
        switch accent {
        case .emerald: AccentColors(0x1E5B45, 0x17493A, 0xE3EDE6, 0xD9E8DF, 0xA8822E, 0xD6B870, 0xF1DFAE)
        case .royal: AccentColors(0x1F4E8C, 0x173C6B, 0xE2EAF4, 0xD8E4F3, 0xB08A3E, 0xD9BE78, 0xF2E2B6)
        case .maroon: AccentColors(0x7A2335, 0x5E1A29, 0xF3E3E6, 0xF1DADF, 0xB08A3E, 0xD9BE78, 0xF2E2B6)
        case .teal: AccentColors(0x136F72, 0x0E5658, 0xDDEFEF, 0xD3ECEC, 0xA8822E, 0xD6B870, 0xF1DFAE)
        case .amethyst: AccentColors(0x5B3A8C, 0x462C6D, 0xECE5F4, 0xE6DDF3, 0xB08A3E, 0xD9BE78, 0xF2E2B6)
        case .charcoal: AccentColors(0x2F3437, 0x202427, 0xE8E8E6, 0xE2E3E0, 0xB8963F, 0xD6B870, 0xF1DFAE)
        }
    }
}

/// Holds the chosen accent. Views that read `Palette` accent colours re-render when it changes.
@Observable
final class AppTheme {
    static let shared = AppTheme()
    var accent = AccentColors.of(.emerald)
}

/// "Paper and ink": warm paper, an accent colour for actions, gold only for ornaments.
enum Palette {
    static let paper = Color(hex: 0xF6F1E7)
    static let page = Color(hex: 0xFFFDF8)
    static let ink = Color(hex: 0x1C1B18)
    static let inkSoft = Color(hex: 0x3A3833)
    static let muted = Color(hex: 0x6B665C)
    static var emerald: Color { AppTheme.shared.accent.primary }
    static var emeraldDark: Color { AppTheme.shared.accent.dark }
    static var emeraldTint: Color { AppTheme.shared.accent.tint }
    static var emeraldOnDark: Color { AppTheme.shared.accent.onDark }
    static var gold: Color { AppTheme.shared.accent.gold }
    static var goldLight: Color { AppTheme.shared.accent.goldLight }
    static var cream: Color { AppTheme.shared.accent.cream }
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
        case .mint:
            ReaderColors(background: Color(hex: 0xE6EFE8), page: Color(hex: 0xF3F8F3), ink: Color(hex: 0x17241D),
                         muted: Color(hex: 0x56665C), gold: Color(hex: 0x9C8A45), highlight: Palette.emerald.opacity(0.14),
                         line: Color(hex: 0xCFDDD2))
        case .midnight:
            ReaderColors(background: Color(hex: 0x0D1220), page: Color(hex: 0x131A2B), ink: Color(hex: 0xE6E9F2),
                         muted: Color(hex: 0x9AA3B8), gold: Color(hex: 0xC2A35E), highlight: Color(hex: 0x7FA6E8).opacity(0.18),
                         line: Color(hex: 0x253049))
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
