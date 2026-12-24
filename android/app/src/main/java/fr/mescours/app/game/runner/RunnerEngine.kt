package fr.mescours.app.game.runner

import kotlin.random.Random

/**
 * Moteur de la « course aux portes », indépendant de l'affichage.
 *
 * Le monde est décrit en **distances devant le joueur** (`d`, en unités de piste) : la rangée de
 * portes de réponses, des pièces et des obstacles avancent vers lui (`d` diminue). Une distance de
 * [VIEW] correspond à l'horizon. Quand la rangée de portes arrive (d ≤ 0), la voie du joueur décide.
 *
 * Règles :
 * - **ralentissement systématique** quand les portes sont proches et lisibles (à partir de
 *   [SLOW_START]) : les dernières unités avant les portes durent toujours [decisionWindow] secondes,
 *   quelle que soit la vitesse de course, pour laisser le temps de lire et de choisir ;
 * - **pièces** alignées sur une voie au hasard, pour inciter à changer de voie ;
 * - **obstacles** au hasard, mais **jamais dans les [SAFE] dernières unités avant les portes**, jamais
 *   sur une pièce, et jamais sur toute la largeur de la piste ;
 * - mode [Style.CLASSIC] : [gates] portes, score à battre ; mode [Style.ENDLESS] : on court jusqu'à
 *   perdre ses vies, la vitesse augmente avec le temps, **le temps de survie** est le record.
 */
