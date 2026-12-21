import SwiftUI

/// Browse by surah, juz or page.
struct IndexView: View {
    @Binding var path: NavigationPath
    @Environment(\.quran) private var quran
    @State private var mode = 0
    @State private var pageText = ""

    var body: some View {
        ZStack(alignment: .top) {
            StarPattern(opacity: 0.14).frame(height: 220).ignoresSafeArea(edges: .top)
            VStack(alignment: .leading, spacing: 14) {
                ScreenTitle(text: "Quran")
                Segmented(options: ["Surah", "Juz", "Page"], selected: $mode)
                ScrollView {
                    switch mode {
                    case 0:
                        LazyVStack(spacing: 0) {
                            ForEach(quran.surahs) { s in
                                Button { path.append(Route.surah(s.id, ayah: 1)) } label: { SurahRow(surah: s) }.buttonStyle(.plain)
                            }
                        }
                    case 1:
                        LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 10), count: 3), spacing: 10) {
                            ForEach(quran.juzStarts()) { j in
                                Button { path.append(Route.mushaf(page: j.page)) } label: {
                                    VStack(spacing: 1) {
                                        Text("JUZ").font(.system(size: 11, weight: .semibold)).tracking(0.6).foregroundStyle(Palette.muted)
                                        Text("\(j.juz)").font(.system(size: 20, weight: .bold)).foregroundStyle(Palette.ink)
                                        Text("\(quran.surah(j.surah).nameEn) \(j.ayah)").font(.system(size: 11)).foregroundStyle(Palette.muted).lineLimit(1)
                                    }
                                    .frame(maxWidth: .infinity, minHeight: 74)
                                    .background(Palette.page, in: RoundedRectangle(cornerRadius: 14))
                                    .overlay(RoundedRectangle(cornerRadius: 14).stroke(Palette.line))
                                }
                                .buttonStyle(.plain)
                            }
                        }
                        .padding(.top, 4)
                    default:
                        goToPage
                    }
                    Color.clear.frame(height: tabBarClearance)
                }
                .scrollDismissesKeyboard(.interactively)
            }
            .padding(.horizontal, 20).padding(.top, 16)
        }
    }

    private var goToPage: some View {
        let page = Int(pageText).flatMap { (1...QuranDatabase.pageCount).contains($0) ? $0 : nil }
        return VStack(alignment: .leading, spacing: 16) {
            Text("Go to page (1 to 604)").font(.system(size: 14, weight: .semibold))
            HStack(spacing: 10) {
                TextField("e.g. 293", text: $pageText).keyboardType(.numberPad).font(.system(size: 17))
                    .padding(.horizontal, 16).frame(height: 50)
                    .background(Palette.page, in: RoundedRectangle(cornerRadius: 14))
                    .overlay(RoundedRectangle(cornerRadius: 14).stroke(Palette.border))
                Button("Open") { if let page { path.append(Route.mushaf(page: page)) } }
                    .font(.system(size: 15, weight: .semibold)).foregroundStyle(.white)
                    .padding(.horizontal, 22).frame(height: 50)
                    .background(page == nil ? Palette.border : Palette.emerald, in: RoundedRectangle(cornerRadius: 14))
                    .disabled(page == nil)
            }
            Text("Page numbers follow the 604-page Madani mushaf.").font(.system(size: 13)).foregroundStyle(Palette.muted)
        }
        .padding(.top, 8)
    }
}

/// Search Arabic (vowel marks ignored), English and Urdu, or jump with "2:255".
struct SearchView: View {
    @Binding var path: NavigationPath
    @Environment(\.quran) private var quran
    @State private var query = ""
    @State private var filter = "All"
    @State private var hits: [SearchHit] = []

    private var shown: [SearchHit] {
        let q = query.trimmingCharacters(in: .whitespaces)
        switch filter {
        case "English": return hits.filter { $0.ayah.en.localizedCaseInsensitiveContains(q) }
        case "Urdu": return hits.filter { ArabicText.normalize($0.ayah.ur).contains(ArabicText.normalize(q)) }
        case "Arabic": return hits.filter { ArabicText.normalize($0.ayah.text).contains(ArabicText.normalize(q)) }
        default: return hits
        }
    }

    var body: some View {
        ZStack(alignment: .top) {
            StarPattern(opacity: 0.14).frame(height: 220).ignoresSafeArea(edges: .top)
            VStack(alignment: .leading, spacing: 14) {
                ScreenTitle(text: "Search")
                HStack(spacing: 10) {
                    Image(systemName: "magnifyingglass").foregroundStyle(Palette.muted)
                    TextField("Ayah, word, surah or 2:255", text: $query).font(.system(size: 16))
                        .autocorrectionDisabled().textInputAutocapitalization(.never).submitLabel(.search)
                    if !query.isEmpty {
                        IconButton(systemName: "xmark.circle.fill", label: "Clear", tint: Palette.muted, size: 32) { query = "" }
                    }
                }
                .padding(.horizontal, 16).frame(height: 50)
                .background(Palette.page.opacity(0.85), in: Capsule())
                .overlay(Capsule().stroke(Palette.border))
                HStack(spacing: 8) {
                    ForEach(["All", "Arabic", "English", "Urdu"], id: \.self) { f in Pill(label: f, selected: filter == f) { filter = f } }
                }
                ScrollView {
                    LazyVStack(alignment: .leading, spacing: 12) {
                        if query.trimmingCharacters(in: .whitespaces).isEmpty {
                            Text("Try “mercy”, “رحمة”, “صبر”, or a reference like 2:255.").font(.system(size: 14)).foregroundStyle(Palette.muted)
                        } else {
                            Text(shown.isEmpty ? "No ayahs found for “\(query)”" : "\(shown.count)\(hits.count >= 100 ? "+" : "") ayahs")
                                .font(.system(size: 13)).foregroundStyle(Palette.muted)
                        }
                        ForEach(shown) { hit in
                            Button { path.append(Route.surah(hit.ayah.surah, ayah: hit.ayah.ayah)) } label: { ResultCard(hit: hit, query: query) }
                                .buttonStyle(.plain)
                        }
                    }
                    .padding(.top, 6).padding(.bottom, tabBarClearance)
                }
                .scrollDismissesKeyboard(.interactively)
            }
            .padding(.horizontal, 20).padding(.top, 16)
        }
        .task(id: query) {
            try? await Task.sleep(for: .milliseconds(250))
            guard !Task.isCancelled else { return }
            hits = quran.search(query)
        }
    }
}

