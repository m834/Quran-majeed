import Foundation
import Observation

/// What to memorise, in order, and how many new ayahs a day.
struct HifzPlan: Codable, Equatable {
    var name: String
    var firstAyahId: Int
    var lastAyahId: Int
    var perDay: Int
    var start: String
    /// Learn the last surah of the range first (Juz Amma from An-Nas), each surah still from its first ayah.
    var lastSurahFirst = false
}

/// The three parts of a day's hifz, as taught in madrasas.
enum HifzPart: String, Codable, CaseIterable, Hashable {
    case sabaq = "Sabaq", sabqi = "Sabqi", manzil = "Manzil"
    var arabic: String { switch self { case .sabaq: "سبق"; case .sabqi: "سبقی"; case .manzil: "منزل" } }
    var about: String {
        switch self {
        case .sabaq: "New lesson"
        case .sabqi: "Recent revision, from the last 30 days"
        case .manzil: "Older revision"
        }
    }
}

enum Grade: String, CaseIterable { case good = "Good", weak = "Weak", forgot = "Forgot" }

/// A run of consecutive ayahs in one surah, shown and graded together.
struct Passage: Hashable {
    let part: HifzPart
    let surah: Int
    let fromAyah: Int
    let toAyah: Int
    let ayahIds: [Int]
    var key: String { "\(part.rawValue):\(surah):\(fromAyah)-\(toAyah)" }
}

private struct HifzAyah: Codable {
    var surah: Int
    var ayah: Int
    var learned: String
    var interval: Int
    var due: String
    var lastReview: String?
}

/// Hifz on the device: a plan, which ayahs are memorised and when each is due for revision.
/// New ayahs come back the next day, then at growing gaps: Good stretches the gap, Weak shortens it,
/// Forgot starts again. Ayahs learned in the last 30 days are sabqi; older ones are manzil.
@Observable
final class HifzStore {
    private(set) var plan: HifzPlan?
    private var ayahs: [Int: HifzAyah] = [:]
    private var done: [String: Set<String>] = [:]
    /// Set in tests to move the calendar.
    @ObservationIgnored var now: () -> Date = { Date() }

    private struct Snapshot: Codable {
        var plan: HifzPlan?
        var ayahs: [Int: HifzAyah]
        var done: [String: Set<String>]
    }

    @ObservationIgnored private let url: URL = {
        let dir = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask)[0]
        try? FileManager.default.createDirectory(at: dir, withIntermediateDirectories: true)
        return dir.appendingPathComponent("hifz.json")
    }()

    init() {
        if let data = try? Data(contentsOf: url), let snap = try? JSONDecoder().decode(Snapshot.self, from: data) {
            plan = snap.plan
            ayahs = snap.ayahs
            done = snap.done
        }
    }

    private var today: String { ReadingLog.key(now()) }
    private func day(_ offset: Int) -> String {
        ReadingLog.key(Calendar(identifier: .gregorian).date(byAdding: .day, value: offset, to: now())!)
    }

    var doneToday: Set<String> { done[today] ?? [] }

    static func nextInterval(_ current: Int, _ grade: Grade) -> Int {
        switch grade {
        case .good: min(60, max(2, Int((Double(current) * 2.2).rounded())))
        case .weak: max(1, current / 2)
        case .forgot: 1
        }
    }

    func startPlan(name: String, first: Int, last: Int, perDay: Int, lastSurahFirst: Bool) {
        plan = HifzPlan(name: name, firstAyahId: first, lastAyahId: last, perDay: perDay, start: today, lastSurahFirst: lastSurahFirst)
        save()
    }

    func setPace(_ perDay: Int) { plan?.perDay = perDay; save() }
    func endPlan() { plan = nil; save() }

    func learn(_ p: Passage) {
        for (i, id) in p.ayahIds.enumerated() where ayahs[id] == nil {
            ayahs[id] = HifzAyah(surah: p.surah, ayah: p.fromAyah + i, learned: today, interval: 1, due: day(1))
        }
        done[today, default: []].insert(p.key)
        save()
    }

    func grade(_ p: Passage, _ grade: Grade) {
        for id in p.ayahIds {
            guard var a = ayahs[id] else { continue }
            a.interval = Self.nextInterval(a.interval, grade)
            a.due = day(a.interval)
            a.lastReview = today
            ayahs[id] = a
        }
        done[today, default: []].insert(p.key)
        save()
    }

    private func passages(_ part: HifzPart, _ ids: [Int]) -> [Passage] {
        var out: [Passage] = []
        var run: [Int] = []
        func flush() {
            guard let f = run.first, let l = run.last, let a = ayahs[f], let b = ayahs[l] else { return }
            out.append(Passage(part: part, surah: a.surah, fromAyah: a.ayah, toAyah: b.ayah, ayahIds: run))
            run = []
        }
        for id in ids.sorted() {
            if let last = run.last, let a = ayahs[last], let b = ayahs[id], a.surah == b.surah, b.ayah == a.ayah + 1, run.count < 10 {
                run.append(id)
            } else {
                flush()
                run = [id]
            }
        }
        flush()
        return out
    }

    private var reviewIds: [Int] {
        ayahs.filter { ($0.value.due <= today || $0.value.lastReview == today) && $0.value.learned != today }.map(\.key)
    }

    var sabqi: [Passage] {
        let cutoff = day(-30)
        return passages(.sabqi, reviewIds.filter { ayahs[$0]!.learned >= cutoff })
    }

    var manzil: [Passage] {
        let cutoff = day(-30)
        return passages(.manzil, reviewIds.filter { ayahs[$0]!.learned < cutoff })
    }

    /// Today's new lesson: the next unlearned run within one surah, in the plan's order.
    func sabaq(_ quran: QuranDatabase) -> Passage? {
        guard let plan else { return nil }
        let learnedToday = ayahs.filter { $0.value.learned == today }.map(\.key)
        if !learnedToday.isEmpty { return passages(.sabaq, learnedToday).first }
        var bySurah: [(Int, [Ayah])] = []
        for a in quran.ayahs(between: plan.firstAyahId, and: plan.lastAyahId) {
            if bySurah.last?.0 == a.surah { bySurah[bySurah.count - 1].1.append(a) } else { bySurah.append((a.surah, [a])) }
        }
        let ordered = (plan.lastSurahFirst ? bySurah.reversed() : bySurah).flatMap(\.1)
        guard let start = ordered.firstIndex(where: { ayahs[$0.id] == nil }) else { return nil }
        let first = ordered[start]
        let run = ordered[start...].prefix { $0.surah == first.surah && ayahs[$0.id] == nil }.prefix(plan.perDay)
        return Passage(part: .sabaq, surah: first.surah, fromAyah: first.ayah, toAyah: run.last!.ayah, ayahIds: run.map(\.id))
    }

    var memorised: Int {
        guard let plan else { return ayahs.count }
        return ayahs.keys.filter { (plan.firstAyahId...plan.lastAyahId).contains($0) }.count
    }

    var memorisedKeys: [Int] { ayahs.keys.sorted() }

    var total: Int { plan.map { $0.lastAyahId - $0.firstAyahId + 1 } ?? ayahs.count }

    private func save() {
        // Only today's ticks matter.
        done = done.filter { $0.key == today }
        if let data = try? JSONEncoder().encode(Snapshot(plan: plan, ayahs: ayahs, done: done)) {
            try? data.write(to: url, options: .atomic)
        }
    }
}

extension HifzStore {
    var memorisedIds: [Int] { memorisedKeys }
}
