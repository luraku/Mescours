package fr.mescours.app.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.mescours.app.model.Course
import fr.mescours.app.model.Flashcard
import fr.mescours.app.model.Gamification
import fr.mescours.app.model.Theme
import fr.mescours.app.ui.AppViewModel
import fr.mescours.app.ui.MathText
import fr.mescours.app.ui.theme.subjectColor
import fr.mescours.app.util.AnswerCheck
import fr.mescours.app.util.MathFormat
import kotlinx.coroutines.delay

private val Good = Color(0xFF2F9E44)
private val Bad = Color(0xFFE03131)

/** Les jeux d'apprentissage proposés sur chaque fiche. */
enum class GameKind(val id: String, val emoji: String, val title: String, val subtitle: String) {
    TRUE_FALSE("truefalse", "✅", "Vrai ou faux", "Réponds vite !"),
    FILL_BLANK("fillblank", "✏️", "Texte à trous", "Trouve le mot manquant"),
    MATCH("match", "🔗", "Associer", "Relie mots et définitions"),
    FLASHCARDS("flashcards", "🃏", "Cartes mémoire", "Retourne et mémorise");

    companion object {
        fun of(id: String) = entries.firstOrNull { it.id == id }
    }
}

/** Paires pour « Associer » : le vocabulaire de la fiche, sinon les cartes mémoire courtes. */
fun matchPairs(theme: Theme): List<Pair<String, String>> {
    val vocab = theme.vocabulary.filter { it.term.isNotBlank() && it.definition.isNotBlank() }.map { it.term to it.definition }
    val cards = theme.games?.flashcards.orEmpty().filter { it.back.length <= 80 }.map { it.front to it.back }
    return (vocab + cards).distinctBy { it.first.lowercase() }.take(6)
}

/** Le jeu peut-il être lancé sans génération (Associer à partir du vocabulaire) ? */
fun gameReady(theme: Theme, kind: GameKind): Boolean = when (kind) {
    GameKind.TRUE_FALSE -> theme.games?.trueFalse.orEmpty().isNotEmpty()
    GameKind.FILL_BLANK -> theme.games?.fillBlanks.orEmpty().isNotEmpty()
    GameKind.FLASHCARDS -> theme.games?.flashcards.orEmpty().isNotEmpty()
    GameKind.MATCH -> matchPairs(theme).size >= 3
}

@Composable
fun GameScreen(vm: AppViewModel, courseId: String, themeId: String, kindId: String, onBack: () -> Unit) {
    val library by vm.library.collectAsState()
    val busy by vm.busy.collectAsState()
    val course = library.courses.find { it.id == courseId }
    val theme = course?.themes?.find { it.id == themeId }
    val kind = GameKind.of(kindId)
    if (course == null || theme == null || kind == null) {
        LaunchedEffect(Unit) { onBack() }
        return
    }
    val color = subjectColor(course.subject)
    // Nouvelle partie à chaque génération de jeux ou sur « Rejouer ».
    var attempt by rememberSaveable { mutableIntStateOf(0) }
    val gamesKey = theme.games.hashCode() * 31 + attempt

    Scaffold(topBar = {
        BackTopBar("${kind.emoji} ${kind.title} · ${MathFormat.toPlainText(theme.title)}", onBack) {
            if (kind != GameKind.MATCH || theme.games != null) {
                IconButton(onClick = { vm.generateGames(course, theme) }) { Icon(Icons.Default.Refresh, "Nouveaux jeux") }
            }
        }
    }) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().padding(16.dp)) {
            if (!gameReady(theme, kind)) {
                if (busy == null) {
                    EmptyState(
                        "Pas encore de jeu",
                        if (kind == GameKind.MATCH) "Il faut au moins 3 mots de vocabulaire : génère les jeux de ce thème."
                        else "Génère les jeux de ce thème (vrai/faux, textes à trous, cartes mémoire).",
                    )
                    Button(onClick = { vm.generateGames(course, theme) }, Modifier.fillMaxWidth()) { Text("Générer les jeux") }
                }
                return@Column
            }
            val onFinish: (Int, Int) -> Unit = { correct, total -> vm.recordGame(course, theme, kind.id, correct, total) }
            val replay: () -> Unit = { attempt++ }
            when (kind) {
                GameKind.TRUE_FALSE -> TrueFalseGame(theme, gamesKey, color, onFinish, replay, onBack)
                GameKind.FILL_BLANK -> FillBlankGame(theme, gamesKey, color, onFinish, replay, onBack)
                GameKind.MATCH -> MatchGame(theme, gamesKey, color, onFinish, replay, onBack)
                GameKind.FLASHCARDS -> FlashcardsGame(theme, gamesKey, color, onFinish, replay, onBack)
            }
        }
    }
}

