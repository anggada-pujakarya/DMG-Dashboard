@file:OptIn(ExperimentalLayoutApi::class)

package net.pujakarya.dmgdashboard.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import net.pujakarya.dmgdashboard.AppViewModel
import net.pujakarya.dmgdashboard.UiState
import net.pujakarya.dmgdashboard.data.CreatorBlock
import net.pujakarya.dmgdashboard.data.Insight
import net.pujakarya.dmgdashboard.data.Metrics
import net.pujakarya.dmgdashboard.data.MonthData
import net.pujakarya.dmgdashboard.data.Platforms
import net.pujakarya.dmgdashboard.data.Post
import net.pujakarya.dmgdashboard.ui.Fmt
import net.pujakarya.dmgdashboard.ui.Lang
import net.pujakarya.dmgdashboard.ui.Links
import net.pujakarya.dmgdashboard.ui.LocalLang
import net.pujakarya.dmgdashboard.ui.components.AiBox
import net.pujakarya.dmgdashboard.ui.components.DropdownPill
import net.pujakarya.dmgdashboard.ui.components.EmptyState
import net.pujakarya.dmgdashboard.ui.components.ErRow
import net.pujakarya.dmgdashboard.ui.components.FitText
import net.pujakarya.dmgdashboard.ui.components.HBarChart
import net.pujakarya.dmgdashboard.ui.components.KpiGrid
import net.pujakarya.dmgdashboard.ui.components.LegendRow
import net.pujakarya.dmgdashboard.ui.components.NoteBanner
import net.pujakarya.dmgdashboard.ui.components.OrganicPaidTable
import net.pujakarya.dmgdashboard.ui.components.PaidPill
import net.pujakarya.dmgdashboard.ui.components.Pill
import net.pujakarya.dmgdashboard.ui.components.ScreenHeader
import net.pujakarya.dmgdashboard.ui.components.SectionCard
import net.pujakarya.dmgdashboard.ui.components.SectionTitle
import net.pujakarya.dmgdashboard.ui.components.Segment
import net.pujakarya.dmgdashboard.ui.components.StackedBar
import net.pujakarya.dmgdashboard.ui.components.TwoPane
import net.pujakarya.dmgdashboard.ui.text
import net.pujakarya.dmgdashboard.ui.theme.CreatorPalette
import net.pujakarya.dmgdashboard.ui.theme.DedyPalette
import net.pujakarya.dmgdashboard.ui.theme.Neutral
import net.pujakarya.dmgdashboard.ui.theme.Numeric
import net.pujakarya.dmgdashboard.ui.theme.StatusColors
import net.pujakarya.dmgdashboard.ui.theme.paletteFor
import net.pujakarya.dmgdashboard.ui.tr

@Composable
fun CreatorScreen(state: UiState, vm: AppViewModel, key: String, expanded: Boolean) {
    BackHandler { vm.closeCreator() }
    val lang = LocalLang.current
    val pal = paletteFor(key)
    val month = state.month?.takeIf { it.ym == state.selectedYm }
    val c = month?.creator(key)
    Column(Modifier.fillMaxSize().background(Neutral.Canvas)) {
        ScreenHeader(
            title = Fmt.creator(key),
            subtitle = Fmt.ym(state.selectedYm, lang) + " · " + creatorHandles(key),
            lang = lang,
            onLang = vm::setLang,
            titleColor = pal.onContainer,
            background = pal.container,
            onBack = vm::closeCreator,
            creator = key,
        )
        if (month == null || c == null) {
            Box(Modifier.padding(16.dp)) { SectionCard { EmptyState(tr("Data belum tersedia", "No data yet"), tr("Kembali dan pilih bulan lain.", "Go back and choose another month.")) } }
            return@Column
        }
        val hPad = if (expanded) 24.dp else 16.dp
        if (expanded) {
            TwoPane(
                modifier = Modifier.fillMaxSize().padding(horizontal = hPad),
                left = {
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        CreatorSummaryCard(month, c, pal) { vm.openPaidPosts(key) }
                        VolumeCard(c, pal)
                        OrganicPaidCard(c)
                        MetricsCard(c, pal)
                    }
                },
                right = {
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        RankingsCard(month, c, pal)
                        ContentListCard(month, c.key, pal)
                        SheetCta(month)
                    }
                },
            )
        } else {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = hPad, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                CreatorSummaryCard(month, c, pal) { vm.openPaidPosts(key) }
                VolumeCard(c, pal)
                OrganicPaidCard(c)
                MetricsCard(c, pal)
                RankingsCard(month, c, pal)
                ContentListCard(month, c.key, pal)
                SheetCta(month)
            }
        }
    }
}

