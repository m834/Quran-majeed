import CoreText
import SwiftUI

/// Ayah-by-ayah reading with translation, recitation and per-ayah actions.
struct SurahReaderView: View {
    let surahId: Int
    let startAyah: Int
    @Binding var path: NavigationPath
    @Environment(UserStore.self) private var user
    @Environment(RecitationPlayer.self) private var player
    @Environment(\.quran) private var quran
    @Environment(\.dismiss) private var dismiss
    @State private var ayahs: [Ayah] = []
    @State private var glyphs: [Int: [(page: Int, glyph: String)]] = [:]
    @State private var visibleAyah: Int?
    @State private var showSettings = false
    @State private var noteFor: Ayah?
    @State private var noteText = ""
    @State private var autoScroll = false
    @State private var onScreen: [Int: Date] = [:]
    @Environment(ReadingLog.self) private var reading

    var body: some View {
        let surah = quran.surah(surahId)
        let colors = ReaderColors.of(user.settings.theme)
        ZStack(alignment: .bottom) {
            colors.background.ignoresSafeArea()
            StarPattern(color: colors.gold, opacity: 0.14).frame(height: 200).frame(maxHeight: .infinity, alignment: .top)
                .ignoresSafeArea(edges: .top)
            VStack(spacing: 0) {
                header(surah, colors)
                ScrollViewReader { proxy in
                    ScrollView {
                        LazyVStack(spacing: 12) {
                            if surahId != 1 && surahId != 9 {
                                Text(bismillah(user.settings.script)).font(AppFont.forScript(user.settings.script, user.settings.arabicSize + 2))
                                    .foregroundStyle(colors.ink)
                                    .padding(.vertical, 8)
                            }
                            ForEach(ayahs) { a in
                                AyahCard(ayah: a, surah: surah, colors: colors, glyphs: glyphs[a.id], noteFor: $noteFor, noteText: $noteText)
                                    .id(a.ayah)
                                    .onAppear {
                                        visibleAyah = a.ayah
                                        onScreen[a.id] = Date()
                                        user.setLastRead(LastRead(surah: a.surah, ayah: a.ayah, page: a.page))
                                    }
                                    .onDisappear { onScreen[a.id] = nil }
                            }
                        }
                        .padding(.horizontal, 20).padding(.top, 4).padding(.bottom, 120)
                    }
                    .onChange(of: ayahs) { _, _ in
                        if startAyah > 1 { proxy.scrollTo(startAyah, anchor: .top) }
                    }
                    .onChange(of: player.ayah) { _, new in
                        if player.surah == surahId, new > 0 { withAnimation { proxy.scrollTo(new, anchor: .center) } }
                    }
                    .task(id: "\(autoScroll)-\(user.settings.scrollSpeed)") {
                        // Auto-scroll: glide from ayah to ayah, giving each one time in step with its length.
                        guard autoScroll else { return }
                        var next = (visibleAyah ?? 1)
                        while !Task.isCancelled, let a = ayahs.first(where: { $0.ayah == next }) {
                            let seconds = max(2.5, Double(a.text.count + a.en.count / 2) / Double(4 + user.settings.scrollSpeed * 3))
                            withAnimation(.linear(duration: seconds)) { proxy.scrollTo(next, anchor: .top) }
                            try? await Task.sleep(for: .seconds(seconds))
                            next += 1
                        }
                        if !Task.isCancelled { autoScroll = false }
                    }
                }
            }
            if autoScroll {
                AutoScrollBar(colors: colors, label: "Auto-scroll") { autoScroll = false }
                    .padding(.horizontal, 16).padding(.bottom, 8)
            } else if player.active { PlayerBar(colors: colors).padding(.horizontal, 16).padding(.bottom, 8) }
        }
        .toolbar(.hidden, for: .navigationBar)
        .trackReadingTime()
        .task(id: surahId) {
            // An ayah counts as read once it has stayed on screen for 8 seconds.
            while !Task.isCancelled {
                try? await Task.sleep(for: .seconds(8))
                let cutoff = Date().addingTimeInterval(-8)
                let ids = Set(onScreen.filter { $0.value <= cutoff }.keys)
                reading.markRead(ayahs.filter { ids.contains($0.id) })
            }
        }
        .task(id: surahId) { ayahs = quran.ayahs(surah: surahId) }
        .task(id: "\(surahId)-\(user.settings.script.rawValue)") {
            glyphs = user.settings.script.pageFontKind == nil ? [:] : quran.mushafGlyphs(surah: surahId)
        }
        .sheet(isPresented: $showSettings) { ReaderSettingsSheet().presentationDetents([.medium, .large]) }
        .alert("Note · \(noteFor?.ref ?? "")", isPresented: Binding(get: { noteFor != nil }, set: { if !$0 { noteFor = nil } })) {
            TextField("Your reflection on this ayah", text: $noteText, axis: .vertical)
            Button("Save") { if let a = noteFor { user.saveNote(a.surah, a.ayah, text: noteText) }; noteFor = nil }
            Button("Cancel", role: .cancel) { noteFor = nil }
        }
    }

