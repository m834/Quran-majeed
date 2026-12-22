import SwiftUI

private func ref(_ p: Passage, _ quran: QuranDatabase) -> String {
    let name = quran.surah(p.surah).nameEn
    return p.fromAyah == p.toAyah ? "\(name) \(p.fromAyah)" : "\(name) \(p.fromAyah)–\(p.toAyah)"
}

/// Quran home card: today's hifz lesson at a glance.
struct HifzCard: View {
    @Environment(HifzStore.self) private var hifz
    @Environment(\.quran) private var quran
    let onOpen: () -> Void

    var body: some View {
        let left = (hifz.sabqi + hifz.manzil).filter { !hifz.doneToday.contains($0.key) }.count
        let sabaq = hifz.sabaq(quran)
        let text: String = {
            if hifz.plan == nil && hifz.memorised == 0 { return "Memorise with a daily plan: new lesson and revision" }
            if let s = sabaq, !hifz.doneToday.contains(s.key) { return "Today: \(ref(s, quran))" + (left > 0 ? " · \(left) to revise" : "") }
            return left > 0 ? "\(left) passages to revise today" : "Today's hifz is done"
        }()
        Button(action: onOpen) {
            HStack(spacing: 14) {
                Text("حفظ").font(AppFont.quran(20)).foregroundStyle(Palette.emerald)
                    .frame(width: 48, height: 48).background(Palette.emeraldTint, in: RoundedRectangle(cornerRadius: 16))
                VStack(alignment: .leading, spacing: 2) {
                    Text("Hifz").font(.system(size: 15, weight: .semibold))
                    Text(text).font(.system(size: 13)).foregroundStyle(Palette.muted)
                }
                Spacer(minLength: 0)
                Image(systemName: "arrow.right").foregroundStyle(Palette.emerald)
            }
            .foregroundStyle(Palette.ink)
            .padding(16)
            .background(Palette.page, in: RoundedRectangle(cornerRadius: 22))
            .overlay(RoundedRectangle(cornerRadius: 22).stroke(Palette.line))
        }
        .buttonStyle(.plain)
    }
}

private struct Target: Hashable {
    let label: String
    let firstSurah: Int
    let lastSurah: Int
    var lastSurahFirst = false
}

private let targets = [
    Target(label: "Juz 30, short surahs first", firstSurah: 78, lastSurah: 114, lastSurahFirst: true),
    Target(label: "Juz 30 in order", firstSurah: 78, lastSurah: 114),
    Target(label: "Juz 29", firstSurah: 67, lastSurah: 77),
    Target(label: "Al-Mulk", firstSurah: 67, lastSurah: 67),
    Target(label: "Al-Kahf", firstSurah: 18, lastSurah: 18),
    Target(label: "Yasin", firstSurah: 36, lastSurah: 36),
    Target(label: "Al-Baqarah", firstSurah: 2, lastSurah: 2),
    Target(label: "Whole Quran", firstSurah: 1, lastSurah: 114),
]

/// Hifz home: today's sabaq, sabqi and manzil, overall progress, and the plan.
struct HifzView: View {
    @Binding var path: NavigationPath
    @Environment(HifzStore.self) private var hifz
    @Environment(\.quran) private var quran
    @Environment(\.dismiss) private var dismiss
    @State private var target = targets[0]
    @State private var perDay = 5
    @State private var chooseSurah = false
    @State private var custom: Target?