@Composable
private fun CreatorSummaryCard(month: MonthData, c: CreatorBlock, pal: CreatorPalette, onPaid: () -> Unit) {
    val lang = LocalLang.current
    val m = c.metrics.total
    SectionCard(container = pal.container, border = pal.containerStrong) {
        SectionTitle(tr("Ringkasan ", "Summary · ") + Fmt.ym(month.ym, lang), tr("YouTube, Instagram & TikTok", "YouTube, Instagram & TikTok"), color = pal.onContainer)
        Text(
            c.summary.text(lang) ?: tr("Ringkasan AI belum tersedia. Angka tetap dihitung langsung dari tracker.", "AI summary not available yet. Numbers are still calculated from the tracker."),
            style = MaterialTheme.typography.bodyLarge, color = pal.onContainer,
        )
        KpiGrid(
            listOf(
                Triple("Views", Fmt.num(m.views, lang), null),
                Triple("Engagement", Fmt.num(m.engagements, lang), null),
                Triple(tr("Konten tayang", "Published"), "${m.contents}", "+ ${m.stories} Story"),
            ),
            valueColor = pal.onContainer,
        )
        ErRow(m.organic?.overallEr, m.paidBoost?.overallEr, m.overallEr, m.paidBoost?.contents ?: 0, pal.onContainer, onPaid)
        if (m.pending > 0) NoteBanner(tr("${m.pending} konten belum diisi metriknya; ditampilkan sebagai \"-\" dan belum ikut dihitung.", "${m.pending} posts have no metrics yet; shown as \"-\" and not counted yet."))
    }
}

@Composable
private fun OrganicPaidCard(c: CreatorBlock) {
    SectionCard {
        SectionTitle(tr("Organik vs Paid Boost", "Organic vs Paid Boost"), tr("Semua kanal · Total = gabungan organik + paid", "All channels · Total = organic + paid combined"))
        OrganicPaidTable(c.metrics.total)
        c.metrics.byPlatform.filter { it.platform in Platforms.own && (it.metrics.paidBoost?.contents ?: 0) > 0 }.forEach { pm ->
            Text(Fmt.platform(pm.platform), style = MaterialTheme.typography.labelLarge, color = Neutral.Text)
            OrganicPaidTable(pm.metrics, compact = true)
        }
        Text(
            tr("ER = total engagement ÷ total views, hanya dari konten yang punya views.", "ER = total engagement ÷ total views, counting only posts with views."),
            style = MaterialTheme.typography.bodySmall, color = Neutral.TextMuted,
        )
    }
}