    private func header(_ surah: Surah, _ colors: ReaderColors) -> some View {
        VStack(spacing: 4) {
            HStack(spacing: 0) {
                IconButton(systemName: "chevron.left", label: "Back", tint: colors.ink) { dismiss() }
                VStack(spacing: 1) {
                    Text(surah.nameEn).font(.system(size: 16, weight: .semibold)).foregroundStyle(colors.ink)
                    Text("\(surah.meaningEn) · \(surah.ayahCount) ayahs").font(.system(size: 12)).foregroundStyle(colors.muted)
                }
                .frame(maxWidth: .infinity)
                IconButton(systemName: autoScroll ? "pause.circle" : "arrow.down.to.line.compact",
                           label: autoScroll ? "Stop auto-scroll" : "Auto-scroll",
                           tint: autoScroll ? Palette.emerald : colors.ink) { autoScroll.toggle() }
                IconButton(systemName: "book", label: "Mushaf view", tint: colors.ink) {
                    let page = ayahs.first { $0.ayah == (visibleAyah ?? 1) }?.page ?? surah.firstPage
                    path.removeLast()
                    path.append(Route.mushaf(page: page))
                }
                IconButton(systemName: "slider.horizontal.3", label: "Reading settings", tint: colors.ink) { showSettings = true }
            }
            .padding(.horizontal, 8)
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 8) {
                    ForEach(TranslationMode.allCases) { m in
                        Pill(label: m.rawValue, selected: user.settings.translation == m) { user.settings.translation = m }
                    }
                }
                .padding(.horizontal, 20)
            }
            .padding(.bottom, 10)
        }
    }
}

private struct AyahCard: View {
    let ayah: Ayah
    let surah: Surah
    let colors: ReaderColors
    let glyphs: [(page: Int, glyph: String)]?
    @Binding var noteFor: Ayah?
    @Binding var noteText: String
    @Environment(UserStore.self) private var user
    @Environment(RecitationPlayer.self) private var player

    var body: some View {
        let playing = player.surah == ayah.surah && player.ayah == ayah.ayah
        let marked = user.isBookmarked(ayah.surah, ayah.ayah)
        let hasNote = user.note(ayah.surah, ayah.ayah) != nil
        VStack(alignment: .leading, spacing: 12) {
            HStack(spacing: 0) {
                RefBadge(text: ayah.ref)
                Spacer()
                IconButton(systemName: "play", label: "Play from this ayah", tint: colors.ink, size: 40) {
                    player.play(surah: surah.id, from: ayah.ayah, ayahCount: surah.ayahCount, reciter: user.reciter)
                }
                IconButton(systemName: marked ? "bookmark.fill" : "bookmark", label: marked ? "Remove bookmark" : "Bookmark",
                           tint: marked ? Palette.emerald : colors.ink, size: 40) { user.toggleBookmark(ayah.surah, ayah.ayah) }
                IconButton(systemName: hasNote ? "square.and.pencil.circle.fill" : "square.and.pencil", label: hasNote ? "Edit note" : "Add note",
                           tint: hasNote ? Palette.emerald : colors.ink, size: 40) {
                    noteText = user.note(ayah.surah, ayah.ayah)?.text ?? ""
                    noteFor = ayah
                }
                ShareLink(item: shareText(surahName: surah.nameEn, ayah: ayah)) {
                    Image(systemName: "square.and.arrow.up").font(.system(size: 17, weight: .medium)).foregroundStyle(colors.ink)
                        .frame(width: 40, height: 40)
                }
                .accessibilityLabel("Share")
            }
            Group {
                if let kind = user.settings.script.pageFontKind, let glyphs, !glyphs.isEmpty {
                    PageGlyphAyahText(ayah: ayah, glyphs: glyphs, kind: kind, size: user.settings.arabicSize,
                                      colors: colors, night: user.settings.theme.isDark)
                } else {
                    Text(ayahText(ayah, user.settings.script))
                        .font(AppFont.forScript(user.settings.script, user.settings.arabicSize))
                        .lineSpacing(user.settings.arabicSize * 0.7)
                        .foregroundStyle(colors.ink)
                }
            }
                .frame(maxWidth: .infinity, alignment: .leading)
                .multilineTextAlignment(.leading)
                .environment(\.layoutDirection, .rightToLeft)
            if user.settings.translation.showsEnglish {
                Text(ayah.en).font(.system(size: 15)).lineSpacing(4).foregroundStyle(colors.ink.opacity(0.86))
            }
            if user.settings.translation.showsUrdu {
                Text(ayah.ur).font(AppFont.urdu(16)).lineSpacing(10).foregroundStyle(colors.ink.opacity(0.86))
                    .frame(maxWidth: .infinity, alignment: .leading).multilineTextAlignment(.leading)
                    .environment(\.layoutDirection, .rightToLeft)
            }
        }
        .padding(16)
        .background(colors.page, in: RoundedRectangle(cornerRadius: 18))
        .overlay(RoundedRectangle(cornerRadius: 18).stroke(playing ? Palette.emerald : colors.line, lineWidth: playing ? 1.5 : 1))
    }
}

