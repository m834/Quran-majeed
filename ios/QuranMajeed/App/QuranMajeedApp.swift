import SwiftUI

@main
struct QuranMajeedApp: App {
    @State private var quran = QuranDatabase()
    @State private var user = UserStore()
    @State private var player = RecitationPlayer()
    @State private var reading = ReadingLog()

    var body: some Scene {
        WindowGroup {
            RootView()
                .environment(user)
                .environment(player)
                .environment(reading)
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
}

struct RootView: View {
    @State private var showSplash = true
    @State private var path = NavigationPath()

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
                        }
                    }
            }
            if showSplash {
                SplashView { withAnimation(.easeOut(duration: 0.35)) { showSplash = false } }
                    .transition(.opacity)
                    .zIndex(1)
            }
        }
    }
}
