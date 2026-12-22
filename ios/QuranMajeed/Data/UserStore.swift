import Foundation
import Observation

/// The reader's own data: bookmarks, notes, last-read position and settings.
/// Stored on the device as JSON for now; account sync comes with the backend.
@Observable
final class UserStore {
    static let folders = ["Daily", "Memorise", "Reflect"]

    private(set) var bookmarks: [Bookmark] = []
    private(set) var notes: [Note] = []
    private(set) var lastRead: LastRead?
    var settings = ReaderSettings() {
        didSet {
            if settings.accent != oldValue.accent { AppTheme.shared.accent = AccentColors.of(settings.accent) }
            save()
        }
    }

    private struct Snapshot: Codable {
        var bookmarks: [Bookmark]
        var notes: [Note]
        var lastRead: LastRead?
        var settings: ReaderSettings
    }

    @ObservationIgnored private let url: URL = {
        let dir = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask)[0]
        try? FileManager.default.createDirectory(at: dir, withIntermediateDirectories: true)
        return dir.appendingPathComponent("user.json")
    }()

    init() {
        if let data = try? Data(contentsOf: url), let snap = try? JSONDecoder().decode(Snapshot.self, from: data) {
            bookmarks = snap.bookmarks
            notes = snap.notes
            lastRead = snap.lastRead
            settings = snap.settings
        }
        AppTheme.shared.accent = AccentColors.of(settings.accent)
    }

    var reciter: Reciter { Reciter.byId(settings.reciterId) }

    func isBookmarked(_ surah: Int, _ ayah: Int) -> Bool { bookmarks.contains { $0.surah == surah && $0.ayah == ayah } }

    func toggleBookmark(_ surah: Int, _ ayah: Int, folder: String = UserStore.folders[0]) {
        if isBookmarked(surah, ayah) {
            bookmarks.removeAll { $0.surah == surah && $0.ayah == ayah }
        } else {
            bookmarks.insert(Bookmark(surah: surah, ayah: ayah, folder: folder, createdAt: .now), at: 0)
        }
        save()
    }

    func note(_ surah: Int, _ ayah: Int) -> Note? { notes.first { $0.surah == surah && $0.ayah == ayah } }

    func saveNote(_ surah: Int, _ ayah: Int, text: String) {
        notes.removeAll { $0.surah == surah && $0.ayah == ayah }
        let trimmed = text.trimmingCharacters(in: .whitespacesAndNewlines)
        if !trimmed.isEmpty { notes.insert(Note(surah: surah, ayah: ayah, text: trimmed, updatedAt: .now), at: 0) }
        save()
    }

    func setLastRead(_ value: LastRead) {
        guard value != lastRead else { return }
        lastRead = value
        save()
    }

    private func save() {
        let snap = Snapshot(bookmarks: bookmarks, notes: notes, lastRead: lastRead, settings: settings)
        if let data = try? JSONEncoder().encode(snap) { try? data.write(to: url, options: .atomic) }
    }
}
