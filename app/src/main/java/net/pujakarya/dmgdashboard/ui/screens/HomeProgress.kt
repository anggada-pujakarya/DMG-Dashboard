package net.pujakarya.dmgdashboard.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt
import net.pujakarya.dmgdashboard.data.Creators
import net.pujakarya.dmgdashboard.data.Goal
import net.pujakarya.dmgdashboard.data.Goals
import net.pujakarya.dmgdashboard.data.MonthData
import net.pujakarya.dmgdashboard.data.calendarDays
import net.pujakarya.dmgdashboard.data.daysCovered
import net.pujakarya.dmgdashboard.data.pace
import net.pujakarya.dmgdashboard.ui.Fmt
import net.pujakarya.dmgdashboard.ui.Lang
import net.pujakarya.dmgdashboard.ui.LocalLang
import net.pujakarya.dmgdashboard.ui.components.Avatar
import net.pujakarya.dmgdashboard.ui.components.FitText
import net.pujakarya.dmgdashboard.ui.components.SectionCard
import net.pujakarya.dmgdashboard.ui.components.SectionTitle
import net.pujakarya.dmgdashboard.ui.components.TwoPane
import net.pujakarya.dmgdashboard.ui.theme.Neutral
import net.pujakarya.dmgdashboard.ui.theme.Numeric
import net.pujakarya.dmgdashboard.ui.theme.StatusColors
import net.pujakarya.dmgdashboard.ui.theme.paletteFor
import net.pujakarya.dmgdashboard.ui.tr

private const val MIN_DAYS = 7 // fewer days than this say nothing about a month

/** Is each creator doing better or worse than the month before? Organic posts only, per day. */
@Composable
fun VersusLastMonth(month: MonthData, prev: MonthData, expanded: Boolean) {
    val lang = LocalLang.current
    val days = month.daysCovered
    // when unfolded each creator gets a card of their own, so nothing sits on the crease
    val dedy = @Composable { VersusBlock(month, prev, Creators.DEDY) }
    val anya = @Composable { VersusBlock(month, prev, Creators.ANYA) }
    val title = @Composable { SectionTitle(tr("Dibanding bulan lalu", "Compared with last month"), tr("Hanya konten organik, tanpa Paid Boost", "Organic posts only, without Paid Boost")) }
    val note = @Composable {
        if (days < month.calendarDays) {
            Text(
                tr(
                    "Data ${Fmt.ym(month.ym, lang)} baru mencakup $days dari ${month.calendarDays} hari, jadi dibandingkan per hari. Views konten baru masih bisa bertambah.",
                    "${Fmt.ym(month.ym, lang)} covers $days of ${month.calendarDays} days so far, so totals are compared per day. Newer posts can still gain views.",
                ),
                style = MaterialTheme.typography.bodySmall, color = Neutral.TextMuted,
            )
        }
    }
    if (expanded) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            title()
            TwoPane(left = { SectionCard { dedy() } }, right = { SectionCard { anya() } })
            note()
        }
    } else {
        SectionCard { title(); dedy(); anya(); note() }
    }
}

@Composable
private fun VersusBlock(month: MonthData, prev: MonthData, key: String) {
    val lang = LocalLang.current
    val a = prev.pace(key)
    val b = month.pace(key)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Avatar(key, 36.dp)
            Text(Fmt.creator(key), style = MaterialTheme.typography.titleSmall, color = paletteFor(key).onContainer)
        }
        val va = a?.viewsPerDay
        val vb = b?.viewsPerDay
        if (va == null || vb == null || va <= 0) {
            Text(tr("Data belum cukup untuk dibandingkan.", "Not enough data to compare yet."), style = MaterialTheme.typography.bodySmall, color = Neutral.TextSecondary)
            return@Column
        }
        val change = ((vb - va) / va * 100).roundToInt()
        val n = abs(change)
        val last = Fmt.ym(prev.ym, lang)
        val (verdict, color) = when {
            month.daysCovered < MIN_DAYS -> tr("Masih terlalu awal untuk dinilai", "Too early to judge") to Neutral.TextMuted
            n < 5 -> tr("Views hampir sama dengan $last", "Views about the same as $last") to Neutral.TextMuted
            change > 0 -> tr("▲ Views naik $n% dari $last", "▲ Views up $n% on $last") to StatusColors.PublishedFg
            else -> tr("▼ Views turun $n% dari $last", "▼ Views down $n% on $last") to StatusColors.RejectedFg
        }
        Text(verdict, style = MaterialTheme.typography.titleLarge, color = color)
        val shape = RoundedCornerShape(12.dp)
        Column(Modifier.fillMaxWidth().clip(shape).border(1.dp, Neutral.Border, shape)) {
            VersusRow("", Fmt.ym(prev.ym, lang, short = true), Fmt.ym(month.ym, lang, short = true), "Δ" to Neutral.TextSecondary, header = true)
            listOf(
                tr("Views per hari", "Views per day") to (va to vb),
                tr("Views per konten", "Views per post") to (a.viewsPerPost to b.viewsPerPost),
                tr("Engagement per hari", "Engagement per day") to (a.engagementPerDay to b.engagementPerDay),
            ).forEach { (label, v) -> VersusRow(label, Fmt.compact(v.first, lang), Fmt.compact(v.second, lang), changePct(v.first, v.second)) }
            VersusRow(tr("Rata-rata ER", "Average ER"), Fmt.pct(a.avgEr, lang), Fmt.pct(b.avgEr, lang), changePts(a.avgEr, b.avgEr, lang))
        }
    }
}

