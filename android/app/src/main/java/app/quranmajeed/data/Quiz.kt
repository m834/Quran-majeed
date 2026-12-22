package app.quranmajeed.data

import kotlin.random.Random

/** One self-test question. The reader answers from memory; nothing is recorded or sent. */
sealed interface Question {
    /** Recite the rest of the ayah from its first words, then reveal and say how it went. */
    data class Continue(val ayah: Ayah, val hintWords: Int) : Question

    /** Pick the ayah that follows. */
    data class WhatNext(val ayah: Ayah, val options: List<Ayah>, val answer: Ayah) : Question

    /** Put consecutive ayahs back in order. */
    data class Order(val shuffled: List<Ayah>, val correct: List<Ayah>) : Question

    /** Name the surah an ayah is from. */
    data class WhichSurah(val ayah: Ayah, val options: List<Int>, val answer: Int) : Question
}

object QuizMaker {
    /**
     * Builds [count] questions from [pool] (the ayahs being tested), using [surahAyahs] to find
     * neighbours. Mixes the four kinds, skipping a kind when the pool can't support it.
     */
    fun make(pool: List<Ayah>, surahAyahs: Map<Int, List<Ayah>>, count: Int = 10, random: Random = Random.Default): List<Question> {
        if (pool.isEmpty()) return emptyList()
        val surahs = pool.map { it.surah }.distinct()
        val out = mutableListOf<Question>()
        var guard = 0
        while (out.size < count && guard++ < count * 20) {
            val a = pool.random(random)
            val all = surahAyahs[a.surah].orEmpty()
            val q: Question? = when (out.size % 4) {
                0 -> Continue(a, hintWords = 3)
                1 -> all.firstOrNull { it.ayah == a.ayah + 1 }?.let { next ->
                    val others = all.filter { it.ayah != a.ayah && it.ayah != next.ayah }.shuffled(random).take(2)
                    if (others.size < 2) null else Question.WhatNext(a, (others + next).shuffled(random), next)
                }
                2 -> {
                    val start = (a.ayah - 1).coerceAtMost(all.size - 4)
                    if (all.size < 4 || start < 0) null else {
                        val run = all.subList(start, start + 4)
                        var shuffled = run.shuffled(random)
                        while (shuffled == run) shuffled = run.shuffled(random)
                        Question.Order(shuffled, run)
                    }
                }
                else -> {
                    val wrong = (surahs.filter { it != a.surah }.shuffled(random) + (1..114).filter { it != a.surah }.shuffled(random))
                        .distinct().take(3)
                    Question.WhichSurah(a, (wrong + a.surah).shuffled(random), a.surah)
                }
            }
            if (q != null && out.none { it == q }) out += q
        }
        return out
    }

    private fun Continue(a: Ayah, hintWords: Int) = Question.Continue(a, hintWords)
}
