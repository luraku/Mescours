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

    private fun distance(a: String, b: String): Int {
        val dp = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            var prev = dp[0]
            dp[0] = i
            for (j in 1..b.length) {
                val tmp = dp[j]
                dp[j] = minOf(dp[j] + 1, dp[j - 1] + 1, prev + if (a[i - 1] == b[j - 1]) 0 else 1)
                prev = tmp
            }
        }
        return dp[b.length]
    }
}
