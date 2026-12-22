package app.quranmajeed

import android.app.Application
import app.quranmajeed.audio.RecitationPlayer
import app.quranmajeed.data.PageFonts
import app.quranmajeed.data.QuranRepository
import app.quranmajeed.data.UserStore

/** Holds the app-wide singletons. Small enough that a DI framework would only add size. */
class QuranApp : Application() {
    val quran by lazy { QuranRepository(this) }
    val user by lazy { UserStore(this) }
    val player by lazy { RecitationPlayer(this) }
    val pageFonts by lazy { PageFonts(this) }
}
