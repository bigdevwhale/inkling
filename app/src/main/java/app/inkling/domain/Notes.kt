package app.inkling.domain

import app.inkling.data.Note

/** The notebook's own rules: searching it and turning a leaf into a spell. */
object Notes {
    // ё and е are the same letter for a search; the length stays, so places found fit the text itself
    private fun plain(s: String) = String(CharArray(s.length) { i -> s[i].lowercaseChar().let { if (it == 'ё') 'е' else it } })
    private fun words(query: String) = plain(query).split(' ', '\n').filter { it.isNotEmpty() }

    /** Every word of [query] is somewhere in the topic or the notes. */
    fun found(n: Note, query: String): Boolean { val t = plain(n.title + "\n" + n.text); return words(query).all { it in t } }

    /** Where the words of [query] stand in [text]. */
    fun hits(text: String, query: String): List<IntRange> {
        val t = plain(text)
        return words(query).flatMap { w -> generateSequence(t.indexOf(w).takeIf { it >= 0 }) { i -> t.indexOf(w, i + w.length).takeIf { it >= 0 } }.map { it until it + w.length }.toList() }
    }

    /** What the sphinx would ask about this leaf: the topic (or the first line) and the gist; null when there are only photos. */
    fun spell(n: Note): Pair<String, String>? {
        val text = n.text.trim()
        if (n.title.isNotBlank()) return n.title.trim() to text
        if (text.isEmpty()) return null
        val first = text.lineSequence().first().trim()
        return if (first.length <= 80) first to text.substring(text.lineSequence().first().length).trim() else first.take(79).trimEnd() + "…" to text
    }
}