/// Floating glass player, shown while a recitation is active.
struct PlayerBar: View {
    let colors: ReaderColors
    @Environment(RecitationPlayer.self) private var player
    @Environment(\.quran) private var quran

    var body: some View {
        HStack(spacing: 0) {
            VStack(alignment: .leading, spacing: 2) {
                Text(player.reciter.name).font(.system(size: 14, weight: .semibold)).foregroundStyle(colors.ink).lineLimit(1)
                Text(player.error ?? "\(quran.surah(max(player.surah, 1)).nameEn) · Ayah \(player.ayah)\(player.repeatEach > 1 ? " · Repeat \(player.repeatEach)x" : "")")
                    .font(.system(size: 12)).foregroundStyle(player.error == nil ? colors.muted : .red).lineLimit(1)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            IconButton(systemName: "backward.end.fill", label: "Previous ayah", tint: colors.ink) { player.previous() }
            Button { player.toggle() } label: {
                Group {
                    if player.buffering && !player.playing { ProgressView().tint(.white) } else {
                        Image(systemName: player.playing ? "pause.fill" : "play.fill").font(.system(size: 18)).foregroundStyle(.white)
                    }
                }
                .frame(width: 48, height: 48).background(Palette.emerald, in: Circle())
            }
            .buttonStyle(.plain)
            .accessibilityLabel(player.playing ? "Pause" : "Play")
            IconButton(systemName: "forward.end.fill", label: "Next ayah", tint: colors.ink) { player.next() }
            IconButton(systemName: "xmark", label: "Stop", tint: colors.muted, size: 40) { player.stop() }
        }
        .padding(.leading, 18).padding(.trailing, 8)
        .frame(height: 64)
        .glass(in: Capsule(), tint: colors.page.opacity(0.35))
    }
}

/// Reading settings: theme, Arabic size, reciter and repeat.
struct ReaderSettingsSheet: View {
    @Environment(UserStore.self) private var user
    @Environment(RecitationPlayer.self) private var player

