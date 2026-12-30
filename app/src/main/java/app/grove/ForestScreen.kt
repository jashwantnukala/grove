package app.grove

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.grove.rules.*
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val forestDate = DateTimeFormatter.ofPattern("MMM d", Locale.getDefault())

@Composable
fun ForestScreen(all: List<Done>, today: Long, leaves: Int, trees: List<Grown>) {
    val goals = Goals(LocalContext.current)
    val achieved = Forest.achievements(all, today) { goals.on(it) }
    val nextSpecies = Species.entries.firstOrNull { it.cost > leaves }
    val lastUnlocked = Species.entries.last { it.cost <= leaves }
    val livingTrees = trees.count { it.species != null }
    val wiltedSaplings = trees.size - livingTrees

    LazyColumn(
        Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp)
    ) {
        item {
            Text("Your forest", style = MaterialTheme.typography.headlineLarge)
            Text("Every tree marks focus time you chose to give yourself.")
        }
        item {
            GCard {
                ForestLandscape(trees)
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("$livingTrees ${if (livingTrees == 1) "tree" else "trees"}", style = MaterialTheme.typography.titleLarge)
                        if (wiltedSaplings > 0) Text("$wiltedSaplings wilted saplings")
                    }
                    Text("$leaves Leaves", color = AmberInk, style = MaterialTheme.typography.titleLarge)
                }
            }
        }
        if (nextSpecies != null) item {
            GCard {
                Text("A grove that grows with you", style = MaterialTheme.typography.titleLarge)
                Text("${nextSpecies.cost - leaves} more Leaves unlock ${nextSpecies.name}.")
                val unlockProgress = ((leaves - lastUnlocked.cost).toFloat() /
                    (nextSpecies.cost - lastUnlocked.cost)).coerceIn(0f, 1f)
                LinearProgressIndicator(
                    progress = unlockProgress,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        } else item {
            GCard {
                Text("Every tree species is unlocked.", style = MaterialTheme.typography.titleLarge)
                Text("Keep growing your forest one honest session at a time.")
            }
        }
        if (trees.isEmpty()) item {
            GCard {
                Text("Your first tree is waiting", style = MaterialTheme.typography.titleLarge)
                Text("Complete a focus session of at least 10 minutes to plant it. Short sessions still count toward your daily goal.")
            }
        } else {
            item { Text("Trees you've grown", style = MaterialTheme.typography.titleLarge) }
            itemsIndexed(trees.asReversed()) { _, tree ->
                GCard {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TreeArt(tree)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                if (tree.species == null) "Wilted sapling" else "${tree.species.name} tree",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text("${tree.minutes} focus ${if (tree.minutes == 1) "minute" else "minutes"}")
                            Text(LocalDate.ofEpochDay(tree.day).format(forestDate))
                            if (tree.species == null) Text("This session ended early; it earned no Leaves.")
                        }
                    }
                }
            }
        }
        item {
            GCard {
                Text("Milestones", style = MaterialTheme.typography.titleLarge)
                achieved.forEach { (name, complete) ->
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(name, Modifier.weight(1f))
                        Text(
                            if (complete) "Reached" else "In progress",
                            color = if (complete) AmberInk else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ForestLandscape(trees: List<Grown>) {
    val dark = isSystemInDarkTheme()
    val sky = if (dark) Color(0xFF263A35) else Color(0xFFDCEBE0)
    val farHill = if (dark) Color(0xFF3A5C4B) else Color(0xFFA9C6A6)
    val nearHill = if (dark) Color(0xFF294A3B) else Color(0xFF70966E)
    Canvas(
        Modifier.fillMaxWidth().height(190.dp).semantics {
            contentDescription = "Illustration of Grove's forest with ${trees.size} planted sessions"
        }
    ) {
        drawRect(sky)
        drawCircle(
            color = if (dark) Color(0xFFE8C980) else Color(0xFFF2C879),
            radius = size.minDimension * 0.085f,
            center = Offset(size.width * 0.82f, size.height * 0.22f)
        )
        val distant = Path().apply {
            moveTo(0f, size.height * 0.68f)
            quadraticTo(size.width * 0.20f, size.height * 0.40f, size.width * 0.39f, size.height * 0.63f)
            quadraticTo(size.width * 0.68f, size.height * 0.31f, size.width, size.height * 0.62f)
            lineTo(size.width, size.height)
            lineTo(0f, size.height)
            close()
        }
        drawPath(distant, farHill)
        val foreground = Path().apply {
            moveTo(0f, size.height * 0.83f)
            quadraticTo(size.width * 0.20f, size.height * 0.57f, size.width * 0.51f, size.height * 0.78f)
            quadraticTo(size.width * 0.79f, size.height * 0.94f, size.width, size.height * 0.69f)
            lineTo(size.width, size.height)
            lineTo(0f, size.height)
            close()
        }
        drawPath(foreground, nearHill)

        val visibleTrees = trees.takeLast(6)
        val trail = Path().apply {
            moveTo(size.width * 0.58f, size.height)
            quadraticTo(size.width * 0.53f, size.height * 0.88f, size.width * 0.63f, size.height * 0.78f)
        }
        drawPath(
            trail,
            Color(0xFFD9C9A6).copy(alpha = if (dark) 0.42f else 0.8f),
            style = Stroke(size.width * 0.06f, cap = StrokeCap.Round)
        )
        visibleTrees.forEachIndexed { index, tree ->
            val count = visibleTrees.size
            val x = size.width * ((index + 1f) / (count + 1f))
            val baseline = size.height * (0.77f + ((index % 2) * 0.08f))
            val growth = (tree.minutes / 90f).coerceIn(0.35f, 1f)
            val height = size.height * (0.24f + 0.25f * growth)
            drawForestTree(x, baseline, height, tree.species)
        }
    }
}

@Composable
private fun TreeArt(tree: Grown) {
    val label = if (tree.species == null) "Wilted sapling" else "${tree.species.name} tree"
    Canvas(
        Modifier.size(width = 88.dp, height = 104.dp).semantics {
            contentDescription = "$label, grown from ${tree.minutes} focus minutes"
        }
    ) {
        val height = size.height * (0.50f + (tree.minutes / 180f).coerceIn(0f, 0.5f))
        val baseline = size.height * 0.91f
        drawOval(
            Color(0xFF352D25).copy(alpha = 0.12f),
            Offset(size.width * 0.22f, baseline - size.height * 0.035f),
            Size(size.width * 0.56f, size.height * 0.07f)
        )
        drawForestTree(size.width / 2f, baseline, height, tree.species)
        val grass = if (tree.species == null) Color(0xFF8F9B78) else Color(0xFF78A16D)
        drawLine(grass, Offset(size.width * 0.15f, baseline), Offset(size.width * 0.30f, baseline - size.height * 0.05f), 2.dp.toPx(), StrokeCap.Round)
        drawLine(grass, Offset(size.width * 0.85f, baseline), Offset(size.width * 0.70f, baseline - size.height * 0.05f), 2.dp.toPx(), StrokeCap.Round)
    }
}

private fun DrawScope.drawForestTree(x: Float, baseline: Float, height: Float, species: Species?) {
    val trunk = if (species == null) Color(0xFF8A7766) else Color(0xFF76543A)
    val crown = when (species) {
        null -> Color(0xFF9A9A7E)
        Species.Oak -> Color(0xFF2F6B45)
        Species.Pine -> Color(0xFF245B50)
        Species.Blossom -> Color(0xFFCE8293)
        Species.Maple -> Color(0xFFB85D3C)
    }
    val trunkWidth = (height * 0.105f).coerceAtLeast(2f)
    val trunkTop = baseline - height * 0.47f
    drawRect(trunk, Offset(x - trunkWidth / 2f, trunkTop), Size(trunkWidth, baseline - trunkTop))
    drawLine(
        trunk.copy(alpha = 0.75f),
        Offset(x, baseline - height * 0.19f),
        Offset(x - height * 0.12f, baseline - height * 0.33f),
        (trunkWidth * 0.55f).coerceAtLeast(1.5f),
        StrokeCap.Round
    )
    drawLine(
        trunk.copy(alpha = 0.75f),
        Offset(x, baseline - height * 0.24f),
        Offset(x + height * 0.12f, baseline - height * 0.37f),
        (trunkWidth * 0.55f).coerceAtLeast(1.5f),
        StrokeCap.Round
    )
    when (species) {
        Species.Pine -> {
            for (tier in 0..2) {
                val top = baseline - height * (0.96f - tier * 0.22f)
                val bottom = baseline - height * (0.43f - tier * 0.035f)
                val width = height * (0.22f + tier * 0.055f)
                val bough = Path().apply {
                    moveTo(x, top)
                    lineTo(x + width, bottom)
                    lineTo(x - width, bottom)
                    close()
                }
                drawPath(bough, if (tier == 1) crown.copy(alpha = 0.88f) else crown)
            }
        }
        null -> {
            drawCircle(crown, height * 0.12f, Offset(x, baseline - height * 0.53f))
            drawCircle(crown.copy(alpha = 0.82f), height * 0.10f, Offset(x - height * 0.10f, baseline - height * 0.55f))
            drawCircle(crown.copy(alpha = 0.82f), height * 0.10f, Offset(x + height * 0.10f, baseline - height * 0.55f))
        }
        else -> {
            val center = Offset(x, baseline - height * 0.64f)
            val radius = height * 0.22f
            drawCircle(crown.copy(alpha = 0.88f), radius * 0.74f, Offset(center.x - radius * 0.78f, center.y + radius * 0.12f))
            drawCircle(crown, radius * 0.78f, Offset(center.x + radius * 0.78f, center.y + radius * 0.12f))
            drawCircle(crown, radius, center)
            drawCircle(crown.copy(alpha = 0.92f), radius * 0.72f, Offset(center.x, center.y - radius * 0.72f))
            if (species == Species.Blossom) {
                val blossom = Color(0xFFFFE5E8)
                listOf(
                    Offset(center.x - radius * 0.55f, center.y - radius * 0.30f),
                    Offset(center.x + radius * 0.42f, center.y - radius * 0.38f),
                    Offset(center.x + radius * 0.12f, center.y + radius * 0.52f)
                ).forEach { drawCircle(blossom, height * 0.025f, it) }
            }
        }
    }
}