@Composable
private fun Progress(done: Int, total: Int, color: Color) {
    LinearProgressIndicator(
        progress = { if (total == 0) 0f else done / total.toFloat() },
        modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(50)),
        color = color,
        drawStopIndicator = {},
    )
    Text("$done / $total", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 4.dp, bottom = 12.dp))
}

/** Fin de partie : score, encouragement, rejouer. La partie est enregistrée une seule fois. */
@Composable
private fun GameOver(score: Int, total: Int, key: Int, onFinish: (Int, Int) -> Unit, onReplay: () -> Unit, onBack: () -> Unit) {
    LaunchedEffect(key) { onFinish(score, total) }
    val pct = if (total == 0) 0 else score * 100 / total
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Spacer(Modifier.height(24.dp))
        Text(if (pct >= 90) "🏆" else if (pct >= 60) "👍" else "💪", fontSize = 64.sp)
        Text("$score / $total", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.ExtraBold)
        Text(
            when {
                pct >= 90 -> "Excellent !"
                pct >= 60 -> "Bien joué, encore un effort pour le sans-faute."
                else -> "Relis la fiche puis rejoue : tu vas progresser !"
            },
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Button(onClick = onReplay, Modifier.fillMaxWidth()) { Text("Rejouer") }
        TextButton(onClick = onBack, Modifier.fillMaxWidth()) { Text("Retour à la fiche") }
    }
}

// ------------------------------------------------------------------ Vrai ou faux

@Composable
private fun TrueFalseGame(theme: Theme, key: Int, color: Color, onFinish: (Int, Int) -> Unit, onReplay: () -> Unit, onBack: () -> Unit) {
    val items = remember(key) { theme.games?.trueFalse.orEmpty().shuffled() }
    var index by rememberSaveable(key) { mutableIntStateOf(0) }
    var answer by rememberSaveable(key) { mutableStateOf<Boolean?>(null) }
    var score by rememberSaveable(key) { mutableIntStateOf(0) }
    if (index >= items.size) {
        GameOver(score, items.size, key, onFinish, onReplay, onBack)
        return
    }
    val item = items[index]
    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Progress(index, items.size, color)
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = color.copy(alpha = 0.12f)),
            modifier = Modifier.fillMaxWidth().heightIn(min = 160.dp),
        ) {
            Box(Modifier.fillMaxWidth().padding(22.dp), contentAlignment = Alignment.Center) {
                MathText(item.statement, style = MaterialTheme.typography.titleLarge)
            }
        }
        val chosen = answer
        if (chosen == null) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                listOf(true to "👍 Vrai", false to "👎 Faux").forEach { (value, label) ->
                    Button(
                        onClick = {
                            answer = value
                            if (value == item.isTrue) score++
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = if (value) Good else Bad),
                        modifier = Modifier.weight(1f).height(64.dp),
                    ) { Text(label, fontSize = 20.sp, fontWeight = FontWeight.Bold) }
                }
            }
        } else {
            val right = chosen == item.isTrue
            Text(
                (if (right) "Bien vu ! " else "Raté… ") + "C'était " + (if (item.isTrue) "VRAI" else "FAUX") + ".",
                color = if (right) Good else Bad, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium,
            )
            if (item.explanation.isNotBlank()) MathText(item.explanation, style = MaterialTheme.typography.bodyLarge)
            Button(onClick = { index++; answer = null }, Modifier.fillMaxWidth()) {
                Text(if (index + 1 < items.size) "Suivant" else "Voir mon score")
            }
        }
    }
}

// ------------------------------------------------------------------ Texte à trous

