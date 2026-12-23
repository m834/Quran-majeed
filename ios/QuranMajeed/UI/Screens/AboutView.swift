import SwiftUI

/// Credits for the Quran text, fonts, page layouts, translations and audio. Several licences ask for these.
struct AboutSheet: View {
    private let credits: [(String, String)] = [
        ("Uthmani text and fonts", "King Fahd Complex for the Printing of the Holy Quran (KFGQPC); text via Quranpedia.net"),
        ("Indo-Pak text and font", "DigitalKhatt (MIT and SIL Open Font License 1.1)"),
        ("Madani, 15-line and 16-line page layouts", "Quranic Universal Library (Tarteel, Quran Foundation); 16-line edition after the Taj Company"),
        ("13-line page layout", "Open 13-line Mushaf by Mikroserv, CC BY 4.0"),
        ("English translation", "Saheeh International, via Tanzil.net"),
        ("Urdu translation", "Abul A'la Maududi, via Tanzil.net"),
        ("Recitation audio", "EveryAyah.com"),
        ("Urdu font", "Noto Nastaliq Urdu (SIL Open Font License 1.1)"),
        ("Juz, hizb and page data", "quran-meta (MIT)"),
    ]

    private var version: String {
        Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String ?? ""
    }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                VStack(alignment: .leading, spacing: 2) {
                    Text("About").font(.system(size: 18, weight: .bold))
                    Text("Version \(version)").font(.system(size: 13)).foregroundStyle(Palette.muted)
                }
                Text("No account, no ads and no tracking. Your bookmarks, notes and progress stay on this device.")
                    .font(.system(size: 14)).foregroundStyle(Palette.inkSoft)
                ForEach(credits, id: \.0) { c in
                    VStack(alignment: .leading, spacing: 2) {
                        Text(c.0).font(.system(size: 13, weight: .semibold))
                        Text(c.1).font(.system(size: 13)).foregroundStyle(Palette.muted)
                    }
                    .accessibilityElement(children: .combine)
                }
            }
            .foregroundStyle(Palette.ink)
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(20)
        }
        .background(Palette.page)
    }
}
