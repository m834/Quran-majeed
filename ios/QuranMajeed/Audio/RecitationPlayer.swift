import AVFoundation
import Observation

/// Plays a surah ayah by ayah so the reader can highlight the current ayah.
/// Each ayah can repeat `repeatEach` times, which helps memorisation.
@Observable
final class RecitationPlayer {
    private(set) var surah = 0
    private(set) var ayah = 0
    private(set) var lastAyah = 0
    private(set) var playing = false
    private(set) var buffering = false
    private(set) var error: String?
    private(set) var reciter = Reciter.all[0]
    private(set) var repeatEach = 1

    var active: Bool { surah != 0 }

    @ObservationIgnored private let player = AVQueuePlayer()
    @ObservationIgnored private var items: [(item: AVPlayerItem, ayah: Int)] = []
    @ObservationIgnored private var observers: [NSKeyValueObservation] = []
    @ObservationIgnored private var endObserver: Any?

    init() {
        observers.append(player.observe(\.currentItem, options: [.new]) { [weak self] p, _ in
            DispatchQueue.main.async { self?.syncCurrent(p.currentItem) }
        })
        observers.append(player.observe(\.timeControlStatus, options: [.new]) { [weak self] p, _ in
            DispatchQueue.main.async {
                self?.playing = p.timeControlStatus == .playing
                self?.buffering = p.timeControlStatus == .waitingToPlayAtSpecifiedRate
            }
        })
    }

    func play(surah: Int, from ayah: Int, ayahCount: Int, reciter: Reciter, repeatEach: Int? = nil) {
        try? AVAudioSession.sharedInstance().setCategory(.playback, mode: .spokenAudio)
        try? AVAudioSession.sharedInstance().setActive(true)
        let times = repeatEach ?? self.repeatEach
        self.surah = surah
        self.ayah = ayah
        self.lastAyah = ayahCount
        self.reciter = reciter
        self.repeatEach = times
        self.error = nil
        player.removeAllItems()
        items = []
        for a in ayah...ayahCount {
            for _ in 0..<times {
                let item = AVPlayerItem(url: reciter.ayahURL(surah: surah, ayah: a))
                items.append((item, a))
                player.insert(item, after: nil)
            }
        }
        player.play()
    }

    func toggle() {
        guard active else { return }
        if playing { player.pause() } else {
            if player.currentItem == nil { play(surah: surah, from: 1, ayahCount: lastAyah, reciter: reciter) } else { player.play() }
        }
    }

    func next() { jump(+1) }
    func previous() { jump(-1) }

    func setRepeat(_ times: Int) {
        repeatEach = times
        if active { play(surah: surah, from: ayah, ayahCount: lastAyah, reciter: reciter, repeatEach: times) }
    }

    func stop() {
        player.pause()
        player.removeAllItems()
        items = []
        surah = 0
        ayah = 0
        playing = false
    }

    private func jump(_ delta: Int) {
        guard active else { return }
        let target = min(max(ayah + delta, 1), lastAyah)
        play(surah: surah, from: target, ayahCount: lastAyah, reciter: reciter)
    }

    private func syncCurrent(_ item: AVPlayerItem?) {
        guard let item else {
            playing = false
            return
        }
        if let match = items.first(where: { $0.item === item }) { ayah = match.ayah }
        if item.status == .failed { error = "Could not play. Check your connection." }
    }
}
