import SwiftUI

extension View {
    /// Frosted glass. On iOS 26 this is the system Liquid Glass; earlier versions use the ultra-thin material.
    @ViewBuilder
    func glass(in shape: some Shape, tint: Color = .clear) -> some View {
        #if compiler(>=6.2)
        if #available(iOS 26.0, *) {
            self.glassEffect(.regular.tint(tint), in: shape)
        } else {
            self.background(.ultraThinMaterial, in: shape)
                .overlay(shape.stroke(Color.white.opacity(0.7), lineWidth: 1))
                .shadow(color: Color(hex: 0x281E0E).opacity(0.16), radius: 15, y: 10)
        }
        #else
        self.background(.ultraThinMaterial, in: shape)
            .overlay(shape.stroke(Color.white.opacity(0.7), lineWidth: 1))
            .shadow(color: Color(hex: 0x281E0E).opacity(0.16), radius: 15, y: 10)
        #endif
    }
}

struct ScreenTitle: View {
    let text: String
    var body: some View {
        Text(text).font(.system(size: 28, weight: .bold)).tracking(-0.4).foregroundStyle(Palette.ink)
            .accessibilityAddTraits(.isHeader)
    }
}

struct SurahRow: View {
    let surah: Surah
    var body: some View {
        VStack(spacing: 0) {
            HStack(spacing: 14) {
                SurahNumber(n: surah.id)
                VStack(alignment: .leading, spacing: 2) {
                    Text(surah.nameEn).font(.system(size: 16, weight: .semibold)).foregroundStyle(Palette.ink)
                    Text("\(surah.meaningEn) · \(surah.revelationLabel) · \(surah.ayahCount)")
                        .font(.system(size: 13)).foregroundStyle(Palette.muted).lineLimit(1)
                }
                Spacer(minLength: 8)
                Text(surah.nameAr).font(AppFont.quran(22)).foregroundStyle(Palette.emerald).lineLimit(1).fixedSize()
            }
            .padding(.vertical, 10)
            Divider().overlay(Palette.line)
        }
        .contentShape(Rectangle())
    }
}

/// Segmented control (Surah / Juz / Page …).
struct Segmented: View {
    let options: [String]
    @Binding var selected: Int

    var body: some View {
        HStack(spacing: 4) {
            ForEach(options.indices, id: \.self) { i in
                Button { selected = i } label: {
                    Text(options[i]).font(.system(size: 14, weight: .semibold))
                        .foregroundStyle(i == selected ? Palette.ink : Palette.muted)
                        .frame(maxWidth: .infinity, minHeight: 36)
                        .background(i == selected ? Palette.page : .clear, in: RoundedRectangle(cornerRadius: 10))
                }
                .buttonStyle(.plain)
                .accessibilityAddTraits(i == selected ? .isSelected : [])
            }
        }
        .padding(4)
        .background(Palette.sand, in: RoundedRectangle(cornerRadius: 14))
    }
}

/// Pill-shaped filter chip; dark when selected.
struct Pill: View {
    let label: String
    let selected: Bool
    var swatch: Color? = nil
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: 8) {
                if let swatch { Circle().fill(swatch).frame(width: 20, height: 20).overlay(Circle().stroke(Palette.ink.opacity(0.25))) }
                Text(label).font(.system(size: 13, weight: .semibold))
            }
                .foregroundStyle(selected ? .white : Palette.ink)
                .padding(.leading, swatch == nil ? 14 : 8).padding(.trailing, 14).frame(height: 36)
                .background(selected ? Palette.emerald : Palette.page, in: Capsule())
                .overlay(Capsule().stroke(selected ? Palette.emerald : Palette.border, lineWidth: 1))
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(selected ? .isSelected : [])
    }
}

struct RefBadge: View {
    let text: String
    var body: some View {
        Text(text).font(.system(size: 12, weight: .semibold)).foregroundStyle(Palette.emerald)
            .padding(.horizontal, 10).padding(.vertical, 4)
            .background(Palette.emeraldTint, in: RoundedRectangle(cornerRadius: 10))
    }
}

struct IconButton: View {
    let systemName: String
    let label: String
    var tint: Color = Palette.ink
    var size: CGFloat = 44
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Image(systemName: systemName).font(.system(size: 17, weight: .medium)).foregroundStyle(tint)
                .frame(width: size, height: size).contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityLabel(label)
    }
}

/// Opens the share sheet with an ayah and its translation.
func shareText(surahName: String, ayah: Ayah) -> String {
    "\(ayah.text)\n\n\(ayah.en)\n\n— \(surahName) \(ayah.ref)"
}
