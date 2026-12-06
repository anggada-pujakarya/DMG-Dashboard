package net.pujakarya.dmgdashboard.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowInfoTracker
import androidx.window.layout.WindowLayoutInfo
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

private fun Context.findActivity(): Activity? {
    var c: Context? = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}

/** X position (window px) of a vertical fold/hinge, e.g. the crease of the unfolded Galaxy Z Fold. */
@Composable
fun rememberVerticalHingeX(): Float? {
    val context = LocalContext.current
    val flow: Flow<WindowLayoutInfo?> = remember(context) {
        val activity = context.findActivity()
        if (activity != null) WindowInfoTracker.getOrCreate(activity).windowLayoutInfo(activity) else emptyFlow()
    }
    val info by flow.collectAsState(initial = null)
    val fold = info?.displayFeatures?.filterIsInstance<FoldingFeature>()
        ?.firstOrNull { it.orientation == FoldingFeature.Orientation.VERTICAL }
    return fold?.bounds?.let { (it.left + it.right) / 2f }
}

/**
 * Two panes side by side. When the device reports a vertical hinge (unfolded foldable),
 * the gap between panes is aligned with the crease so no card is split by it.
 */
@Composable
fun TwoPane(
    modifier: Modifier = Modifier,
    gap: Dp = 20.dp,
    left: @Composable () -> Unit,
    right: @Composable () -> Unit,
) {
    val hingeX = rememberVerticalHingeX()
    var originX by remember { mutableFloatStateOf(0f) }
    val density = LocalDensity.current
    BoxWithConstraints(modifier.onGloballyPositioned { originX = it.positionInWindow().x }) {
        val totalPx = constraints.maxWidth.toFloat()
        val gapPx = with(density) { gap.toPx() }
        val splitPx = hingeX?.let { (it - originX).coerceIn(totalPx * 0.35f, totalPx * 0.65f) } ?: (totalPx / 2f)
        val leftWidth = with(density) { (splitPx - gapPx / 2f).coerceAtLeast(0f).toDp() }
        Row(Modifier.fillMaxWidth()) {
            Box(Modifier.width(leftWidth)) { left() }
            Spacer(Modifier.width(gap))
            Box(Modifier.weight(1f)) { right() }
        }
    }
}
