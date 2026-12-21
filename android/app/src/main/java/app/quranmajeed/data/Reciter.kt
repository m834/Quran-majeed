package app.quranmajeed.data

/**
 * Reciters and where their per-ayah recordings stream from.
 *
 * Development source: everyayah.com per-ayah MP3s. Before store release this moves to the
 * Quran Foundation audio API (see project notes on licensing); only [ayahUrl] changes.
 */
data class Reciter(val id: String, val name: String, private val folder: String) {
    fun ayahUrl(surah: Int, ayah: Int): String =
        "https://everyayah.com/data/$folder/%03d%03d.mp3".format(surah, ayah)

    companion object {
        val ALL = listOf(
            Reciter("alafasy", "Mishary Rashid Alafasy", "Alafasy_128kbps"),
            Reciter("husary", "Mahmoud Khalil Al-Husary", "Husary_128kbps"),
            Reciter("abdulbasit", "Abdul Basit (Murattal)", "Abdul_Basit_Murattal_192kbps"),
            Reciter("sudais", "Abdur-Rahman As-Sudais", "Abdurrahmaan_As-Sudais_192kbps"),
        )

        fun byId(id: String?): Reciter = ALL.firstOrNull { it.id == id } ?: ALL.first()
    }
}
