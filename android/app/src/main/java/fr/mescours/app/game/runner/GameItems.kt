package fr.mescours.app.game.runner

import fr.mescours.app.model.Course
import fr.mescours.app.model.GRADES
import fr.mescours.app.util.MathFormat
import kotlin.random.Random

/** Une question de mini-jeu d'action : 2 ou 3 réponses, une seule juste. */
data class GameItem(
    val prompt: String,
    val choices: List<String>,
    val correct: Int,
    val explanation: String = "",
    /** Compétence travaillée, ex. « calc.tables.7 », « conj.present.finir ». */
    val skill: String = "",
)

/** Niveau 0 (CP) à 11 (Terminale) d'après la classe de l'enfant. */
fun gradeLevel(grade: String): Int = GRADES.indexOf(grade).let { if (it < 0) 5 else it }

private fun <T> List<T>.pick(rng: Random) = this[rng.nextInt(size)]

/** Mélange la bonne réponse et les distracteurs (distincts) en un [GameItem]. */
private fun item(prompt: String, answer: String, wrong: List<String>, rng: Random, explanation: String, skill: String): GameItem {
    val distractors = wrong.filter { it != answer }.distinct().shuffled(rng).take(2)
    val choices = (distractors + answer).shuffled(rng)
    return GameItem(prompt, choices, choices.indexOf(answer), explanation, skill)
}

// ------------------------------------------------------------------ calcul mental

/** Calcul mental généré localement : contenu illimité, toujours juste, sans réseau. */
class MathGenerator(private val level: Int, private val rng: Random = Random.Default) {

    fun next(): GameItem = when {
        level <= 0 -> listOf(::addSmall, ::subSmall).pick(rng)()
        level == 1 -> listOf(::addTo20, ::subTo20, ::tablesEasy).pick(rng)()
        level == 2 -> listOf(::addTo100, ::subTo100, ::tablesEasy, ::tablesEasy).pick(rng)()
        level <= 4 -> listOf(::tables, ::tables, ::times10, ::doubleHalf, ::division, ::addTo100).pick(rng)()
        else -> listOf(::tables12, ::priority, ::square, ::fractionOf, ::division).pick(rng)()
    }

    /** Distracteurs plausibles : ±1, ±10, opérande voisine, chiffres inversés. */
    private fun wrongNumbers(answer: Int, step: Int): List<String> {
        val swapped = answer.toString().reversed().toIntOrNull()?.takeIf { answer >= 10 && it != answer }
        return listOfNotNull(answer + 1, answer - 1, answer + step, answer - step, answer + 10, swapped)
            .filter { it >= 0 && it != answer }
            .shuffled(rng)
            .map(Int::toString)
    }

    private fun numeric(prompt: String, answer: Int, step: Int, skill: String, explanation: String = "$prompt = $answer") =
        item("$prompt = ?", answer.toString(), wrongNumbers(answer, step), rng, explanation.replace(" = ?", ""), skill)

    private fun addSmall(): GameItem {
        val a = rng.nextInt(0, 10); val b = rng.nextInt(0, 11 - a)
        return numeric("$a + $b", a + b, 2, "calc.add.10")
    }

    private fun subSmall(): GameItem {
        val a = rng.nextInt(1, 11); val b = rng.nextInt(0, a + 1)
        return numeric("$a − $b", a - b, 2, "calc.sub.10")
    }

    private fun addTo20(): GameItem {
        val a = rng.nextInt(2, 15); val b = rng.nextInt(2, 21 - a)
        return numeric("$a + $b", a + b, 2, "calc.add.20")
    }

    private fun subTo20(): GameItem {
        val a = rng.nextInt(8, 21); val b = rng.nextInt(1, a)
        return numeric("$a − $b", a - b, 2, "calc.sub.20")
    }

    private fun addTo100(): GameItem {
        val a = rng.nextInt(10, 80); val b = rng.nextInt(5, 100 - a)
        return numeric("$a + $b", a + b, 10, "calc.add.100")
    }

