package fr.mescours.app

import fr.mescours.app.game.runner.ConjugationGenerator
import fr.mescours.app.game.runner.GameItem
import fr.mescours.app.game.runner.MathGenerator
import fr.mescours.app.game.runner.RunnerEngine
import fr.mescours.app.game.runner.Trophies
import fr.mescours.app.game.runner.Trophy
import fr.mescours.app.model.ChildProgress
import fr.mescours.app.model.Gamification
import fr.mescours.app.model.ProgressEvent
import fr.mescours.app.game.runner.gradeLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class RunnerEngineTest {
    private fun items(vararg correct: Int) = correct.map { GameItem("q", listOf("a", "b", "c"), it) }.iterator()

    /** Moteur sans pièces ni obstacles, pour tester la logique des portes. */
    private fun plain(next: () -> GameItem?, style: RunnerEngine.Style = RunnerEngine.Style.CLASSIC, gates: Int = 99) =
        RunnerEngine(next, style = style, gates = gates, withObstacles = false, withCoins = false)

    /** Fait avancer la partie jusqu'à la prochaine porte (ou la fin). */
    private fun RunnerEngine.passGate() {
        repeat(5000) {
            if (phase != RunnerEngine.Phase.RUNNING) return
            update(0.05f)
        }
    }

    private fun RunnerEngine.finishFeedback() {
        repeat(200) {
            if (phase != RunnerEngine.Phase.FEEDBACK) return
            update(0.05f)
        }
    }

    @Test fun rightGateScoresAndWrongGateCostsALife() {
        val source = items(0, 2, 1)
        val e = plain({ if (source.hasNext()) source.next() else null })
        e.start()
        e.moveTo(0); e.passGate()
        assertEquals(1, e.correct); assertEquals(10, e.score); assertEquals(1, e.combo)
        e.finishFeedback()
        e.moveTo(0); e.passGate() // bonne porte : voie 2
        assertEquals(2, e.lives); assertEquals(0, e.combo)
        e.finishFeedback()
        e.moveTo(1); e.passGate()
        e.finishFeedback()
        assertEquals(RunnerEngine.Phase.OVER, e.phase) // plus de questions
        assertEquals(3, e.answered); assertEquals(2, e.correct)
    }

    @Test fun threeMistakesEndTheRaceAndComboMultiplies() {
        val e = plain({ GameItem("q", listOf("a", "b", "c"), 2) })
        e.start()
        repeat(6) { e.moveTo(2); e.passGate(); e.finishFeedback() }
        assertEquals(6, e.bestCombo)
        assertEquals(2, e.multiplier) // x2 dès 5 bonnes réponses d'affilée
        assertEquals(10 * 4 + 20 * 2, e.score)
        repeat(3) { e.moveTo(0); e.passGate(); e.finishFeedback() }
        assertEquals(RunnerEngine.Phase.OVER, e.phase)
        assertEquals(0, e.lives)
    }

    @Test fun twoChoicesUseOuterLanes() {
        val e = plain({ GameItem("vrai ?", listOf("Vrai", "Faux"), 1) })
        e.start()
        e.moveTo(1); e.passGate() // voie du milieu vide : erreur
        assertEquals(2, e.lives)
        assertEquals(2, e.feedback!!.correctLane)
    }

    @Test fun classicEndsAfterItsGatesButEndlessKeepsGoing() {
        val classic = plain({ GameItem("q", listOf("a", "b", "c"), 1) }, gates = 5)
        classic.start()
        repeat(5) { classic.passGate(); classic.finishFeedback() }
        assertEquals(RunnerEngine.Phase.OVER, classic.phase)
        val endless = plain({ GameItem("q", listOf("a", "b", "c"), 1) }, style = RunnerEngine.Style.ENDLESS)
        endless.start()
        val startSpeed = endless.speed
        repeat(30) { endless.passGate(); endless.finishFeedback() }
        assertTrue(endless.phase != RunnerEngine.Phase.OVER)
        assertTrue(endless.elapsed > 30f)
        assertTrue(endless.speed > startSpeed)
    }

    @Test fun gatesAlwaysSlowDownWhenTheyApproach() {
        val e = plain({ GameItem("q", listOf("a", "b", "c"), 1) })
        e.start()
        assertEquals(1f, e.slowFactor(), 0.001f) // portes encore loin
        var timeFast = 0f
        var timeSlow = 0f
        while (e.phase == RunnerEngine.Phase.RUNNING) {
            if (e.gateD > RunnerEngine.SLOW_FAR) timeFast += 0.02f
            if (e.gateD < RunnerEngine.SLOW_FAR - RunnerEngine.SLOW_RAMP) {
                assertEquals(RunnerEngine.SLOW_FACTOR, e.slowFactor(), 0.001f)
                timeSlow += 0.02f
            }
            e.update(0.02f)
        }
        // La zone ralentie (plus courte en distance) dure plus longtemps que l'approche rapide.
        assertTrue("lent $timeSlow s, rapide $timeFast s", timeSlow > timeFast)
        assertTrue(timeSlow >= 4f)
    }

    @Test fun obstaclesNeverBlockTheLastMetersNorCoinsNorTheWholeRoad() {
        repeat(400) { seed ->
            val e = RunnerEngine({ GameItem("q", listOf("a", "b", "c"), seed % 3) }, rng = Random(seed))
            e.start()
            repeat(4) {
                val lastSafe = e.gateD - RunnerEngine.SAFE
                e.obstacles.forEach { o ->
                    assertTrue("obstacle à ${o.d} > $lastSafe", o.d <= lastSafe + 1e-4f)
                    assertTrue(e.coins.none { it.lane == o.lane && kotlin.math.abs(it.d - o.d) < 0.12f })
                }
                val ds = e.obstacles.map { it.d }.sorted()
                ds.zipWithNext().forEach { (a, b) -> assertTrue(b - a >= 0.18f) }
                e.coins.forEach { assertTrue(it.d <= lastSafe + 1e-4f) }
                // Passe la rangée par la bonne porte pour en générer une nouvelle.
                e.moveTo(seed % 3); e.passGate(); e.finishFeedback()
                if (e.phase == RunnerEngine.Phase.OVER) return@repeat
            }
        }
    }

    @Test fun coinsAreCollectedOnTheirLane() {
        val e = RunnerEngine({ GameItem("q", listOf("a", "b", "c"), 1) }, withObstacles = false)
        e.start()
        val coinLane = e.coins.first().lane
        val n = e.coins.size
        e.moveTo(coinLane)
        while (e.coins.any { !it.taken && it.d > 0f }) e.update(0.02f)
        assertEquals(n, e.coinsCollected)
        assertEquals(n * RunnerEngine.COIN_POINTS, e.score)
    }

    @Test fun hittingABarrierCostsALife() {
        for (seed in 0 until 200) {
            val e = RunnerEngine({ GameItem("q", listOf("a", "b", "c"), 1) }, withCoins = false, rng = Random(seed))
            e.start()
            val o = e.obstacles.firstOrNull() ?: continue
            e.moveTo(o.lane)
            while (o.d > -0.05f && e.phase == RunnerEngine.Phase.RUNNING) e.update(0.02f)
            assertEquals(2, e.lives)
            assertTrue(e.hitFlash > 0f)
            return
        }
        error("aucun obstacle généré")
    }
}

