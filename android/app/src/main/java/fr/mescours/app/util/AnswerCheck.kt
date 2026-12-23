package fr.mescours.app.util

import java.text.Normalizer

/** Correction tolérante des réponses tapées (texte à trous) : accents, casse, articles, petite faute. */
object AnswerCheck {
    private val ARTICLES = Regex("^(le|la|les|l'|un|une|des|du|de la|de l'|d')\\s*")
    private val PUNCT = Regex("[^\\p{L}\\p{N}' ]")

    fun normalize(s: String): String {
        val noAccents = Normalizer.normalize(s.lowercase().trim(), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")
        val clean = PUNCT.replace(noAccents.replace('’', '\''), " ").replace(Regex("\\s+"), " ").trim()
        return ARTICLES.replace(clean, "").trim()
    }

    /** Juste si identique après normalisation, ou à une faute de frappe près pour un mot de 5+ lettres. */
    fun isCorrect(input: String, answer: String, alternatives: List<String> = emptyList()): Boolean {
        val given = normalize(input)
        if (given.isEmpty()) return false
        return (listOf(answer) + alternatives).map(::normalize).filter { it.isNotEmpty() }.any { expected ->
            given == expected || (expected.length >= 5 && distance(given, expected) <= 1)
        }
    }

    /** Distance d'édition où une inversion de deux lettres voisines compte pour une faute. */
    private fun distance(a: String, b: String): Int {
        val d = Array(a.length + 1) { IntArray(b.length + 1) }
        for (i in 0..a.length) d[i][0] = i
        for (j in 0..b.length) d[0][j] = j
        for (i in 1..a.length) {
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                d[i][j] = minOf(d[i - 1][j] + 1, d[i][j - 1] + 1, d[i - 1][j - 1] + cost)
                if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) {
                    d[i][j] = minOf(d[i][j], d[i - 2][j - 2] + 1)
                }
            }
        }
        return d[a.length][b.length]
    }
}