    private fun subTo100(): GameItem {
        val a = rng.nextInt(30, 100); val b = rng.nextInt(5, a)
        return numeric("$a − $b", a - b, 10, "calc.sub.100")
    }

    private fun table(maxTable: Int, tablesOf: List<Int>): GameItem {
        val t = tablesOf.pick(rng); val n = rng.nextInt(1, maxTable + 1)
        return numeric("$t × $n", t * n, t, "calc.tables.$t")
    }

    private fun tablesEasy() = table(10, listOf(2, 3, 4, 5, 10))
    private fun tables() = table(10, (2..9).toList())
    private fun tables12() = table(12, (2..12).toList())

    private fun times10(): GameItem {
        val a = rng.nextInt(2, 100); val m = listOf(10, 100).pick(rng)
        val answer = a * m
        return item("$a × $m = ?", answer.toString(), listOf(a * m * 10, a * m / 10, a + m).map(Int::toString), rng,
            "$a × $m = $answer : on ajoute ${if (m == 10) "un zéro" else "deux zéros"}.", "calc.times10")
    }

    private fun doubleHalf(): GameItem = if (rng.nextBoolean()) {
        val a = rng.nextInt(6, 60)
        numeric("le double de $a", a * 2, 10, "calc.double", "le double de $a = ${a * 2}")
    } else {
        val a = rng.nextInt(3, 50) * 2
        numeric("la moitié de $a", a / 2, 5, "calc.half", "la moitié de $a = ${a / 2}")
    }

    private fun division(): GameItem {
        val t = rng.nextInt(2, 10); val n = rng.nextInt(2, 10)
        return numeric("${t * n} ÷ $t", n, 1, "calc.div.$t", "${t * n} ÷ $t = $n car $t × $n = ${t * n}")
    }

    private fun priority(): GameItem {
        val a = rng.nextInt(1, 10); val b = rng.nextInt(2, 10); val c = rng.nextInt(2, 10)
        val answer = a + b * c
        return item("$a + $b × $c = ?", answer.toString(), listOf((a + b) * c, answer + 1, answer - c).map(Int::toString), rng,
            "On calcule d'abord $b × $c = ${b * c}, puis $a + ${b * c} = $answer.", "calc.priority")
    }

    private fun square(): GameItem {
        val a = rng.nextInt(2, 13)
        return item("$a² = ?", (a * a).toString(), listOf(a * 2, a * a + a, (a + 1) * (a + 1)).map(Int::toString), rng,
            "$a² = $a × $a = ${a * a}", "calc.square")
    }

    private fun fractionOf(): GameItem {
        val d = listOf(2, 3, 4, 5, 10).pick(rng); val q = rng.nextInt(2, 12) * d
        val answer = q / d
        return item("1/$d de $q = ?", answer.toString(), listOf(q * d, q - d, answer + d).filter { it > 0 }.map(Int::toString), rng,
            "1/$d de $q = $q ÷ $d = $answer", "calc.fraction")
    }
}

// ------------------------------------------------------------------ conjugaison

/** Conjugaison au présent, futur et imparfait (verbes courants et réguliers des 1er et 2e groupes). */
class ConjugationGenerator(private val level: Int, private val rng: Random = Random.Default) {

    enum class Tense(val label: String, val prefix: String) {
        PRESENT("présent", ""), FUTUR("futur", "Demain, "), IMPARFAIT("imparfait", "Autrefois, ")
    }

    private data class Verb(val infinitive: String, val complement: String, val minLevel: Int)

    private val pronouns = listOf("je", "tu", "il", "nous", "vous", "ils")