@Composable
private fun VolumeCard(c: CreatorBlock, pal: CreatorPalette) {
    val lang = LocalLang.current
    val types = Fmt.typeOrder.filter { t -> (c.volume.total[t] ?: 0) > 0 }
    val colorOf = { t: String -> pal.series[Fmt.typeOrder.indexOf(t).coerceIn(0, pal.series.lastIndex)] }
    val total = c.volume.total.values.sum()
    SectionCard {
        SectionTitle(tr("Jumlah konten per jenis", "Content count by type"), tr("Total $total konten bulan ini", "$total posts this month"))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            types.forEach { t -> Pill("${Fmt.type(t, lang)} ${c.volume.total[t]}", pal.container, pal.onContainer) }
        }
        c.volume.byPlatform.forEach { pc ->
            val count = pc.counts.values.sum()
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row {
                    Text(Fmt.platform(pc.platform), style = MaterialTheme.typography.labelLarge, color = Neutral.Text, modifier = Modifier.weight(1f))
                    Text("$count " + tr("konten", "posts"), style = Numeric.merge(MaterialTheme.typography.labelMedium), color = Neutral.TextSecondary)
                }
                StackedBar(types.map { t -> Segment((pc.counts[t] ?: 0).toFloat(), colorOf(t)) }, maxTotal = null)
                Text(
                    types.filter { (pc.counts[it] ?: 0) > 0 }.joinToString(" · ") { "${pc.counts[it]} ${Fmt.type(it, lang)}" }.ifBlank { tr("Tidak ada konten", "No content") },
                    style = MaterialTheme.typography.bodySmall, color = Neutral.TextSecondary,
                )
            }
        }
        LegendRow(types.map { Fmt.type(it, lang) to colorOf(it) })
        NoteBanner(tr("Story dihitung jumlahnya saja; views dan engagement Story tidak dicatat (\"-\").", "Stories are counted only; their views and engagement aren't tracked (\"-\")."))
    }
}

@Composable
private fun MetricsCard(c: CreatorBlock, pal: CreatorPalette) {
    val lang = LocalLang.current
    val platforms = c.metrics.byPlatform.filter { it.platform in Platforms.own }
    SectionCard {
        SectionTitle(tr("Perolehan performa", "Performance totals"), tr("Grand total & dipisah per platform", "Grand total & split by platform"))
        val t = c.metrics.total
        KpiGrid(
            listOf(
                Triple("Views", Fmt.num(t.views, lang), null),
                Triple(tr("Komentar", "Comments"), Fmt.num(t.comments, lang), null),
                Triple("Share & Repost", Fmt.num(t.shares, lang), null),
                Triple("Saves", Fmt.num(t.saves, lang), null),
                Triple("Likes", Fmt.num(t.likes, lang), null),
            ),
            valueColor = pal.onContainer,
        )
        HorizontalDivider(color = Neutral.Border)
        Text(tr("Views per platform", "Views by platform"), style = MaterialTheme.typography.labelLarge, color = Neutral.Text)
        HBarChart(
            rows = platforms.mapIndexed { i, pm -> Triple(Fmt.platform(pm.platform), pm.metrics.views, pal.series[i.coerceAtMost(pal.series.lastIndex)]) },
            valueText = { Fmt.compact(it, lang) },
        )
        HorizontalDivider(color = Neutral.Border)
        MetricTable(platforms.map { it.platform to it.metrics }, t)
        Text(
            tr("\"-\" = data tidak tersedia di platform itu (mis. YouTube tidak punya data share & saves) atau belum diisi.", "\"-\" = not available on that platform (e.g. YouTube has no share & save data) or not filled in yet."),
            style = MaterialTheme.typography.bodySmall, color = Neutral.TextMuted,
        )
    }
}

@Composable
private fun MetricTable(cols: List<Pair<String, Metrics>>, total: Metrics) {
    val lang = LocalLang.current
    val headers = cols.map { Fmt.platform(it.first) } + listOf("Total")
    val all = cols.map { it.second } + listOf(total)
    val rows: List<Pair<String, (Metrics) -> String>> = listOf(
        tr("Konten", "Posts") to { m -> "${m.contents}" },
        "Story" to { m -> "${m.stories}" },
        "Views" to { m -> Fmt.compact(m.views, lang) },
        "Likes" to { m -> Fmt.compact(m.likes, lang) },
        tr("Komentar", "Comments") to { m -> Fmt.compact(m.comments, lang) },
        "Share & Repost" to { m -> Fmt.compact(m.shares, lang) },
        "Saves" to { m -> Fmt.compact(m.saves, lang) },
        "Engagement" to { m -> Fmt.compact(m.engagements, lang) },
        tr("ER organik", "Organic ER") to { m -> Fmt.pct(m.organic?.overallEr, lang) },
    )
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).border(1.dp, Neutral.Border, RoundedCornerShape(12.dp))) {
        Row(Modifier.fillMaxWidth().background(Neutral.Track).padding(horizontal = 10.dp, vertical = 8.dp)) {
            FitText("", style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1.3f))
            headers.forEach { h -> FitText(h, style = MaterialTheme.typography.labelMedium, color = Neutral.TextSecondary, modifier = Modifier.weight(1f), textAlign = TextAlign.End) }
        }
        rows.forEachIndexed { i, (label, f) ->
            Row(Modifier.fillMaxWidth().background(if (i % 2 == 1) Neutral.Canvas else Color.White).padding(horizontal = 10.dp, vertical = 7.dp)) {
                FitText(label, style = MaterialTheme.typography.bodySmall, color = Neutral.Text, modifier = Modifier.weight(1.3f))
                all.forEachIndexed { j, m ->
                    FitText(
                        f(m), style = Numeric.merge(MaterialTheme.typography.bodySmall),
                        fontWeight = if (j == all.lastIndex) FontWeight.SemiBold else FontWeight.Normal,
                        color = Neutral.Text, modifier = Modifier.weight(1f), textAlign = TextAlign.End,
                    )
                }
            }
        }
    }
}

