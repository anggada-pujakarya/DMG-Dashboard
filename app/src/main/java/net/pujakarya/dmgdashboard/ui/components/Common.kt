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
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import net.pujakarya.dmgdashboard.ui.Lang
import net.pujakarya.dmgdashboard.ui.LocalLang
import net.pujakarya.dmgdashboard.ui.theme.Neutral
import net.pujakarya.dmgdashboard.ui.theme.Numeric
import net.pujakarya.dmgdashboard.ui.theme.StatusColors

val CardShape = RoundedCornerShape(18.dp)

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
        Text(text, style = MaterialTheme.typography.labelMedium, color = fg, maxLines = 1)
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
    Column(modifier.widthIn(min = 120.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = Neutral.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(value, style = Numeric.merge(MaterialTheme.typography.titleLarge), color = valueColor, maxLines = 1)
        if (hint != null) Text(hint, style = MaterialTheme.typography.bodySmall, color = Neutral.TextMuted, maxLines = 2)
    }
}

/** Flowing grid of KPI tiles; wraps naturally on the cover screen and spreads out on the inner screen. */
@Composable
fun KpiFlow(items: List<Triple<String, String, String?>>, valueColor: Color = Neutral.Text, extra: @Composable () -> Unit = {}) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.fillMaxWidth()) {
        items.forEach { (label, value, hint) -> KpiTile(label, value, hint = hint, valueColor = valueColor) }
        extra()
    }
}

val ErOrganicColor = Color(0xFF16A34A)  // bright "stock up" green
val ErPaidColor = Color(0xFF991B1B)     // dark red

/** One row, three equal columns: Average ER | Organic avg ER (green) | Paid Boost avg ER (dark red). Never wraps.
 * onPaid makes the Paid Boost column open the paid posts. */
@Composable
fun ErRow(avgEr: Double?, organicEr: Double?, paidEr: Double?, paidPosts: Int, valueColor: Color = Neutral.Text, onPaid: (() -> Unit)? = null) {
    val lang = net.pujakarya.dmgdashboard.ui.LocalLang.current
    @Composable
    fun cell(mod: Modifier, label: String, value: String, color: Color, hint: String?, hintColor: Color = Neutral.TextMuted) {
        Column(mod, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = Neutral.TextSecondary, maxLines = 2)
            Text(value, style = Numeric.merge(MaterialTheme.typography.titleLarge), color = color, maxLines = 1)
            if (hint != null) Text(hint, style = MaterialTheme.typography.bodySmall, color = hintColor, maxLines = 1)
        }
    }
    val open = onPaid?.takeIf { paidPosts > 0 }
    val t = { id: String, en: String -> if (lang == net.pujakarya.dmgdashboard.ui.Lang.EN) en else id }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        cell(Modifier.weight(1f), t("Rata-rata ER", "Average ER"), net.pujakarya.dmgdashboard.ui.Fmt.pct(avgEr, lang), valueColor, t("organik + paid", "organic + paid"))
        cell(Modifier.weight(1f), t("ER Organik", "Organic avg ER"), net.pujakarya.dmgdashboard.ui.Fmt.pct(organicEr, lang), ErOrganicColor, null)
        cell(
            Modifier.weight(1f).then(if (open != null) Modifier.clip(RoundedCornerShape(10.dp)).clickable(onClickLabel = t("Lihat konten Paid Boost", "See the Paid Boost posts"), onClick = open) else Modifier),
            t("ER Paid Boost", "Paid Boost avg ER"), if (paidPosts > 0) net.pujakarya.dmgdashboard.ui.Fmt.pct(paidEr, lang) else "-", ErPaidColor, "$paidPosts " + t("konten paid", "paid posts") + if (open != null) " ›" else "",
            if (open != null) ErPaidColor else Neutral.TextMuted,
        )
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
                Text(label, style = MaterialTheme.typography.labelMedium, color = if (selected) Color.White else Neutral.TextSecondary)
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
            Text(label, style = MaterialTheme.typography.labelLarge, color = Neutral.Text, maxLines = 1)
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
            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { open = !open },
            verticalAlignment = Alignment.CenterVertically,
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