    var body: some View {
        @Bindable var user = user
        ScrollView {
            VStack(alignment: .leading, spacing: 18) {
                Text("Reading settings").font(.system(size: 18, weight: .bold))
                section("Mushaf reading") {
                    VStack(alignment: .leading, spacing: 8) {
                        HStack(spacing: 8) {
                            Pill(label: "Book", selected: !user.settings.pageScroll) { user.settings.pageScroll = false }
                            Pill(label: "Scroll", selected: user.settings.pageScroll) { user.settings.pageScroll = true }
                        }
                        Text(user.settings.pageScroll ? "Pages run top to bottom, one after another." : "Swipe sideways, a page at a time, like a printed Quran.")
                            .font(.system(size: 12)).foregroundStyle(Palette.muted)
                    }
                }
                section("Indo-Pak pages") {
                    VStack(alignment: .leading, spacing: 8) {
                        HStack(spacing: 8) {
                            ForEach([13, 15, 16, 0], id: \.self) { n in
                                Pill(label: n == 0 ? "Flowing" : "\(n) lines",
                                     selected: user.settings.script == .indopak && user.settings.indopakLines == n) {
                                    user.settings.script = .indopak
                                    user.settings.indopakLines = n
                                }
                            }
                        }
                        Text("Choosing one switches to the Indo-Pak script.").font(.system(size: 12)).foregroundStyle(Palette.muted)
                    }
                }
                section("Quran script") {
                    VStack(alignment: .leading, spacing: 8) {
                        HStack(spacing: 8) {
                            ForEach(QuranScript.allCases.prefix(2)) { sc in Pill(label: sc.rawValue, selected: user.settings.script == sc) { user.settings.script = sc } }
                        }
                        HStack(spacing: 8) {
                            ForEach(QuranScript.allCases.suffix(2)) { sc in Pill(label: sc.rawValue, selected: user.settings.script == sc) { user.settings.script = sc } }
                        }
                        if user.settings.script.pageFontKind != nil {
                            Text("The exact Madani pages. Each page downloads once, the first time you open it.")
                                .font(.system(size: 12)).foregroundStyle(Palette.muted)
                        }
                    }
                }
                AppearanceSections()
                section("Arabic text size · \(Int(user.settings.arabicSize))") {
                    Slider(value: $user.settings.arabicSize, in: 20...40, step: 2)
                }
                section("Reciter") {
                    VStack(alignment: .leading, spacing: 8) {
                        ForEach(Reciter.all) { r in Pill(label: r.name, selected: user.settings.reciterId == r.id) { user.settings.reciterId = r.id } }
                    }
                }
                section("Repeat each ayah") {
                    HStack(spacing: 8) {
                        ForEach([1, 3, 5, 7], id: \.self) { n in Pill(label: n == 1 ? "Off" : "\(n)x", selected: player.repeatEach == n) { player.setRepeat(n) } }
                    }
                }
            }
            .padding(20)
        }
        .background(Palette.page)
    }

    private func section(_ title: String, @ViewBuilder content: () -> some View) -> some View {
        VStack(alignment: .leading, spacing: 10) {
            Text(title).font(.system(size: 13, weight: .semibold)).foregroundStyle(Palette.muted)
            content()
        }
    }
}

/// App colour and reading background, shared by the reader settings and the hub's appearance sheet.
struct AppearanceSections: View {
    @Environment(UserStore.self) private var user

    var body: some View {
        VStack(alignment: .leading, spacing: 18) {
            VStack(alignment: .leading, spacing: 10) {
                Text("App colour · \(user.settings.accent.rawValue)").font(.system(size: 13, weight: .semibold)).foregroundStyle(Palette.muted)
                HStack(spacing: 12) {
                    ForEach(AppAccent.allCases) { a in
                        let c = AccentColors.of(a)
                        let on = user.settings.accent == a
                        Button { user.settings.accent = a } label: {
                            Circle().fill(LinearGradient(colors: [c.primary, c.dark], startPoint: .topLeading, endPoint: .bottomTrailing))
                                .overlay(alignment: .bottomTrailing) { Circle().fill(c.goldLight).frame(width: 9, height: 9).padding(5) }
                                .padding(on ? 4 : 0)
                                .frame(width: 40, height: 40)
                                .overlay(Circle().stroke(on ? Palette.ink : Palette.line, lineWidth: on ? 2 : 1))
                        }
                        .buttonStyle(.plain)
                        .accessibilityLabel(a.rawValue)
                        .accessibilityAddTraits(on ? .isSelected : [])
                    }
                }
            }
            VStack(alignment: .leading, spacing: 10) {
                Text("Reading background").font(.system(size: 13, weight: .semibold)).foregroundStyle(Palette.muted)
                HStack(spacing: 8) {
                    ForEach(ReaderTheme.allCases.prefix(3)) { t in
                        Pill(label: t.rawValue, selected: user.settings.theme == t, swatch: ReaderColors.of(t).page) { user.settings.theme = t }
                    }
                }
                HStack(spacing: 8) {
                    ForEach(ReaderTheme.allCases.suffix(2)) { t in
                        Pill(label: t.rawValue, selected: user.settings.theme == t, swatch: ReaderColors.of(t).page) { user.settings.theme = t }
                    }
                }
            }
        }
    }
}

/// The appearance sheet opened from the hub.
struct AppearanceSheet: View {
    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 18) {
                Text("Appearance").font(.system(size: 18, weight: .bold))
                AppearanceSections()
            }
            .padding(20)
        }
        .background(Palette.page)
    }
}

