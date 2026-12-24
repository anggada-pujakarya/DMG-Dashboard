package net.pujakarya.dmgdashboard.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import net.pujakarya.dmgdashboard.ui.theme.Neutral
import net.pujakarya.dmgdashboard.ui.theme.Numeric

data class Segment(val value: Float, val color: Color)

@Composable
private fun rememberGrow(key: Any?): Animatable<Float, AnimationVector1D> {
    val anim = remember(key) { Animatable(0f) }
    LaunchedEffect(key) { anim.animateTo(1f, tween(600)) }
    return anim
}

/** A single horizontal stacked bar. Segments with value 0 are skipped; a 2dp gap separates segments. */
@Composable
fun StackedBar(segments: List<Segment>, modifier: Modifier = Modifier, height: Dp = 14.dp, maxTotal: Float? = null) {
    val total = segments.sumOf { it.value.toDouble() }.toFloat()
    val grow = rememberGrow(segments)
    Canvas(modifier.fillMaxWidth().height(height)) {
        val radius = CornerRadius(size.height / 2, size.height / 2)
        drawRoundRect(Neutral.Track, size = size, cornerRadius = radius)
        val denom = maxTotal?.takeIf { it > 0 } ?: total
        if (denom <= 0f) return@Canvas
        val gap = 2.dp.toPx()
        var x = 0f
        val visible = segments.filter { it.value > 0f }
        visible.forEachIndexed { i, s ->
            val w = (s.value / denom) * size.width * grow.value
            val drawW = if (i < visible.lastIndex) (w - gap).coerceAtLeast(1f) else w
            drawRoundRect(s.color, topLeft = Offset(x, 0f), size = Size(drawW, size.height), cornerRadius = radius)
            x += w
        }
    }
}

/** Labeled horizontal bars (e.g. views per platform). Values are absolute; null shows "-". */
@Composable
fun HBarChart(
    rows: List<Triple<String, Double?, Color>>,
    valueText: (Double?) -> String,
    modifier: Modifier = Modifier,
) {
    val max = rows.mapNotNull { it.second }.maxOrNull()?.takeIf { it > 0 } ?: 1.0
    val grow = rememberGrow(rows)
    val scale = LocalDensity.current.fontScale.coerceAtLeast(1f) // the text columns grow with the phone's font size
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        rows.forEach { (label, value, color) ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FitText(label, style = MaterialTheme.typography.bodySmall, color = Neutral.TextSecondary, modifier = Modifier.width(84.dp * scale))
                Canvas(Modifier.weight(1f).height(16.dp)) {
                    val r = CornerRadius(size.height / 2, size.height / 2)
                    drawRoundRect(Neutral.Track, size = size, cornerRadius = r)
                    val frac = ((value ?: 0.0) / max).toFloat() * grow.value
                    if (frac > 0f) drawRoundRect(color, size = Size((size.width * frac).coerceAtLeast(size.height), size.height), cornerRadius = r)
                }
                FitText(valueText(value), style = Numeric.merge(MaterialTheme.typography.labelLarge), color = Neutral.Text, modifier = Modifier.width(76.dp * scale), textAlign = TextAlign.End)
            }
        }
    }
}
