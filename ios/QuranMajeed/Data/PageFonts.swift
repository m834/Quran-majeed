import CoreText
import Foundation
import SwiftUI

enum PageFontKind: String {
    case plain = "v2"
    case tajweed = "v4"

    var remotePath: String { self == .plain ? "v2/ttf" : "v4/colrv1/ttf" }
}

/// The King Fahd Complex page fonts of the Madani mushaf (QPC V2, and V4 with tajweed colours).
/// Each of the 604 pages has its own font whose glyphs are the words of that page, so the page
/// prints exactly as the mushaf does. Fonts come from the Quran Foundation the first time a page
/// is opened (25 to 300 KB each) and stay on the device.
actor PageFonts {
    static let shared = PageFonts()

    /// Quran Foundation hosts the page fonts of Quran.com; the second host is its public source repository.
    private static let hosts = [
        "https://quran.com/fonts/quran/hafs",
        "https://raw.githubusercontent.com/quran/quran.com-frontend-next/production/public/fonts/quran/hafs",
    ]

    private var descriptors: [String: CTFontDescriptor] = [:]
    private var inFlight: [String: Task<CTFontDescriptor?, Never>] = [:]

    private static let folder: URL = {
        let dir = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask)[0].appendingPathComponent("qcf")
        try? FileManager.default.createDirectory(at: dir, withIntermediateDirectories: true)
        return dir
    }()

    static func file(_ kind: PageFontKind, _ page: Int) -> URL {
        folder.appendingPathComponent("\(kind.rawValue)/p\(page).ttf")
    }

    /// The font of `page`, downloading it first if needed; nil when offline.
    func descriptor(_ kind: PageFontKind, page: Int) async -> CTFontDescriptor? {
        let key = "\(kind.rawValue)/\(page)"
        if let d = descriptors[key] { return d }
        if let t = inFlight[key] { return await t.value }
        let task = Task<CTFontDescriptor?, Never> {
            guard let data = await Self.load(kind, page),
                  let list = CTFontManagerCreateFontDescriptorsFromData(data as CFData) as? [CTFontDescriptor] else { return nil }
            return list.first
        }
        inFlight[key] = task
        let d = await task.value
        inFlight[key] = nil
        if let d { descriptors[key] = d }
        return d
    }

    /// Fetches the pages around `page` so swiping does not wait.
    func prefetch(_ kind: PageFontKind, around page: Int) async {
        for p in [page + 1, page - 1, page + 2] where (1...QuranDatabase.pageCount).contains(p) {
            _ = await Self.load(kind, p)
        }
    }

    private static func load(_ kind: PageFontKind, _ page: Int) async -> Data? {
        let target = file(kind, page)
        if let data = try? Data(contentsOf: target) { return data }
        try? FileManager.default.createDirectory(at: target.deletingLastPathComponent(), withIntermediateDirectories: true)
        for host in hosts {
            guard let url = URL(string: "\(host)/\(kind.remotePath)/p\(page).ttf"),
                  let (data, response) = try? await URLSession.shared.data(from: url),
                  (response as? HTTPURLResponse)?.statusCode == 200,
                  data.prefix(4) == Data([0, 1, 0, 0]) // TrueType, not an error page
            else { continue }
            try? data.write(to: target, options: .atomic)
            return data
        }
        return nil
    }
}

extension CTFontDescriptor {
    func font(size: CGFloat) -> Font { Font(CTFontCreateWithFontDescriptor(self, size, nil)) }
}
