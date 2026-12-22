import SwiftUI

/// Brand moment after the launch screen: emblem, Arabic title, then on to the hub.
struct SplashView: View {
    let onDone: () -> Void

    var body: some View {
        ZStack {
            Palette.emeraldDark.ignoresSafeArea()
            StarPattern(color: Palette.goldLight, opacity: 0.12, cell: 64).ignoresSafeArea()
            VStack(spacing: 28) {
                Canvas { ctx, size in
                    let c = CGPoint(x: size.width / 2, y: size.height / 2)
                    let gold = Color(hex: 0xE2C77E)
                    ctx.stroke(rubElHizb(c, side: size.width * 0.6, ring: false), with: .color(gold), lineWidth: 1.6)
                    let r1 = size.width * 0.48, r2 = size.width * 0.21
                    ctx.stroke(Path(ellipseIn: CGRect(x: c.x - r1, y: c.y - r1, width: r1 * 2, height: r1 * 2)), with: .color(gold.opacity(0.35)), lineWidth: 1.6)
                    ctx.stroke(Path(ellipseIn: CGRect(x: c.x - r2, y: c.y - r2, width: r2 * 2, height: r2 * 2)), with: .color(gold.opacity(0.6)), lineWidth: 1.6)
                }
                .frame(width: 168, height: 168)
                .overlay(Image(systemName: "book").font(.system(size: 30, weight: .light)).foregroundStyle(.white))
                .accessibilityLabel("Quran Majeed emblem")
                VStack(spacing: 4) {
                    Text("القرآن المجيد").font(AppFont.quran(40)).foregroundStyle(Palette.cream)
                    Text("QURAN MAJEED").font(.system(size: 22, weight: .semibold)).tracking(3).foregroundStyle(.white)
                }
            }
        }
        .contentShape(Rectangle())
        .onTapGesture(perform: onDone)
        .task {
            try? await Task.sleep(for: .milliseconds(1200))
            onDone()
        }
    }
}

/// The app's front door: Quran Majeed first, other sections as they arrive.
struct HubView: View {
    @Binding var path: NavigationPath
    @Environment(UserStore.self) private var user
    @Environment(\.quran) private var quran
    @State private var showAppearance = false

    private let tiles: [(String, String, Bool)] = [
        ("Prayer times", "clock", false), ("Qibla", "safari", true), ("Tasbih", "circle.hexagongrid", true),
        ("Zakat", "creditcard", false), ("Duas", "heart", false), ("99 Names", "star", true),
    ]