@Composable
private fun VersusRow(label: String, a: String, b: String, delta: Pair<String, Color>, header: Boolean = false) {
    val style = if (header) MaterialTheme.typography.labelMedium else Numeric.merge(MaterialTheme.typography.bodySmall)
    val color = if (header) Neutral.TextSecondary else Neutral.Text
    Row(Modifier.fillMaxWidth().background(if (header) Neutral.Track else Neutral.Surface).padding(horizontal = 10.dp, vertical = if (header) 8.dp else 6.dp)) {
        FitText(label, Modifier.weight(1.5f), style = style, color = color)
        FitText(a, Modifier.weight(1f), style = style, color = color, textAlign = TextAlign.End)
        FitText(b, Modifier.weight(1f), style = style, color = color, textAlign = TextAlign.End, fontWeight = if (header) null else FontWeight.SemiBold)
        FitText(delta.first, Modifier.weight(0.9f), style = style, color = delta.second, textAlign = TextAlign.End)
    }
}

/** Whole percent, rounded the same way as the headline above the table. */
private fun changePct(a: Double?, b: Double?): Pair<String, Color> {
    if (a == null || b == null || a <= 0) return "-" to Neutral.TextMuted
    val n = ((b - a) / a * 100).roundToInt()
    return if (n == 0) "0%" to Neutral.TextMuted else ((if (n > 0) "▲" else "▼") + "${abs(n)}%") to (if (n > 0) StatusColors.PublishedFg else StatusColors.RejectedFg)
}

private fun changePts(a: Double?, b: Double?, lang: Lang): Pair<String, Color> {
    if (a == null || b == null) return "-" to Neutral.TextMuted
    val d = b - a
    return if (abs(d) < 0.005) "0" to Neutral.TextMuted else ((if (d > 0) "▲" else "▼") + Fmt.signedPts(d, lang).drop(1)) to (if (d > 0) StatusColors.PublishedFg else StatusColors.RejectedFg)
}

/** One bar per target in web/goals.json. */
@Composable
fun GoalsCard(month: MonthData, expanded: Boolean) {
    val lang = LocalLang.current
    val period = Goals.forMonth(month.ym) ?: return
    val title = @Composable { SectionTitle(tr("Progres target", "Progress towards goals"), if (lang == Lang.EN) period.en else period.id) }
    if (expanded) {
        // each creator's own goals sit in their pane; shared goals run across, like the other summary cards
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            title()
            TwoPane(
                left = { GoalGroup(period.goals.filter { it.creator == Creators.DEDY }, month) },
                right = { GoalGroup(period.goals.filter { it.creator == Creators.ANYA }, month) },
            )
            GoalGroup(period.goals.filter { it.creator == null }, month)
        }
    } else {
        SectionCard { title(); period.goals.forEach { GoalBar(it, month) } }
    }
}

@Composable
private fun GoalGroup(goals: List<Goal>, month: MonthData) {
    if (goals.isNotEmpty()) SectionCard { goals.forEach { GoalBar(it, month) } }
}

@Composable
private fun GoalBar(g: Goal, month: MonthData) {
    val lang = LocalLang.current
    val value: Double?
    val label: String
    val hint: String
    val color: Color
    if (g.kind == "SAVES") {
        value = month.creators.flatMap { it.metrics.byPlatform }.filter { it.platform in g.platforms }.mapNotNull { it.metrics.organic?.saves }.takeIf { it.isNotEmpty() }?.sum()
        label = tr("Saves bulan ini, ", "Saves this month, ") + g.platforms.joinToString(" + ") { Fmt.platform(it) }
        hint = tr("Dedy + Anya, organik", "Dedy + Anya, organic")
        color = MaterialTheme.colorScheme.primary
    } else {
        value = month.creator(g.creator.orEmpty())?.followers?.firstOrNull { it.platform == g.platform }?.end
        val on = month.posts.filter { it.creator == g.creator && it.platform == g.platform && it.followers != null }.mapNotNull { it.date }.maxOrNull()
        val yt = g.platform == "YT"
        val who = Fmt.creatorShort(g.creator)
        label = tr("${if (yt) "Subscriber" else "Followers"} ${Fmt.platform(g.platform)} $who", "$who's ${Fmt.platform(g.platform)} ${if (yt) "subscribers" else "followers"}")
        hint = if (on != null) tr("tercatat ", "recorded ") + Fmt.date(on, lang) else ""
        color = paletteFor(g.creator).strong
    }
    val done = value != null && value >= g.target
    val pct = if (value == null) 0.0 else floor(value / g.target * 1000).coerceIn(0.0, 1000.0) / 10
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = Neutral.Text)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(Fmt.num(value, lang), Modifier.alignByBaseline(), style = Numeric.merge(MaterialTheme.typography.headlineSmall), color = Neutral.Text)
            Text(tr("dari ", "of ") + Fmt.num(g.target, lang), Modifier.alignByBaseline(), style = MaterialTheme.typography.bodySmall, color = Neutral.TextSecondary)
        }
        Box(Modifier.fillMaxWidth().height(12.dp).clip(RoundedCornerShape(6.dp)).background(Neutral.Track)) {
            Box(Modifier.fillMaxWidth((pct / 100).toFloat()).fillMaxHeight().clip(RoundedCornerShape(6.dp)).background(color))
        }
        Text(
            when {
                value == null -> tr("Belum tercatat bulan ini", "Not recorded this month yet")
                done -> tr("Target tercapai", "Goal reached")
                else -> {
                    val left = Fmt.num(g.target - value, lang)
                    val share = Fmt.share(pct, lang)
                    tr("$share · kurang $left", "$share · $left to go")
                }
            },
            style = MaterialTheme.typography.bodySmall, color = if (done) StatusColors.PublishedFg else Neutral.Text,
        )
        if (hint.isNotEmpty()) Text(hint, style = MaterialTheme.typography.bodySmall, color = Neutral.TextMuted)
    }
}