@Composable
private fun RankingsCard(month: MonthData, c: CreatorBlock, pal: CreatorPalette) {
    val lang = LocalLang.current
    var platform by rememberSaveable(c.key) { mutableStateOf(c.rankings.firstOrNull { it.poolSize > 0 }?.platform ?: "YT") }
    val r = c.rankings.firstOrNull { it.platform == platform }
    SectionCard {
        SectionTitle(
            tr("Konten works & kurang works", "Top & underperforming content"),
            tr("Per platform · views, engagement & ER dibanding rata-rata platform bulan ini", "Per platform · views, engagement & ER vs. the platform's monthly average"),
        )
        NoteBanner(
            tr(
                "Hanya konten Organik. Konten bertanda Paid Boost tidak pernah ditampilkan di sini. Konten masuk jika ER-nya dalam rentang ±0,75 poin dari rata-rata ER per konten organik di platform itu.",
                "Organic posts only. Posts tagged Paid Boost are never featured here. A post qualifies when its ER is within ±0.75 points of the platform's average ER per organic post.",
            ),
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Platforms.own.forEach { p ->
                val sel = p == platform
                Box(
                    Modifier.clip(RoundedCornerShape(50))
                        .background(if (sel) pal.strong else pal.container)
                        .clickable { platform = p }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) { Text(Fmt.platform(p), style = MaterialTheme.typography.labelLarge, color = if (sel) Color.White else pal.onContainer) }
            }
        }
        if (r == null || r.poolSize == 0) {
            NoteBanner(tr("Belum ada konten ${Fmt.platform(platform)} dengan metrik bulan ini.", "No ${Fmt.platform(platform)} posts with metrics this month yet."))
            return@SectionCard
        }
        Text(
            tr("Rata-rata ER per konten organik ${Fmt.platform(platform)}: ", "${Fmt.platform(platform)} average ER per organic post: ") + Fmt.pct(r.avgEr, lang) +
                tr(" · dari ${r.poolSize} konten organik terukur", " · from ${r.poolSize} measured organic posts"),
            style = MaterialTheme.typography.bodySmall, color = Neutral.TextSecondary,
        )
        RankHeader(tr("3 konten yang works", "3 content that works"), StatusColors.TopBg, StatusColors.TopFg)
        if (r.top.isEmpty()) Text(tr("Belum ada konten yang memenuhi kriteria.", "No posts meet the criteria yet."), style = MaterialTheme.typography.bodySmall, color = Neutral.TextSecondary)
        r.top.forEachIndexed { i, id -> month.post(id)?.let { PostInsightCard(it, month.insight(id), i + 1, true, r.avgEr, pal) } }
        if (r.top.size in 1..2) Text(tr("Hanya ${r.top.size} konten yang memenuhi kriteria.", "Only ${r.top.size} post(s) meet the criteria."), style = MaterialTheme.typography.bodySmall, color = Neutral.TextMuted)
        RankHeader(tr("3 konten yang kurang works", "3 content that underperformed"), StatusColors.BottomBg, StatusColors.BottomFg)
        if (r.bottom.isEmpty()) Text(tr("Tidak ada konten yang memenuhi kriteria.", "No posts meet the criteria."), style = MaterialTheme.typography.bodySmall, color = Neutral.TextSecondary)
        r.bottom.forEachIndexed { i, id -> month.post(id)?.let { PostInsightCard(it, month.insight(id), i + 1, false, r.avgEr, pal) } }
    }
}

