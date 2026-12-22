import SwiftUI

/// Ring that fills as today's goal is reached.
struct GoalRing<Content: View>: View {
    let progress: Double
    let size: CGFloat
    let stroke: CGFloat
    @ViewBuilder var content: () -> Content

    var body: some View {
        ZStack {
            Circle().stroke(Palette.line, lineWidth: stroke)
            Circle().trim(from: 0, to: progress)
                .stroke(Palette.emerald, style: StrokeStyle(lineWidth: stroke, lineCap: .round))
                .rotationEffect(.degrees(-90))
            content()
        }
        .padding(stroke / 2)
        .frame(width: size, height: size)
    }
}

private func goalText(_ log: ReadingLog) -> String {
    log.goalMet ? "Goal met today. Masha'Allah."
        : "\(log.goal.amount - log.today.amount(log.goal.unit)) \(log.goal.unit.rawValue.lowercased()) to go"
}

private func daysText(_ n: Int) -> String { n == 1 ? "1 day" : "\(n) days" }

/// The home screen's daily card: goal ring, streak and the khatm portion.
struct TodayCard: View {
    @Environment(ReadingLog.self) private var log
    let onOpen: () -> Void

    var body: some View {
        Button(action: onOpen) {
            VStack(alignment: .leading, spacing: 12) {
                HStack(spacing: 14) {
                    GoalRing(progress: log.goalProgress, size: 64, stroke: 7) {
                        VStack(spacing: 0) {
                            Text("\(log.today.amount(log.goal.unit))").font(.system(size: 18, weight: .bold))
                            Text("of \(log.goal.amount)").font(.system(size: 10)).foregroundStyle(Palette.muted)
                        }
                    }
                    VStack(alignment: .leading, spacing: 2) {
                        Text("Today's goal · \(log.goal.amount) \(log.goal.unit.rawValue.lowercased())").font(.system(size: 15, weight: .semibold))
                        Text(goalText(log)).font(.system(size: 13)).foregroundStyle(log.goalMet ? Palette.emerald : Palette.muted)
                    }
                    Spacer(minLength: 0)
                    VStack(spacing: 2) {
                        Image(systemName: "flame.fill").font(.system(size: 18)).foregroundStyle(Color(hex: 0xB0661A))
                            .frame(width: 40, height: 40).background(Color(hex: 0xF3E7C9), in: Circle())
                        Text(daysText(log.streaks.current)).font(.system(size: 11, weight: .semibold)).foregroundStyle(Palette.inkSoft)
                    }
                }
                if let k = log.khatmProgress, !k.done { KhatmLine(k: k) }
            }
            .foregroundStyle(Palette.ink)
            .padding(16)
            .background(Palette.page, in: RoundedRectangle(cornerRadius: 22))
            .overlay(RoundedRectangle(cornerRadius: 22).stroke(Palette.line))
        }
        .buttonStyle(.plain)
        .accessibilityHint("Opens your reading progress")
    }
}

private struct KhatmLine: View {
    let k: KhatmProgress

    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            HStack {
                Text("Khatm · day \(k.dayNumber) of \(k.plan.days)").font(.system(size: 12, weight: .semibold))
                Spacer()
                Text("\(k.pagesRead) of \(QuranDatabase.pageCount) pages").font(.system(size: 12)).foregroundStyle(Palette.muted)
            }
            ProgressView(value: k.fraction).tint(Palette.emerald)
            let left = max(0, k.todayTarget - k.readToday)
            Text(left == 0 ? "Today's portion is done." : "Today: \(left) more pages, from page \(k.nextPage)")
                .font(.system(size: 12)).foregroundStyle(Palette.muted)
        }
    }
}

/// Full progress: today's goal and its setting, streaks, a calendar of reading days and the khatm plan.
struct ProgressScreen: View {
    @Binding var path: NavigationPath
    @Environment(ReadingLog.self) private var log
    @Environment(Reminders.self) private var reminders
    @Environment(\.dismiss) private var dismiss
    @State private var planDays = 30

