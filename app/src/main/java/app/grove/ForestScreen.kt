package app.grove

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.grove.rules.*

@Composable
fun ForestScreen(all: List<Done>, today: Long, leaves: Int, trees: List<Grown>) {
    val goals = Goals(LocalContext.current)
    val achieved = Forest.achievements(all, today) { goals.on(it) }
    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text("Forest", style = MaterialTheme.typography.headlineLarge)
            Text("$leaves Leaves", color = Color(0xFFF2A93B))
            Species.entries.firstOrNull { it.cost > leaves }
                ?.let { Text("${it.name} trees unlock at ${it.cost} Leaves") }
            // Scenery: sun at 500 Leaves, pond at 1500.
            Canvas(Modifier.fillMaxWidth().height(90.dp)) {
                drawRect(Color(0xFF8FAF7A), Offset(0f, size.height * .6f), Size(size.width, size.height * .4f))
                if (leaves >= 500) drawCircle(Color(0xFFF2D27A), size.height * .2f, Offset(size.width * .85f, size.height * .25f))
                if (leaves >= 1500) drawOval(Color(0xFF6FA8C7), Offset(size.width * .15f, size.height * .7f),
                    Size(size.width * .3f, size.height * .2f))
            }
            Text("Sun at 500 Leaves, pond at 1500.")
            if (trees.isEmpty()) Text("Finish a session of 10 minutes or more to plant your first tree.")
        }
        items(trees.asReversed().chunked(3)) { row ->
            GCard {
                Row {
                    row.forEach { tree ->
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            TreeArt(tree)
                            Text(tree.species?.name ?: "Wilted")
                            Text("${tree.minutes} min", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
        item {
            GCard {
                Text("Achievements", style = MaterialTheme.typography.titleLarge)
                achieved.forEach { (name, done) ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(name)
                        Text(if (done) "Done" else "Not yet", color = if (done) Amber else Color.Gray)
                    }
                }
            }
        }
    }
}

@Composable
private fun TreeArt(t: Grown) {
    Canvas(Modifier.size(80.dp)) {
        val h = size.height * if (t.species == null) 0.35f else (t.minutes / 60f).coerceIn(0.5f, 1f)
        val x = size.width / 2
        val base = size.height
        drawRect(Color(0xFF7A5637), Offset(x - h * .05f, base - h * .45f), Size(h * .1f, h * .45f))
        val crown = when (t.species) {
            null -> Color(0xFF9A8F7A)
            Species.Oak -> Color(0xFF2F6B45)
            Species.Pine -> Color(0xFF1F5D55)
            Species.Blossom -> Color(0xFFD98BA3)
            Species.Maple -> Color(0xFFB4533C)
        }
        if (t.species == Species.Pine) drawPath(Path().apply {
            moveTo(x, base - h); lineTo(x + h * .3f, base - h * .3f); lineTo(x - h * .3f, base - h * .3f); close()
        }, crown)
        else drawCircle(crown, h * .3f, Offset(x, base - h * .65f))
    }
}