    private val irregularPresent = mapOf(
        "être" to listOf("suis", "es", "est", "sommes", "êtes", "sont"),
        "avoir" to listOf("ai", "as", "a", "avons", "avez", "ont"),
        "aller" to listOf("vais", "vas", "va", "allons", "allez", "vont"),
        "faire" to listOf("fais", "fais", "fait", "faisons", "faites", "font"),
        "pouvoir" to listOf("peux", "peux", "peut", "pouvons", "pouvez", "peuvent"),
        "vouloir" to listOf("veux", "veux", "veut", "voulons", "voulez", "veulent"),
        "venir" to listOf("viens", "viens", "vient", "venons", "venez", "viennent"),
        "prendre" to listOf("prends", "prends", "prend", "prenons", "prenez", "prennent"),
        "dire" to listOf("dis", "dis", "dit", "disons", "dites", "disent"),
        "voir" to listOf("vois", "vois", "voit", "voyons", "voyez", "voient"),
    )

    private val futureStems = mapOf(
        "être" to "ser", "avoir" to "aur", "aller" to "ir", "faire" to "fer", "pouvoir" to "pourr",
        "vouloir" to "voudr", "venir" to "viendr", "prendre" to "prendr", "dire" to "dir", "voir" to "verr",
    )

    private val verbs = listOf(
        Verb("être", "à la maison", 0), Verb("avoir", "un chat", 0),
        Verb("chanter", "une chanson", 0), Verb("aimer", "les fraises", 0), Verb("jouer", "au ballon", 0),
        Verb("regarder", "un film", 0), Verb("danser", "la salsa", 1), Verb("écouter", "de la musique", 1),
        Verb("parler", "français", 1), Verb("manger", "une pomme", 1), Verb("travailler", "à la bibliothèque", 2),
        Verb("commencer", "l'exercice", 3),
        Verb("finir", "les exercices", 2), Verb("choisir", "un livre", 2), Verb("grandir", "vite", 2),
        Verb("réussir", "le contrôle", 3), Verb("remplir", "le verre", 3),
        Verb("aller", "à l'école", 2), Verb("faire", "du vélo", 2), Verb("venir", "à la fête", 3),
        Verb("prendre", "le bus", 3), Verb("pouvoir", "venir demain", 4), Verb("vouloir", "un gâteau", 4),
        Verb("dire", "bonjour", 4), Verb("voir", "la mer", 4),
    )

    private fun tenses(): List<Tense> = when {
        level <= 2 -> listOf(Tense.PRESENT)
        level <= 4 -> listOf(Tense.PRESENT, Tense.PRESENT, Tense.FUTUR)
        else -> listOf(Tense.PRESENT, Tense.FUTUR, Tense.IMPARFAIT)
    }

    fun present(inf: String): List<String> {
        irregularPresent[inf]?.let { return it }
        return if (inf.endsWith("ir")) {
            val s = inf.dropLast(2)
            listOf("is", "is", "it", "issons", "issez", "issent").map { s + it }
        } else {
            val s = inf.dropLast(2)
            listOf("e", "es", "e", "ons", "ez", "ent").mapIndexed { i, e ->
                when {
                    i == 3 && s.endsWith("g") -> s + "e" + e // nous mangeons
                    i == 3 && s.endsWith("c") -> s.dropLast(1) + "ç" + e // nous commençons
                    else -> s + e
                }
            }
        }
    }

    fun futur(inf: String): List<String> {
        val stem = futureStems[inf] ?: inf
        return listOf("ai", "as", "a", "ons", "ez", "ont").map { stem + it }
    }

    fun imparfait(inf: String): List<String> {
        val stem = if (inf == "être") "ét" else present(inf)[3].removeSuffix("ons")
        return listOf("ais", "ais", "ait", "ions", "iez", "aient").map { e ->
            when {
                e.startsWith("i") && stem.endsWith("ge") -> stem.dropLast(1) + e // nous mangions
                e.startsWith("i") && stem.endsWith("ç") -> stem.dropLast(1) + "c" + e // nous commencions
                else -> stem + e
            }
        }
    }

    fun forms(inf: String, tense: Tense) = when (tense) {
        Tense.PRESENT -> present(inf)
        Tense.FUTUR -> futur(inf)
        Tense.IMPARFAIT -> imparfait(inf)
    }

