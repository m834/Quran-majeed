package app.quranmajeed

import app.quranmajeed.data.ReadingLog

import android.app.Application
import app.quranmajeed.audio.RecitationPlayer
import app.quranmajeed.data.PageFonts
import app.quranmajeed.data.QuranRepository
import app.quranmajeed.data.UserStore

/** Holds the app-wide singletons. Small enough that a DI framework would only add size. */
class QuranApp : Application() {
    val quran by lazy { QuranRepository(this) }
    val user by lazy { UserStore(this) }
    val reading by lazy { ReadingLog(this) }
    val hifz by lazy { app.quranmajeed.data.HifzStore(this, quran) }
    val reminders by lazy { app.quranmajeed.reminders.Reminders(this) }
    val player by lazy { RecitationPlayer(this) }
    val pageFonts by lazy { PageFonts(this) }

    override fun onCreate() {
        super.onCreate()
        // Alarms are cleared when the app is updated or force-stopped; book them again.
        reminders.scheduleAll()
    }
}