    var body: some View {
        ZStack(alignment: .top) {
            Palette.paper.ignoresSafeArea()
            StarPattern().frame(height: 260).ignoresSafeArea(edges: .top)
            ScrollView {
                VStack(alignment: .leading, spacing: 16) {
                    HStack(spacing: 4) {
                        IconButton(systemName: "chevron.left", label: "Back", tint: Palette.ink) { dismiss() }
                        VStack(alignment: .leading, spacing: 0) {
                            Text("Hifz").font(.system(size: 24, weight: .bold))
                            if let p = hifz.plan {
                                Text("\(p.name) · \(p.perDay) new ayahs a day").font(.system(size: 13)).foregroundStyle(Palette.muted)
                            }
                        }
                    }
                    Button { path.append(Route.hifzTest) } label: {
                        HStack(spacing: 14) {
                            Image(systemName: "checkmark").font(.system(size: 18, weight: .bold)).foregroundStyle(Color(hex: 0x7A5A14))
                                .frame(width: 44, height: 44).background(Color(hex: 0xF3E7C9), in: RoundedRectangle(cornerRadius: 14))
                            VStack(alignment: .leading, spacing: 1) {
                                Text("Test yourself").font(.system(size: 15, weight: .semibold))
                                Text("10 questions: continue the ayah, what comes next, order, which surah")
                                    .font(.system(size: 12)).foregroundStyle(Palette.muted)
                            }
                            Spacer(minLength: 0)
                            Image(systemName: "arrow.right").foregroundStyle(Palette.emerald)
                        }
                        .foregroundStyle(Palette.ink)
                        .padding(16)
                        .background(Palette.page, in: RoundedRectangle(cornerRadius: 22))
                        .overlay(RoundedRectangle(cornerRadius: 22).stroke(Palette.line))
                    }
                    .buttonStyle(.plain)
                    if hifz.plan == nil { setup } else { progressCard }
                    if hifz.plan != nil || !hifz.sabqi.isEmpty || !hifz.manzil.isEmpty {
                        if let s = hifz.sabaq(quran) {
                            part(.sabaq) {
                                row(s) {
                                    Pill(label: "I've memorised it", selected: true) { hifz.learn(s) }
                                }
                            }
                        } else if hifz.plan != nil {
                            part(.sabaq) { Text("Your plan is complete. Alhamdulillah.").font(.system(size: 14)) }
                        }
                        part(.sabqi) {
                            if hifz.sabqi.isEmpty { empty("Nothing due. Ayahs come back here the day after you learn them.") }
                            ForEach(hifz.sabqi, id: \.self) { p in graded(p) }
                        }
                        part(.manzil) {
                            if hifz.manzil.isEmpty { empty("Nothing due. Ayahs move here 30 days after you learn them.") }
                            ForEach(hifz.manzil, id: \.self) { p in graded(p) }
                        }
                    }
                    if let plan = hifz.plan {
                        Text("New ayahs a day").font(.system(size: 13, weight: .semibold)).foregroundStyle(Palette.muted)
                        ScrollView(.horizontal, showsIndicators: false) {
                            HStack(spacing: 8) {
                                ForEach([1, 3, 5, 7, 10, 15], id: \.self) { n in Pill(label: "\(n)", selected: plan.perDay == n) { hifz.setPace(n) } }
                                Pill(label: "End plan", selected: false) { hifz.endPlan() }
                            }
                        }
                    }
                }
                .padding(.horizontal, 20).padding(.bottom, 40)
            }
        }
        .toolbar(.hidden, for: .navigationBar)
        .sheet(isPresented: $chooseSurah) {
            NavigationStack {
                List(quran.surahs) { s in
                    Button {
                        custom = Target(label: s.nameEn, firstSurah: s.id, lastSurah: s.id)
                        target = custom!
                        chooseSurah = false
                    } label: {
                        HStack { Text("\(s.id). \(s.nameEn)"); Spacer(); Text("\(s.ayahCount) ayahs").foregroundStyle(Palette.muted) }
                    }
                    .foregroundStyle(Palette.ink)
                }
                .navigationTitle("Choose a surah")
            }
        }
    }

