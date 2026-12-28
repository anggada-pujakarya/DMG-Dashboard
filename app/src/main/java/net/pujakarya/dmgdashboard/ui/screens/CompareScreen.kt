@file:OptIn(ExperimentalLayoutApi::class)

package net.pujakarya.dmgdashboard.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import net.pujakarya.dmgdashboard.AppViewModel
import net.pujakarya.dmgdashboard.UiState
import net.pujakarya.dmgdashboard.data.CreatorBlock
import net.pujakarya.dmgdashboard.data.Creators
import net.pujakarya.dmgdashboard.data.Metrics
import net.pujakarya.dmgdashboard.data.MonthData
import net.pujakarya.dmgdashboard.data.Platforms
import net.pujakarya.dmgdashboard.ui.Fmt
import net.pujakarya.dmgdashboard.ui.Lang
import net.pujakarya.dmgdashboard.ui.LocalLang
import net.pujakarya.dmgdashboard.ui.components.Avatar
import net.pujakarya.dmgdashboard.ui.components.DropdownPill
import net.pujakarya.dmgdashboard.ui.components.EmptyState
import net.pujakarya.dmgdashboard.ui.components.FitText
import net.pujakarya.dmgdashboard.ui.components.NoteBanner
import net.pujakarya.dmgdashboard.ui.components.ScreenHeader
import net.pujakarya.dmgdashboard.ui.components.SectionCard
import net.pujakarya.dmgdashboard.ui.components.SectionTitle
import net.pujakarya.dmgdashboard.ui.components.TwoPane
import net.pujakarya.dmgdashboard.ui.theme.CreatorPalette
import net.pujakarya.dmgdashboard.ui.theme.Neutral
import net.pujakarya.dmgdashboard.ui.theme.Numeric
import net.pujakarya.dmgdashboard.ui.theme.StatusColors
import net.pujakarya.dmgdashboard.ui.theme.paletteFor
import net.pujakarya.dmgdashboard.ui.tr

private enum class Kind { COUNT, NUM, PCT }

private data class CRow(val label: String, val a: Double?, val b: Double?, val kind: Kind, val sub: Boolean = false, val header: Boolean = false)

private const val TOTAL = "TOTAL"

@Composable
fun CompareScreen(state: UiState, vm: AppViewModel, expanded: Boolean) {
    val lang = LocalLang.current
    val months = state.index?.months.orEmpty()
    val a = state.compareA
    val b = state.compareB
    val ma = a?.let { state.compareMonths[it] }
    val mb = b?.let { state.compareMonths[it] }
    var creator by rememberSaveable { mutableStateOf(Creators.DEDY) }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(
            title = tr("Bandingkan", "Compare"),
            subtitle = tr("Performa per kanal antar 2 bulan", "Per-channel performance between 2 months"),
            lang = lang,
            onLang = vm::setLang,
            below = {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DropdownPill(Fmt.ym(a, lang, short = true), months, { Fmt.ym(it.ym, lang) }, { vm.setCompare(it.ym, b) })
                    Text("vs", modifier = Modifier.align(Alignment.CenterVertically), style = MaterialTheme.typography.labelLarge, color = Neutral.TextSecondary)
                    DropdownPill(Fmt.ym(b, lang, short = true), months, { Fmt.ym(it.ym, lang) }, { vm.setCompare(a, it.ym) })
                }
            },
        )
        if (state.compareLoading.isNotEmpty()) LinearProgressIndicator(Modifier.fillMaxWidth())
        val hPad = if (expanded) 24.dp else 16.dp
        when {
            months.size < 2 -> Column(Modifier.padding(hPad)) {
                SectionCard { EmptyState(tr("Butuh minimal 2 bulan data", "Needs at least 2 months of data"), tr("Data bulan lain akan muncul setelah engine selesai.", "Other months appear once the engine finishes.")) }
            }
            ma == null || mb == null -> Column(Modifier.padding(hPad)) {
                SectionCard { Text(tr("Memuat data bulan…", "Loading month data…"), color = Neutral.TextSecondary) }
            }
            expanded -> TwoPane(
                modifier = Modifier.fillMaxSize().padding(horizontal = hPad),
                left = { CreatorCompareColumn(Creators.DEDY, ma, mb) },
                right = { CreatorCompareColumn(Creators.ANYA, ma, mb) },
            )
            else -> Column(Modifier.fillMaxSize()) {
                Row(Modifier.padding(start = hPad, end = hPad, top = 12.dp)) {
                    ChipRow(
                        listOf(Creators.DEDY to "Dedy Irvan", Creators.ANYA to "Anya"),
                        creator, paletteFor(creator),
                    ) { creator = it }
                }
                Column(Modifier.padding(horizontal = hPad)) { CreatorCompareColumn(creator, ma, mb) }
            }
        }
    }
}