@Composable
private fun RankHeader(text: String, bg: Color, fg: Color) {
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(bg).padding(horizontal = 12.dp, vertical = 8.dp)) {
        Text(text, style = MaterialTheme.typography.titleSmall, color = fg)
    }
}

@Composable
private fun PostInsightCard(p: Post, ins: Insight?, rank: Int, top: Boolean, avgEr: Double?, pal: CreatorPalette) {
    val lang = LocalLang.current
    val ctx = LocalContext.current
    val (rbg, rfg) = if (top) StatusColors.TopBg to StatusColors.TopFg else StatusColors.BottomBg to StatusColors.BottomFg
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).border(1.dp, Neutral.Border, RoundedCornerShape(14.dp)).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Pill("#$rank", rbg, rfg)
            Pill(Fmt.platform(p.platform) + " · " + Fmt.type(p.type, lang), pal.container, pal.onContainer)
            PaidPill(p.paid)
            Pill(Fmt.date(p.date, lang), Neutral.Track, Neutral.TextSecondary)
        }
        Text(p.desc, style = MaterialTheme.typography.bodyMedium, color = Neutral.Text)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            MiniMetric("Views", Fmt.num(p.views, lang))
            MiniMetric("Likes", Fmt.num(p.likes, lang))
            MiniMetric(tr("Komentar", "Comments"), Fmt.num(p.comments, lang))
            MiniMetric("Share", Fmt.num(p.shares, lang))
            MiniMetric("Saves", Fmt.num(p.saves, lang))
            MiniMetric("ER", Fmt.pct(p.er, lang))
        }
        if (p.er != null && avgEr != null) {
            Text(
                "ER ${Fmt.pct(p.er, lang)} · ${Fmt.signedPts(p.er - avgEr, lang)} " + tr("poin vs rata-rata per konten", "pts vs the average per post") + " ${Fmt.pct(avgEr, lang)}",
                style = Numeric.merge(MaterialTheme.typography.labelMedium), color = rfg,
            )
        }
        if (ins != null) {
            AiBox(tr("Konten apa ini", "What it is"), ins.what.text(lang), pal.strong, pal.container)
            AiBox(if (top) tr("Kenapa works", "Why it worked") else tr("Kenapa kurang works", "Why it underperformed"), ins.why.text(lang), pal.strong, pal.container)
            AiBox(if (top) tr("Cara mengulang", "How to repeat it") else tr("Saran perbaikan", "How to improve"), ins.tip.text(lang), pal.strong, pal.container)
        } else {
            Text(tr("Analisis AI belum tersedia untuk konten ini.", "AI analysis isn't available for this post yet."), style = MaterialTheme.typography.bodySmall, color = Neutral.TextMuted)
        }
        p.link?.let { link ->
            OutlinedButton(onClick = { Links.openUrl(ctx, link) }) { Text(tr("Lihat konten ↗", "View post ↗")) }
        }
    }
}

@Composable
internal fun MiniMetric(label: String, value: String, highlight: Boolean = false) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = Neutral.TextMuted)
        Text(
            value, style = Numeric.merge(MaterialTheme.typography.labelLarge),
            color = if (highlight) DedyPalette.strong else Neutral.Text, fontWeight = if (highlight) FontWeight.Bold else null,
        )
    }
}

