import SwiftUI

private let right = Color(hex: 0x2E7D4F)
private let wrong = Color(hex: 0xB3412F)

/// Self-test, like a teacher's spot check: continue the ayah, pick what comes next, put ayahs in
/// order, name the surah. Ten questions, then a score.
struct QuizView: View {
    @Environment(HifzStore.self) private var hifz
    @Environment(UserStore.self) private var user
    @Environment(\.quran) private var quran
    @Environment(\.dismiss) private var dismiss
    @State private var questions: [Question] = []
    @State private var fromMemorised = true
    @State private var index = 0
    @State private var score = 0
    @State private var answered = false
    @State private var round = 0

    var body: some View {
        ZStack(alignment: .bottom) {
            Palette.paper.ignoresSafeArea()
            VStack(alignment: .leading, spacing: 0) {
                HStack {
                    IconButton(systemName: "chevron.left", label: "Back", tint: Palette.ink) { dismiss() }
                    VStack(spacing: 1) {
                        Text("Test yourself").font(.system(size: 16, weight: .semibold))
                        Text(fromMemorised ? "From what you've memorised" : "From the last 22 surahs").font(.system(size: 12)).foregroundStyle(Palette.muted)
                    }
                    .frame(maxWidth: .infinity)
                    Color.clear.frame(width: 44, height: 44)
                }
                .padding(.horizontal, 8)
                if !questions.isEmpty && index >= questions.count {
                    results
                } else if !questions.isEmpty {
                    ProgressView(value: Double(index + 1), total: Double(questions.count)).tint(Palette.emerald).padding(.horizontal, 20)
                    Text("\(index + 1) of \(questions.count)").font(.system(size: 12)).foregroundStyle(Palette.muted).padding(.horizontal, 20).padding(.top, 6)
                    ScrollView {
                        QuestionView(question: questions[index], answered: answered) { ok in
                            guard !answered else { return }
                            answered = true
                            if ok { score += 1 }
                        }
                        .id("\(round)-\(index)")
                        .padding(.horizontal, 20).padding(.vertical, 12).padding(.bottom, 90)
                    }
                }
            }
            if answered && index < questions.count {
                Button {
                    index += 1
                    answered = false
                } label: {
                    Text(index == questions.count - 1 ? "See your score" : "Next question").font(.system(size: 15, weight: .semibold)).foregroundStyle(.white)
                        .frame(maxWidth: .infinity, minHeight: 52).background(Palette.emerald, in: Capsule())
                }
                .padding(16)
            }
        }
        .toolbar(.hidden, for: .navigationBar)
        .task(id: round) { build() }
    }

    private func build() {
        let ids = Set(hifz.memorisedIds)
        fromMemorised = ids.count >= 4
        let surahIds = fromMemorised ? Array(Set(ids.compactMap { quran.ayah(id: $0)?.surah })) : Array(93...114)
        var bySurah: [Int: [Ayah]] = [:]
        for s in surahIds { bySurah[s] = quran.ayahs(surah: s) }
        let pool = bySurah.values.flatMap { $0 }.filter { !fromMemorised || ids.contains($0.id) }
        var rng = SystemRandomNumberGenerator()
        questions = QuizMaker.make(pool: pool, surahAyahs: bySurah, count: 10, using: &rng)
        index = 0
        score = 0
        answered = false
    }

    private var results: some View {
        VStack(spacing: 16) {
            Spacer()
            GoalRing(progress: Double(score) / Double(max(questions.count, 1)), size: 150, stroke: 12) {
                Text("\(score) / \(questions.count)").font(.system(size: 30, weight: .bold))
            }
            Text(score == questions.count ? "Excellent. Masha'Allah."
                 : Double(score) >= Double(questions.count) * 0.7 ? "Well done. Revise the ones you missed."
                 : "Keep going. Practise these passages again.")
                .font(.system(size: 17, weight: .semibold)).multilineTextAlignment(.center)
            HStack(spacing: 10) {
                Pill(label: "New test", selected: true) { round += 1 }
                Pill(label: "Done", selected: false) { dismiss() }
            }
            Spacer()
        }
        .frame(maxWidth: .infinity)
        .padding(24)
    }
}

private struct QuestionView: View {
    let question: Question
    let answered: Bool
    let onResult: (Bool) -> Void
    @Environment(UserStore.self) private var user
    @Environment(\.quran) private var quran
    @State private var revealed = false
    @State private var picked: Int?
    @State private var chosen: [Ayah] = []

