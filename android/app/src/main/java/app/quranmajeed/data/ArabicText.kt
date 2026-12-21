package app.quranmajeed.data

/**
 * Search normalisation. Must match plain_arabic() in data/tools/build_db.py,
 * and ArabicText.swift on iOS.
 */
object ArabicText {
    private val marks = Regex("[\u0610-\u061A\u064B-\u065F\u0670\u06D6-\u06ED\u0640]")
    private val letters = mapOf(
        '\u0671' to '\u0627', '\u0623' to '\u0627', '\u0625' to '\u0627', '\u0622' to '\u0627',
        '\u0649' to '\u064A', '\u0629' to '\u0647', '\u06CC' to '\u064A', '\u06C1' to '\u0647',
    )

    fun normalize(text: String): String {
        val stripped = marks.replace(text, "")
        val sb = StringBuilder(stripped.length)
        for (ch in stripped) sb.append(letters[ch] ?: ch)
        return sb.toString().replace(Regex("\\s+"), " ").trim()
    }

    private val easternDigits = charArrayOf('٠', '١', '٢', '٣', '٤', '٥', '٦', '٧', '٨', '٩')

    /** 12 -> "١٢", for ayah end markers. */
    fun arabicNumber(n: Int): String = n.toString().map { easternDigits[it - '0'] }.joinToString("")
}