    private var setup: some View {
        card {
            Text(hifz.memorised > 0 ? "Start a new plan" : "Start memorising").font(.system(size: 17, weight: .bold))
            Text("Each day brings a new lesson (sabaq), revision of what you learned this month (sabqi) and of older parts (manzil).")
                .font(.system(size: 13)).foregroundStyle(Palette.muted)
            Text("What will you memorise?").font(.system(size: 13, weight: .semibold)).foregroundStyle(Palette.muted)
            let all = targets + (custom.map { [$0] } ?? [])
            ForEach(0..<((all.count + 1) / 2), id: \.self) { r in
                HStack(spacing: 8) {
                    ForEach(all[(r * 2)..<min(all.count, r * 2 + 2)], id: \.self) { t in
                        Pill(label: t.label, selected: target == t) { target = t }
                    }
                }
            }
            Pill(label: "Choose a surah…", selected: false) { chooseSurah = true }
            Text("New ayahs a day").font(.system(size: 13, weight: .semibold)).foregroundStyle(Palette.muted)
            HStack(spacing: 8) {
                ForEach([1, 3, 5, 7, 10, 15], id: \.self) { n in Pill(label: "\(n)", selected: perDay == n) { perDay = n } }
            }
            let count = (target.firstSurah...target.lastSurah).reduce(0) { $0 + quran.surah($1).ayahCount }
            Text("\(count) ayahs · about \((count + perDay - 1) / perDay) days").font(.system(size: 12)).foregroundStyle(Palette.muted)
            Pill(label: "Start plan", selected: true) {
                let first = quran.ayah(surah: target.firstSurah, ayah: 1)!.id
                let last = quran.ayah(surah: target.lastSurah, ayah: quran.surah(target.lastSurah).ayahCount)!.id
                hifz.startPlan(name: target.label, first: first, last: last, perDay: perDay, lastSurahFirst: target.lastSurahFirst)
            }
        }
    }

    private var progressCard: some View {
        VStack(alignment: .leading, spacing: 6) {
            Text("Memorised").font(.system(size: 13)).foregroundStyle(Palette.emeraldOnDark)
            Text("\(hifz.memorised) of \(hifz.total) ayahs").font(.system(size: 22, weight: .bold)).foregroundStyle(.white)
            ProgressView(value: Double(hifz.memorised), total: Double(max(hifz.total, 1))).tint(Palette.cream)
            if let p = hifz.plan {
                let left = hifz.total - hifz.memorised
                Text(left == 0 ? "Plan complete" : "About \((left + p.perDay - 1) / p.perDay) days to go at \(p.perDay) a day")
                    .font(.system(size: 12)).foregroundStyle(Palette.emeraldOnDark)
            }
        }
        .padding(18)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(Palette.emerald, in: RoundedRectangle(cornerRadius: 22))
    }

    private func card(@ViewBuilder _ content: () -> some View) -> some View {
        VStack(alignment: .leading, spacing: 12, content: content)
            .padding(16)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(Palette.page, in: RoundedRectangle(cornerRadius: 22))
            .overlay(RoundedRectangle(cornerRadius: 22).stroke(Palette.line))
    }

    private func part(_ part: HifzPart, @ViewBuilder _ content: () -> some View) -> some View {
        card {
            HStack {
                VStack(alignment: .leading, spacing: 1) {
                    Text(part.rawValue).font(.system(size: 16, weight: .bold))
                    Text(part.about).font(.system(size: 12)).foregroundStyle(Palette.muted)
                }
                Spacer()
                Text(part.arabic).font(AppFont.urdu(16)).foregroundStyle(Palette.gold)
            }
            content()
        }
    }

    private func empty(_ text: String) -> some View { Text(text).font(.system(size: 13)).foregroundStyle(Palette.muted) }

