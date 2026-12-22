import Foundation
import Observation
import UserNotifications

/// Daily, streak and Friday Al-Kahf reminders, scheduled on the device. iOS can't run code when a
/// reminder is due, so the next two weeks are booked ahead and today's is dropped once it no longer applies.
@Observable
final class Reminders: NSObject, UNUserNotificationCenterDelegate {
    var daily = false { didSet { changed() } }
    var dailyMinutes = 20 * 60 { didSet { changed() } }
    var streak = false { didSet { changed() } }
    var kahf = false { didSet { changed() } }
    /// Where a tapped reminder asked to go: "continue" or "kahf".
    var openRequest: String?

    @ObservationIgnored private let defaults = UserDefaults.standard
    @ObservationIgnored private var loading = true
    @ObservationIgnored private weak var log: ReadingLog?

    override init() {
        super.init()
        daily = defaults.bool(forKey: "reminder_daily")
        dailyMinutes = defaults.object(forKey: "reminder_daily_minutes") as? Int ?? 20 * 60
        streak = defaults.bool(forKey: "reminder_streak")
        kahf = defaults.bool(forKey: "reminder_kahf")
        loading = false
        UNUserNotificationCenter.current().delegate = self
    }

    func attach(_ log: ReadingLog) { self.log = log; reschedule() }

    private func changed() {
        guard !loading else { return }
        defaults.set(daily, forKey: "reminder_daily")
        defaults.set(dailyMinutes, forKey: "reminder_daily_minutes")
        defaults.set(streak, forKey: "reminder_streak")
        defaults.set(kahf, forKey: "reminder_kahf")
        if daily || streak || kahf {
            UNUserNotificationCenter.current().requestAuthorization(options: [.alert, .sound, .badge]) { _, _ in }
        }
        reschedule()
    }

    /// Books the next 14 days. Call when settings change, when the app comes to the front and when today's reading changes.
    func reschedule() {
        let center = UNUserNotificationCenter.current()
        center.removeAllPendingNotificationRequests()
        let cal = Calendar.current
        let now = Date()
        let goalMet = log?.goalMet ?? false
        let readToday = log?.today.read ?? false
        for offset in 0..<14 {
            guard let day = cal.date(byAdding: .day, value: offset, to: cal.startOfDay(for: now)) else { continue }
            if daily, !(offset == 0 && goalMet),
               let at = cal.date(bySettingHour: dailyMinutes / 60, minute: dailyMinutes % 60, second: 0, of: day), at > now {
                let goal = log.map { "\($0.goal.amount) \($0.goal.unit.rawValue.lowercased())" } ?? "a few minutes"
                add(center, id: "daily-\(offset)", at: at, title: "Time for your Quran", body: "Your goal today is \(goal).", open: "continue")
            }
            if streak, !(offset == 0 && readToday),
               let at = cal.date(bySettingHour: 21, minute: 30, second: 0, of: day), at > now {
                add(center, id: "streak-\(offset)", at: at, title: "Keep your streak going",
                    body: "A few minutes of reading tonight keeps it going.", open: "continue")
            }
        }
        if kahf {
            let content = UNMutableNotificationContent()
            content.title = "It's Friday"
            content.body = "Read Surah Al-Kahf today."
            content.userInfo = ["open": "kahf"]
            let trigger = UNCalendarNotificationTrigger(dateMatching: DateComponents(hour: 10, minute: 0, weekday: 6), repeats: true)
            center.add(UNNotificationRequest(identifier: "kahf", content: content, trigger: trigger))
        }
    }

    private func add(_ center: UNUserNotificationCenter, id: String, at: Date, title: String, body: String, open: String) {
        let content = UNMutableNotificationContent()
        content.title = title
        content.body = body
        content.sound = .default
        content.userInfo = ["open": open]
        let parts = Calendar.current.dateComponents([.year, .month, .day, .hour, .minute], from: at)
        center.add(UNNotificationRequest(identifier: id, content: content, trigger: UNCalendarNotificationTrigger(dateMatching: parts, repeats: false)))
    }

    func userNotificationCenter(_ center: UNUserNotificationCenter, didReceive response: UNNotificationResponse) async {
        let open = response.notification.request.content.userInfo["open"] as? String
        await MainActor.run { openRequest = open }
    }

    func userNotificationCenter(_ center: UNUserNotificationCenter, willPresent notification: UNNotification) async -> UNNotificationPresentationOptions {
        [.banner, .sound]
    }
}
