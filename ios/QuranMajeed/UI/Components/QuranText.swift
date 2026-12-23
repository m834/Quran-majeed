import CoreText
import SwiftUI
import UIKit

let bismillahUthmani = "بِسۡمِ ٱللَّهِ ٱلرَّحۡمَٰنِ ٱلرَّحِيمِ"
let bismillahIndoPak = "بِسْمِ اللّٰهِ الرَّحْمٰنِ الرَّحِيْمِ"

func bismillah(_ script: QuranScript) -> String { script == .indopak ? bismillahIndoPak : bismillahUthmani }

/// Ayah text in a bundled script, ending with that font's ayah-number sign.
func ayahText(_ a: Ayah, _ script: QuranScript) -> String {
    switch script {
    // DigitalKhatt draws U+06DD followed by Arabic-Indic digits as one numbered ayah sign.
    case .indopak: a.indopak + " \u{06DD}" + ArabicText.arabicNumber(a.ayah)
    // The KFGQPC Hafs font turns a run of Arabic-Indic digits into the ayah sign by itself.
    default: a.text + " " + ArabicText.arabicNumber(a.ayah)
    }
}

extension View {
    /// The tajweed page fonts colour words on black ink. On a dark page, invert and rotate the hue
    /// by 180° so the ink turns light and the tajweed colours keep their hues.
    @ViewBuilder func nightTajweed(_ on: Bool) -> some View {
        if on { self.colorInvert().hueRotation(.degrees(180)) } else { self }
    }
}

/// QPC V2 and V4 lines measure 15.4 to 16.9 em; but on an iPhone the widest tajweed lines still ran
/// over a 17.4 em box, so leave more room.
private let lineEms: CGFloat = 18.4

/// One page of the Madani mushaf, drawn line by line with that page's own font: every line fills
/// the width like the printed page, with the glyphs spread to justify it.
struct QcfPageView: View {
    let layout: MushafPageLayout
    let font: CTFontDescriptor
    let colors: ReaderColors
    let selectedAyahId: Int?
    let recitingAyahId: Int?
    let nightTajweed: Bool
    let onTap: (MushafGlyph) -> Void
    @Environment(\.quran) private var quran

    var body: some View {
        GeometryReader { geo in
            let opening = layout.page <= 2 // Al-Fatiha and the start of Al-Baqarah sit centred.
            let lineH = geo.size.height / 15
            let em = min(geo.size.width / lineEms, lineH / 1.75) * (opening ? 1.1 : 1)
            let width = min(geo.size.width, em * lineEms)
            let pageFont = font.font(size: em)
            VStack(spacing: 0) {
                if opening { Spacer(minLength: 0) }
                ForEach(layout.lines) { line in
                    Group {
                        switch line.kind {
                        case .surahHeader:
                            SurahFrame(nameAr: quran.surah(line.surah).nameAr, size: em * 0.95, colors: colors)
                                .frame(height: lineH * 0.86)
                        case .basmala:
                            Text(bismillahUthmani).font(AppFont.quran(em * 0.92)).foregroundStyle(colors.ink).fixedSize()
                        case .text:
                            HStack(spacing: 0) {
                                ForEach(Array(line.glyphs.enumerated()), id: \.element.col) { i, g in
                                    if i > 0 { if opening { Color.clear.frame(width: em * 0.28) } else { Spacer(minLength: 0) } }
                                    let on = g.ayahId == selectedAyahId || (selectedAyahId == nil && g.ayahId == recitingAyahId)
                                    Text(g.glyph).font(pageFont)
                                        .foregroundStyle(nightTajweed ? Color.black : colors.ink)
                                        .fixedSize()
                                        .frame(maxHeight: .infinity)
                                        .background(on ? (nightTajweed ? Color(hex: 0x87375F).opacity(0.16) : colors.highlight) : .clear,
                                                    in: RoundedRectangle(cornerRadius: 4))
                                        .contentShape(Rectangle())
                                        .onTapGesture { onTap(g) }
                                }
                            }
                            .frame(maxWidth: opening ? nil : .infinity)
                            .nightTajweed(nightTajweed)
                        }
                    }
                    .frame(width: width, height: lineH)
                }
                if opening { Spacer(minLength: 0) }
            }
            .frame(width: geo.size.width, height: geo.size.height)
            .environment(\.layoutDirection, .rightToLeft)
        }
    }
}

/// A 13, 15 or 16 line Indo-Pak mushaf page in DigitalKhatt, each line justified edge to edge like the printed page.
struct IndoPakPageView: View {
    let layout: IpPageLayout
    let colors: ReaderColors
    let selectedAyahId: Int?
    let recitingAyahId: Int?
    let onTap: (Int) -> Void
    @Environment(\.quran) private var quran