    var body: some View {
        @Bindable var log = log
        ZStack(alignment: .top) {
            Palette.paper.ignoresSafeArea()
            StarPattern().frame(height: 260).ignoresSafeArea(edges: .top)
            ScrollView {
                VStack(alignment: .leading, spacing: 16) {
                    HStack(spacing: 4) {
                        IconButton(systemName: "chevron.left", label: "Back", tint: Palette.ink) { dismiss() }
                        Text("Your reading").font(.system(size: 24, weight: .bold))
                    }
                    card {
                        HStack(spacing: 18) {
                            GoalRing(progress: log.goalProgress, size: 104, stroke: 10) {
                                VStack(spacing: 0) {
                                    Text("\(log.today.amount(log.goal.unit))").font(.system(size: 28, weight: .bold))
                                    Text("of \(log.goal.amount) \(log.goal.unit.short)").font(.system(size: 11)).foregroundStyle(Palette.muted)
                                }
                            }
                            VStack(alignment: .leading, spacing: 4) {
                                Text("Today").font(.system(size: 13)).foregroundStyle(Palette.muted)
                                Text(goalText(log)).font(.system(size: 16, weight: .semibold))
                                Text("\(log.today.minutes) min · \(log.today.pages.count) pages · \(log.today.ayahs.count) ayahs")
                                    .font(.system(size: 12)).foregroundStyle(Palette.muted)
                            }
                        }
                        Text("Daily goal").font(.system(size: 13, weight: .semibold)).foregroundStyle(Palette.muted)
                        HStack(spacing: 8) {
                            ForEach(GoalUnit.allCases) { u in
                                Pill(label: u.rawValue, selected: log.goal.unit == u) {
                                    if u != log.goal.unit { log.goal = DailyGoal(unit: u, amount: u.presets[u.presets.count / 2 - 1]) }
                                }
                            }
                        }
                        ScrollView(.horizontal, showsIndicators: false) {
                            HStack(spacing: 8) {
                                ForEach(log.goal.unit.presets, id: \.self) { n in
                                    Pill(label: "\(n)", selected: log.goal.amount == n) { log.goal.amount = n }
                                }
                            }
                        }
                    }
                    let s = log.streaks
                    HStack(spacing: 10) {
                        stat("Streak", daysText(s.current))
                        stat("Best", daysText(s.best))
                        stat("Last 7 days", "\((0..<7).reduce(0) { $0 + log.day(Calendar.current.date(byAdding: .day, value: -$1, to: Date())!).minutes }) min")
                    }
                    card {
                        Text("Reading days").font(.system(size: 15, weight: .semibold))
                        Heatmap()
                    }
                    card {
                        @Bindable var reminders = reminders
                        Text("Reminders").font(.system(size: 15, weight: .semibold))
                        Toggle(isOn: $reminders.daily) {
                            VStack(alignment: .leading, spacing: 2) {
                                Text("Daily reading").font(.system(size: 14, weight: .semibold))
                                Text("Skipped once today's goal is met").font(.system(size: 12)).foregroundStyle(Palette.muted)
                            }
                        }
                        if reminders.daily {
                            DatePicker("Time", selection: Binding(
                                get: { Calendar.current.date(bySettingHour: reminders.dailyMinutes / 60, minute: reminders.dailyMinutes % 60, second: 0, of: Date()) ?? Date() },
                                set: { let c = Calendar.current.dateComponents([.hour, .minute], from: $0); reminders.dailyMinutes = (c.hour ?? 20) * 60 + (c.minute ?? 0) }
                            ), displayedComponents: .hourAndMinute)
                            .font(.system(size: 14))
                        }
                        Toggle(isOn: $reminders.streak) {
                            VStack(alignment: .leading, spacing: 2) {
                                Text("Keep my streak").font(.system(size: 14, weight: .semibold))
                                Text("At 9:30 pm if you haven't read today").font(.system(size: 12)).foregroundStyle(Palette.muted)
                            }
                        }
                        Toggle(isOn: $reminders.kahf) {
                            VStack(alignment: .leading, spacing: 2) {
                                Text("Friday Al-Kahf").font(.system(size: 14, weight: .semibold))
                                Text("Friday at 10 am").font(.system(size: 12)).foregroundStyle(Palette.muted)
                            }
                        }
                    }
                    .tint(Palette.emerald)
                    card {
                        Text("Khatm plan").font(.system(size: 15, weight: .semibold))
                        if let k = log.khatmProgress {
                            KhatmLine(k: k)
                            HStack(spacing: 8) {
                                Pill(label: k.done ? "Khatm complete" : "Continue from page \(k.nextPage)", selected: true) {
                                    if !k.done { path.append(Route.mushaf(page: k.nextPage)) }
                                }
                                Pill(label: "End plan", selected: false) { log.stopKhatm() }
                            }
                        } else {
                            Text("Finish the whole Quran in a set number of days. Each day shows the pages left for today.")
                                .font(.system(size: 13)).foregroundStyle(Palette.muted)
                            ScrollView(.horizontal, showsIndicators: false) {
                                HStack(spacing: 8) {
                                    ForEach([7, 15, 30, 60, 90], id: \.self) { d in Pill(label: "\(d) days", selected: planDays == d) { planDays = d } }
                                }
                            }
                            Text("About \((QuranDatabase.pageCount + planDays - 1) / planDays) pages a day").font(.system(size: 12)).foregroundStyle(Palette.muted)
                            Pill(label: "Start plan", selected: true) { log.startKhatm(days: planDays) }
                        }
                    }
                }
                .padding(.horizontal, 20).padding(.bottom, 40)
            }
        }
        .toolbar(.hidden, for: .navigationBar)
    }

