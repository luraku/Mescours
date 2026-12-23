package fr.mescours.app.game.runner

/**
 * Moteur de la « course aux portes », indépendant de l'affichage :
 * le joueur court sur 3 voies ; une rangée de portes (une réponse par porte) arrive vers lui.
 * Passer par la bonne porte augmente le combo et la vitesse ; une erreur coûte une vie.
 *
 * `gateZ` va de 0 (horizon) à 1 (hauteur du joueur), où la porte traversée est jugée.
 */
class RunnerEngine(
    private val next: () -> GameItem?,
    private val startSpeed: Float = 0.22f,
    private val maxSpeed: Float = 0.55f,
    startLives: Int = 3,
) {
    enum class Phase { READY, RUNNING, FEEDBACK, OVER }

    data class Feedback(val right: Boolean, val correctLane: Int, val explanation: String)

    var phase = Phase.READY; private set
    var item: GameItem? = null; private set
    var lane = 1; private set
    var gateZ = 0f; private set
    var lives = startLives; private set
    var score = 0; private set
    var combo = 0; private set
    var bestCombo = 0; private set
    var answered = 0; private set
    var correct = 0; private set
    var speed = startSpeed; private set
    var feedback: Feedback? = null; private set
    /** Distance parcourue (anime le décor). */
    var distance = 0f; private set

    private var feedbackLeft = 0f

    /** Multiplicateur de points : x1, puis x2 dès 5 bonnes réponses d'affilée, x3 dès 10… */
    val multiplier get() = 1 + combo / 5

    /** Voies occupées par les réponses : 3 réponses → 0,1,2 ; 2 réponses → 0 et 2. */
    fun lanesFor(item: GameItem): List<Int> = if (item.choices.size == 2) listOf(0, 2) else listOf(0, 1, 2)

    fun start() {
        if (phase != Phase.READY) return
        item = next()
        phase = if (item == null) Phase.OVER else Phase.RUNNING
    }

    fun steer(direction: Int) {
        if (phase == Phase.RUNNING || phase == Phase.FEEDBACK) lane = (lane + direction).coerceIn(0, 2)
    }

    fun moveTo(target: Int) {
        if (phase == Phase.RUNNING || phase == Phase.FEEDBACK) lane = target.coerceIn(0, 2)
    }

    /** Avance le jeu de [dt] secondes. */
    fun update(dt: Float) {
        val step = dt.coerceIn(0f, 0.1f) // pas de saut après une pause ou un écran figé
        when (phase) {
            Phase.RUNNING -> {
                distance += speed * step
                gateZ += speed * step
                if (gateZ >= 1f) resolve()
            }
            Phase.FEEDBACK -> {
                distance += speed * step * 0.5f
                feedbackLeft -= step
                if (feedbackLeft <= 0f) advance()
            }
            else -> Unit
        }
    }

    private fun resolve() {
        val current = item ?: return
        val lanes = lanesFor(current)
        val correctLane = lanes[current.correct]
        val right = lane == correctLane
        answered++
        if (right) {
            correct++
            combo++
            bestCombo = maxOf(bestCombo, combo)
            score += 10 * multiplier
            speed = (speed * 1.05f).coerceAtMost(maxSpeed)
        } else {
            lives--
            combo = 0
        }
        feedback = Feedback(right, correctLane, current.explanation)
        // Une erreur laisse le temps de lire la correction.
        feedbackLeft = if (right) 0.6f else 1.8f
        phase = Phase.FEEDBACK
    }

    private fun advance() {
        feedback = null
        if (lives <= 0) {
            phase = Phase.OVER
            return
        }
        val n = next()
        if (n == null) {
            phase = Phase.OVER
            return
        }
        item = n
        gateZ = 0f
        phase = Phase.RUNNING
    }
}