@Composable
private fun CreatorCompareColumn(key: String, ma: MonthData, mb: MonthData) {
    val lang = LocalLang.current
    val pal = paletteFor(key)
    val ca = ma.creator(key)
    val cb = mb.creator(key)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Avatar(key, 40.dp)
            Text(Fmt.creator(key), style = MaterialTheme.typography.titleLarge, color = pal.onContainer)
        }
        if (ca == null || cb == null) {
            NoteBanner(tr("Data kreator ini belum lengkap untuk salah satu bulan.", "This creator's data is missing for one of the months."))
            return@Column
        }
        if ((ma.totals.pending > 0) || (mb.totals.pending > 0)) {
            NoteBanner(tr("Salah satu bulan masih punya konten yang metriknya belum diisi, jadi angkanya bisa berubah.", "One of the months still has posts without metrics, so numbers may still change."))
        }
        (listOf(TOTAL) + Platforms.own).forEach { p ->
            ChannelCompareCard(p, ca, cb, ma, mb, pal)
        }
        Text(
            tr("Δ = perubahan dari bulan kiri ke bulan kanan. ER dalam poin persentase.", "Δ = change from the left month to the right month. ER changes are in percentage points."),
            style = MaterialTheme.typography.bodySmall, color = Neutral.TextMuted,
        )
    }
}

@Composable
private fun ChannelCompareCard(platform: String, ca: CreatorBlock, cb: CreatorBlock, ma: MonthData, mb: MonthData, pal: CreatorPalette) {
    val lang = LocalLang.current
    fun metricsOf(c: CreatorBlock): Metrics =
        if (platform == TOTAL) c.metrics.total else c.metrics.byPlatform.firstOrNull { it.platform == platform }?.metrics ?: Metrics()
    fun countsOf(c: CreatorBlock): Map<String, Int> =
        if (platform == TOTAL) c.volume.total else c.volume.byPlatform.firstOrNull { it.platform == platform }?.counts.orEmpty()
    fun followersOf(c: CreatorBlock): Pair<Double?, Double?> {
        val list = if (platform == TOTAL) c.followers else c.followers.filter { it.platform == platform }
        val start = list.mapNotNull { it.start }.takeIf { it.size == list.size && it.isNotEmpty() }?.sum()
        val end = list.mapNotNull { it.end }.takeIf { it.size == list.size && it.isNotEmpty() }?.sum()
        return start to end
    }
    val a = metricsOf(ca)
    val b = metricsOf(cb)
    val ka = countsOf(ca)
    val kb = countsOf(cb)
    val (fa0, fa1) = followersOf(ca)
    val (fb0, fb1) = followersOf(cb)
    val types = Fmt.typeOrder.filter { (ka[it] ?: 0) > 0 || (kb[it] ?: 0) > 0 }
    val org = tr("Organik", "Organic")

    val rows = buildList {
        add(CRow(tr("Konten", "Content"), null, null, Kind.COUNT, header = true))
        add(CRow(tr("Konten tayang (non-Story)", "Posts (non-Story)"), a.contents.toDouble(), b.contents.toDouble(), Kind.COUNT))
        types.forEach { t -> add(CRow(Fmt.type(t, lang), (ka[t] ?: 0).toDouble(), (kb[t] ?: 0).toDouble(), Kind.COUNT, sub = true)) }
        add(CRow("Views", null, null, Kind.NUM, header = true))
        add(CRow("Total", a.views, b.views, Kind.NUM))
        add(CRow(org, a.organic?.views, b.organic?.views, Kind.NUM, sub = true))
        add(CRow("Paid Boost", a.paidBoost?.views, b.paidBoost?.views, Kind.NUM, sub = true))
        add(CRow("Engagement", null, null, Kind.NUM, header = true))
        add(CRow("Total", a.engagements, b.engagements, Kind.NUM))
        add(CRow(org, a.organic?.engagements, b.organic?.engagements, Kind.NUM, sub = true))
        add(CRow("Paid Boost", a.paidBoost?.engagements, b.paidBoost?.engagements, Kind.NUM, sub = true))
        add(CRow("Likes", a.likes, b.likes, Kind.NUM, sub = true))
        add(CRow(tr("Komentar", "Comments"), a.comments, b.comments, Kind.NUM, sub = true))
        add(CRow("Share & Repost", a.shares, b.shares, Kind.NUM, sub = true))
        add(CRow("Saves", a.saves, b.saves, Kind.NUM, sub = true))
        add(CRow(tr("Rata-rata ER", "Average ER"), null, null, Kind.PCT, header = true))
        add(CRow("Total", a.avgEr, b.avgEr, Kind.PCT))
        add(CRow(org, a.organic?.avgEr, b.organic?.avgEr, Kind.PCT, sub = true))
        add(CRow("Paid Boost", a.paidBoost?.avgEr, b.paidBoost?.avgEr, Kind.PCT, sub = true))
        add(CRow(tr("ER keseluruhan", "Overall ER"), a.overallEr, b.overallEr, Kind.PCT, sub = true))
        add(CRow(tr("Followers", "Followers"), null, null, Kind.NUM, header = true))
        add(CRow(tr("Akhir bulan", "End of month"), fa1, fb1, Kind.NUM))
        add(CRow(tr("Pertumbuhan", "Growth"), if (fa0 != null && fa1 != null) fa1 - fa0 else null, if (fb0 != null && fb1 != null) fb1 - fb0 else null, Kind.NUM, sub = true))
    }

    SectionCard(padding = 14.dp) {
        SectionTitle(if (platform == TOTAL) tr("Semua kanal", "All channels") else Fmt.platform(platform), color = pal.onContainer)
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).border(1.dp, Neutral.Border, RoundedCornerShape(12.dp))) {
            Row(Modifier.fillMaxWidth().background(Neutral.Track).padding(horizontal = 10.dp, vertical = 8.dp)) {
                FitText("", Modifier.weight(1.5f), style = MaterialTheme.typography.labelMedium)
                FitText(Fmt.ym(ma.ym, lang, short = true), Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, color = Neutral.TextSecondary, textAlign = TextAlign.End)
                FitText(Fmt.ym(mb.ym, lang, short = true), Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, color = Neutral.TextSecondary, textAlign = TextAlign.End)
                FitText("Δ", Modifier.weight(0.9f), style = MaterialTheme.typography.labelMedium, color = Neutral.TextSecondary, textAlign = TextAlign.End)
            }
            rows.forEach { r -> CompareRowView(r, lang) }
        }
    }
}