    private func row(_ p: Passage, @ViewBuilder actions: () -> some View) -> some View {
        let isDone = hifz.doneToday.contains(p.key)
        return VStack(alignment: .leading, spacing: 8) {
            HStack(spacing: 10) {
                if isDone {
                    Image(systemName: "checkmark").font(.system(size: 11, weight: .bold)).foregroundStyle(.white)
                        .frame(width: 22, height: 22).background(Palette.emerald, in: Circle())
                }
                VStack(alignment: .leading, spacing: 1) {
                    Text(ref(p, quran)).font(.system(size: 15, weight: .semibold)).foregroundStyle(isDone ? Palette.muted : Palette.ink)
                    Text("\(p.ayahIds.count) ayahs").font(.system(size: 12)).foregroundStyle(Palette.muted)
                }
                Spacer()
                Pill(label: "Practise", selected: false) { path.append(Route.hifzSession(p.part, surah: p.surah, from: p.fromAyah, to: p.toAyah)) }
            }
            if !isDone { actions() }
        }
    }

    private func graded(_ p: Passage) -> some View {
        row(p) {
            HStack(spacing: 8) {
                ForEach(Grade.allCases, id: \.self) { g in Pill(label: g.rawValue, selected: false) { hifz.grade(p, g) } }
            }
        }
    }
}

/// First letter of each word, with its vowel marks, so the reader recalls the rest.
func firstLetters(_ text: String) -> String {
    text.split(separator: " ").map { word -> String in
        let scalars = Array(word.unicodeScalars)
        guard let i = scalars.firstIndex(where: { $0.properties.generalCategory == .otherLetter }) else { return String(word) }
        var out = String.UnicodeScalarView([scalars[i]])
        var j = i + 1
        while j < scalars.count, scalars[j].properties.generalCategory == .nonspacingMark { out.append(scalars[j]); j += 1 }
        return String(out)
    }.joined(separator: "  ")
}

/// Practise one passage: listen on a loop with each ayah repeated, hide the text or show only first
/// letters (tap an ayah to peek), then mark it learned or grade the revision.
struct HifzSessionView: View {
    let part: HifzPart
    let surah: Int
    let fromAyah: Int
    let toAyah: Int
    @Environment(HifzStore.self) private var hifz
    @Environment(UserStore.self) private var user
    @Environment(RecitationPlayer.self) private var player
    @Environment(\.quran) private var quran
    @Environment(\.dismiss) private var dismiss
    @State private var mode = 0
    @State private var peek: Set<Int> = []
    @State private var repeatEach = 3