    var body: some View {
        GeometryReader { geo in
            let lineH = geo.size.height / CGFloat(max(layout.lines, 1))
            let widest = layout.rows.filter { $0.kind == .text && !$0.centered }
                .map { Self.width(of: $0.words.map(\.text).joined(separator: " ")) }.max() ?? Self.width(of: bismillahIndoPak)
            let em = min(20 * geo.size.width / max(widest, 1) * 0.97, lineH / 1.85)
            VStack(spacing: 0) {
                ForEach(layout.rows) { row in
                    Group {
                        switch row.kind {
                        case .surahHeader:
                            SurahFrame(nameAr: quran.surah(row.surah).nameAr, size: em * 0.95, colors: colors)
                                .frame(height: lineH * 0.86)
                        case .basmala:
                            Text(bismillahIndoPak).font(AppFont.indopak(em)).foregroundStyle(colors.ink).fixedSize()
                        case .text:
                            HStack(spacing: row.centered ? em * 0.3 : 0) {
                                ForEach(Array(row.words.enumerated()), id: \.element.id) { i, w in
                                    if i > 0 && !row.centered { Spacer(minLength: 0) }
                                    let on = w.ayahId == selectedAyahId || (selectedAyahId == nil && w.ayahId == recitingAyahId)
                                    Text(w.text).font(AppFont.indopak(em)).foregroundStyle(colors.ink)
                                        .fixedSize()
                                        .frame(maxHeight: .infinity)
                                        .background(on ? colors.highlight : .clear, in: RoundedRectangle(cornerRadius: 4))
                                        .contentShape(Rectangle())
                                        .onTapGesture { onTap(w.ayahId) }
                                }
                            }
                            .frame(maxWidth: row.centered ? nil : .infinity)
                        }
                    }
                    .frame(width: geo.size.width, height: lineH)
                }
            }
            .environment(\.layoutDirection, .rightToLeft)
        }
    }

    /// Width of a line set at 20 pt, to size the page's text so the longest line just fits.
    private static func width(of text: String) -> CGFloat {
        let font = UIFont(name: "DigitalKhattIndoPakRegular", size: 20) ?? .systemFont(ofSize: 20)
        return (text as NSString).size(withAttributes: [.font: font]).width
    }
}

/// The ornamental band that opens a surah on a mushaf page.
struct SurahFrame: View {
    let nameAr: String
    let size: CGFloat
    let colors: ReaderColors

    var body: some View {
        ZStack {
            Capsule().stroke(colors.gold, lineWidth: 1)
            Capsule().stroke(colors.gold.opacity(0.6), lineWidth: 0.6).padding(2.5)
            HStack {
                Rectangle().stroke(colors.gold).frame(width: 8, height: 8).rotationEffect(.degrees(45))
                Spacer()
                Rectangle().stroke(colors.gold).frame(width: 8, height: 8).rotationEffect(.degrees(45))
            }
            .padding(.horizontal, 14)
            Text("سُورَةُ \(nameAr)").font(AppFont.quran(size)).foregroundStyle(colors.ink).fixedSize()
        }
    }
}

/// An ayah in the mushaf fonts: each word in the font of the page it is printed on.
/// Falls back to the Uthmani text while fonts download or when offline.
struct PageGlyphAyahText: View {
    let ayah: Ayah
    let glyphs: [(page: Int, glyph: String)]
    let kind: PageFontKind
    let size: CGFloat
    let colors: ReaderColors
    let night: Bool
    @State private var text: AttributedString?

    var body: some View {
        Group {
            if let text {
                Text(text).lineSpacing(size * 0.6)
                    .foregroundStyle(night && kind == .tajweed ? Color.black : colors.ink)
                    .nightTajweed(night && kind == .tajweed)
            } else {
                Text(ayahText(ayah, .uthmani)).font(AppFont.quran(size)).lineSpacing(size * 0.7).foregroundStyle(colors.ink)
            }
        }
        .task(id: "\(ayah.id)-\(kind.rawValue)-\(size)") {
            var fonts: [Int: CTFontDescriptor] = [:]
            for p in Set(glyphs.map(\.page)) {
                guard let d = await PageFonts.shared.descriptor(kind, page: p) else { text = nil; return }
                fonts[p] = d
            }
            var out = AttributedString()
            for (i, g) in glyphs.enumerated() {
                if i > 0 { out += AttributedString(" ") }
                var part = AttributedString(g.glyph)
                part.font = fonts[g.page]?.font(size: size * 1.05)
                out += part
            }
            text = out
        }
    }
}
