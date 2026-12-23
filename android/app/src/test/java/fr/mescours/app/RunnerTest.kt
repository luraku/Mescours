package fr.mescours.app

import fr.mescours.app.game.runner.ConjugationGenerator
import fr.mescours.app.game.runner.GameItem
import fr.mescours.app.game.runner.MathGenerator
import fr.mescours.app.game.runner.RunnerEngine
import fr.mescours.app.game.runner.gradeLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class RunnerEngineTest {
    private fun items(vararg correct: Int) = correct.map { GameItem("q", listOf("a", "b", "c"), it) }.iterator()

    /** Fait avancer la partie jusqu'à la prochaine porte (ou la fin). */
    private fun RunnerEngine.passGate() {
        repeat(2000) {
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
        val e = RunnerEngine({ if (source.hasNext()) source.next() else null })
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
        val e = RunnerEngine({ GameItem("q", listOf("a", "b", "c"), 2) })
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
        val e = RunnerEngine({ GameItem("vrai ?", listOf("Vrai", "Faux"), 1) })
        e.start()
        e.moveTo(1); e.passGate() // voie du milieu vide : erreur
        assertEquals(2, e.lives)
        assertEquals(2, e.feedback!!.correctLane)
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
