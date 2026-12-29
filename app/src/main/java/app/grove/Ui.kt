package app.grove

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.Typeface
import androidx.compose.ui.unit.dp
import app.grove.rules.Rules

private val LocalAmberInk = staticCompositionLocalOf { Color(0xFF815000) }
val AmberInk: Color
    @Composable get() = LocalAmberInk.current

@Composable
fun GroveTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val assets = LocalContext.current.assets
    val font = remember {
        FontFamily(Typeface(android.graphics.Typeface.Builder(assets, "nunito.ttf")
            .setFontVariationSettings("'wght' 600").build()))
    }
    val t = Typography()
    val typography = t.copy(
        displayLarge = t.displayLarge.copy(fontFamily = font),
        displayMedium = t.displayMedium.copy(fontFamily = font),
        displaySmall = t.displaySmall.copy(fontFamily = font),
        headlineLarge = t.headlineLarge.copy(fontFamily = font),
        headlineMedium = t.headlineMedium.copy(fontFamily = font),
        headlineSmall = t.headlineSmall.copy(fontFamily = font),
        titleLarge = t.titleLarge.copy(fontFamily = font),
        titleMedium = t.titleMedium.copy(fontFamily = font),
        titleSmall = t.titleSmall.copy(fontFamily = font),
        bodyLarge = t.bodyLarge.copy(fontFamily = font),
        bodyMedium = t.bodyMedium.copy(fontFamily = font),
        bodySmall = t.bodySmall.copy(fontFamily = font),
        labelLarge = t.labelLarge.copy(fontFamily = font),
        labelMedium = t.labelMedium.copy(fontFamily = font),
        labelSmall = t.labelSmall.copy(fontFamily = font)
    )
    val colors = if (dark)
        darkColorScheme(primary = Color(0xFF8FCFA5), background = Color(0xFF121712), surface = Color(0xFF1C231D))
    else lightColorScheme(primary = Color(0xFF2F6B45), background = Color(0xFFF7F3EC), surface = Color.White,
        secondaryContainer = Color(0xFFD9EADF), surfaceContainer = Color(0xFFFFFDF9))
    CompositionLocalProvider(LocalAmberInk provides
        if (dark) Color(0xFFFFCB73) else Color(0xFF815000)) {
        MaterialTheme(colors, typography = typography, content = content)
    }
}

@Composable
fun GCard(content: @Composable ColumnScope.() -> Unit) = Card(Modifier.fillMaxWidth(), RoundedCornerShape(24.dp),
    CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
}

@Composable
fun Ring(progress: Float, label: String) {
    val color = MaterialTheme.colorScheme.primary
    Box(Modifier.fillMaxWidth(), Alignment.Center) {
        Canvas(Modifier.size(180.dp).padding(10.dp)) {
            val stroke = Stroke(16.dp.toPx(), cap = StrokeCap.Round)
            drawArc(color.copy(alpha = .15f), 0f, 360f, false, style = stroke)
            drawArc(color, -90f, 360f * progress.coerceIn(0f, 1f), false, style = stroke)
        }
        Text(label, style = MaterialTheme.typography.headlineLarge)
    }
}

/** A sapling until 10 minutes, then grows until 60. */
@Composable
fun GrowingTree(minutes: Float) {
    val grow = if (minutes < Rules.MIN_COUNTED) 0.25f else (minutes / 60f).coerceIn(0.4f, 1f)
    val leaf = MaterialTheme.colorScheme.primary
    Canvas(Modifier.fillMaxWidth().height(220.dp)) {
        val h = size.height * grow
        val x = size.width / 2
        drawRect(Color(0xFF7A5637), Offset(x - h * .04f, size.height - h * .5f), Size(h * .08f, h * .5f))
        drawCircle(leaf, h * .3f, Offset(x, size.height - h * .68f))
        drawCircle(leaf, h * .18f, Offset(x - h * .24f, size.height - h * .55f))
        drawCircle(leaf, h * .18f, Offset(x + h * .24f, size.height - h * .55f))
    }
}