@Composable
private fun CompareRowView(r: CRow, lang: Lang) {
    if (r.header) {
        FitText(
            r.label, style = MaterialTheme.typography.labelLarge, color = Neutral.Text, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.fillMaxWidth().background(Neutral.Canvas).padding(horizontal = 10.dp, vertical = 6.dp),
        )
        return
    }
    fun fmt(v: Double?) = when (r.kind) {
        Kind.COUNT -> if (v == null) "-" else Fmt.num(v, lang)
        Kind.NUM -> Fmt.compact(v, lang)
        Kind.PCT -> Fmt.pct(v, lang)
    }
    val (deltaText, deltaColor) = delta(r, lang)
    Row(Modifier.fillMaxWidth().background(Color.White).padding(horizontal = 10.dp, vertical = 5.dp)) {
        FitText(
            (if (r.sub) "   " else "") + r.label, Modifier.weight(1.5f), style = MaterialTheme.typography.bodySmall,
            color = if (r.sub) Neutral.TextSecondary else Neutral.Text,
        )
        FitText(fmt(r.a), Modifier.weight(1f), style = Numeric.merge(MaterialTheme.typography.bodySmall), color = Neutral.Text, textAlign = TextAlign.End)
        FitText(fmt(r.b), Modifier.weight(1f), style = Numeric.merge(MaterialTheme.typography.bodySmall), color = Neutral.Text, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.End)
        FitText(deltaText, Modifier.weight(0.9f), style = Numeric.merge(MaterialTheme.typography.labelSmall), color = deltaColor, textAlign = TextAlign.End)
    }
}

private fun delta(r: CRow, lang: Lang): Pair<String, Color> {
    val a = r.a
    val b = r.b
    if (a == null || b == null) return "-" to Neutral.TextMuted
    val up = StatusColors.PublishedFg
    val down = StatusColors.RejectedFg
    return when (r.kind) {
        Kind.PCT -> {
            val d = b - a
            if (abs(d) < 0.005) "0" to Neutral.TextMuted else ((if (d > 0) "▲" else "▼") + Fmt.signedPts(d, lang).drop(1)) to (if (d > 0) up else down)
        }
        else -> {
            if (a == 0.0 && b == 0.0) "0" to Neutral.TextMuted
            else if (a == 0.0) (if (lang == Lang.EN) "new" else "baru") to up
            else {
                val pct = (b - a) / abs(a) * 100
                if (abs(pct) < 0.05) "0%" to Neutral.TextMuted
                else ((if (pct > 0) "▲" else "▼") + Fmt.pct(abs(pct), lang).replace(Regex("[.,]\\d+%$"), "%")) to (if (pct > 0) up else down)
            }
        }
    }
}