/// Page-by-page mushaf, swiped right-to-left like a printed Quran. The Mushaf and Mushaf Tajweed
/// scripts draw the exact 15-line Madani page with its own font; Uthmani and Indo-Pak flow the
/// text of the page in the bundled fonts.
struct MushafView: View {
    let startPage: Int
    @Binding var path: NavigationPath
    @Environment(UserStore.self) private var user
    @Environment(RecitationPlayer.self) private var player
    @Environment(\.quran) private var quran
    @Environment(\.dismiss) private var dismiss
    @State private var page: Int = 1
    @State private var selected: Ayah?
    @State private var showSettings = false
    @State private var anchorId = 0
    @State private var autoTurn = false
    @State private var scrolledPage: Int?
    /// Goes up when the app, not a swipe, picks the page, so the pager is rebuilt on it.
    @State private var jump = 0
    @Environment(ReadingLog.self) private var reading

    /// 13, 15 or 16 when reading an Indo-Pak mushaf layout, 0 for the Madani pages.
    private var ipLines: Int { user.settings.script == .indopak ? user.settings.indopakLines : 0 }

    var body: some View {
        let colors = ReaderColors.of(user.settings.theme)
        let lines = ipLines
        let first = quran.firstAyah(lines: lines, page: page)
        ZStack(alignment: .bottom) {
            colors.background.ignoresSafeArea()
            VStack(spacing: 0) {
                HStack(spacing: 0) {
                    IconButton(systemName: "chevron.left", label: "Back", tint: colors.ink) { dismiss() }
                    VStack(spacing: 1) {
                        Text(first.map { quran.surah($0.surah).nameEn } ?? "").font(.system(size: 16, weight: .semibold)).foregroundStyle(colors.ink)
                        Text("Juz \(first?.juz ?? 1) · Page \(page)\(lines > 0 ? " · \(lines) lines" : "")").font(.system(size: 12)).foregroundStyle(colors.muted)
                    }
                    .frame(maxWidth: .infinity)
                    IconButton(systemName: "text.alignleft", label: "Translation view", tint: colors.ink) {
                        if let a = selected ?? first {
                            path.removeLast()
                            path.append(Route.surah(a.surah, ayah: a.ayah))
                        }
                    }
                    IconButton(systemName: autoTurn ? "pause.circle" : "arrow.down.to.line.compact",
                               label: autoTurn ? "Stop turning pages" : "Turn pages automatically",
                               tint: autoTurn ? Palette.emerald : colors.ink) { autoTurn.toggle() }
                    IconButton(systemName: "slider.horizontal.3", label: "Reading settings", tint: colors.ink) { showSettings = true }
                }
                .padding(.horizontal, 8)
                let pages = 1...quran.pageCount(lines: lines)
                if jump == 0 {
                    // The first page is worked out in onAppear; a pager built before that opens on page 1.
                    Color.clear
                } else if user.settings.pageScroll {
                    GeometryReader { geo in
                        ScrollView {
                            LazyVStack(spacing: 0) {
                                ForEach(pages, id: \.self) { p in
                                    pageView(p, colors).frame(height: geo.size.height * 0.94).id(p)
                                }
                            }
                            .scrollTargetLayout()
                            .padding(.bottom, 96)
                        }
                        .scrollPosition(id: $scrolledPage, anchor: .top)
                        .environment(\.pageBottom, 6)
                    }
                    .id("scroll-\(lines)-\(jump)")
                    .onAppear { scrolledPage = page }
                    .onChange(of: scrolledPage) { _, p in if let p, p != page { page = p } }
                } else {
                    // Last page first, so pages turn right to left. A right-to-left pager opens on the wrong page.
                    TabView(selection: $page) {
                        ForEach(pages.reversed(), id: \.self) { p in
                            pageView(p, colors).environment(\.layoutDirection, .rightToLeft).tag(p)
                        }
                    }
                    .tabViewStyle(.page(indexDisplayMode: .never))
                    .environment(\.layoutDirection, .leftToRight)
                    .id("book-\(lines)-\(jump)")
                }
            }
            if autoTurn && selected == nil {
                AutoScrollBar(colors: colors, label: user.settings.pageScroll ? "Auto-scroll" : "Turning pages") { autoTurn = false }
                    .padding(.horizontal, 16).padding(.bottom, 8)
            } else if let sel = selected {
                ayahActions(sel, colors).padding(.horizontal, 16).padding(.bottom, 8)
            } else if player.active {
                PlayerBar(colors: colors).padding(.horizontal, 16).padding(.bottom, 8)
            }
        }
        .toolbar(.hidden, for: .navigationBar)
        .onAppear {
            anchorId = quran.firstAyah(lines: 0, page: startPage)?.id ?? 1
            page = quran.page(lines: ipLines, ayahId: anchorId)
            jump += 1
        }
        .trackReadingTime()
        .task(id: "\(page)-\(ipLines)") {
            // A page counts as read after 20 seconds on it.
            try? await Task.sleep(for: .seconds(20))
            guard !Task.isCancelled else { return }
            reading.markRead(quran.ayahsOnPage(lines: ipLines, page: page))
        }
        .onChange(of: ipLines) { _, lines in
            // Keep the reader on the same ayah when the layout changes.
            page = quran.page(lines: lines, ayahId: anchorId)
            jump += 1
        }
        .onChange(of: page) { _, p in
            selected = nil
            if ipLines == 0, let kind = user.settings.script.pageFontKind { Task { await PageFonts.shared.prefetch(kind, around: p) } }
            if let a = quran.firstAyah(lines: ipLines, page: p) {
                anchorId = a.id
                user.setLastRead(LastRead(surah: a.surah, ayah: a.ayah, page: a.page))
            }
        }
        .task(id: "\(autoTurn)-\(user.settings.scrollSpeed)-\(ipLines)-\(user.settings.pageScroll)") {
            // Auto-scroll: in Scroll mode the pages glide up steadily, one page every 20 s to 2 min;
            // in Book mode the page turns on the same timing.
            guard autoTurn else { return }
            if user.settings.pageScroll {
                while !Task.isCancelled {
                    let seconds = Double(150 - user.settings.scrollSpeed * 13)
                    if page >= quran.pageCount(lines: ipLines) { autoTurn = false; return }
                    withAnimation(.linear(duration: seconds)) { scrolledPage = page + 1 }
                    try? await Task.sleep(for: .seconds(seconds))
                }
                return
            }
            while !Task.isCancelled {
                try? await Task.sleep(for: .seconds(150 - user.settings.scrollSpeed * 13))
                guard !Task.isCancelled else { return }
                if page >= quran.pageCount(lines: ipLines) { autoTurn = false; return }
                withAnimation { page += 1 }
            }
        }
        .sheet(isPresented: $showSettings) { ReaderSettingsSheet().presentationDetents([.medium, .large]) }
    }