    private var script: QuranScript { user.settings.script == .indopak ? .indopak : .uthmani }
    private func text(_ a: Ayah) -> String { script == .indopak ? a.indopak : a.text }
    private func firstWords(_ t: String, _ n: Int) -> String {
        let words = t.split(separator: " ")
        return words.count <= n ? t : words.prefix(n).joined(separator: " ") + " …"
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 14) {
            switch question {
            case let .continueAyah(a, hint):
                prompt("Continue the ayah")
                note("Recite the rest from memory, then check. \(quran.surah(a.surah).nameEn) \(a.ayah)")
                box { arabic(revealed ? ayahText(a, script) : firstWords(text(a), hint)) }
                if !revealed {
                    Pill(label: "Show the rest", selected: true) { revealed = true }
                } else if !answered {
                    HStack(spacing: 8) {
                        Pill(label: "I knew it", selected: true) { onResult(true) }
                        Pill(label: "I missed some", selected: false) { onResult(false) }
                    }
                }
            case let .whatNext(a, options, answer):
                prompt("Which ayah comes next?")
                note("\(quran.surah(a.surah).nameEn) \(a.ayah)")
                box { arabic(text(a)) }
                note("Choose the next ayah")
                ForEach(options) { o in
                    option(state: picked == nil ? nil : o == answer ? true : o.id == picked ? false : nil) {
                        arabic(firstWords(text(o), 5), size: 22)
                    } action: {
                        guard !answered else { return }
                        picked = o.id
                        onResult(o == answer)
                    }
                }
            case let .order(shuffled, correct):
                prompt("Put these ayahs in order")
                note("Tap them from first to last. \(quran.surah(correct[0].surah).nameEn)")
                ForEach(shuffled) { a in
                    let pos = chosen.firstIndex(of: a)
                    HStack(spacing: 10) {
                        Text(pos.map { "\($0 + 1)" } ?? "").font(.system(size: 13, weight: .bold)).foregroundStyle(.white)
                            .frame(width: 30, height: 30).background(pos == nil ? Palette.sand : Palette.emerald, in: Circle())
                        option(state: !answered || pos == nil ? nil : correct.firstIndex(of: a) == pos) {
                            arabic(firstWords(text(a), 6), size: 22)
                        } action: {
                            guard !answered else { return }
                            if let pos { chosen.remove(at: pos) } else { chosen.append(a) }
                            if chosen.count == correct.count { onResult(chosen == correct) }
                        }
                    }
                }
                if answered && chosen != correct {
                    note("The right order: " + correct.map { "ayah \($0.ayah)" }.joined(separator: ", "))
                }
            case let .whichSurah(a, options, answer):
                prompt("Which surah is this from?")
                box { arabic(text(a)) }
                note("Choose the surah")
                ForEach(options, id: \.self) { s in
                    option(state: picked == nil ? nil : s == answer ? true : s == picked ? false : nil) {
                        Text("\(quran.surah(s).nameEn) · \(quran.surah(s).nameAr)").font(.system(size: 15, weight: .semibold))
                            .frame(maxWidth: .infinity, alignment: .leading)
                    } action: {
                        guard !answered else { return }
                        picked = s
                        onResult(s == answer)
                    }
                }
            }
        }
    }

    private func prompt(_ t: String) -> some View { Text(t).font(.system(size: 18, weight: .bold)) }
    private func note(_ t: String) -> some View { Text(t).font(.system(size: 13)).foregroundStyle(Palette.muted) }

    private func arabic(_ t: String, size: CGFloat? = nil) -> some View {
        Text(t).font(AppFont.forScript(script, size ?? user.settings.arabicSize))
            .multilineTextAlignment(.trailing)
            .frame(maxWidth: .infinity, alignment: .trailing)
            .environment(\.layoutDirection, .rightToLeft)
    }

    private func box(@ViewBuilder _ content: () -> some View) -> some View {
        content().padding(16).background(Palette.emeraldTint, in: RoundedRectangle(cornerRadius: 18))
    }

    private func option(state: Bool?, @ViewBuilder _ content: () -> some View, action: @escaping () -> Void) -> some View {
        let edge: Color = state == true ? right : state == false ? wrong : Palette.line
        return Button(action: action) {
            content()
                .foregroundStyle(Palette.ink)
                .padding(.horizontal, 16).padding(.vertical, 12)
                .background(state == nil ? Palette.page : edge.opacity(0.08), in: RoundedRectangle(cornerRadius: 16))
                .overlay(RoundedRectangle(cornerRadius: 16).stroke(edge, lineWidth: state == nil ? 1 : 2))
        }
        .buttonStyle(.plain)
    }
}
