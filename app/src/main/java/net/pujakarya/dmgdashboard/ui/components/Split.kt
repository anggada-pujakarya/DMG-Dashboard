package net.pujakarya.dmgdashboard.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import net.pujakarya.dmgdashboard.data.Metrics
import net.pujakarya.dmgdashboard.ui.Fmt
import net.pujakarya.dmgdashboard.ui.LocalLang
import net.pujakarya.dmgdashboard.ui.theme.Neutral
import net.pujakarya.dmgdashboard.ui.theme.Numeric
import net.pujakarya.dmgdashboard.ui.theme.StatusColors
import net.pujakarya.dmgdashboard.ui.tr

/**
 * Organic vs Paid Boost vs Total (holistic) side by side.
 * compact = fewer rows (used on the Home creator cards).
 */
@Composable
fun OrganicPaidTable(m: Metrics, compact: Boolean = false, modifier: Modifier = Modifier) {
    val lang = LocalLang.current
    val org = m.organic ?: Metrics()
    val paid = m.paidBoost ?: Metrics()
    val cols = listOf(org, paid, m)
    val headers = listOf(tr("Organik", "Organic"), "Paid Boost", "Total")
    val headerColors = listOf(StatusColors.OrganicFg, StatusColors.PaidFg, Neutral.Text)
    val rows: List<Pair<String, (Metrics) -> String>> = buildList {
        add(tr("Konten", "Posts") to { x -> "${x.contents}" })
        add("Views" to { x -> Fmt.compact(x.views, lang) })
        add("Engagement" to { x -> Fmt.compact(x.engagements, lang) })
        if (!compact) {
            add("Likes" to { x -> Fmt.compact(x.likes, lang) })
            add(tr("Komentar", "Comments") to { x -> Fmt.compact(x.comments, lang) })
            add("Share & Repost" to { x -> Fmt.compact(x.shares, lang) })
            add("Saves" to { x -> Fmt.compact(x.saves, lang) })
        }
        add(tr("Rata-rata ER", "Average ER") to { x -> Fmt.pct(x.avgEr, lang) })
        add(tr("ER keseluruhan", "Overall ER") to { x -> Fmt.pct(x.overallEr, lang) })
    }
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).border(1.dp, Neutral.Border, RoundedCornerShape(12.dp)).background(Color.White)) {
        Row(Modifier.fillMaxWidth().background(Neutral.Track).padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text("", modifier = Modifier.weight(1.25f))
            headers.forEachIndexed { i, h ->
                Text(h, style = MaterialTheme.typography.labelMedium, color = headerColors[i], fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), textAlign = TextAlign.End, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        rows.forEachIndexed { r, (label, f) ->
            Row(Modifier.fillMaxWidth().background(if (r % 2 == 1) Neutral.Canvas else Color.White).padding(horizontal = 10.dp, vertical = 6.dp)) {
                Text(label, style = MaterialTheme.typography.bodySmall, color = Neutral.Text, modifier = Modifier.weight(1.25f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                cols.forEachIndexed { i, c ->
                    Text(
                        f(c), style = Numeric.merge(MaterialTheme.typography.bodySmall),
                        fontWeight = if (i == 2) FontWeight.SemiBold else FontWeight.Normal,
                        color = Neutral.Text, modifier = Modifier.weight(1f), textAlign = TextAlign.End, maxLines = 1,
                    )
                }
            }
        }
    }
    if (paid.contents == 0) {
        Text(
            tr("Belum ada konten bertanda PAID BOOST bulan ini.", "No posts tagged PAID BOOST this month."),
            style = MaterialTheme.typography.bodySmall, color = Neutral.TextMuted,
        )
    }
}
