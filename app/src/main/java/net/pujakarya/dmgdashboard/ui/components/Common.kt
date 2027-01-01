@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package net.pujakarya.dmgdashboard.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import net.pujakarya.dmgdashboard.ui.Lang
import net.pujakarya.dmgdashboard.ui.LocalLang
import net.pujakarya.dmgdashboard.ui.theme.Neutral
import net.pujakarya.dmgdashboard.ui.theme.Numeric
import net.pujakarya.dmgdashboard.ui.theme.StatusColors

val CardShape = RoundedCornerShape(18.dp)

/**
 * Makes text tappable without cutting it: the rounded tap area reaches a little past the content on every side,
 * while the content keeps its place in the layout. (Clipping the text itself to rounded corners shaves its letters.)
 */
fun Modifier.tapArea(label: String? = null, onClick: () -> Unit): Modifier = this
    .layout { measurable, constraints ->
        val h = 10.dp.roundToPx()
        val v = 6.dp.roundToPx()
        val p = measurable.measure(constraints.offset(h * 2, v * 2))
        layout(p.width - h * 2, p.height - v * 2) { p.place(-h, -v) }
    }
    .clip(RoundedCornerShape(10.dp))
    .clickable(onClickLabel = label, onClick = onClick)
    .padding(horizontal = 10.dp, vertical = 6.dp)

/**
 * Text for narrow places (table cells, tab labels, metric values). It may wrap between words, but when a single word or
 * number is wider than the space, the text gets a little smaller instead of being cut or split inside the word.
 */
@Composable
fun FitText(text: String, modifier: Modifier = Modifier, style: TextStyle = LocalTextStyle.current, color: Color = Color.Unspecified, fontWeight: FontWeight? = null, textAlign: TextAlign? = null) {
    var scale by remember(text, style) { mutableFloatStateOf(1f) }
    Text(
        text, modifier = modifier, style = style, color = color, fontWeight = fontWeight, textAlign = textAlign, fontSize = style.fontSize * scale,
        onTextLayout = { if (scale > 0.6f && it.splitsWord()) scale *= 0.94f },
    )
}

private fun TextLayoutResult.splitsWord(): Boolean {
    val t = layoutInput.text.text
    return (0 until lineCount - 1).any { i -> getLineEnd(i).let { it in 1 until t.length && !t[it - 1].isWhitespace() && !t[it].isWhitespace() && t[it - 1] !in "-/·&" } }
}

/** Text that opens something, lined up with the text around it. */
@Composable
fun TextLink(text: String, color: Color, style: TextStyle = MaterialTheme.typography.labelLarge, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Text(text, style = style, color = color, modifier = modifier.tapArea(onClick = onClick).padding(vertical = 6.dp))
}

@Composable
fun SectionCard(
    modifier: Modifier = Modifier,
    container: Color = Neutral.Surface,
    border: Color = Neutral.Border,
    padding: Dp = 18.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = CardDefaults.cardColors(containerColor = container)
    val inner: @Composable ColumnScope.() -> Unit = {
        Column(Modifier.padding(padding), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
    if (onClick != null) {
        Card(onClick = onClick, modifier = modifier.fillMaxWidth(), shape = CardShape, colors = colors, border = BorderStroke(1.dp, border), content = inner)
    } else {
        Card(modifier = modifier.fillMaxWidth(), shape = CardShape, colors = colors, border = BorderStroke(1.dp, border), content = inner)
    }
}

@Composable
fun SectionTitle(title: String, subtitle: String? = null, color: Color = Neutral.Text, trailing: (@Composable () -> Unit)? = null) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = color)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Neutral.TextSecondary)
        }
        trailing?.invoke()
    }
}

@Composable
fun Pill(text: String, bg: Color, fg: Color, modifier: Modifier = Modifier) {
    Box(
        modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(text, style = MaterialTheme.typography.labelMedium, color = fg)
    }
}

