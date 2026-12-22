package app.quranmajeed.data

import android.content.Context
import android.util.LruCache
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * The King Fahd Complex page fonts of the Madani mushaf (QPC V2, and V4 with tajweed colours).
 * Each of the 604 pages has its own font whose glyphs are the words of that page, so the
 * page prints exactly as the mushaf does. Fonts are fetched from the Quran Foundation the first
 * time a page is opened (25 to 300 KB each) and kept on the device.
 */
class PageFonts(private val context: Context) {

    enum class Kind(val path: String, val folder: String) {
        Plain("v2/ttf", "v2"),
        Tajweed("v4/colrv1/ttf", "v4"),
    }

    private val families = LruCache<String, FontFamily>(24)
    private val locks = HashMap<String, Mutex>()

    fun file(kind: Kind, page: Int) = File(context.filesDir, "qcf/${kind.folder}/p$page.ttf")

    fun isDownloaded(kind: Kind, page: Int) = file(kind, page).exists()

    /** The font of [page], downloading it first if needed; null when offline. */
    suspend fun family(kind: Kind, page: Int): FontFamily? {
        val key = "${kind.folder}/$page"
        families.get(key)?.let { return it }
        val f = download(kind, page) ?: return null
        return FontFamily(Font(f)).also { families.put(key, it) }
    }

    /** Fetches the fonts of the pages around [page] so swiping does not wait. */
    suspend fun prefetch(kind: Kind, page: Int) {
        for (p in listOf(page + 1, page - 1, page + 2)) if (p in 1..QuranRepository.PAGE_COUNT) download(kind, p)
    }

    private suspend fun download(kind: Kind, page: Int): File? {
        val target = file(kind, page)
        if (target.exists()) return target
        val lock = synchronized(locks) { locks.getOrPut("${kind.folder}/$page") { Mutex() } }
        return lock.withLock {
            if (target.exists()) return@withLock target
            withContext(Dispatchers.IO) {
                target.parentFile?.mkdirs()
                for (base in HOSTS) {
                    val ok = runCatching {
                        val conn = URL("$base/${kind.path}/p$page.ttf").openConnection() as HttpURLConnection
                        conn.connectTimeout = 10_000
                        conn.readTimeout = 20_000
                        try {
                            if (conn.responseCode != 200) return@runCatching false
                            val tmp = File(target.path + ".part")
                            conn.inputStream.use { input -> tmp.outputStream().use { input.copyTo(it) } }
                            // A font starts with the TrueType version tag; anything else is an error page.
                            val head = ByteArray(4).also { b -> tmp.inputStream().use { it.read(b) } }
                            if (!head.contentEquals(byteArrayOf(0, 1, 0, 0))) { tmp.delete(); return@runCatching false }
                            tmp.renameTo(target)
                        } finally {
                            conn.disconnect()
                        }
                    }.getOrDefault(false)
                    if (ok) return@withContext target
                }
                null
            }
        }
    }

    companion object {
        /** Quran Foundation hosts the page fonts of Quran.com; the second host is its public source repository. */
        val HOSTS = listOf(
            "https://quran.com/fonts/quran/hafs",
            "https://raw.githubusercontent.com/quran/quran.com-frontend-next/production/public/fonts/quran/hafs",
        )
    }
}

val QuranScript.pageFontKind: PageFonts.Kind?
    get() = when (this) {
        QuranScript.Mushaf -> PageFonts.Kind.Plain
        QuranScript.Tajweed -> PageFonts.Kind.Tajweed
        else -> null
    }