@Composable
private fun FillBlankGame(theme: Theme, key: Int, color: Color, onFinish: (Int, Int) -> Unit, onReplay: () -> Unit, onBack: () -> Unit) {
    val items = remember(key) { theme.games?.fillBlanks.orEmpty().shuffled() }
    var index by rememberSaveable(key) { mutableIntStateOf(0) }
    var input by rememberSaveable(key, index) { mutableStateOf("") }
    var checked by rememberSaveable(key, index) { mutableStateOf<Boolean?>(null) }
    var showHint by rememberSaveable(key, index) { mutableStateOf(false) }
    var score by rememberSaveable(key) { mutableIntStateOf(0) }
    if (index >= items.size) {
        GameOver(score, items.size, key, onFinish, onReplay, onBack)
        return
    }
    val item = items[index]
    val check = {
        if (checked == null && input.isNotBlank()) {
            val ok = AnswerCheck.isCorrect(input, item.answer, item.alternatives)
            checked = ok
            if (ok) score++
        }
    }
    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Progress(index, items.size, color)
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = color.copy(alpha = 0.12f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            // Le trou est montré « _____ », puis rempli par la bonne réponse une fois vérifié.
            val shown = item.sentence.replace("___", if (checked != null) "【${item.answer}】" else "_____")
            MathText(shown, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(22.dp))
        }
        OutlinedTextField(
            value = input,
            onValueChange = { if (checked == null) input = it },
            label = { Text("Le mot manquant") },
            singleLine = true,
            enabled = checked == null,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { check() }),
            modifier = Modifier.fillMaxWidth(),
        )
        when (checked) {
            null -> {
                Button(onClick = check, enabled = input.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text("Valider") }
                if (item.hint.isNotBlank()) {
                    TextButton(onClick = { showHint = !showHint }) { MathText(if (showHint) "💡 ${item.hint}" else "Besoin d'un indice ?") }
                }
                TextButton(onClick = { checked = false }) { Text("Je ne sais pas, voir la réponse") }
            }
            else -> {
                Text(
                    if (checked == true) "Bonne réponse !" else "La réponse était : ${item.answer}",
                    color = if (checked == true) Good else Bad, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium,
                )
                Button(onClick = { index++ }, Modifier.fillMaxWidth()) {
                    Text(if (index + 1 < items.size) "Suivant" else "Voir mon score")
                }
            }
        }
    }
}

// ------------------------------------------------------------------ Associer

@Composable
private fun MatchGame(theme: Theme, key: Int, color: Color, onFinish: (Int, Int) -> Unit, onReplay: () -> Unit, onBack: () -> Unit) {
    val pairs = remember(key) { matchPairs(theme).shuffled() }
    val definitions = remember(key) { pairs.indices.shuffled() }
    val matched = remember(key) { mutableStateListOf<Int>() }
    var selectedTerm by remember(key) { mutableStateOf<Int?>(null) }
    var wrong by remember(key) { mutableStateOf<Pair<Int, Int>?>(null) }
    var errors by remember(key) { mutableIntStateOf(0) }

    LaunchedEffect(wrong) {
        if (wrong != null) {
            delay(700)
            wrong = null
        }
    }
    if (matched.size == pairs.size) {
        GameOver((pairs.size - errors).coerceAtLeast(0), pairs.size, key, onFinish, onReplay, onBack)
        return
    }
    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Progress(matched.size, pairs.size, color)
        Text("Touche un mot, puis sa définition. Erreurs : $errors", style = MaterialTheme.typography.bodyMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.weight(0.42f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                pairs.forEachIndexed { i, (term, _) ->
                    MatchTile(
                        text = term,
                        bold = true,
                        state = when {
                            i in matched -> TileState.DONE
                            wrong?.first == i -> TileState.WRONG
                            selectedTerm == i -> TileState.SELECTED
                            else -> TileState.IDLE
                        },
                        color = color,
                    ) { if (i !in matched && wrong == null) selectedTerm = i }
                }
            }
            Column(Modifier.weight(0.58f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                definitions.forEach { d ->
                    MatchTile(
                        text = pairs[d].second,
                        bold = false,
                        state = when {
                            d in matched -> TileState.DONE
                            wrong?.second == d -> TileState.WRONG
                            else -> TileState.IDLE
                        },
                        color = color,
                    ) {
                        val t = selectedTerm ?: return@MatchTile
                        if (d in matched || wrong != null) return@MatchTile
                        if (t == d) {
                            matched.add(d)
                        } else {
                            errors++
                            wrong = t to d
                        }
                        selectedTerm = null
                    }
                }
            }
        }
    }
}

private enum class TileState { IDLE, SELECTED, DONE, WRONG }

