import SwiftUI

@main
struct QuranMajeedApp: App {
    @State private var quran = QuranDatabase()
    @State private var user = UserStore()
    @State private var player = RecitationPlayer()
    @State private var reading = ReadingLog()
    @State private var reminders = Reminders()
    @State private var hifz = HifzStore()

    var body: some Scene {
        WindowGroup {
            RootView()
                .environment(user)
                .environment(player)
                .environment(reading)
                .environment(reminders)
                .environment(hifz)
                .environment(\.quran, quran)
                .tint(Palette.emerald)
        }
    }
}

private struct QuranKey: EnvironmentKey {
    static let defaultValue: QuranDatabase? = nil
}

extension EnvironmentValues {
    var quranDB: QuranDatabase? {
        get { self[QuranKey.self] }
        set { self[QuranKey.self] = newValue }
    }

    /// The bundled Quran database. Set once at the app root.
    var quran: QuranDatabase {
        get { quranDB! }
        set { quranDB = newValue }
    }
}

/// Where the app can go.
enum Route: Hashable {
    case quran
    case surah(Int, ayah: Int)
    case mushaf(page: Int)
    case progress
    case hifz
    case hifzTest
    case hifzSession(HifzPart, surah: Int, from: Int, to: Int)
}

struct RootView: View {
    @State private var showSplash = true
    @State private var path = NavigationPath()
    @Environment(UserStore.self) private var user
    @Environment(ReadingLog.self) private var reading
    @Environment(Reminders.self) private var reminders
    @Environment(\.scenePhase) private var phase

    var body: some View {
        ZStack {
            NavigationStack(path: $path) {
                HubView(path: $path)
                    .navigationDestination(for: Route.self) { route in
                        switch route {
                        case .quran: QuranTabsView(path: $path)
                        case let .surah(s, a): SurahReaderView(surahId: s, startAyah: a, path: $path)
                        case let .mushaf(p): MushafView(startPage: p, path: $path)
                        case .progress: ProgressScreen(path: $path)
                        case .hifz: HifzView(path: $path)
                        case .hifzTest: QuizView()
                        case let .hifzSession(part, s, f, t): HifzSessionView(part: part, surah: s, fromAyah: f, toAyah: t)
                        }
                    }
            }
            if showSplash && reminders.openRequest == nil {
                SplashView { withAnimation(.easeOut(duration: 0.35)) { showSplash = false } }
                    .transition(.opacity)
                    .zIndex(1)
            }
        }
        .onAppear { reminders.attach(reading) }
        .onChange(of: phase) { _, p in if p == .active { reminders.reschedule() } }
        .onChange(of: reading.goalMet) { _, _ in reminders.reschedule() }
        .onChange(of: reading.today.read) { _, _ in reminders.reschedule() }
        .onChange(of: reminders.openRequest) { _, open in
            // A tapped reminder: open the reading it points to.
            guard let open else { return }
            showSplash = false
            let target = open == "kahf" ? (18, 1) : (user.lastRead.map { ($0.surah, $0.ayah) } ?? (1, 1))
            path = NavigationPath()
            path.append(Route.quran)
            path.append(Route.surah(target.0, ayah: target.1))
            reminders.openRequest = nil
        }
    }
}