    @ViewBuilder
    private func pageView(_ p: Int, _ colors: ReaderColors) -> some View {
        let lines = ipLines
        if lines > 0 {
            IndoPakPage(lines: lines, page: p, colors: colors, selected: $selected)
        } else if let kind = user.settings.script.pageFontKind {
            ExactPage(page: p, kind: kind, colors: colors, selected: $selected)
        } else {
            MushafPage(page: p, colors: colors, selected: $selected)
        }
    }

    private func ayahActions(_ a: Ayah, _ colors: ReaderColors) -> some View {
        let marked = user.isBookmarked(a.surah, a.ayah)
        return HStack(spacing: 0) {
            Text("Ayah \(a.ref)").font(.system(size: 14, weight: .semibold)).foregroundStyle(colors.ink)
                .frame(maxWidth: .infinity, alignment: .leading)
            IconButton(systemName: "play", label: "Play from here", tint: colors.ink) {
                let s = quran.surah(a.surah)
                player.play(surah: s.id, from: a.ayah, ayahCount: s.ayahCount, reciter: user.reciter)
                selected = nil
            }
            IconButton(systemName: marked ? "bookmark.fill" : "bookmark", label: marked ? "Remove bookmark" : "Bookmark",
                       tint: marked ? Palette.emerald : colors.ink) { user.toggleBookmark(a.surah, a.ayah); selected = nil }
            Button("Translation") { path.removeLast(); path.append(Route.surah(a.surah, ayah: a.ayah)) }
                .font(.system(size: 13, weight: .semibold)).foregroundStyle(.white)
                .padding(.horizontal, 14).padding(.vertical, 10).background(Palette.emerald, in: Capsule())
        }
        .padding(.leading, 18).padding(.trailing, 8)
        .frame(height: 64)
        .glass(in: Capsule(), tint: colors.page.opacity(0.35))
    }
}

/// A 13, 15 or 16 line Indo-Pak page, framed like the printed mushaf.
private struct IndoPakPage: View {
    let lines: Int
    let page: Int
    let colors: ReaderColors
    @Binding var selected: Ayah?
    @Environment(RecitationPlayer.self) private var player
    @Environment(\.quran) private var quran
    @Environment(\.pageBottom) private var pageBottom