private struct ResultCard: View {
    let hit: SearchHit
    let query: String

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack {
                Text(hit.surahName).font(.system(size: 13, weight: .semibold))
                Spacer()
                RefBadge(text: hit.ayah.ref)
            }
            Text(hit.ayah.text).font(AppFont.quran(22)).lineSpacing(12).lineLimit(3)
                .frame(maxWidth: .infinity, alignment: .trailing).multilineTextAlignment(.trailing)
                .environment(\.layoutDirection, .rightToLeft)
            Text(highlighted).font(.system(size: 14)).foregroundStyle(Palette.inkSoft).lineLimit(4)
        }
        .foregroundStyle(Palette.ink)
        .padding(16)
        .background(Palette.page, in: RoundedRectangle(cornerRadius: 18))
        .overlay(RoundedRectangle(cornerRadius: 18).stroke(Palette.line))
    }

    private var highlighted: AttributedString {
        var s = AttributedString(hit.ayah.en)
        let q = query.trimmingCharacters(in: .whitespaces)
        guard q.count >= 2 else { return s }
        var searchRange = s.startIndex..<s.endIndex
        while let r = s[searchRange].range(of: q, options: .caseInsensitive) {
            s[r].backgroundColor = Palette.cream
            s[r].font = .system(size: 14, weight: .semibold)
            searchRange = r.upperBound..<s.endIndex
        }
        return s
    }
}

struct SavedView: View {
    @Binding var path: NavigationPath
    @Environment(UserStore.self) private var user
    @Environment(\.quran) private var quran
    @State private var mode = 0

    private let folderColors: [String: Color] = [
        UserStore.folders[0]: Palette.emerald, UserStore.folders[1]: Color(hex: 0xB8862B), UserStore.folders[2]: Color(hex: 0x3E6FA8),
    ]

    var body: some View {
        ZStack(alignment: .top) {
            StarPattern(opacity: 0.14).frame(height: 220).ignoresSafeArea(edges: .top)
            VStack(alignment: .leading, spacing: 14) {
                ScreenTitle(text: "Saved")
                Segmented(options: ["Bookmarks", "Notes"], selected: $mode)
                ScrollView {
                    LazyVStack(spacing: 12) {
                        if mode == 0 {
                            if user.bookmarks.isEmpty { empty("No bookmarks yet. Tap the bookmark on any ayah to keep it here.") }
                            ForEach(user.bookmarks) { b in
                                let s = quran.surah(b.surah)
                                Button { path.append(Route.surah(b.surah, ayah: b.ayah)) } label: {
                                    HStack(spacing: 14) {
                                        Capsule().fill(folderColors[b.folder] ?? Palette.emerald).frame(width: 4)
                                        VStack(alignment: .leading, spacing: 3) {
                                            Text(s.nameEn).font(.system(size: 15, weight: .semibold))
                                            Text("\(s.meaningEn) · \(b.folder)").font(.system(size: 13)).foregroundStyle(Palette.muted)
                                        }
                                        Spacer()
                                        RefBadge(text: "\(b.surah):\(b.ayah)")
                                    }
                                    .foregroundStyle(Palette.ink)
                                    .padding(.horizontal, 16).padding(.vertical, 14).frame(height: 72)
                                    .background(Palette.page, in: RoundedRectangle(cornerRadius: 18))
                                    .overlay(RoundedRectangle(cornerRadius: 18).stroke(Palette.line))
                                }
                                .buttonStyle(.plain)
                            }
                        } else {
                            if user.notes.isEmpty { empty("No notes yet. Use the note button on any ayah.") }
                            ForEach(user.notes) { n in
                                Button { path.append(Route.surah(n.surah, ayah: n.ayah)) } label: {
                                    VStack(alignment: .leading, spacing: 8) {
                                        Text("\(quran.surah(n.surah).nameEn) · \(n.surah):\(n.ayah)")
                                            .font(.system(size: 13, weight: .semibold)).foregroundStyle(Palette.emerald)
                                        Text(n.text).font(.system(size: 15)).foregroundStyle(Palette.ink).lineLimit(6)
                                            .multilineTextAlignment(.leading)
                                    }
                                    .frame(maxWidth: .infinity, alignment: .leading)
                                    .padding(16)
                                    .background(Palette.page, in: RoundedRectangle(cornerRadius: 18))
                                    .overlay(RoundedRectangle(cornerRadius: 18).stroke(Palette.line))
                                }
                                .buttonStyle(.plain)
                            }
                        }
                    }
                    .padding(.top, 4).padding(.bottom, tabBarClearance)
                }
            }
            .padding(.horizontal, 20).padding(.top, 16)
        }
    }

    private func empty(_ text: String) -> some View {
        Text(text).font(.system(size: 14)).foregroundStyle(Palette.muted).frame(maxWidth: .infinity, alignment: .leading).padding(.top, 12)
    }
}
