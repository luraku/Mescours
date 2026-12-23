package fr.mescours.app

import fr.mescours.app.model.ChildProgress
import fr.mescours.app.model.Gamification
import fr.mescours.app.model.ProgressEvent
import fr.mescours.app.util.AnswerCheck
import fr.mescours.app.util.MathFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AnswerCheckTest {
    @Test fun accentsCaseAndArticlesIgnored() {
        assertTrue(AnswerCheck.isCorrect("Dénominateur", "dénominateur"))
        assertTrue(AnswerCheck.isCorrect("le numérateur", "numérateur"))
        assertTrue(AnswerCheck.isCorrect("numerateur", "Numérateur"))
        assertTrue(AnswerCheck.isCorrect("Paris.", "Paris"))
        assertTrue(AnswerCheck.isCorrect("l’eau", "eau"))
    }

    @Test fun oneTypoToleratedOnLongWordsOnly() {
        assertTrue(AnswerCheck.isCorrect("numérateru", "numérateur"))
        assertFalse(AnswerCheck.isCorrect("chat", "chien"))
        assertFalse(AnswerCheck.isCorrect("rat", "rot"))
        assertFalse(AnswerCheck.isCorrect("dénominateur", "numérateur"))
        assertFalse(AnswerCheck.isCorrect("", "x"))
    }

    @Test fun alternativesAccepted() {
        assertTrue(AnswerCheck.isCorrect("fractions", "fraction", listOf("fractions")))
    }
}

class GamificationTest {
    @Test fun gamesGiveXpAndUnlockBadges() {
        var p = ChildProgress()
        Gamification.GAME_KINDS.forEachIndexed { i, kind ->
            val correct = if (kind == "flashcards") 8 else 5
            val (next, reward) = Gamification.apply(p, ProgressEvent.GameFinished("t", kind, correct, 8), 1, 100L + i)
            p = next
            assertTrue(reward!!.xp >= Gamification.XP_GAME)
        }
        assertEquals(4, p.gamesPlayed.size)
        assertEquals(8, p.cardsKnown)
        assertEquals(4, p.streak)
        assertTrue("games_all" in p.badges)
    }

    @Test fun perfectGameBonusAndStreakReset() {
        val (p1, r1) = Gamification.apply(ChildProgress(), ProgressEvent.GameFinished("t", "truefalse", 8, 8), 1, 10L)
        assertEquals(Gamification.XP_GAME + 8 * Gamification.XP_GAME_PER_CORRECT + Gamification.XP_GAME_PERFECT_BONUS, r1!!.xp)
        val (p2, _) = Gamification.apply(p1, ProgressEvent.CourseAdded, 1, 13L)
        assertEquals(1, p2.streak)
    }

    @Test fun exerciseCountedOnce() {
        val (p, _) = Gamification.apply(ChildProgress(), ProgressEvent.ExerciseDone("e"), 1, 1L)
        val (_, again) = Gamification.apply(p, ProgressEvent.ExerciseDone("e"), 1, 1L)
        assertEquals(null, again)
    }
}

class MathFormatTest {
    @Test fun latexReadable() {
        assertEquals("comme ²⁄₃ ou x² × 4", MathFormat.toPlainText("comme \$\\frac{2}{3}\$ ou \$x^{2} \\times 4\$"))
        val segments = MathFormat.parse("\$\\frac{1}{2}\$")
        assertTrue(segments.single() is MathFormat.Segment.Fraction)
    }
}