    var body: some View {
        let ayahs = quran.ayahs(surah: surah).filter { (fromAyah...toAyah).contains($0.ayah) }
        let script: QuranScript = user.settings.script == .indopak ? .indopak : .uthmani
        let here = player.active && player.loop && player.surah == surah && player.firstAyah == fromAyah
        let passage = Passage(part: part, surah: surah, fromAyah: fromAyah, toAyah: toAyah, ayahIds: ayahs.map(\.id))
        ZStack(alignment: .bottom) {
            Palette.paper.ignoresSafeArea()
            VStack(spacing: 0) {
                HStack {
                    IconButton(systemName: "chevron.left", label: "Back", tint: Palette.ink) { dismiss() }
                    VStack(spacing: 1) {
                        let name = quran.surah(surah).nameEn
                        Text(fromAyah == toAyah ? "\(name) \(fromAyah)" : "\(name) \(fromAyah)–\(toAyah)").font(.system(size: 16, weight: .semibold))
                        Text("\(part.rawValue) · \(part.about)").font(.system(size: 12)).foregroundStyle(Palette.muted)
                    }
                    .frame(maxWidth: .infinity)
                    Color.clear.frame(width: 44, height: 44)
                }
                .padding(.horizontal, 8)
                Segmented(options: ["Show", "First letters", "Hidden"], selected: $mode)
                    .padding(.horizontal, 20).padding(.vertical, 8)
                    .onChange(of: mode) { _, _ in peek = [] }
                ScrollView {
                    LazyVStack(spacing: 12) {
                        ForEach(ayahs) { a in
                            let shown = mode == 0 || peek.contains(a.id)
                            let reciting = here && player.ayah == a.ayah
                            VStack(alignment: .leading, spacing: 6) {
                                Text("\(a.ayah)").font(.system(size: 12, weight: .semibold)).foregroundStyle(Palette.muted)
                                Group {
                                    if shown {
                                        Text(ayahText(a, script)).font(AppFont.forScript(script, user.settings.arabicSize))
                                    } else if mode == 1 {
                                        Text(firstLetters(script == .indopak ? a.indopak : a.text))
                                            .font(AppFont.forScript(script, user.settings.arabicSize)).foregroundStyle(Palette.inkSoft)
                                    } else {
                                        VStack(alignment: .trailing, spacing: 10) {
                                            let lines = min(6, max(1, a.text.count / 45))
                                            ForEach(0..<lines, id: \.self) { i in
                                                Capsule().fill(Palette.sand).frame(height: 14)
                                                    .frame(maxWidth: i == lines - 1 ? 180 : .infinity)
                                            }
                                            Text("Tap to peek").font(.system(size: 12)).foregroundStyle(Palette.muted)
                                        }
                                    }
                                }
                                .frame(maxWidth: .infinity, alignment: .trailing)
                                .multilineTextAlignment(.trailing)
                                .environment(\.layoutDirection, .rightToLeft)
                            }
                            .padding(16)
                            .background(reciting ? Palette.emeraldTint : Palette.page, in: RoundedRectangle(cornerRadius: 18))
                            .overlay(RoundedRectangle(cornerRadius: 18).stroke(reciting ? Palette.emerald.opacity(0.4) : Palette.line))
                            .contentShape(Rectangle())
                            .onTapGesture { if mode != 0 { if peek.contains(a.id) { peek.remove(a.id) } else { peek.insert(a.id) } } }
                        }
                    }
                    .padding(.horizontal, 20).padding(.top, 8).padding(.bottom, 200)
                }
            }
            VStack(spacing: 10) {
                HStack(spacing: 8) {
                    Button {
                        if here { player.toggle() } else {
                            player.playRange(surah: surah, from: fromAyah, to: toAyah, reciter: user.reciter, repeatEach: repeatEach, loop: true)
                        }
                    } label: {
                        Image(systemName: here && player.playing ? "pause.fill" : "play.fill").foregroundStyle(.white)
                            .frame(width: 48, height: 48).background(Palette.emerald, in: Circle())
                    }
                    .accessibilityLabel(here && player.playing ? "Pause" : "Play on a loop")
                    VStack(alignment: .leading, spacing: 1) {
                        Text("Listen").font(.system(size: 13, weight: .semibold))
                        Text("Each ayah \(repeatEach)×").font(.system(size: 12)).foregroundStyle(Palette.muted)
                    }
                    Spacer(minLength: 0)
                    ForEach([1, 3, 5, 10], id: \.self) { n in
                        Pill(label: "\(n)×", selected: repeatEach == n) {
                            repeatEach = n
                            if here { player.setRepeat(n) }
                        }
                    }
                }
                if part == .sabaq {
                    Button { hifz.learn(passage); dismiss() } label: {
                        Text("I've memorised it").font(.system(size: 15, weight: .semibold)).foregroundStyle(.white)
                            .frame(maxWidth: .infinity, minHeight: 48).background(Palette.emerald, in: Capsule())
                    }
                } else {
                    HStack(spacing: 8) {
                        Text("How did it go?").font(.system(size: 13, weight: .semibold))
                        Spacer()
                        ForEach(Grade.allCases, id: \.self) { g in
                            Pill(label: g.rawValue, selected: g == .good) { hifz.grade(passage, g); dismiss() }
                        }
                    }
                }
            }
            .padding(14)
            .glass(in: RoundedRectangle(cornerRadius: 28), tint: Palette.page.opacity(0.4))
            .padding(16)
        }
        .toolbar(.hidden, for: .navigationBar)
        .onDisappear { if player.loop { player.stop() } }
    }
}
