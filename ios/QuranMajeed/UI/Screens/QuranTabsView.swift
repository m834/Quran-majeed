import SwiftUI

/// The Quran section: four tabs under one floating glass bar.
struct QuranTabsView: View {
    @Binding var path: NavigationPath
    @State private var tab = 0

    private let tabs: [(label: String, icon: String, iconOn: String)] = [
        ("Home", "house", "house.fill"), ("Quran", "book.closed", "book.closed.fill"),
        ("Search", "magnifyingglass", "magnifyingglass"), ("Saved", "bookmark", "bookmark.fill"),
    ]

    var body: some View {
        ZStack(alignment: .bottom) {
            Palette.paper.ignoresSafeArea()
            Group {
                switch tab {
                case 0: QuranHomeView(path: $path, seeAll: { tab = 1 })
                case 1: IndexView(path: $path)
                case 2: SearchView(path: $path)
                default: SavedView(path: $path)
                }
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity)

            HStack(spacing: 4) {
                ForEach(tabs.indices, id: \.self) { i in
                    let on = i == tab
                    Button { tab = i } label: {
                        VStack(spacing: 3) {
                            Image(systemName: on ? tabs[i].iconOn : tabs[i].icon).font(.system(size: 19))
                            Text(tabs[i].label).font(.system(size: 11, weight: .semibold))
                        }
                        .foregroundStyle(on ? Palette.emerald : Color(hex: 0x57534A))
                        .frame(maxWidth: .infinity, maxHeight: .infinity)
                        .background(on ? Palette.emerald.opacity(0.13) : .clear, in: Capsule())
                        .contentShape(Capsule())
                    }
                    .buttonStyle(.plain)
                    .accessibilityAddTraits(on ? [.isSelected, .isButton] : .isButton)
                }
            }
            .padding(6)
            .frame(height: 68)
            .glass(in: Capsule(), tint: Palette.page.opacity(0.35))
            .padding(.horizontal, 16)
            .padding(.bottom, 8)
        }
        .toolbar(.hidden, for: .navigationBar)
    }
}

struct QuranHomeView: View {
    @Binding var path: NavigationPath
    let seeAll: () -> Void
    @Environment(UserStore.self) private var user
    @Environment(\.quran) private var quran
    @Environment(\.dismiss) private var dismiss

    /// Surahs people open most often outside their reading order.
    private let quick = [36, 67, 56, 55]

    var body: some View {
        ZStack(alignment: .top) {
            StarPattern().frame(height: 380).ignoresSafeArea(edges: .top)
            ScrollView {
                LazyVStack(alignment: .leading, spacing: 0) {
                    Button { dismiss() } label: {
                        Label("All sections", systemImage: "chevron.left").font(.system(size: 14, weight: .semibold))
                            .foregroundStyle(Palette.emerald).padding(.vertical, 4)
                    }
                    .buttonStyle(.plain)
                    ScreenTitle(text: "Quran Majeed")
                    continueCard.padding(.top, 22)
                    TodayCard { path.append(Route.progress) }.padding(.top, 14)
                    HifzCard { path.append(Route.hifz) }.padding(.top, 14)
                    HStack(spacing: 10) {
                        ForEach(quick, id: \.self) { id in
                            let s = quran.surah(id)
                            Button { path.append(Route.surah(id, ayah: 1)) } label: {
                                VStack(spacing: 6) {
                                    Text(s.nameAr).font(AppFont.quran(20)).foregroundStyle(Palette.emerald).lineLimit(1)
                                    Text(s.nameEn).font(.system(size: 12, weight: .semibold)).foregroundStyle(Palette.ink).lineLimit(1)
                                        .minimumScaleFactor(0.8)
                                }
                                .frame(maxWidth: .infinity).padding(.vertical, 14).padding(.horizontal, 4)
                                .background(Palette.page, in: RoundedRectangle(cornerRadius: 16))
                                .overlay(RoundedRectangle(cornerRadius: 16).stroke(Palette.line))
                            }
                            .buttonStyle(.plain)
                        }
                    }
                    .padding(.top, 22)
                    HStack {
                        Text("Surahs").font(.system(size: 17, weight: .bold))
                        Spacer()
                        Button("See all 114", action: seeAll).font(.system(size: 14, weight: .semibold)).foregroundStyle(Palette.emerald)
                    }
                    .padding(.top, 22).padding(.bottom, 4)
                    ForEach(quran.surahs.prefix(10)) { s in
                        Button { path.append(Route.surah(s.id, ayah: 1)) } label: { SurahRow(surah: s) }.buttonStyle(.plain)
                    }
                }
                .padding(.horizontal, 20).padding(.top, 16).padding(.bottom, tabBarClearance)
            }
        }
    }

    private var continueCard: some View {
        let last = user.lastRead
        let s = quran.surah(last?.surah ?? 1)
        let ayah = last?.ayah ?? 1
        return Button { path.append(Route.surah(s.id, ayah: ayah)) } label: {
            ZStack(alignment: .topLeading) {
                Palette.emerald
                CardOrnament()
                VStack(alignment: .leading, spacing: 14) {
                    Text(last == nil ? "START READING" : "CONTINUE READING").font(.system(size: 12, weight: .semibold)).tracking(0.8)
                        .foregroundStyle(Palette.emeraldOnDark)
                    HStack(alignment: .bottom) {
                        VStack(alignment: .leading, spacing: 2) {
                            Text(s.nameEn).font(.system(size: 22, weight: .bold)).foregroundStyle(.white)
                            Text("Ayah \(ayah) of \(s.ayahCount)").font(.system(size: 14)).foregroundStyle(Palette.emeraldOnDark)
                        }
                        Spacer()
                        Text(s.nameAr).font(AppFont.quran(30)).foregroundStyle(Palette.cream)
                    }
                    GeometryReader { g in
                        ZStack(alignment: .leading) {
                            Capsule().fill(Color.white.opacity(0.22))
                            Capsule().fill(Palette.cream).frame(width: g.size.width * CGFloat(ayah) / CGFloat(s.ayahCount))
                        }
                    }
                    .frame(height: 4)
                    Label(last == nil ? "Open" : "Resume", systemImage: "arrow.right").labelStyle(TrailingIconLabel())
                        .font(.system(size: 14, weight: .semibold)).foregroundStyle(.white)
                }
                .padding(20)
            }
            .clipShape(RoundedRectangle(cornerRadius: 22))
            .shadow(color: Palette.emerald.opacity(0.28), radius: 14, y: 12)
        }
        .buttonStyle(.plain)
    }
}