@Composable
fun StatusPill(status: String) {
    val lang = LocalLang.current
    val (bg, fg) = when (status) {
        "PUBLISHED" -> StatusColors.PublishedBg to StatusColors.PublishedFg
        "ADAPTED" -> StatusColors.AdaptedBg to StatusColors.AdaptedFg
        "REJECTED" -> StatusColors.RejectedBg to StatusColors.RejectedFg
        else -> StatusColors.PendingBg to StatusColors.PendingFg
    }
    Pill(net.pujakarya.dmgdashboard.ui.Fmt.ideaStatus(status, lang), bg, fg)
}

@Composable
fun PaidPill(paid: Boolean) {
    val lang = LocalLang.current
    if (paid) Pill("Paid Boost", StatusColors.PaidBg, StatusColors.PaidFg)
    else Pill(if (lang == Lang.EN) "Organic" else "Organik", StatusColors.OrganicBg, StatusColors.OrganicFg)
}

@Composable
fun KpiTile(label: String, value: String, modifier: Modifier = Modifier, hint: String? = null, valueColor: Color = Neutral.Text) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        FitText(label, style = MaterialTheme.typography.labelMedium, color = Neutral.TextSecondary)
        FitText(value, style = Numeric.merge(MaterialTheme.typography.titleLarge), color = valueColor)
        if (hint != null) FitText(hint, style = MaterialTheme.typography.bodySmall, color = Neutral.TextMuted)
    }
}

/** KPI tiles in equal columns. Three columns by default, the same ones as [ErRow], so the numbers of both rows line up. */
@Composable
fun KpiGrid(items: List<Triple<String, String, String?>>, valueColor: Color = Neutral.Text, columns: Int = 3) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        items.chunked(columns).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { (label, value, hint) -> KpiTile(label, value, Modifier.weight(1f), hint, valueColor) }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

val ErOrganicColor = Color(0xFF16A34A)  // bright "stock up" green
val ErPaidColor = Color(0xFF991B1B)     // dark red

/** One row, three equal columns: Organic ER (green) | Paid Boost ER (dark red) | Total ER, each total engagement ÷ total views. Text wraps rather than being cut.
 * onPaid makes the Paid Boost column open the paid posts. */
@Composable
fun ErRow(organicEr: Double?, paidEr: Double?, totalEr: Double?, paidPosts: Int, valueColor: Color = Neutral.Text, onPaid: (() -> Unit)? = null) {
    val lang = net.pujakarya.dmgdashboard.ui.LocalLang.current
    @Composable
    fun cell(mod: Modifier, label: String, value: String, color: Color, hint: String?, hintColor: Color = Neutral.TextMuted) {
        Column(mod, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            FitText(label, style = MaterialTheme.typography.labelMedium, color = Neutral.TextSecondary)
            FitText(value, style = Numeric.merge(MaterialTheme.typography.titleLarge), color = color)
            if (hint != null) FitText(hint, style = MaterialTheme.typography.bodySmall, color = hintColor)
        }
    }
    val open = onPaid?.takeIf { paidPosts > 0 }
    val t = { id: String, en: String -> if (lang == net.pujakarya.dmgdashboard.ui.Lang.EN) en else id }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        cell(Modifier.weight(1f), t("ER Organik", "Organic ER"), net.pujakarya.dmgdashboard.ui.Fmt.pct(organicEr, lang), ErOrganicColor, t("tanpa paid", "without paid"))
        cell(
            Modifier.weight(1f).then(if (open != null) Modifier.tapArea(t("Lihat konten Paid Boost", "See the Paid Boost posts"), open) else Modifier),
            t("ER Paid Boost", "Paid Boost ER"), if (paidPosts > 0) net.pujakarya.dmgdashboard.ui.Fmt.pct(paidEr, lang) else "-", ErPaidColor, "$paidPosts " + t("konten paid", "paid posts") + if (open != null) " ›" else "",
            if (open != null) ErPaidColor else Neutral.TextMuted,
        )
        cell(Modifier.weight(1f), t("ER Total", "Total ER"), net.pujakarya.dmgdashboard.ui.Fmt.pct(totalEr, lang), valueColor, t("organik + paid", "organic + paid"))
    }
}