    private func card(@ViewBuilder _ content: () -> some View) -> some View {
        VStack(alignment: .leading, spacing: 12, content: content)
            .padding(16)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(Palette.page, in: RoundedRectangle(cornerRadius: 22))
            .overlay(RoundedRectangle(cornerRadius: 22).stroke(Palette.line))
    }

    private func stat(_ label: String, _ value: String) -> some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(label).font(.system(size: 12)).foregroundStyle(Palette.muted)
            Text(value).font(.system(size: 17, weight: .bold))
        }
        .padding(12)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(Palette.page, in: RoundedRectangle(cornerRadius: 18))
        .overlay(RoundedRectangle(cornerRadius: 18).stroke(Palette.line))
    }
}

/// Last 17 weeks, a column per week, shaded by how much of the goal each day reached.
private struct Heatmap: View {
    @Environment(ReadingLog.self) private var log
    private let weeks = 17

    var body: some View {
        var cal = Calendar(identifier: .gregorian)
        cal.firstWeekday = 2
        let today = cal.startOfDay(for: Date())
        let thisMonday = cal.dateInterval(of: .weekOfYear, for: today)?.start ?? today
        let first = cal.date(byAdding: .weekOfYear, value: -(weeks - 1), to: thisMonday)!
        return VStack(alignment: .leading, spacing: 8) {
            HStack(spacing: 3) {
                VStack(spacing: 3) {
                    ForEach(Array(["M", "", "W", "", "F", "", "S"].enumerated()), id: \.offset) { _, l in
                        Text(l).font(.system(size: 9)).foregroundStyle(Palette.muted).frame(width: 12, height: 14)
                    }
                }
                ForEach(0..<weeks, id: \.self) { w in
                    VStack(spacing: 3) {
                        ForEach(0..<7, id: \.self) { d in
                            let date = cal.date(byAdding: .day, value: w * 7 + d, to: first)!
                            RoundedRectangle(cornerRadius: 3).fill(color(date, today)).frame(height: 14)
                        }
                    }
                }
            }
            HStack(spacing: 6) {
                Text("Since \(first.formatted(.dateTime.month(.abbreviated).day()))").font(.system(size: 11)).foregroundStyle(Palette.muted)
                Spacer()
                Text("Less").font(.system(size: 11)).foregroundStyle(Palette.muted)
                ForEach([0.25, 0.5, 0.75, 1.0], id: \.self) { l in
                    RoundedRectangle(cornerRadius: 2).fill(Palette.emerald.opacity(0.25 + 0.75 * l)).frame(width: 10, height: 10)
                }
                Text("Goal met").font(.system(size: 11)).foregroundStyle(Palette.muted)
            }
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("Reading calendar for the last \(weeks) weeks")
    }

    private func color(_ date: Date, _ today: Date) -> Color {
        if date > today { return .clear }
        let d = log.day(date)
        guard d.read else { return Palette.line.opacity(0.6) }
        let level = min(1, max(0.25, Double(d.amount(log.goal.unit)) / Double(max(log.goal.amount, 1))))
        return Palette.emerald.opacity(0.25 + 0.75 * level)
    }
}

/// Counts time on a reading screen while the app is in front, in 15-second steps.
struct TrackReadingTime: ViewModifier {
    @Environment(ReadingLog.self) private var log
    @Environment(\.scenePhase) private var phase

    func body(content: Content) -> some View {
        content.task(id: phase) {
            guard phase == .active else { return }
            while !Task.isCancelled {
                try? await Task.sleep(for: .seconds(15))
                if Task.isCancelled { return }
                log.addSeconds(15)
            }
        }
    }
}

extension View {
    func trackReadingTime() -> some View { modifier(TrackReadingTime()) }
}