    var body: some View {
        let layout = quran.indoPakPage(lines: lines, page: page)
        let reciting = player.active ? quran.ayah(surah: player.surah, ayah: player.ayah)?.id : nil
        VStack(spacing: 4) {
            IndoPakPageView(layout: layout, colors: colors, selectedAyahId: selected?.id, recitingAyahId: reciting) { id in
                selected = selected?.id == id ? nil : quran.ayah(id: id)
            }
            .padding(.horizontal, 10).padding(.vertical, 8)
            .background(colors.page)
            .overlay(RoundedRectangle(cornerRadius: 3).stroke(colors.gold, lineWidth: 0.75))
            .padding(4)
            .overlay(RoundedRectangle(cornerRadius: 6).stroke(colors.gold, lineWidth: 1.5))
            Text("\(page)").font(.system(size: 12)).foregroundStyle(colors.muted)
        }
        .padding(.horizontal, 12).padding(.top, 4).padding(.bottom, pageBottom)
    }
}

private struct PageBottomKey: EnvironmentKey { static let defaultValue: CGFloat = 92 }

extension EnvironmentValues {
    /// Room under a mushaf page: the floating bars in Book mode, a small gap between pages in Scroll mode.
    var pageBottom: CGFloat {
        get { self[PageBottomKey.self] }
        set { self[PageBottomKey.self] = newValue }
    }
}

/// Floating control while the page scrolls or turns by itself: slower, speed, faster, stop.
struct AutoScrollBar: View {
    let colors: ReaderColors
    let label: String
    let onStop: () -> Void
    @Environment(UserStore.self) private var user

    var body: some View {
        let speed = user.settings.scrollSpeed
        HStack(spacing: 0) {
            VStack(alignment: .leading, spacing: 1) {
                Text(label).font(.system(size: 14, weight: .semibold)).foregroundStyle(colors.ink)
                Text("Speed \(speed) of 10").font(.system(size: 12)).foregroundStyle(colors.muted)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            IconButton(systemName: "minus", label: "Slower", tint: colors.ink) { user.settings.scrollSpeed = max(1, speed - 1) }
            IconButton(systemName: "plus", label: "Faster", tint: colors.ink) { user.settings.scrollSpeed = min(10, speed + 1) }
            Button(action: onStop) {
                Image(systemName: "pause.fill").font(.system(size: 18)).foregroundStyle(.white)
                    .frame(width: 48, height: 48).background(Palette.emerald, in: Circle())
            }
            .accessibilityLabel("Stop")
        }
        .padding(.leading, 18).padding(.trailing, 8)
        .frame(height: 64)
        .glass(in: Capsule(), tint: colors.page.opacity(0.35))
    }
}

/// A page drawn with the King Fahd Complex font of that page, in the frame of the printed mushaf.
private struct ExactPage: View {
    let page: Int
    let kind: PageFontKind
    let colors: ReaderColors
    @Binding var selected: Ayah?
    @Environment(UserStore.self) private var user
    @Environment(RecitationPlayer.self) private var player
    @Environment(\.quran) private var quran
    @Environment(\.pageBottom) private var pageBottom
    @State private var font: CTFontDescriptor?
    @State private var failed = false
    @State private var attempt = 0