    fun next(): GameItem {
        val verb = verbs.filter { it.minLevel <= level.coerceAtLeast(0) }.pick(rng)
        val tense = tenses().pick(rng)
        val forms = forms(verb.infinitive, tense)
        val person = rng.nextInt(6)
        val answer = forms[person]
        val pronoun = pronouns[person]
        // Élision : « j' » devant une voyelle ou un h (j'ai, j'aime, j'étais).
        val subject = if (person == 0 && answer.first().lowercaseChar() in "aeéèêiouyh") "j'" else "$pronoun "
        val sentence = (tense.prefix + subject + "___ " + verb.complement + ".").replaceFirstChar { it.uppercase() }
        val prompt = "$sentence (${verb.infinitive} · ${tense.label})"
        return item(prompt, answer, forms, rng, "$pronoun → $answer (${verb.infinitive} au ${tense.label})",
            "conj.${tense.name.lowercase()}.${verb.infinitive}")
    }
}

// ------------------------------------------------------------------ questions des cours

/** Détection simple de la langue d'un texte (mots outils français / anglais). */
object Language {
    private val EN = setOf(
        "the", "is", "are", "of", "and", "what", "which", "who", "to", "in", "an", "this", "that", "these",
        "does", "do", "how", "why", "with", "for", "from", "it", "be", "by", "not", "or", "was", "were",
        "has", "have", "can", "will", "its", "their", "true", "false", "when", "where", "into", "between",
    )
    private val FR = setOf(
        "le", "la", "les", "de", "des", "du", "et", "est", "un", "une", "quel", "quelle", "quels", "quelles",
        "que", "qui", "dans", "pour", "sur", "au", "aux", "pas", "ce", "cette", "ces", "il", "elle", "sont",
        "à", "avec", "par", "son", "sa", "ses", "leur", "comment", "pourquoi", "vrai", "faux", "d'un", "d'une",
    )

    /** Vrai si le texte est probablement en anglais (plus de mots outils anglais que français). */
    fun looksEnglish(text: String): Boolean {
        val words = text.lowercase().split(Regex("[^\\p{L}']+")).filter { it.isNotBlank() }
        val en = words.count { it in EN }
        val fr = words.count { it in FR || it.startsWith("l'") || it.startsWith("d'") || it.startsWith("qu'") }
        return en >= 2 && en > fr
    }
}

/** Questions des cours de l'enfant (quiz QCM et vrai/faux) adaptées aux portes. */
object CourseItems {
    private const val MAX_CHOICE = 42

    /** Fiches dont le quiz enregistré est en anglais (généré avant le passage au français). */
    fun englishQuizThemes(courses: List<Course>) = courses.flatMap { c ->
        c.themes.filter { t -> t.quiz.isNotEmpty() && Language.looksEnglish(t.quiz.joinToString(" ") { it.question + " " + it.options.joinToString(" ") }) }
            .map { c to it }
    }

    /** Questions en français uniquement : les questions anglaises sont écartées. */
    fun from(courses: List<Course>, rng: Random = Random.Default): List<GameItem> {
        val out = mutableListOf<GameItem>()
        for (course in courses) for (theme in course.themes) {
            theme.quiz.forEach { q ->
                val options = q.options.map(MathFormat::toPlainText)
                val answer = options.getOrNull(q.correctIndex) ?: return@forEach
                if (options.any { it.length > MAX_CHOICE }) return@forEach
                if (Language.looksEnglish(q.question + " " + options.joinToString(" "))) return@forEach
                out += item(MathFormat.toPlainText(q.question), answer, options, rng,
                    MathFormat.toPlainText(q.explanation), "cours.${theme.id}")
            }
            theme.games?.trueFalse.orEmpty().forEach { tf ->
                if (Language.looksEnglish(tf.statement)) return@forEach
                val choices = listOf("Vrai", "Faux")
                out += GameItem(MathFormat.toPlainText(tf.statement), choices, if (tf.isTrue) 0 else 1,
                    MathFormat.toPlainText(tf.explanation), "cours.${theme.id}")
            }
        }
        return out.shuffled(rng)
    }
}