class TrophiesTest {
    @Test fun tiersAndNextGoal() {
        assertEquals(null, Trophies.classic(149))
        assertEquals(Trophy.BRONZE, Trophies.classic(150))
        assertEquals(Trophy.PLATINUM, Trophies.classic(999))
        assertEquals(Trophy.GOLD, Trophies.endless(150))
        assertEquals(Trophy.SILVER, Trophies.chrono(20))
        assertEquals(Trophy.GOLD to 40, Trophies.nextGoal(410, Trophies.CLASSIC_SCORE))
        assertEquals(null, Trophies.nextGoal(700, Trophies.CLASSIC_SCORE))
    }

    @Test fun progressKeepsBestTrophyAndRecords() {
        var p = ChildProgress()
        p = Gamification.apply(p, ProgressEvent.RunnerFinished("calc", 18, 20, 470, 12, "classic", 40, 95), 1, 1L).first
        assertEquals(3, p.trophies["classic.calc"])
        assertEquals(40, p.coinsTotal)
        val (p2, reward) = Gamification.apply(p, ProgressEvent.RunnerFinished("calc", 5, 9, 60, 2, "classic", 4, 30), 1, 1L)
        assertEquals(3, p2.trophies["classic.calc"]) // le meilleur trophée reste
        assertEquals(null, reward!!.trophy)
        val p3 = Gamification.apply(p2, ProgressEvent.RunnerFinished("conj", 30, 33, 0, 9, "endless", 10, 130), 1, 1L).first
        assertEquals(130, p3.runnerBestSurvival)
        assertEquals(2, p3.trophies["endless.conj"])
        assertTrue("endless120" in p3.badges)
        val p4 = Gamification.apply(p3, ProgressEvent.ChronoFinished(31, 34), 1, 1L).first
        assertEquals(31, p4.chronoBest)
        assertEquals(3, p4.trophies["chrono"])
        assertTrue("chrono30" in p4.badges && "trophy_gold" in p4.badges)
    }
}