    var body: some View {
        let layout = quran.mushafPage(page)
        VStack(spacing: 4) {
            Group {
                if let font {
                    let reciting = player.active ? layout.lines.lazy.flatMap(\.glyphs).first { $0.surah == player.surah && $0.ayah == player.ayah }?.ayahId : nil
                    QcfPageView(layout: layout, font: font, colors: colors, selectedAyahId: selected?.id, recitingAyahId: reciting,
                                nightTajweed: kind == .tajweed && user.settings.theme.isDark) { g in
                        selected = selected?.id == g.ayahId ? nil : quran.ayah(surah: g.surah, ayah: g.ayah)
                    }
                } else if failed {
                    VStack(spacing: 6) {
                        Text("This page needs a one-time download.").foregroundStyle(colors.ink)
                        Text("Check your connection.").foregroundStyle(colors.muted)
                        Button("Try again") { failed = false; attempt += 1 }
                            .font(.system(size: 14, weight: .semibold)).foregroundStyle(.white)
                            .padding(.horizontal, 18).padding(.vertical, 10).background(Palette.emerald, in: Capsule())
                            .padding(.top, 10)
                    }
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
                } else {
                    ProgressView().tint(colors.gold).frame(maxWidth: .infinity, maxHeight: .infinity)
                }
            }
            .padding(.horizontal, 10).padding(.vertical, 8)
            .background(colors.page)
            .overlay(RoundedRectangle(cornerRadius: 3).stroke(colors.gold, lineWidth: 0.75))
            .padding(4)
            .overlay(RoundedRectangle(cornerRadius: 6).stroke(colors.gold, lineWidth: 1.5))
            Text("\(page)").font(.system(size: 12)).foregroundStyle(colors.muted)
        }
        .padding(.horizontal, 12).padding(.top, 4).padding(.bottom, pageBottom)
        .task(id: "\(page)-\(kind.rawValue)-\(attempt)") {
            font = await PageFonts.shared.descriptor(kind, page: page)
            failed = font == nil
        }
    }
}

private struct MushafPage: View {
    let page: Int
    let colors: ReaderColors
    @Binding var selected: Ayah?
    @Environment(UserStore.self) private var user
    @Environment(RecitationPlayer.self) private var player
    @Environment(\.quran) private var quran

    var body: some View {
        let ayahs = quran.ayahs(page: page)
        let blocks = Self.split(ayahs)
        ScrollView {
            VStack(spacing: 14) {
                ForEach(blocks, id: \.first!.id) { block in
                    let first = block[0]
                    if first.ayah == 1 {
                        surahHeader(quran.surah(first.surah))
                        if first.surah != 1 && first.surah != 9 {
                            Text(bismillah(user.settings.script)).font(AppFont.forScript(user.settings.script, user.settings.arabicSize))
                                .foregroundStyle(colors.ink)
                        }
                    }
                    Text(text(for: block))
                        .font(AppFont.forScript(user.settings.script, user.settings.arabicSize))
                        .lineSpacing(user.settings.arabicSize * 0.75)
                        .foregroundStyle(colors.ink)
                        .multilineTextAlignment(.center)
                        .environment(\.openURL, OpenURLAction { url in
                            if let id = Int(url.lastPathComponent), let a = ayahs.first(where: { $0.id == id }) {
                                selected = selected?.id == a.id ? nil : a
                            }
                            return .handled
                        })
                }
                Text("\(page)").font(.system(size: 13)).foregroundStyle(colors.muted)
            }
            .padding(.horizontal, 16).padding(.vertical, 18)
            .frame(maxWidth: .infinity)
        }
        .background(colors.page)
        .overlay(RoundedRectangle(cornerRadius: 3).stroke(colors.gold, lineWidth: 0.75))
        .padding(5)
        .overlay(RoundedRectangle(cornerRadius: 6).stroke(colors.gold, lineWidth: 1.5))
        .padding(.horizontal, 16).padding(.top, 6).padding(.bottom, 96)
    }

    /// Each ayah is a link so a tap selects it; the selected or recited ayah is highlighted.
    private func text(for block: [Ayah]) -> AttributedString {
        var out = AttributedString()
        for a in block {
            var part = AttributedString(ayahText(a, user.settings.script))
            part.link = URL(string: "ayah://select/\(a.id)")
            let on = selected?.id == a.id || (selected == nil && player.surah == a.surah && player.ayah == a.ayah)
            if on { part.backgroundColor = colors.highlight }
            out += part
            out += AttributedString(" ")
        }
        out.foregroundColor = colors.ink
        out.underlineStyle = nil
        return out
    }

    private func surahHeader(_ s: Surah) -> some View {
        ZStack {
            Capsule().stroke(colors.gold, lineWidth: 1)
            HStack {
                Rectangle().stroke(colors.gold).frame(width: 10, height: 10).rotationEffect(.degrees(45))
                Spacer()
                Rectangle().stroke(colors.gold).frame(width: 10, height: 10).rotationEffect(.degrees(45))
            }
            .padding(.horizontal, 14)
            Text("سُورَةُ \(s.nameAr)").font(AppFont.quran(22)).foregroundStyle(colors.ink)
        }
        .frame(height: 46)
    }

    static func split(_ ayahs: [Ayah]) -> [[Ayah]] {
        var blocks: [[Ayah]] = []
        for a in ayahs {
            if a.ayah == 1 || blocks.isEmpty { blocks.append([a]) } else { blocks[blocks.count - 1].append(a) }
        }
        return blocks
    }
}