    var body: some View {
        ZStack(alignment: .top) {
            Palette.paper.ignoresSafeArea()
            StarPattern().frame(height: 380).ignoresSafeArea(edges: .top)
            ScrollView {
                VStack(alignment: .leading, spacing: 20) {
                    HStack {
                        VStack(alignment: .leading, spacing: 2) {
                            Text("Assalamu alaikum").font(.system(size: 13, weight: .medium)).foregroundStyle(Palette.muted)
                            ScreenTitle(text: "Quran Majeed")
                        }
                        Spacer()
                        Button { showAppearance = true } label: {
                            Image(systemName: "paintpalette").font(.system(size: 18)).foregroundStyle(Palette.emerald)
                                .frame(width: 44, height: 44)
                                .background(Palette.page, in: Circle()).overlay(Circle().stroke(Palette.line))
                        }
                        .buttonStyle(.plain)
                        .accessibilityLabel("Appearance")
                        Image(systemName: "person").font(.system(size: 18)).foregroundStyle(Palette.ink)
                            .frame(width: 44, height: 44)
                            .background(Palette.page, in: Circle()).overlay(Circle().stroke(Palette.line))
                            .accessibilityLabel("Profile")
                    }
                    quranCard
                    TodayCard { path.append(Route.progress) }
                    HStack(alignment: .firstTextBaseline) {
                        Text("More for your day").font(.system(size: 17, weight: .bold))
                        Spacer()
                        Text("Coming in later updates").font(.system(size: 12)).foregroundStyle(Palette.muted)
                    }
                    LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 10), count: 3), spacing: 10) {
                        ForEach(tiles, id: \.0) { t in
                            VStack(spacing: 10) {
                                Image(systemName: t.1).font(.system(size: 20))
                                    .foregroundStyle(t.2 ? Color(hex: 0x7A5A14) : Palette.emerald)
                                    .frame(width: 48, height: 48)
                                    .background(t.2 ? Color(hex: 0xF3E7C9) : Palette.emeraldTint, in: RoundedRectangle(cornerRadius: 16))
                                Text(t.0).font(.system(size: 13, weight: .semibold)).multilineTextAlignment(.center)
                                Text("Soon").font(.system(size: 11, weight: .semibold)).foregroundStyle(Color(hex: 0x57534A))
                                    .padding(.horizontal, 8).padding(.vertical, 3).background(Palette.sand, in: RoundedRectangle(cornerRadius: 8))
                            }
                            .frame(maxWidth: .infinity)
                            .padding(.top, 16).padding(.bottom, 14)
                            .background(Palette.page, in: RoundedRectangle(cornerRadius: 20))
                            .overlay(RoundedRectangle(cornerRadius: 20).stroke(Palette.line))
                        }
                    }
                }
                .padding(.horizontal, 20).padding(.top, 16).padding(.bottom, 40)
            }
        }
        .toolbar(.hidden, for: .navigationBar)
        .sheet(isPresented: $showAppearance) { AppearanceSheet().presentationDetents([.medium]) }
    }

    private var quranCard: some View {
        Button { path.append(Route.quran) } label: {
            ZStack(alignment: .topLeading) {
                Palette.emerald
                CardOrnament()
                VStack(alignment: .leading, spacing: 18) {
                    VStack(alignment: .leading, spacing: 2) {
                        Text("القرآن المجيد").font(AppFont.quran(30)).foregroundStyle(Palette.cream)
                        Text("Quran Majeed").font(.system(size: 26, weight: .bold)).foregroundStyle(.white)
                        Text("Read, listen and understand").font(.system(size: 14)).foregroundStyle(Palette.emeraldOnDark)
                    }
                    if let last = user.lastRead {
                        Button {
                            path.append(Route.quran)
                            path.append(Route.surah(last.surah, ayah: last.ayah))
                        } label: {
                            HStack {
                                VStack(alignment: .leading, spacing: 2) {
                                    Text("Continue").font(.system(size: 12)).foregroundStyle(Palette.emeraldOnDark)
                                    Text("\(quran.surah(last.surah).nameEn) · Ayah \(last.ayah)")
                                        .font(.system(size: 15, weight: .semibold)).foregroundStyle(.white)
                                }
                                Spacer()
                                Image(systemName: "arrow.right").font(.system(size: 15, weight: .bold)).foregroundStyle(Palette.emeraldDark)
                                    .frame(width: 40, height: 40).background(Palette.cream, in: Circle())
                            }
                            .padding(.horizontal, 14).padding(.vertical, 12)
                            .background(Color.white.opacity(0.12), in: RoundedRectangle(cornerRadius: 16))
                            .overlay(RoundedRectangle(cornerRadius: 16).stroke(Color.white.opacity(0.18)))
                        }
                        .buttonStyle(.plain)
                    } else {
                        Label("Start reading", systemImage: "arrow.right").font(.system(size: 14, weight: .semibold))
                            .foregroundStyle(.white).labelStyle(TrailingIconLabel())
                    }
                }
                .padding(22)
            }
            .frame(minHeight: 210)
            .clipShape(RoundedRectangle(cornerRadius: 26))
            .shadow(color: Palette.emerald.opacity(0.3), radius: 16, y: 14)
        }
        .buttonStyle(.plain)
        .accessibilityLabel("Open Quran Majeed")
    }
}

struct TrailingIconLabel: LabelStyle {
    func makeBody(configuration: Configuration) -> some View {
        HStack(spacing: 8) { configuration.title; configuration.icon }
    }
}
