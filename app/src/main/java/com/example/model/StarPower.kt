package com.example.model

/** Isi star power per rangkaian bintang yang tuntas: tiga rangkaian = penuh. */
const val STAR_PHRASE_GAIN = 0.34f
private const val PHRASE_LENGTH = 8

/** Tandai rangkaian not bintang, tersebar rata sepanjang lagu (kira-kira enam rangkaian). */
fun markStarPhrases(notes: List<ChartNote>): List<ChartNote> {
    val playable = notes.filter { it.type != NoteType.DARK }.sortedBy { it.timeMs }
    val period = maxOf(24, playable.size / 6)
    val phraseById = HashMap<Int, Int>()
    var start = period / 3
    var phrase = 1
    while (start + PHRASE_LENGTH <= playable.size) {
        var end = start + PHRASE_LENGTH
        // Chord jangan terpotong
        while (end < playable.size && playable[end].timeMs == playable[end - 1].timeMs) end++
        for (i in start until end) phraseById[playable[i].id] = phrase
        phrase++
        start += period
    }
    return notes.map { it.copy(starPhrase = phraseById[it.id] ?: 0) }
}

/**
 * Panggil setelah status not diperbarui. Meleset menghanguskan rangkaiannya.
 * Mengembalikan true kalau rangkaian baru saja tuntas.
 */
fun settleStarPhrase(notes: MutableList<ChartNote>, phrase: Int, hit: Boolean): Boolean {
    if (phrase == 0 || notes.none { it.starPhrase == phrase }) return false
    val unfinished = notes.any {
        it.starPhrase == phrase && (it.hitState == HitState.PENDING || it.hitState == HitState.HOLDING)
    }
    if (hit && unfinished) return false
    for (i in notes.indices) {
        if (notes[i].starPhrase == phrase) notes[i] = notes[i].copy(starPhrase = 0)
    }
    return hit
}