class GeneratorsTest {
    @Test fun mathItemsAreCorrectAndDistinct() {
        for (level in 0..8) {
            val gen = MathGenerator(level, Random(level))
            repeat(300) {
                val item = gen.next()
                assertEquals(item.choices.size, item.choices.toSet().size)
                assertTrue(item.choices.size in 2..3)
                val expr = item.prompt.removeSuffix(" = ?")
                evaluate(expr)?.let { assertEquals("$expr", it.toString(), item.choices[item.correct]) }
            }
        }
    }

    /** Évalue les expressions simples produites par le générateur (sinon null). */
    private fun evaluate(expr: String): Int? {
        Regex("""^(\d+) ([+−×÷]) (\d+)$""").matchEntire(expr)?.destructured?.let { (a, op, b) ->
            val x = a.toInt(); val y = b.toInt()
            return when (op) { "+" -> x + y; "−" -> x - y; "×" -> x * y; else -> x / y }
        }
        Regex("""^(\d+) \+ (\d+) × (\d+)$""").matchEntire(expr)?.destructured?.let { (a, b, c) ->
            return a.toInt() + b.toInt() * c.toInt()
        }
        return null
    }

    @Test fun conjugationTables() {
        val g = ConjugationGenerator(8)
        assertEquals(listOf("mange", "manges", "mange", "mangeons", "mangez", "mangent"), g.present("manger"))
        assertEquals("commençons", g.present("commencer")[3])
        assertEquals(listOf("finis", "finis", "finit", "finissons", "finissez", "finissent"), g.present("finir"))
        assertEquals(listOf("mangeais", "mangeais", "mangeait", "mangions", "mangiez", "mangeaient"), g.imparfait("manger"))
        assertEquals("commencions", g.imparfait("commencer")[3])
        assertEquals("étions", g.imparfait("être")[3])
        assertEquals("voyions", g.imparfait("voir")[3])
        assertEquals("faisais", g.imparfait("faire")[0])
        assertEquals("finirons", g.futur("finir")[3])
        assertEquals("iront", g.futur("aller")[5])
        assertEquals("chanterai", g.futur("chanter")[0])
    }

    @Test fun conjugationItemsHaveElisionAndOneAnswer() {
        val g = ConjugationGenerator(8, Random(7))
        repeat(500) {
            val item = g.next()
            assertEquals(item.choices.size, item.choices.toSet().size)
            assertTrue(item.prompt, item.prompt.contains("___"))
            assertTrue(item.prompt, !item.prompt.startsWith("Je a") && !item.prompt.startsWith("Je ai"))
        }
        assertEquals(0, gradeLevel("CP"))
        assertEquals(5, gradeLevel("6e"))
    }
}
