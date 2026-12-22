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
    /// Hifz: the passage starts again when it ends.
    private(set) var loop = false
    private(set) var firstAyah = 1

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
        playRange(surah: surah, from: ayah, to: ayahCount, reciter: reciter, repeatEach: repeatEach ?? self.repeatEach, loop: false)
    }

    /// Plays ayahs `from`...`to`, each `repeatEach` times; with `loop`, starts the passage again at the end.
    func playRange(surah: Int, from ayah: Int, to ayahCount: Int, reciter: Reciter, repeatEach: Int, loop: Bool) {
        self.loop = loop
        self.firstAyah = loop ? ayah : 1
        try? AVAudioSession.sharedInstance().setCategory(.playback, mode: .spokenAudio)
        try? AVAudioSession.sharedInstance().setActive(true)
        let times = repeatEach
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
        if active { playRange(surah: surah, from: loop ? firstAyah : ayah, to: lastAyah, reciter: reciter, repeatEach: times, loop: loop) }
    }

    func stop() {
        player.pause()
        player.removeAllItems()
        items = []
        surah = 0
        ayah = 0
        playing = false
        loop = false
    }

    private func jump(_ delta: Int) {
        guard active else { return }
        let target = min(max(ayah + delta, firstAyah), lastAyah)
        let start = firstAyah
        playRange(surah: surah, from: target, to: lastAyah, reciter: reciter, repeatEach: repeatEach, loop: loop)
        firstAyah = start
    }

    private func syncCurrent(_ item: AVPlayerItem?) {
        guard let item else {
            if loop && active {
                playRange(surah: surah, from: firstAyah, to: lastAyah, reciter: reciter, repeatEach: repeatEach, loop: true)
            } else {
                playing = false
            }
            return
        }
        if let match = items.first(where: { $0.item === item }) { ayah = match.ayah }
        if item.status == .failed { error = "Could not play. Check your connection." }
    }
}