class RunnerEngine(
    private val next: () -> GameItem?,
    val style: Style = Style.CLASSIC,
    val gates: Int = 20,
    private val rng: Random = Random.Default,
    private val withObstacles: Boolean = true,
    private val withCoins: Boolean = true,
    startLives: Int = 3,
    private val startSpeed: Float = 0.30f,
    private val maxSpeed: Float = 0.62f,
) {
    enum class Style { CLASSIC, ENDLESS }
    enum class Phase { READY, RUNNING, FEEDBACK, OVER }

    data class Feedback(val right: Boolean, val correctLane: Int, val explanation: String)
    data class Coin(val lane: Int, var d: Float, var taken: Boolean = false)
    data class Obstacle(val lane: Int, var d: Float, var hit: Boolean = false)

    var phase = Phase.READY; private set
    var item: GameItem? = null; private set
    var lane = 1; private set
    /** Distance de la rangée de portes devant le joueur. */
    var gateD = GATE_SPAWN; private set
    var lives = startLives; private set
    var score = 0; private set
    var coinsCollected = 0; private set
    var combo = 0; private set
    var bestCombo = 0; private set
    var answered = 0; private set
    var correct = 0; private set
    var speed = startSpeed; private set
    var feedback: Feedback? = null; private set
    /** Temps de course (secondes), hors pauses de correction : le score du mode infini. */
    var elapsed = 0f; private set
    /** Distance parcourue (anime le décor). */
    var distance = 0f; private set
    /** > 0 juste après un obstacle percuté (clignotement, invulnérabilité). */
    var hitFlash = 0f; private set
    /** > 0 juste après une pièce ramassée. */
    var coinFlash = 0f; private set

    val coins = mutableListOf<Coin>()
    val obstacles = mutableListOf<Obstacle>()

    private var feedbackLeft = 0f

    /** Multiplicateur : x1, puis x2 dès 5 bonnes portes d'affilée, x3 dès 10… */
    val multiplier get() = 1 + combo / 5

    /** Voies occupées par les réponses : 3 réponses → 0,1,2 ; 2 réponses → 0 et 2. */
    fun lanesFor(item: GameItem): List<Int> = if (item.choices.size == 2) listOf(0, 2) else listOf(0, 1, 2)

    /**
     * Temps garanti pour parcourir la zone ralentie : [DECISION_TIME] s ; en mode infini il se réduit
     * doucement avec le temps de course, sans descendre sous [MIN_DECISION_TIME] s.
     */
    val decisionWindow: Float
        get() = if (style == Style.ENDLESS) (DECISION_TIME - elapsed / 90f).coerceAtLeast(MIN_DECISION_TIME) else DECISION_TIME

    /** Vitesse d'approche dans la zone ralentie, indépendante de la vitesse de course. */
    private val approachSpeed get() = (SLOW_START - SLOW_RAMP) / decisionWindow

    /** Facteur de vitesse : 1 tant que les portes sont loin, puis ralenti jusqu'à [approachSpeed]. */
    fun slowFactor(): Float {
        if (phase != Phase.RUNNING) return 1f
        val target = (approachSpeed / speed).coerceAtMost(1f)
        val t = ((SLOW_START - gateD) / SLOW_RAMP).coerceIn(0f, 1f)
        return 1f - (1f - target) * t
    }

    /** Vrai quand les portes sont dans la zone ralentie (affichage des réponses en grand). */
    val deciding get() = phase == Phase.RUNNING && gateD < SLOW_START

    /** Profondeur d'affichage : 0 à l'horizon, 1 au niveau du joueur (null si hors champ). */
    fun viewZ(d: Float): Float? = if (d < -0.02f || d > VIEW) null else (1f - d / VIEW).coerceAtMost(1f)

    fun start() {
        if (phase != Phase.READY) return
        val first = next()
        if (first == null) {
            phase = Phase.OVER
            return
        }
        newRow(first)
        phase = Phase.RUNNING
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
        hitFlash = (hitFlash - step).coerceAtLeast(0f)
        coinFlash = (coinFlash - step).coerceAtLeast(0f)
        when (phase) {
            Phase.RUNNING -> run(step)
            Phase.FEEDBACK -> {
                distance += speed * step * 0.5f
                feedbackLeft -= step
                if (feedbackLeft <= 0f) advance()
            }
            else -> Unit
        }
    }

    private fun run(step: Float) {
        elapsed += step
        if (style == Style.ENDLESS) {
            // En mode infini, la course s'accélère aussi avec le temps.
            speed = (speed + ENDLESS_ACCEL * step).coerceAtMost(maxSpeed)
        }
        val move = speed * slowFactor() * step
        distance += move
        gateD -= move
        for (c in coins) {
            val before = c.d
            c.d -= move
            if (!c.taken && before > 0f && c.d <= 0f && c.lane == lane) {
                c.taken = true
                coinsCollected++
                score += COIN_POINTS
                coinFlash = 0.35f
            }
        }
        for (o in obstacles) {
            val before = o.d
            o.d -= move
            if (!o.hit && before > 0f && o.d <= 0f && o.lane == lane && hitFlash <= 0f) {
                o.hit = true
                lives--
                combo = 0
                hitFlash = 1.0f
            }
        }
        coins.removeAll { it.d < -0.15f }
        obstacles.removeAll { it.d < -0.15f }
        if (lives <= 0) {
            phase = Phase.OVER
            return
        }
        if (gateD <= 0f) resolve()
    }

    private fun resolve() {
        val current = item ?: return
        val correctLane = lanesFor(current)[current.correct]
        val right = lane == correctLane
        answered++
        if (right) {
            correct++
            combo++
            bestCombo = maxOf(bestCombo, combo)
            score += 10 * multiplier
            speed = (speed * 1.04f).coerceAtMost(maxSpeed)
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
        if (lives <= 0 || (style == Style.CLASSIC && answered >= gates)) {
            phase = Phase.OVER
            return
        }
        val n = next()
        if (n == null) {
            phase = Phase.OVER
            return
        }
        newRow(n)
        phase = Phase.RUNNING
    }

    /** Nouvelle rangée de portes, avec ses pièces et ses obstacles placés en toute sécurité. */
    private fun newRow(n: GameItem) {
        item = n
        gateD = GATE_SPAWN
        coins.clear()
        obstacles.clear()
        val lastSafe = gateD - SAFE
        if (withCoins) {
            val coinLane = rng.nextInt(3)
            var d = FIRST_OBJECT
            repeat(COINS_PER_ROW) {
                if (d <= lastSafe) coins += Coin(coinLane, d)
                d += COIN_GAP
            }
        }
        if (withObstacles) {
            // De plus en plus d'obstacles avec la progression (mode infini : avec le temps).
            val progress = if (style == Style.ENDLESS) (elapsed / 40f).toInt() else answered / 6
            val count = rng.nextInt(0, (2 + progress).coerceAtMost(4))
            repeat(count) {
                for (attempt in 0 until 8) { // quelques essais pour trouver une place libre
                    val d = FIRST_OBJECT + rng.nextFloat() * (lastSafe - FIRST_OBJECT)
                    val l = rng.nextInt(3)
                    val nearCoin = coins.any { it.lane == l && kotlin.math.abs(it.d - d) < 0.12f }
                    val nearObstacle = obstacles.any { kotlin.math.abs(it.d - d) < 0.18f }
                    if (!nearCoin && !nearObstacle && d <= lastSafe) {
                        obstacles += Obstacle(l, d)
                        break
                    }
                }
            }
        }
    }

    companion object {
        /** Profondeur visible : au-delà, l'objet est derrière l'horizon. */
        const val VIEW = 1.0f
        /** Distance d'apparition d'une nouvelle rangée de portes (un peu au-delà de l'horizon). */
        const val GATE_SPAWN = 1.5f
        /** Début et largeur de la rampe de ralentissement (portes déjà grandes à l'écran). */
        const val SLOW_START = 0.55f
        const val SLOW_RAMP = 0.06f
        /** Durée garantie de la zone ralentie (secondes). */
        const val DECISION_TIME = 5.0f
        const val MIN_DECISION_TIME = 3.5f
        /** Aucun obstacle (ni pièce) dans ces dernières unités avant les portes. */
        const val SAFE = 0.5f
        const val FIRST_OBJECT = 0.55f
        const val COINS_PER_ROW = 4
        const val COIN_GAP = 0.13f
        const val COIN_POINTS = 2
        const val ENDLESS_ACCEL = 0.0025f
    }
}
