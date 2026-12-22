import Foundation

/// One self-test question. The reader answers from memory; nothing is recorded or sent.
enum Question: Equatable {
    /// Recite the rest of the ayah from its first words, then reveal and say how it went.
    case continueAyah(Ayah, hintWords: Int)
    /// Pick the ayah that follows.
    case whatNext(Ayah, options: [Ayah], answer: Ayah)
    /// Put consecutive ayahs back in order.
    case order(shuffled: [Ayah], correct: [Ayah])
    /// Name the surah an ayah is from.
    case whichSurah(Ayah, options: [Int], answer: Int)
}

enum QuizMaker {
    /// Builds `count` questions from `pool`, using `surahAyahs` to find neighbours. Mixes the four kinds,
    /// skipping a kind when the pool can't support it.
    static func make<R: RandomNumberGenerator>(pool: [Ayah], surahAyahs: [Int: [Ayah]], count: Int, using rng: inout R) -> [Question] {
        guard !pool.isEmpty else { return [] }
        let surahs = Array(Set(pool.map(\.surah)))
        var out: [Question] = []
        var guardCount = 0
        while out.count < count && guardCount < count * 20 {
            guardCount += 1
            let a = pool.randomElement(using: &rng)!
            let all = surahAyahs[a.surah] ?? []
            var q: Question?
            switch out.count % 4 {
            case 0: q = .continueAyah(a, hintWords: 3)
            case 1:
                if let next = all.first(where: { $0.ayah == a.ayah + 1 }) {
                    let others = Array(all.filter { $0.ayah != a.ayah && $0.ayah != next.ayah }.shuffled(using: &rng).prefix(2))
                    if others.count == 2 { q = .whatNext(a, options: (others + [next]).shuffled(using: &rng), answer: next) }
                }
            case 2:
                let start = min(a.ayah - 1, all.count - 4)
                if all.count >= 4 && start >= 0 {
                    let run = Array(all[start..<start + 4])
                    var shuffled = run.shuffled(using: &rng)
                    while shuffled == run { shuffled = run.shuffled(using: &rng) }
                    q = .order(shuffled: shuffled, correct: run)
                }
            default:
                var wrong: [Int] = []
                for s in surahs.shuffled(using: &rng) + Array(1...114).shuffled(using: &rng) where s != a.surah && !wrong.contains(s) {
                    wrong.append(s)
                    if wrong.count == 3 { break }
                }
                q = .whichSurah(a, options: (wrong + [a.surah]).shuffled(using: &rng), answer: a.surah)
            }
            if let q, !out.contains(q) { out.append(q) }
        }
        return out
    }
}
