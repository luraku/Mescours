package fr.mescours.app.game.runner

/** Trophées de fin de partie, du bronze au platine. */
enum class Trophy(val emoji: String, val label: String) {
    BRONZE("🥉", "Bronze"),
    SILVER("🥈", "Argent"),
    GOLD("🥇", "Or"),
    PLATINUM("🏆", "Platine");

    /** Rang stocké dans la progression (1 = bronze … 4 = platine). */
    val rank get() = ordinal + 1

    companion object {
        fun ofRank(rank: Int): Trophy? = entries.getOrNull(rank - 1)
    }
}

/**
 * Paliers des trophées :
 * - course classique : **score** (portes justes × combo + pièces) sur 20 portes ;
 * - course infinie : **temps de survie** en secondes ;
 * - contre-la-montre : **calculs justes** en 60 secondes.
 */
object Trophies {
    val CLASSIC_SCORE = listOf(150, 300, 450, 600)
    val ENDLESS_SECONDS = listOf(45, 90, 150, 240)
    val CHRONO_CORRECT = listOf(10, 18, 26, 35)

    private fun tier(value: Int, thresholds: List<Int>): Trophy? =
        thresholds.indexOfLast { value >= it }.takeIf { it >= 0 }?.let { Trophy.entries[it] }

    fun classic(score: Int) = tier(score, CLASSIC_SCORE)
    fun endless(seconds: Int) = tier(seconds, ENDLESS_SECONDS)
    fun chrono(correct: Int) = tier(correct, CHRONO_CORRECT)

    /** Prochain palier à atteindre (pour motiver : « encore 40 points pour l'Or »). */
    fun nextGoal(value: Int, thresholds: List<Int>): Pair<Trophy, Int>? =
        thresholds.indexOfFirst { value < it }.takeIf { it >= 0 }?.let { Trophy.entries[it] to thresholds[it] - value }

    /** Clé de stockage d'un trophée : « classic.calc », « endless.conj », « chrono »… */
    fun key(style: String, mode: String) = if (style == "chrono") "chrono" else "$style.$mode"
}