@Composable
fun NoteBanner(text: String, warn: Boolean = false, modifier: Modifier = Modifier) {
    val bg = if (warn) StatusColors.WarnBg else Neutral.Track
    val fg = if (warn) StatusColors.WarnFg else Neutral.TextSecondary
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(if (warn) Icons.Default.Warning else Icons.Default.Info, contentDescription = null, tint = fg, modifier = Modifier.size(18.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = fg)
    }
}

@Composable
fun AiBox(title: String, body: String?, accent: Color, container: Color, modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(container)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(title, style = MaterialTheme.typography.labelMedium, color = accent, fontWeight = FontWeight.SemiBold)
        Text(body ?: "-", style = MaterialTheme.typography.bodyMedium, color = Neutral.Text)
    }
}

/** ID | EN segmented toggle used in top bars and settings. */
@Composable
fun LangToggle(lang: Lang, onChange: (Lang) -> Unit) {
    Row(
        Modifier
            .clip(RoundedCornerShape(50))
            .border(1.dp, Neutral.Border, RoundedCornerShape(50))
            .background(Neutral.Surface)
            .padding(3.dp)
    ) {
        listOf(Lang.ID to "ID", Lang.EN to "EN").forEach { (l, label) ->
            val selected = l == lang
            Box(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (selected) Neutral.Text else Color.Transparent)
                    .clickable { onChange(l) }
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                FitText(label, style = MaterialTheme.typography.labelMedium, color = if (selected) Color.White else Neutral.TextSecondary)
            }
        }
    }
}

/** Dropdown pill for choosing a month or any other option. */
@Composable
fun <T> DropdownPill(
    label: String,
    options: List<T>,
    optionLabel: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        OutlinedButton(
            onClick = { open = true },
            shape = RoundedCornerShape(50),
            contentPadding = PaddingValues(start = 14.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
            border = BorderStroke(1.dp, Neutral.Border),
        ) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = Neutral.Text)
            Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = Neutral.TextSecondary)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { opt ->
                DropdownMenuItem(text = { Text(optionLabel(opt)) }, onClick = { open = false; onSelect(opt) })
            }
        }
    }
}

@Composable
fun Dot(color: Color, size: Dp = 10.dp) {
    Box(Modifier.size(size).clip(CircleShape).background(color))
}

@Composable
fun LegendRow(items: List<Pair<String, Color>>) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        items.forEach { (label, color) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Dot(color)
                Spacer(Modifier.width(6.dp))
                Text(label, style = MaterialTheme.typography.bodySmall, color = Neutral.TextSecondary)
            }
        }
    }
}

@Composable
fun EmptyState(title: String, body: String) {
    Column(Modifier.fillMaxWidth().padding(vertical = 32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = Neutral.Text)
        Text(body, style = MaterialTheme.typography.bodyMedium, color = Neutral.TextSecondary)
    }
}

/** Card whose body is hidden until the header button is tapped. */
@Composable
fun CollapsibleCard(title: String, subtitle: String?, content: @Composable ColumnScope.() -> Unit) {
    var open by androidx.compose.runtime.saveable.rememberSaveable(title) { mutableStateOf(false) }
    SectionCard {
        Row(
            Modifier.fillMaxWidth().tapArea { open = !open },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = Neutral.Text)
                if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Neutral.TextSecondary)
            }
            Text(
                if (open) net.pujakarya.dmgdashboard.ui.tr("Sembunyikan ▴", "Hide ▴") else net.pujakarya.dmgdashboard.ui.tr("Tampilkan ▾", "Show ▾"),
                style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
            )
        }
        if (open) content()
    }
}

@Composable
fun VSpace(h: Dp) = Spacer(Modifier.height(h))
