package fr.mescours.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.mescours.app.game.runner.GameItem
import fr.mescours.app.game.runner.MathGenerator
import fr.mescours.app.game.runner.Trophies
import fr.mescours.app.game.runner.gradeLevel
import fr.mescours.app.model.ChildProgress
import fr.mescours.app.ui.AppViewModel

private const val CHRONO_SECONDS = 60f
private val Good = Color(0xFF2F9E44)
private val Bad = Color(0xFFE03131)

/** Contre-la-montre de calcul mental : le plus de bonnes réponses en 60 secondes, au pavé numérique. */
@Composable
fun ChronoScreen(vm: AppViewModel, onBack: () -> Unit) {
    val library by vm.library.collectAsState()
    val selectedId by vm.selectedChildId.collectAsState()
    val child = library.children.find { it.id == selectedId } ?: library.children.firstOrNull()
    val progress = child?.let { library.progress[it.id] } ?: ChildProgress()
    val level = gradeLevel(child?.grade ?: "6e")

    var round by remember { mutableIntStateOf(0) }
    val generator = remember(round, level) { MathGenerator(level) }
    var started by remember(round) { mutableStateOf(false) }
    var over by remember(round) { mutableStateOf(false) }
    var timeLeft by remember(round) { mutableFloatStateOf(CHRONO_SECONDS) }
    var item by remember(round) { mutableStateOf<GameItem?>(null) }
    var input by remember(round) { mutableStateOf("") }
    var correct by remember(round) { mutableIntStateOf(0) }
    var attempted by remember(round) { mutableIntStateOf(0) }
    var streak by remember(round) { mutableIntStateOf(0) }
    /** Correction affichée brièvement après une réponse (null = rien). */
    var flash by remember(round) { mutableStateOf<Pair<Boolean, String>?>(null) }
    var flashLeft by remember(round) { mutableFloatStateOf(0f) }

    fun answerOf(i: GameItem) = i.choices[i.correct]

    fun validate() {
        val current = item ?: return
        if (input.isEmpty() || flash != null || over) return
        attempted++
        val ok = input == answerOf(current)
        if (ok) {
            correct++
            streak++
        } else {
            streak = 0
        }
        flash = ok to "${current.prompt.removeSuffix(" = ?")} = ${answerOf(current)}"
        flashLeft = if (ok) 0.25f else 0.9f
    }

    LaunchedEffect(round, started) {
        if (!started) return@LaunchedEffect
        var last = 0L
        while (!over) {
            withFrameNanos { now ->
                val dt = if (last == 0L) 0f else ((now - last) / 1_000_000_000f).coerceAtMost(0.1f)
                last = now
                timeLeft -= dt
                if (flash != null) {
                    flashLeft -= dt
                    if (flashLeft <= 0f) {
                        flash = null
                        input = ""
                        item = generator.next()
                    }
                }
                if (timeLeft <= 0f) {
                    timeLeft = 0f
                    over = true
                }
            }
        }
    }

    Scaffold(topBar = { BackTopBar("⏱️ Contre-la-montre", onBack) }) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when {
                !started -> {
                    Spacer(Modifier.height(24.dp))
                    Text("⏱️", fontSize = 64.sp)
                    Text("60 secondes de calcul mental", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center)
                    Text("Tape la réponse au pavé : elle est validée dès que tu as écrit assez de chiffres. " +
                        "Record actuel : ${progress.chronoBest} calculs.", textAlign = TextAlign.Center)
                    Button(onClick = { item = generator.next(); started = true }, Modifier.fillMaxWidth()) { Text("C'est parti !") }
                }
                over -> {
                    LaunchedEffect(round) { vm.recordChrono(correct, attempted) }
                    val trophy = Trophies.chrono(correct)
                    Spacer(Modifier.height(24.dp))
                    Text(trophy?.emoji ?: "💪", fontSize = 64.sp)
                    Text("$correct calculs justes", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
                    trophy?.let { Text("Trophée ${it.label} !", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary) }
                    Text("$attempted réponses · ${if (attempted > 0) correct * 100 / attempted else 0} % de réussite")
                    Trophies.nextGoal(correct, Trophies.CHRONO_CORRECT)?.let { (next, missing) ->
                        Text("Encore $missing calculs pour le trophée ${next.emoji} ${next.label}",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Button(onClick = { round++ }, Modifier.fillMaxWidth()) { Text("Rejouer") }
                    TextButton(onClick = onBack, Modifier.fillMaxWidth()) { Text("Retour") }
                }
                else -> {
                    LinearProgressIndicator(
                        progress = { timeLeft / CHRONO_SECONDS },
                        modifier = Modifier.fillMaxWidth().height(12.dp).clip(RoundedCornerShape(50)),
                        color = if (timeLeft < 10f) Bad else Color(0xFF0C8599),
                        drawStopIndicator = {},
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("⏱️ ${timeLeft.toInt() + 1} s", fontWeight = FontWeight.Bold)
                        Text("✅ $correct" + if (streak >= 3) "  🔥 $streak" else "", fontWeight = FontWeight.Bold)
                    }
                    val current = item
                    Card(
                        Modifier.fillMaxWidth().widthIn(max = 520.dp),
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = when (flash?.first) {
                                true -> Good.copy(alpha = 0.18f)
                                false -> Bad.copy(alpha = 0.18f)
                                null -> MaterialTheme.colorScheme.surfaceVariant
                            },
                        ),
                    ) {
                        Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                flash?.second ?: (current?.prompt?.removeSuffix(" = ?")?.plus(" = ") ?: ""),
                                style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center,
                            )
                            Text(
                                if (flash == null) input.ifEmpty { "…" } else if (flash?.first == true) "✓" else "✗ $input",
                                fontSize = 40.sp, fontWeight = FontWeight.ExtraBold,
                                color = when (flash?.first) { true -> Good; false -> Bad; null -> MaterialTheme.colorScheme.primary },
                            )
                        }
                    }
                    Keypad(
                        onDigit = { d ->
                            val answer = current?.let(::answerOf) ?: return@Keypad
                            if (flash != null || input.length >= 6) return@Keypad
                            input += d
                            if (input.length >= answer.length) validate()
                        },
                        onDelete = { if (flash == null) input = input.dropLast(1) },
                        onValidate = { validate() },
                    )
                }
            }
        }
    }
}

@Composable
private fun Keypad(onDigit: (String) -> Unit, onDelete: () -> Unit, onValidate: () -> Unit) {
    val rows = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("⌫", "0", "✓"))
    Column(Modifier.widthIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { key ->
                    Button(
                        onClick = {
                            when (key) {
                                "⌫" -> onDelete()
                                "✓" -> onValidate()
                                else -> onDigit(key)
                            }
                        },
                        colors = when (key) {
                            "✓" -> ButtonDefaults.buttonColors(containerColor = Good)
                            "⌫" -> ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
                            else -> ButtonDefaults.buttonColors()
                        },
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.weight(1f).height(64.dp),
                    ) { Text(key, fontSize = 26.sp, fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}
