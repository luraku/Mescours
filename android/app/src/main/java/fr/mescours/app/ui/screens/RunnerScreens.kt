package fr.mescours.app.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.mescours.app.game.runner.ConjugationGenerator
import fr.mescours.app.game.runner.CourseItems
import fr.mescours.app.game.runner.GameItem
import fr.mescours.app.game.runner.MathGenerator
import fr.mescours.app.game.runner.RunnerEngine
import fr.mescours.app.game.runner.Trophies
import fr.mescours.app.game.runner.Trophy
import fr.mescours.app.game.runner.gradeLevel
import fr.mescours.app.model.ChildProgress
import fr.mescours.app.model.formatSeconds
import fr.mescours.app.ui.AppViewModel
import kotlin.math.sin

/** Univers graphique (original) de chaque mode de course. */
private data class RunnerTheme(val sky: Color, val horizon: Color, val ground: Color, val road: Color, val accent: Color)

private fun themeFor(mode: String) = when {
    mode == "calc" -> RunnerTheme(Color(0xFF8EC5FF), Color(0xFFE3F2FF), Color(0xFF9BD67A), Color(0xFFF4E9D4), Color(0xFF3D7BFF))
    mode == "conj" -> RunnerTheme(Color(0xFFB9A7FF), Color(0xFFF1ECFF), Color(0xFFDCD3FF), Color(0xFFFFFFFF), Color(0xFF7048E8))
    else -> RunnerTheme(Color(0xFFFFB38A), Color(0xFFFFF1E6), Color(0xFFFFE0A8), Color(0xFFFFFBF2), Color(0xFFE8590C))
}

private fun modeLabel(mode: String) = when (mode) {
    "calc" -> "Calcul mental"
    "conj" -> "Conjugaison"
    else -> "Mes cours"
}

/** Choix du style (classique / infini), du contenu, et accès au contre-la-montre. */
@Composable
fun RunnerMenuScreen(vm: AppViewModel, onBack: () -> Unit, onPlay: (mode: String, style: String) -> Unit, onChrono: () -> Unit) {
    val library by vm.library.collectAsState()
    val selectedId by vm.selectedChildId.collectAsState()
    val child = library.children.find { it.id == selectedId } ?: library.children.firstOrNull()
    val progress = child?.let { library.progress[it.id] } ?: ChildProgress()
    val courseQuestions = remember(library, child) {
        CourseItems.from(library.courses.filter { it.childId == child?.id }).size
    }
    var style by rememberSaveable { mutableStateOf("classic") }
    val englishQuizzes = remember(library, child) {
        CourseItems.englishQuizThemes(library.courses.filter { it.childId == child?.id })
    }

    Scaffold(topBar = { BackTopBar("🏃 Course aux portes", onBack) }) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                "Glisse à gauche ou à droite pour passer par la porte de la bonne réponse. La course ralentit " +
                    "à l'approche des panneaux pour te laisser réfléchir. Ramasse les pièces 🪙, évite les barrières 🚧 !",
                style = MaterialTheme.typography.bodyMedium,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = style == "classic", onClick = { style = "classic" },
                    label = { Text("🏁 Classique · 20 portes") })
                FilterChip(selected = style == "endless", onClick = { style = "endless" },
                    label = { Text("♾️ Infini · survie") })
            }
            Text(
                if (style == "classic") "Le score mélange bonnes portes (×combo) et pièces : vise les trophées !"
                else "Tiens le plus longtemps possible : la vitesse augmente, ton temps de survie est le record à battre.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (englishQuizzes.isNotEmpty()) {
                Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF3BF))) {
                    Column(Modifier.padding(16.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("🇬🇧 ${englishQuizzes.size} fiche(s) ont un quiz en anglais", fontWeight = FontWeight.Bold)
                        Text("Ils ont été générés avant le passage au français : la course les ignore. " +
                            "Régénère-les pour retrouver leurs questions en français.", style = MaterialTheme.typography.bodySmall)
                        Button(onClick = { vm.regenerateQuizzes(englishQuizzes) }) { Text("Régénérer en français") }
                    }
                }
            }
            listOf("calc" to "🔢", "conj" to "📖", "cours" to "📚").forEach { (mode, emoji) ->
                val enabled = mode != "cours" || courseQuestions > 0
                val key = Trophies.key(style, mode)
                val trophy = Trophy.ofRank(progress.trophies[key] ?: 0)
                ModeCard(
                    emoji, modeLabel(mode),
                    when (mode) {
                        "calc" -> "Additions, tables, divisions… niveau ${child?.grade ?: "6e"}"
                        "conj" -> "Présent, futur, imparfait selon la classe"
                        else -> if (courseQuestions > 0) "$courseQuestions questions tirées des quiz et des vrai/faux"
                        else "Génère d'abord des quiz ou des jeux sur tes fiches"
                    },
                    themeFor(mode).accent, enabled, trophy,
                ) { onPlay(mode, style) }
            }
            ModeCard(
                "⏱️", "Contre-la-montre", "Calcul mental : le plus de bonnes réponses en 60 secondes",
                Color(0xFF0C8599), true, Trophy.ofRank(progress.trophies["chrono"] ?: 0), onChrono,
            )
            Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(16.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("🏆 Records", fontWeight = FontWeight.Bold)
                    Text("Classique : ${progress.runnerBest} points · plus long combo ${progress.runnerBestCombo}")
                    Text("Infini : ${formatSeconds(progress.runnerBestSurvival)} de survie")
                    Text("Contre-la-montre : ${progress.chronoBest} calculs en 60 s")
                    Text("Pièces ramassées : ${progress.coinsTotal} 🪙")
                }
            }
        }
    }
}

