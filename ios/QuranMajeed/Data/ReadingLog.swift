import Foundation
import Observation

/// What a daily goal counts.
enum GoalUnit: String, Codable, CaseIterable, Identifiable {
    case minutes = "Minutes", pages = "Pages", ayahs = "Ayahs"
    var id: String { rawValue }
    var short: String { self == .minutes ? "min" : rawValue.lowercased() }
    var presets: [Int] {
        switch self {
        case .minutes: [5, 10, 15, 20, 30, 45, 60]
        case .pages: [1, 2, 4, 5, 10, 20]
        case .ayahs: [5, 10, 20, 50, 100]
        }
    }
}

struct DailyGoal: Codable, Equatable {
    var unit: GoalUnit = .minutes
    var amount = 10
}

/// One day's reading. Pages are Madani mushaf pages, so every layout counts the same.
struct DayRecord: Codable {
    var seconds = 0
    var ayahs: Set<Int> = []
    var pages: Set<Int> = []
    var minutes: Int { seconds / 60 }
    var read: Bool { seconds >= 60 || !ayahs.isEmpty }
    func amount(_ unit: GoalUnit) -> Int {
        switch unit {
        case .minutes: minutes
        case .pages: pages.count
        case .ayahs: ayahs.count
        }
    }
}

struct KhatmPlan: Codable, Equatable {
    var start: String
    var days: Int
}

struct KhatmProgress {
    let plan: KhatmPlan
    let pagesRead: Int
    let nextPage: Int
    let dayNumber: Int
    let todayTarget: Int
    let readToday: Int
    var done: Bool { pagesRead >= QuranDatabase.pageCount }
    var fraction: Double { Double(pagesRead) / Double(QuranDatabase.pageCount) }
}

/// Reading history kept on the device: time, ayahs and pages each day, the daily goal, streaks and
/// an optional khatm plan. Nothing leaves the phone.
@Observable
final class ReadingLog {
    private(set) var days: [String: DayRecord] = [:]
    var goal = DailyGoal() { didSet { save() } }
    private(set) var khatm: KhatmPlan?

    private struct Snapshot: Codable {
        var days: [String: DayRecord]
        var goal: DailyGoal
        var khatm: KhatmPlan?
    }

    @ObservationIgnored private let url: URL = {
        let dir = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask)[0]
        try? FileManager.default.createDirectory(at: dir, withIntermediateDirectories: true)
        return dir.appendingPathComponent("reading.json")
    }()

    @ObservationIgnored private let calendar = Calendar(identifier: .gregorian)

    init() {
        if let data = try? Data(contentsOf: url), let snap = try? JSONDecoder().decode(Snapshot.self, from: data) {
            days = snap.days
            goal = snap.goal
            khatm = snap.khatm
        }
    }

    static func key(_ date: Date, _ calendar: Calendar = Calendar(identifier: .gregorian)) -> String {
        let c = calendar.dateComponents([.year, .month, .day], from: date)
        return String(format: "%04d-%02d-%02d", c.year ?? 0, c.month ?? 0, c.day ?? 0)
    }

    func day(_ date: Date) -> DayRecord { days[Self.key(date, calendar)] ?? DayRecord() }
    var today: DayRecord { day(Date()) }
    var goalProgress: Double { min(1, Double(today.amount(goal.unit)) / Double(max(goal.amount, 1))) }
    var goalMet: Bool { today.amount(goal.unit) >= goal.amount }

    func addSeconds(_ seconds: Int) {
        days[Self.key(Date(), calendar), default: DayRecord()].seconds += seconds
        save()
    }

    func markRead(_ ayahs: [Ayah]) {
        guard !ayahs.isEmpty else { return }
        let k = Self.key(Date(), calendar)
        var d = days[k] ?? DayRecord()
        for a in ayahs { d.ayahs.insert(a.id); d.pages.insert(a.page) }
        days[k] = d
        save()
    }

    func startKhatm(days n: Int) { khatm = KhatmPlan(start: Self.key(Date(), calendar), days: n); save() }
    func stopKhatm() { khatm = nil; save() }

    /// Current streak (counting today if read, else up to yesterday) and the best ever.
    var streaks: (current: Int, best: Int) {
        let now = Date()
        var current = 0
        var d = today.read ? now : calendar.date(byAdding: .day, value: -1, to: now)!
        while day(d).read { current += 1; d = calendar.date(byAdding: .day, value: -1, to: d)! }
        var best = 0, run = 0
        var prev: Date?
        for k in days.keys.sorted() where days[k]!.read {
            guard let date = Self.date(k) else { continue }
            if let p = prev, calendar.dateComponents([.day], from: p, to: date).day == 1 { run += 1 } else { run = 1 }
            best = max(best, run)
            prev = date
        }
        return (current, max(best, current))
    }

    static func date(_ key: String) -> Date? {
        let f = DateFormatter()
        f.calendar = Calendar(identifier: .gregorian)
        f.locale = Locale(identifier: "en_US_POSIX")
        f.dateFormat = "yyyy-MM-dd"
        return f.date(from: key)
    }

    var khatmProgress: KhatmProgress? {
        guard let plan = khatm else { return nil }
        let todayKey = Self.key(Date(), calendar)
        var read = Set<Int>()
        for (k, d) in days where k >= plan.start { read.formUnion(d.pages) }
        let readToday = today.pages.count
        let start = Self.date(plan.start) ?? Date()
        let dayNumber = max(0, calendar.dateComponents([.day], from: calendar.startOfDay(for: start), to: calendar.startOfDay(for: Date())).day ?? 0) + 1
        let daysLeft = max(1, plan.days - dayNumber + 1)
        let leftThisMorning = max(0, QuranDatabase.pageCount - (read.count - readToday))
        let next = (1...QuranDatabase.pageCount).first { !read.contains($0) } ?? QuranDatabase.pageCount
        _ = todayKey
        return KhatmProgress(plan: plan, pagesRead: read.count, nextPage: next, dayNumber: min(dayNumber, plan.days),
                             todayTarget: (leftThisMorning + daysLeft - 1) / daysLeft, readToday: readToday)
    }

    private func save() {
        // Keep a little over a year of history.
        if let cutoff = calendar.date(byAdding: .day, value: -400, to: Date()) {
            let c = Self.key(cutoff, calendar)
            days = days.filter { $0.key >= c || ($0.key >= (khatm?.start ?? "9999")) }
        }
        if let data = try? JSONEncoder().encode(Snapshot(days: days, goal: goal, khatm: khatm)) {
            try? data.write(to: url, options: .atomic)
        }
    }
}