@Composable
private fun ContentListCard(month: MonthData, key: String, pal: CreatorPalette) {
    val lang = LocalLang.current
    val ctx = LocalContext.current
    val all = month.posts.filter { it.creator == key }
    var platform by rememberSaveable(key) { mutableStateOf("ALL") }
    var type by rememberSaveable(key) { mutableStateOf("ALL") }
    var limit by rememberSaveable(key) { mutableIntStateOf(30) }
    val platforms = listOf("ALL") + listOf("YT", "IG", "TT", "PARTNER").filter { p -> all.any { it.platform == p } }
    val types = listOf("ALL") + Fmt.typeOrder.filter { t -> all.any { it.type == t } }
    val filtered = all.filter { (platform == "ALL" || it.platform == platform) && (type == "ALL" || it.type == type) }
    SectionCard {
        SectionTitle(tr("Semua konten tayang", "All published content"), tr("${filtered.size} konten · ketuk ↗ untuk membuka", "${filtered.size} posts · tap ↗ to open"))
        val allPlatforms = tr("Semua platform", "All platforms")
        val allTypes = tr("Semua jenis", "All types")
        val platformLabel = { p: String -> if (p == "ALL") allPlatforms else Fmt.platform(p) }
        val typeLabel = { t: String -> if (t == "ALL") allTypes else Fmt.type(t, lang) }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DropdownPill(platformLabel(platform), platforms, platformLabel, { platform = it; limit = 30 })
            DropdownPill(typeLabel(type), types, typeLabel, { type = it; limit = 30 })
        }
        filtered.take(limit).forEachIndexed { i, p ->
            if (i > 0) HorizontalDivider(color = Neutral.Border)
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        Fmt.date(p.date, lang) + " · " + Fmt.platform(if (p.platform == "PARTNER") "PARTNER" else p.platform) + " · " + Fmt.type(p.type, lang) + if (p.paid) " · Paid Boost" else "",
                        style = MaterialTheme.typography.labelMedium, color = pal.strong,
                    )
                    Text(p.desc, style = MaterialTheme.typography.bodySmall, color = Neutral.Text)
                    p.collab?.let { Text(tr("Kolaborasi: ", "Collab: ") + it, style = MaterialTheme.typography.labelSmall, color = Neutral.TextMuted) }
                    Text(
                        when {
                            p.type == "STORY" -> tr("Story · metrik tidak dihitung (-)", "Story · metrics not tracked (-)")
                            p.pending -> tr("Metrik belum diisi (-)", "Metrics not filled in yet (-)")
                            else -> "Views ${Fmt.num(p.views, lang)} · Eng ${Fmt.num(p.eng, lang)} · ER ${Fmt.pct(p.er, lang)}"
                        },
                        style = Numeric.merge(MaterialTheme.typography.labelSmall), color = Neutral.TextSecondary,
                    )
                }
                if (p.link != null) {
                    TextButton(onClick = { Links.openUrl(ctx, p.link) }) { Text("↗", style = MaterialTheme.typography.titleMedium, color = pal.strong) }
                } else {
                    Spacer(Modifier.width(48.dp))
                }
            }
        }
        if (filtered.size > limit) {
            OutlinedButton(onClick = { limit += 40 }, modifier = Modifier.fillMaxWidth()) {
                Text(tr("Tampilkan lebih banyak (${filtered.size - limit} lagi)", "Show more (${filtered.size - limit} more)"))
            }
        }
        if (filtered.isEmpty()) Text(tr("Tidak ada konten untuk filter ini.", "No content for this filter."), style = MaterialTheme.typography.bodySmall, color = Neutral.TextSecondary)
    }
}

@Composable
fun ChipRow(options: List<Pair<String, String>>, selected: String, pal: CreatorPalette, onSelect: (String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (value, label) ->
            val sel = value == selected
            Box(
                Modifier.clip(RoundedCornerShape(50))
                    .background(if (sel) pal.strong else Color.White)
                    .border(1.dp, if (sel) pal.strong else Neutral.Border, RoundedCornerShape(50))
                    .clickable { onSelect(value) }
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) { Text(label, style = MaterialTheme.typography.labelMedium, color = if (sel) Color.White else Neutral.TextSecondary) }
        }
    }
}

@Suppress("unused")
private fun unusedLang(l: Lang) = l