@Composable
private fun ModeCard(
    emoji: String, title: String, subtitle: String, color: Color, enabled: Boolean, trophy: Trophy?, onClick: () -> Unit,
) {
    Card(
        Modifier.fillMaxWidth().clickable(enabled = enabled, onClick = onClick),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = color.copy(alpha = if (enabled) 0.16f else 0.06f)),
    ) {
        Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(emoji, fontSize = 36.sp)
            Spacer(Modifier.padding(start = 14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = color)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (trophy != null) Text(trophy.emoji, fontSize = 30.sp)
        }
    }
}

/**
 * Partie de course aux portes. [mode] : `calc`, `conj`, `cours`, ou `theme:<courseId>:<themeId>`
 * (questions d'une seule fiche) ; [styleId] : `classic` ou `endless`.
 */
@Composable
fun RunnerGameScreen(vm: AppViewModel, mode: String, styleId: String, onBack: () -> Unit) {
    val library by vm.library.collectAsState()
    val selectedId by vm.selectedChildId.collectAsState()
    val child = library.children.find { it.id == selectedId } ?: library.children.firstOrNull()
    val level = gradeLevel(child?.grade ?: "6e")
    val style = if (styleId == "endless") RunnerEngine.Style.ENDLESS else RunnerEngine.Style.CLASSIC
    val baseMode = mode.substringBefore(':').let { if (it == "theme") "cours" else it }
    var round by remember { mutableIntStateOf(0) }

    val engine = remember(round) {
        val source: () -> GameItem? = when (baseMode) {
            "calc" -> MathGenerator(level)::next
            "conj" -> ConjugationGenerator(level)::next
            else -> {
                val courses = if (mode.startsWith("theme:")) {
                    val (_, courseId, themeId) = mode.split(":", limit = 3) + listOf("", "")
                    library.courses.filter { it.id == courseId }
                        .map { c -> c.copy(themes = c.themes.filter { it.id == themeId }) }
                } else {
                    library.courses.filter { it.childId == child?.id }
                }
                val items = CourseItems.from(courses)
                // En mode infini, les questions du cours tournent en boucle.
                var index = 0
                ({
                    when {
                        items.isEmpty() -> null
                        index < items.size -> items[index++]
                        style == RunnerEngine.Style.ENDLESS -> items[index++ % items.size]
                        else -> null
                    }
                })
            }
        }
        RunnerEngine(source, style = style)
    }
    val colors = themeFor(baseMode)
    var frame by remember { mutableLongStateOf(0L) }

    // Boucle de jeu, synchronisée sur l'affichage.
    LaunchedEffect(engine) {
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                if (last != 0L) engine.update((now - last) / 1_000_000_000f)
                last = now
                frame = now
            }
        }
    }

    val laneAnim by animateFloatAsState(
        targetValue = run { frame; engine.lane.toFloat() },
        animationSpec = tween(140),
        label = "lane",
    )

    Box(Modifier.fillMaxSize().background(colors.horizon)) {
        RunnerCanvas(engine, colors, laneAnim, frame)

        // Tête d'écran : vies, pièces, score ou temps, question.
        Column(Modifier.fillMaxWidth().statusBarsPadding().padding(12.dp)) {
            run { frame }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(50))) {
                    Icon(Icons.Default.Close, "Quitter", tint = Color.White)
                }
                Spacer(Modifier.padding(start = 8.dp))
                Text("❤️".repeat(engine.lives.coerceAtLeast(0)) + "🤍".repeat((3 - engine.lives).coerceAtLeast(0)), fontSize = 22.sp)
                Spacer(Modifier.padding(start = 8.dp))
                HudPill("🪙 ${engine.coinsCollected}", Color(0xFFF59F00), big = engine.coinFlash > 0f)
                Spacer(Modifier.weight(1f))
                HudPill(
                    if (style == RunnerEngine.Style.ENDLESS) "⏱️ ${formatSeconds(engine.elapsed.toInt())}"
                    else "${engine.score} pts · ${engine.answered}/${engine.gates}",
                    colors.accent,
                )
                if (engine.multiplier > 1) {
                    Spacer(Modifier.padding(start = 6.dp))
                    HudPill("x${engine.multiplier}", Color(0xFFE03131))
                }
            }
            engine.item?.takeIf { engine.phase != RunnerEngine.Phase.READY }?.let { item ->
                Card(
                    Modifier.padding(top = 10.dp).align(Alignment.CenterHorizontally).widthIn(max = 560.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    elevation = CardDefaults.cardElevation(6.dp),
                ) {
                    Text(
                        item.prompt,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        color = Color(0xFF1E1B3A),
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                    )
                }
            }
            engine.item?.takeIf { engine.phase == RunnerEngine.Phase.RUNNING }?.let { item ->
                AnswerBar(engine, item, colors.accent)
            }
            if (engine.deciding) {
                Text(
                    "⏳ Choisis ta porte !",
                    color = Color.White, fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 6.dp).align(Alignment.CenterHorizontally)
                        .background(colors.accent.copy(alpha = 0.85f), RoundedCornerShape(50))
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                )
            }
            engine.feedback?.let { fb ->
                Text(
                    if (fb.right) "Bravo ! +${10 * engine.multiplier}" else "Oups ! " + fb.explanation.ifBlank { "Ce n'était pas la bonne porte." },
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .padding(top = 8.dp)
                        .align(Alignment.CenterHorizontally)
                        .background(if (fb.right) Color(0xFF2F9E44) else Color(0xFFE03131), RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
            if (engine.hitFlash > 0.6f) {
                Text(
                    "💥 Aïe, une barrière !",
                    color = Color.White, fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 8.dp).align(Alignment.CenterHorizontally)
                        .background(Color(0xFFE03131), RoundedCornerShape(14.dp)).padding(horizontal = 14.dp, vertical = 6.dp),
                )
            }
        }

        when (engine.phase) {
            RunnerEngine.Phase.READY -> Overlay {
                Text(if (style == RunnerEngine.Style.ENDLESS) "♾️" else "🏃", fontSize = 56.sp)
                Text("Prêt ?", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
                Text(
                    "Glisse le doigt (ou touche un côté de l'écran) pour changer de voie. " +
                        "Passe par la bonne porte, ramasse les pièces 🪙 et évite les barrières 🚧." +
                        if (style == RunnerEngine.Style.ENDLESS) " Tiens le plus longtemps possible !" else "",
                    textAlign = TextAlign.Center,
                )
                Button(onClick = { engine.start() }, Modifier.fillMaxWidth()) { Text("C'est parti !") }
            }
            RunnerEngine.Phase.OVER -> {
                val seconds = engine.elapsed.toInt()
                val endless = style == RunnerEngine.Style.ENDLESS
                LaunchedEffect(engine) {
                    if (engine.answered > 0 || seconds > 0) {
                        vm.recordRunner(baseMode, styleId, engine.correct, engine.answered, engine.score,
                            engine.bestCombo, engine.coinsCollected, seconds)
                    }
                }
                val trophy = if (endless) Trophies.endless(seconds) else Trophies.classic(engine.score)
                val goal = if (endless) Trophies.nextGoal(seconds, Trophies.ENDLESS_SECONDS)
                else Trophies.nextGoal(engine.score, Trophies.CLASSIC_SCORE)
                Overlay {
                    Text(trophy?.emoji ?: if (engine.lives > 0) "🏁" else "💥", fontSize = 56.sp)
                    Text(
                        if (endless) formatSeconds(seconds) + " de survie" else "${engine.score} points",
                        style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center,
                    )
                    trophy?.let { Text("Trophée ${it.label} !", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary) }
                    if (engine.answered == 0 && !endless) {
                        Text("Aucune question disponible pour cette course.", textAlign = TextAlign.Center)
                    } else {
                        Text(
                            "${engine.correct} bonnes portes sur ${engine.answered} · ${engine.coinsCollected} pièces 🪙 · " +
                                "meilleur combo ${engine.bestCombo}",
                            textAlign = TextAlign.Center,
                        )
                    }
                    goal?.let { (next, missing) ->
                        Text(
                            "Encore " + (if (endless) formatSeconds(missing) else "$missing points") + " pour le trophée ${next.emoji} ${next.label}",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                    Button(onClick = { round++ }, Modifier.fillMaxWidth()) { Text("Rejouer") }
                    TextButton(onClick = onBack, Modifier.fillMaxWidth()) { Text("Retour") }
                }
            }
            else -> Unit
        }
    }
}

/**
 * Les réponses en grand, alignées sur les trois voies (gauche, milieu, droite) : la voie du joueur
 * est surlignée, et toucher une réponse amène la mascotte sur sa voie.
 */
@Composable
private fun AnswerBar(engine: RunnerEngine, item: GameItem, accent: Color) {
    val lanes = engine.lanesFor(item)
    Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (laneIndex in 0..2) {
            val choice = lanes.indexOf(laneIndex)
            if (choice < 0) {
                Spacer(Modifier.weight(1f))
                continue
            }
            val selected = engine.lane == laneIndex
            Card(
                Modifier.weight(1f).heightIn(min = 76.dp).clickable { engine.moveTo(laneIndex) },
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(if (selected) 4.dp else 2.dp, if (selected) accent else Color.White),
                colors = CardDefaults.cardColors(containerColor = if (selected) Color(0xFFFFF9DB) else Color.White.copy(alpha = 0.96f)),
                elevation = CardDefaults.cardElevation(if (selected) 8.dp else 3.dp),
            ) {
                Box(Modifier.fillMaxWidth().heightIn(min = 76.dp).padding(8.dp), contentAlignment = Alignment.Center) {
                    Text(
                        item.choices[choice],
                        fontSize = if (item.choices[choice].length > 18) 17.sp else 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF1E1B3A),
                        textAlign = TextAlign.Center,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun HudPill(text: String, color: Color, big: Boolean = false) {
    Text(
        text,
        fontWeight = FontWeight.ExtraBold, color = Color.White, fontSize = if (big) 20.sp else 16.sp,
        modifier = Modifier.background(color, RoundedCornerShape(50)).padding(horizontal = 12.dp, vertical = 6.dp),
    )
}

@Composable
private fun Overlay(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)), contentAlignment = Alignment.Center) {
        Card(
            Modifier.padding(24.dp).widthIn(max = 420.dp),
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
        ) {
            Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                content()
            }
        }
    }
}

/** Piste en perspective, portes, pièces, obstacles et mascotte, dessinés à chaque image. */
@Composable
private fun RunnerCanvas(engine: RunnerEngine, colors: RunnerTheme, laneAnim: Float, frame: Long) {
    val measurer = rememberTextMeasurer()
    Canvas(
        Modifier
            .fillMaxSize()
            .pointerInput(engine) {
                var acc = 0f
                detectHorizontalDragGestures(onDragStart = { acc = 0f }) { _, dx ->
                    acc += dx
                    if (kotlin.math.abs(acc) > 48f) {
                        engine.steer(if (acc > 0) 1 else -1)
                        acc = 0f
                    }
                }
            }
            .pointerInput(engine) {
                detectTapGestures { pos ->
                    when {
                        pos.x < size.width / 3f -> engine.steer(-1)
                        pos.x > size.width * 2f / 3f -> engine.steer(1)
                    }
                }
            },
    ) {
        frame // relit l'état à chaque image
        val w = size.width
        val h = size.height
        val horizon = h * 0.36f
        val cx = w / 2f
        val bottom = h
        fun depth(z: Float) = z * kotlin.math.sqrt(z) // z^1,5 : les objets grossissent assez tôt pour être lus
        fun halfRoad(p: Float) = w * (0.035f + 0.43f * p)
        fun yAt(p: Float) = horizon + (bottom - horizon) * p
        fun laneX(lane: Float, p: Float) = cx + (lane - 1f) * (2f * halfRoad(p) / 3f)
        // Un objet à la distance 0 est au niveau de la mascotte (p = PLAYER_P).
        fun pOf(d: Float): Float? = engine.viewZ(d)?.let { depth(it) * PLAYER_P }

        // Ciel et sol.
        drawRect(Brush.verticalGradient(listOf(colors.sky, colors.horizon), 0f, horizon), size = Size(w, horizon))
        drawRect(Brush.verticalGradient(listOf(colors.ground.copy(alpha = 0.7f), colors.ground), horizon, h),
            topLeft = Offset(0f, horizon), size = Size(w, h - horizon))
        // Soleil et nuages (décor original).
        drawCircle(Color(0xFFFFE066), radius = w * 0.06f, center = Offset(w * 0.82f, horizon * 0.55f))
        listOf(0.18f to 0.45f, 0.55f to 0.3f).forEach { (x, y) ->
            val shift = ((engine.distance * 0.02f + x) % 1.2f) * w
            drawCircle(Color.White.copy(alpha = 0.9f), w * 0.05f, Offset(shift, horizon * y))
            drawCircle(Color.White.copy(alpha = 0.9f), w * 0.035f, Offset(shift + w * 0.05f, horizon * y + 6f))
        }

        // Route.
        val road = Path().apply {
            moveTo(cx - halfRoad(0f), horizon); lineTo(cx + halfRoad(0f), horizon)
            lineTo(cx + halfRoad(1f), bottom); lineTo(cx - halfRoad(1f), bottom); close()
        }
        drawPath(road, colors.road)
        // Séparations de voies en pointillés qui défilent.
        for (sep in listOf(0.5f, 1.5f)) {
            for (k in 0 until 14) {
                val t = ((k / 14f) + engine.distance * 1.6f) % 1f
                val p0 = depth(t); val p1 = depth((t + 0.035f).coerceAtMost(1f))
                drawLine(colors.accent.copy(alpha = 0.35f), Offset(laneX(sep, p0), yAt(p0)), Offset(laneX(sep, p1), yAt(p1)),
                    strokeWidth = 2f + 6f * p0)
            }
        }
        // Bordures : petits arbres qui défilent des deux côtés.
        for (k in 0 until 8) {
            val t = ((k / 8f) + engine.distance * 1.6f) % 1f
            val p = depth(t)
            for (side in listOf(-1f, 1f)) {
                val x = cx + side * (halfRoad(p) + w * 0.04f * (0.3f + p))
                val y = yAt(p)
                drawRect(Color(0xFF8D6E63), Offset(x - 2f - 3f * p, y - 18f * p), Size(4f + 6f * p, 18f * p))
                drawCircle(Color(0xFF51A351), 6f + 26f * p, Offset(x, y - 26f * p))
            }
        }

        // Objets du plus lointain au plus proche (les proches passent devant).
        data class Drawable(val d: Float, val draw: () -> Unit)
        val drawables = mutableListOf<Drawable>()
        val item = engine.item
        if (item != null && engine.phase == RunnerEngine.Phase.RUNNING) {
            pOf(engine.gateD)?.let { p ->
                val lanes = engine.lanesFor(item)
                drawables += Drawable(engine.gateD) {
                    item.choices.forEachIndexed { i, text ->
                        drawGate(measurer, text, laneX(lanes[i].toFloat(), p), yAt(p), 2f * halfRoad(p) / 3f * 0.98f, colors.accent)
                    }
                }
            }
        }
        engine.coins.filter { !it.taken }.forEach { c ->
            pOf(c.d)?.let { p -> drawables += Drawable(c.d) { drawCoin(Offset(laneX(c.lane.toFloat(), p), yAt(p)), halfRoad(p) * 0.09f, engine.distance) } }
        }
        engine.obstacles.filter { !it.hit }.forEach { o ->
            pOf(o.d)?.let { p -> drawables += Drawable(o.d) { drawBarrier(laneX(o.lane.toFloat(), p), yAt(p), 2f * halfRoad(p) / 3f * 0.7f) } }
        }
        drawables.sortedByDescending { it.d }.forEach { it.draw() }

        // Après une porte : la bonne voie s'allume en vert.
        engine.feedback?.let { fb ->
            val x = laneX(fb.correctLane.toFloat(), 0.9f)
            drawRoundRect(Color(0xFF2F9E44).copy(alpha = 0.35f), Offset(x - halfRoad(0.9f) / 3f, yAt(0.7f)),
                Size(2f * halfRoad(0.9f) / 3f, yAt(1f) - yAt(0.7f)), CornerRadius(24f))
        }

        // Mascotte (clignote après un choc).
        val blinking = engine.hitFlash > 0f && ((engine.hitFlash * 10).toInt() % 2 == 0)
        if (!blinking) {
            drawMascot(Offset(laneX(laneAnim, PLAYER_P), yAt(PLAYER_P) + sin(engine.distance * 60f) * 4f), w.coerceAtMost(h) * 0.07f)
        }
    }
}

private const val PLAYER_P = 0.86f

private fun DrawScope.drawGate(measurer: androidx.compose.ui.text.TextMeasurer, text: String, x: Float, y: Float, width: Float, accent: Color) {
    if (width < 12f) return
    val boardH = width * 0.55f
    val postH = width * 0.45f
    // Poteaux.
    drawRect(Color(0xFFB0BEC5), Offset(x - width / 2f + width * 0.06f, y - postH), Size(width * 0.05f, postH))
    drawRect(Color(0xFFB0BEC5), Offset(x + width / 2f - width * 0.11f, y - postH), Size(width * 0.05f, postH))
    // Panneau.
    val top = y - postH - boardH
    drawRoundRect(accent, Offset(x - width / 2f, top), Size(width, boardH), CornerRadius(width * 0.08f))
    drawRoundRect(Color.White, Offset(x - width / 2f + 4f, top + 4f), Size(width - 8f, boardH - 8f), CornerRadius(width * 0.07f))
    if (width < 50f) return
    val fontPx = (boardH * 0.36f).coerceIn(12f, 80f)
    val layout = measurer.measure(
        text,
        style = TextStyle(fontSize = (fontPx / density).sp, fontWeight = FontWeight.Bold, color = Color(0xFF1E1B3A), textAlign = TextAlign.Center),
        constraints = Constraints(maxWidth = (width - 16f).toInt().coerceAtLeast(1)),
        maxLines = 3,
        overflow = TextOverflow.Ellipsis,
    )
    drawText(layout, topLeft = Offset(x - layout.size.width / 2f, top + (boardH - layout.size.height) / 2f))
}

/** Pièce dorée qui tourne sur elle-même. */
private fun DrawScope.drawCoin(center: Offset, r: Float, spin: Float) {
    if (r < 2f) return
    val squash = (0.35f + 0.65f * kotlin.math.abs(sin(spin * 12f)))
    val c = Offset(center.x, center.y - r * 1.6f)
    drawOval(Color.Black.copy(alpha = 0.12f), Offset(center.x - r, center.y - r * 0.2f), Size(2f * r, r * 0.4f))
    drawOval(Color(0xFFF59F00), Offset(c.x - r * squash, c.y - r), Size(2f * r * squash, 2f * r))
    drawOval(Color(0xFFFFD43B), Offset(c.x - r * squash * 0.7f, c.y - r * 0.7f), Size(1.4f * r * squash, 1.4f * r))
}

/** Barrière de chantier rayée (obstacle). */
private fun DrawScope.drawBarrier(x: Float, y: Float, width: Float) {
    if (width < 6f) return
    val h = width * 0.38f
    val top = y - h - width * 0.2f
    drawRect(Color(0xFF6D4C41), Offset(x - width / 2f + width * 0.05f, top), Size(width * 0.06f, h + width * 0.2f))
    drawRect(Color(0xFF6D4C41), Offset(x + width / 2f - width * 0.11f, top), Size(width * 0.06f, h + width * 0.2f))
    drawRoundRect(Color.White, Offset(x - width / 2f, top), Size(width, h), CornerRadius(width * 0.05f))
    val stripes = 5
    for (i in 0 until stripes step 2) {
        drawRect(Color(0xFFFF6B00), Offset(x - width / 2f + i * width / stripes, top), Size(width / stripes, h))
    }
}

/** Mascotte originale de Mes Cours : une petite boule orange avec cartable et toque. */
private fun DrawScope.drawMascot(center: Offset, r: Float) {
    drawOval(Color.Black.copy(alpha = 0.15f), Offset(center.x - r, center.y + r * 0.85f), Size(2f * r, r * 0.4f))
    drawCircle(Color(0xFFFF922B), r, center)
    drawCircle(Color(0xFFFFD8A8), r * 0.55f, Offset(center.x, center.y + r * 0.25f))
    // Cartable.
    drawRoundRect(Color(0xFF5B4CF0), Offset(center.x - r * 1.15f, center.y - r * 0.2f), Size(r * 0.45f, r * 0.8f), CornerRadius(r * 0.15f))
    // Yeux (vus de dos : simples reflets).
    drawCircle(Color.White, r * 0.16f, Offset(center.x - r * 0.35f, center.y - r * 0.3f))
    drawCircle(Color.White, r * 0.16f, Offset(center.x + r * 0.35f, center.y - r * 0.3f))
    // Toque de diplômé.
    val capTop = center.y - r * 1.05f
    drawRect(Color(0xFF1E1B3A), Offset(center.x - r * 0.7f, capTop - r * 0.12f), Size(r * 1.4f, r * 0.24f))
    drawLine(Color(0xFFFFE066), Offset(center.x + r * 0.6f, capTop), Offset(center.x + r * 0.75f, capTop + r * 0.45f), strokeWidth = r * 0.08f)
    drawCircle(Color(0xFF1E1B3A), r * 0.08f, Offset(center.x, capTop), style = Stroke(r * 0.04f))
}