@Composable
private fun MatchTile(text: String, bold: Boolean, state: TileState, color: Color, onClick: () -> Unit) {
    val (bg, border) = when (state) {
        TileState.IDLE -> MaterialTheme.colorScheme.surface to MaterialTheme.colorScheme.outlineVariant
        TileState.SELECTED -> color.copy(alpha = 0.18f) to color
        TileState.DONE -> Good.copy(alpha = 0.15f) to Good
        TileState.WRONG -> Bad.copy(alpha = 0.15f) to Bad
    }
    Card(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(enabled = state != TileState.DONE, onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(2.dp, border),
        colors = CardDefaults.cardColors(containerColor = bg),
    ) {
        Box(Modifier.fillMaxWidth().padding(10.dp), contentAlignment = Alignment.CenterStart) {
            MathText(
                (if (state == TileState.DONE) "✓ " else "") + text,
                style = if (bold) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.bodyMedium,
                fontWeight = if (bold) FontWeight.Bold else null,
            )
        }
    }
}

// ------------------------------------------------------------------ Cartes mémoire

@Composable
private fun FlashcardsGame(theme: Theme, key: Int, color: Color, onFinish: (Int, Int) -> Unit, onReplay: () -> Unit, onBack: () -> Unit) {
    val deck = remember(key) { theme.games?.flashcards.orEmpty().shuffled() }
    // File de révision : une carte « à revoir » repasse une fois en fin de paquet.
    val queue = remember(key) { mutableStateListOf<Flashcard>().apply { addAll(deck) } }
    val retried = remember(key) { mutableStateListOf<Flashcard>() }
    var known by remember(key) { mutableIntStateOf(0) }
    var turn by remember(key) { mutableIntStateOf(0) }
    var flipped by remember(key, turn) { mutableStateOf(false) }
    val rotation by animateFloatAsState(if (flipped) 180f else 0f, tween(400), label = "flip")

    if (queue.isEmpty()) {
        GameOver(known, deck.size, key, onFinish, onReplay, onBack)
        return
    }
    val card = queue.first()
    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Progress(deck.size - queue.size, deck.size, color)
        Card(
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(containerColor = if (rotation > 90f) color else color.copy(alpha = 0.14f)),
            modifier = Modifier
                .fillMaxWidth()
                .height(260.dp)
                .graphicsLayer { rotationY = rotation; cameraDistance = 12f * density }
                .clickable { flipped = !flipped },
        ) {
            Box(
                Modifier.fillMaxSize().padding(24.dp).graphicsLayer { rotationY = if (rotation > 90f) 180f else 0f },
                contentAlignment = Alignment.Center,
            ) {
                if (rotation <= 90f) {
                    MathText(card.front, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                } else {
                    MathText(card.back, style = MaterialTheme.typography.titleLarge, color = Color.White)
                }
            }
        }
        Text(
            if (flipped) "Tu le savais ?" else "Touche la carte pour la retourner",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
        if (flipped) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = {
                    turn++
                    queue.removeAt(0)
                    if (card !in retried) {
                        retried.add(card)
                        queue.add(card)
                    }
                }, modifier = Modifier.weight(1f).height(56.dp)) { Text("🔁 À revoir") }
                Button(onClick = {
                    turn++
                    queue.removeAt(0)
                    if (card !in retried) known++
                }, colors = ButtonDefaults.buttonColors(containerColor = Good), modifier = Modifier.weight(1f).height(56.dp)) {
                    Text("✅ Je savais")
                }
            }
        }
        Text(
            "+${Gamification.XP_GAME_PER_CORRECT} XP par carte sue du premier coup",
            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
    }
}

/** Grille des jeux sur la fiche d'un thème. */
@Composable
fun GamesGrid(
    course: Course,
    theme: Theme,
    onQuiz: () -> Unit,
    onExercises: () -> Unit,
    onGame: (GameKind) -> Unit,
    onRunner: () -> Unit,
) {
    val color = subjectColor(course.subject)
    data class Tile(val emoji: String, val title: String, val subtitle: String, val ready: Boolean, val onClick: () -> Unit)
    val tiles = listOf(Tile("🧩", "Quiz", "QCM corrigé", theme.quiz.isNotEmpty(), onQuiz)) +
        GameKind.entries.map { k -> Tile(k.emoji, k.title, k.subtitle, gameReady(theme, k)) { onGame(k) } } +
        Tile("🏃", "Course aux portes", "Les questions de la fiche", theme.quiz.isNotEmpty() || theme.games?.trueFalse.orEmpty().isNotEmpty(), onRunner) +
        Tile("📝", "Exercices", "Avec correction", theme.exercises.isNotEmpty(), onExercises)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionTitle("🎮 Révise en jouant")
        tiles.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { t ->
                    Card(
                        Modifier.weight(1f).height(96.dp).clickable(onClick = t.onClick),
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = color.copy(alpha = if (t.ready) 0.18f else 0.08f)),
                    ) {
                        Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.SpaceBetween) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(t.emoji, fontSize = 24.sp)
                                Spacer(Modifier.padding(start = 6.dp))
                                Text(t.title, fontWeight = FontWeight.Bold, color = color)
                            }
                            Text(
                                if (t.ready) t.subtitle else "À générer ✨",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}
