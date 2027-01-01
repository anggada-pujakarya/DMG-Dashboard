@file:OptIn(ExperimentalLayoutApi::class)

package net.pujakarya.dmgdashboard.ui.screens

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import net.pujakarya.dmgdashboard.AppViewModel
import net.pujakarya.dmgdashboard.Tab
import net.pujakarya.dmgdashboard.UiState
import net.pujakarya.dmgdashboard.data.Creators
import net.pujakarya.dmgdashboard.data.IndexResponse
import net.pujakarya.dmgdashboard.data.MonthData
import net.pujakarya.dmgdashboard.data.Platforms
import net.pujakarya.dmgdashboard.data.previousYm
import net.pujakarya.dmgdashboard.ui.Fmt
import net.pujakarya.dmgdashboard.ui.Lang
import net.pujakarya.dmgdashboard.ui.Links
import net.pujakarya.dmgdashboard.ui.LocalLang
import net.pujakarya.dmgdashboard.ui.components.Avatar
import net.pujakarya.dmgdashboard.ui.components.DropdownPill
import net.pujakarya.dmgdashboard.ui.components.EmptyState
import net.pujakarya.dmgdashboard.ui.components.ErPaidColor
import net.pujakarya.dmgdashboard.ui.components.ErRow
import net.pujakarya.dmgdashboard.ui.components.FitText
import net.pujakarya.dmgdashboard.ui.components.KpiGrid
import net.pujakarya.dmgdashboard.ui.components.LegendRow
import net.pujakarya.dmgdashboard.ui.components.NoteBanner
import net.pujakarya.dmgdashboard.ui.components.OrganicPaidTable
import net.pujakarya.dmgdashboard.ui.components.ScreenHeader
import net.pujakarya.dmgdashboard.ui.components.SectionCard
import net.pujakarya.dmgdashboard.ui.components.SectionTitle
import net.pujakarya.dmgdashboard.ui.components.Segment
import net.pujakarya.dmgdashboard.ui.components.StackedBar
import net.pujakarya.dmgdashboard.ui.components.TwoPane
import net.pujakarya.dmgdashboard.ui.components.tapArea
import net.pujakarya.dmgdashboard.ui.text
import net.pujakarya.dmgdashboard.ui.theme.Neutral
import net.pujakarya.dmgdashboard.ui.theme.StatusColors
import net.pujakarya.dmgdashboard.ui.theme.paletteFor
import net.pujakarya.dmgdashboard.ui.tr

fun creatorHandles(key: String) = if (key == Creators.ANYA) "@malaika_gallery · @malaikagallery · @malaika_gallery" else "@dedy_irvan · @dedyirvan · @dedy.irvan"

@Composable
fun HomeScreen(state: UiState, vm: AppViewModel, expanded: Boolean) {
    val lang = LocalLang.current
    val months = state.index?.months.orEmpty()
    val selected = months.firstOrNull { it.ym == state.selectedYm }
    val currentSuffix = tr(" (berjalan)", " (current)")
    Column(Modifier.fillMaxSize()) {
        ScreenHeader(
            title = "DMG Dashboard",
            subtitle = "Paman Dedy × Anya MalaikaGallery",
            lang = lang,
            onLang = vm::setLang,
            below = {
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Row(Modifier.align(Alignment.CenterVertically), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (months.isNotEmpty()) {
                            DropdownPill(
                                label = Fmt.ym(selected?.ym ?: state.selectedYm, lang),
                                options = months,
                                optionLabel = { m -> Fmt.ym(m.ym, lang) + if (m.ym == state.index?.currentYm) currentSuffix else "" },
                                onSelect = { vm.selectMonth(it.ym) },
                            )
                        }
                        if (state.monthLoading || state.indexLoading) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    }
                    UpdateControls(state, vm)
                }
            },
        )
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = if (expanded) 24.dp else 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            state.error?.let { NoteBanner(it, warn = true) }
            UpdateBanner(state, vm)
            MatchReminder(state.matches.size, vm::openMatches)
            SyncCard(state, vm)
            val month = state.month?.takeIf { it.ym == state.selectedYm }
            when {
                month != null -> {
                    state.monthData(previousYm(month.ym))?.let { VersusLastMonth(month, it, expanded) }
                    GoalsCard(month, expanded)
                    KeySummaryCard(month) { vm.openPaidPosts("ALL") }
                    if (expanded) {
                        TwoPane(left = { CreatorCard(month, Creators.DEDY, { vm.openPaidPosts(Creators.DEDY) }) { vm.openCreator(Creators.DEDY) } }, right = { CreatorCard(month, Creators.ANYA, { vm.openPaidPosts(Creators.ANYA) }) { vm.openCreator(Creators.ANYA) } })
                    } else {
                        CreatorCard(month, Creators.DEDY, { vm.openPaidPosts(Creators.DEDY) }) { vm.openCreator(Creators.DEDY) }
                        CreatorCard(month, Creators.ANYA, { vm.openPaidPosts(Creators.ANYA) }) { vm.openCreator(Creators.ANYA) }
                    }
                    state.index?.let { ContentCountsCard(it, vm::openAllPosts) }
                    SheetCta(month)
                }
                state.monthLoading || state.indexLoading -> SectionCard { LinearProgressIndicator(Modifier.fillMaxWidth()); Text(tr("Memuat data…", "Loading data…"), color = Neutral.TextSecondary) }
                months.isEmpty() -> SectionCard {
                    EmptyState(
                        tr("Belum ada data", "No data yet"),
                        tr("Engine belum menyelesaikan pembaruan pertama. Coba lagi beberapa menit lagi.", "The engine hasn't finished its first update yet. Try again in a few minutes."),
                    )
                }
                else -> SectionCard { EmptyState(tr("Data bulan ini belum tersedia", "This month isn't available yet"), tr("Pilih bulan lain atau perbarui data.", "Pick another month or update the data.")) }
            }
            Spacer(Modifier.size(8.dp))
        }
    }
}

@Composable
private fun UpdateBanner(state: UiState, vm: AppViewModel) {
    val info = state.update.info ?: return
    SectionCard(container = StatusColors.OrganicBg, border = StatusColors.OrganicBg) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                tr("Versi baru tersedia: ", "New version available: ") + "v${info.version}",
                style = MaterialTheme.typography.titleSmall, color = StatusColors.OrganicFg, modifier = Modifier.weight(1f),
            )
            OutlinedButton(onClick = { vm.selectTab(Tab.SETTINGS) }) { Text(tr("Lihat", "View")) }
        }
    }
}

@Composable
private fun SyncCard(state: UiState, vm: AppViewModel) {
    val lang = LocalLang.current
    val idx = state.index
    val quota = idx?.quota
    val running = state.polling || idx?.job?.running == true
    val remaining = quota?.remaining ?: 0
    SectionCard {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                tr("Terakhir diperbarui: ", "Last updated: ") + (idx?.lastRun?.at?.let { Fmt.dateTime(it, lang) } ?: "-") +
                    (idx?.lastRun?.trigger?.let { " · " + Fmt.trigger(it, lang) } ?: ""),
                style = MaterialTheme.typography.bodyMedium, color = Neutral.Text,
            )
            Text(
                tr("Update otomatis berikutnya: ", "Next automatic update: ") + Fmt.dateTime(idx?.nextAutoRun, lang),
                style = MaterialTheme.typography.bodySmall, color = Neutral.TextSecondary,
            )
        }
        if (running) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
            Text(
                tr("Sedang memperbarui di server", "Updating on the server") + (idx?.job?.progress?.let { " · " + tr("langkah ", "step ") + it } ?: "") + "…",
                style = MaterialTheme.typography.bodySmall, color = Neutral.TextSecondary,
            )
        } else idx?.lastRun?.incompleteText(lang)?.let { NoteBanner(it, warn = true) }
        if (!running && quota != null && remaining == 0) {
            Text(tr("Kuota manual hari ini habis. Reset pukul 00:00 WIB.", "Today's manual quota is used up. Resets at 00:00 WIB."), style = MaterialTheme.typography.bodySmall, color = StatusColors.RejectedFg)
        }
    }
}

/** Update now + manual quota, placed top-right in the header across from the month selector. */
@Composable
private fun UpdateControls(state: UiState, vm: AppViewModel) {
    val idx = state.index
    val quota = idx?.quota
    val running = state.polling || idx?.job?.running == true
    val remaining = quota?.remaining ?: 0
    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Button(
            onClick = vm::manualRefresh,
            enabled = remaining > 0 && !running && !state.requestingRefresh && idx != null,
            colors = ButtonDefaults.buttonColors(containerColor = Neutral.Text),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp, vertical = 6.dp),
        ) {
            if (state.requestingRefresh || running) CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
            else Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(tr("Perbarui", "Update now"), style = MaterialTheme.typography.labelLarge)
        }
        val fg = if (remaining > 0) StatusColors.OrganicFg else StatusColors.RejectedFg
        Text(tr("Kuota: ", "Quota: ") + "$remaining/${quota?.limit ?: 2} " + tr("hari ini", "today"), style = MaterialTheme.typography.labelSmall, color = fg)
    }
}

@Composable
private fun KeySummaryCard(month: MonthData, onPaid: () -> Unit) {
    val lang = LocalLang.current
    val t = month.totals
    SectionCard {
        SectionTitle(tr("Ringkasan Utama", "Key Summary"), Fmt.ym(month.ym, lang) + " · " + tr("Dedy & Anya, semua kanal", "Dedy & Anya, all channels"))
        Text(
            month.summary.text(lang) ?: tr("Ringkasan AI belum tersedia untuk bulan ini. Angka di bawah tetap dihitung langsung dari Campaign Tracker.", "The AI summary isn't available for this month yet. The numbers below are still calculated directly from the Campaign Tracker."),
            style = MaterialTheme.typography.bodyLarge, color = Neutral.Text,
        )
        KpiGrid(
            listOf(
                Triple(tr("Total views", "Total views"), Fmt.compact(t.views, lang), null),
                Triple(tr("Total engagement", "Total engagement"), Fmt.compact(t.engagements, lang), tr("likes+komentar+share+saves", "likes+comments+shares+saves")),
                Triple(tr("Konten tayang", "Published content"), Fmt.num(t.contents.toDouble(), lang), tr("di luar Story", "excluding Stories")),
                Triple("Story", Fmt.num(t.stories.toDouble(), lang), tr("jumlah saja", "count only")),
            ),
            columns = 2,
        )
        if (t.organic == null) {
            NoteBanner(
                tr(
                    "Data bulan ini masih dari engine versi lama, jadi angka Organik vs Paid Boost belum tersedia. Perbarui Code.gs di Apps Script lalu jalankan rebuildAll.",
                    "This month's data is still from the old engine, so Organic vs Paid Boost numbers aren't available yet. Update Code.gs in Apps Script, then run rebuildAll.",
                ),
                warn = true,
            )
        }
        val org = t.organic
        val paid = t.paidBoost
        if (org != null && paid != null && paid.contents > 0) {
            Text(
                tr("Organik: ", "Organic: ") + "${Fmt.compact(org.views, lang)} views · ER ${Fmt.pct(org.overallEr, lang)}",
                style = MaterialTheme.typography.bodySmall, color = Neutral.TextSecondary,
            )
            Text(
                "Paid Boost: ${Fmt.compact(paid.views, lang)} views · ER ${Fmt.pct(paid.overallEr, lang)} ›",
                style = MaterialTheme.typography.labelMedium, color = ErPaidColor,
                modifier = Modifier.tapArea(onClick = onPaid),
            )
        }
        if (t.pending > 0) {
            NoteBanner(
                tr(
                    "${t.pending} konten belum diisi metriknya oleh tim. Angka akan bertambah setelah tracker diperbarui (setiap Jumat sebelum 17:00 WIB).",
                    "${t.pending} posts don't have metrics yet. Numbers will grow once the tracker is updated (every Friday before 17:00 WIB).",
                ),
            )
        }
        if (month.unassigned.isNotEmpty()) {
            NoteBanner(
                tr(
                    "${month.unassigned.size} konten Partner Channel belum ditandai milik siapa, jadi tidak dihitung. Tulis misalnya \"Partner Channel (Paman Dedy)\" di kolom CHANNEL.",
                    "${month.unassigned.size} Partner Channel post(s) aren't assigned to a creator, so they're not counted. Write e.g. \"Partner Channel (Paman Dedy)\" in the CHANNEL column.",
                ),
            )
        }
        if (month.check?.match == false) {
            NoteBanner(
                tr(
                    "Catatan: total views hasil hitungan (${Fmt.num(month.check?.computedViews, lang)}) berbeda dengan baris total di sheet (${Fmt.num(month.check?.sheetViews, lang)}).",
                    "Note: computed total views (${Fmt.num(month.check?.computedViews, lang)}) differ from the sheet's total row (${Fmt.num(month.check?.sheetViews, lang)}).",
                ),
                warn = true,
            )
        }
    }
}

@Composable
private fun CreatorCard(month: MonthData, key: String, onPaid: () -> Unit, onClick: () -> Unit) {
    val lang = LocalLang.current
    val pal = paletteFor(key)
    val c = month.creator(key) ?: return
    val m = c.metrics.total
    SectionCard(container = pal.container, border = pal.containerStrong, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Avatar(key, 52.dp)
            Column(Modifier.weight(1f)) {
                Text(Fmt.creator(key), style = MaterialTheme.typography.titleLarge, color = pal.onContainer)
                Text(creatorHandles(key), style = MaterialTheme.typography.bodySmall, color = pal.strong)
            }
            Text(tr("Detail ›", "Details ›"), style = MaterialTheme.typography.labelLarge, color = pal.strong, fontWeight = FontWeight.SemiBold)
        }
        c.summary.text(lang)?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = pal.onContainer) }
        KpiGrid(
            listOf(
                Triple("Views", Fmt.compact(m.views, lang), null),
                Triple("Engagement", Fmt.compact(m.engagements, lang), null),
                Triple(tr("Konten", "Content"), Fmt.num(m.contents.toDouble(), lang), "+ ${m.stories} Story"),
            ),
            valueColor = pal.onContainer,
        )
        ErRow(m.organic?.overallEr, m.paidBoost?.overallEr, m.overallEr, m.paidBoost?.contents ?: 0, pal.onContainer, onPaid)
        Text(tr("Organik vs Paid Boost", "Organic vs Paid Boost"), style = MaterialTheme.typography.labelLarge, color = pal.onContainer)
        OrganicPaidTable(m, compact = true)
        val views = Platforms.own.map { p -> p to (c.metrics.byPlatform.firstOrNull { it.platform == p }?.metrics?.views ?: 0.0) }
        if (views.any { it.second > 0 }) {
            Text(tr("Porsi views per platform", "Views share by platform"), style = MaterialTheme.typography.labelMedium, color = pal.onContainer)
            StackedBar(views.mapIndexed { i, (_, v) -> Segment(v.toFloat(), pal.series[i]) })
            LegendRow(views.mapIndexed { i, (p, v) -> "${Fmt.platform(p)} ${Fmt.compact(v, lang)}" to pal.series[i] })
        }
        val followers = c.followers.filter { it.end != null }
        if (followers.isNotEmpty()) {
            Text(
                tr("Followers/subscriber: ", "Followers/subscribers: ") + followers.joinToString(" · ") { f ->
                    val growth = if (f.start != null && f.end != null && f.end != f.start) " (${Fmt.signedNum(f.end - f.start, lang)})" else ""
                    "${Fmt.platform(f.platform)} ${Fmt.compact(f.end, lang)}$growth"
                },
                style = MaterialTheme.typography.bodySmall, color = pal.onContainer,
            )
        }
    }
}

/** Published content by type, per year and lifetime. Uses only the index, so it adds no download. */
@Composable
private fun ContentCountsCard(index: IndexResponse, onOpen: () -> Unit) {
    val lang = LocalLang.current
    val years = index.years.take(3)
    val first = index.months.minOfOrNull { it.ym } ?: return
    val cols = years + "ALL"
    val typed = index.library != null
    val data = cols.map { y ->
        index.typeCounts(y) ?: index.months.filter { y == "ALL" || it.ym.startsWith(y) }.let { ms -> // engine before 1.5.0: totals only
            mapOf("OTHER" to ms.sumOf { it.contents }, "STORY" to ms.sumOf { it.stories })
        }
    }
    val types = if (typed) PostTypes.filter { (data.last()[it] ?: 0) > 0 } else emptyList()
    SectionCard {
        SectionTitle(tr("Konten tayang per jenis", "Published content by type"), tr("Sejak ", "Since ") + Fmt.ym(first, lang) + " · Dedy & Anya")
        Column {
            CountRow("", years + tr("Total", "Lifetime"), header = true)
            types.forEach { t -> CountRow(Fmt.type(t, lang), data.map { Fmt.num((it[t] ?: 0).toDouble(), lang) }) }
            CountRow(tr("Total di luar Story", "Total excl. Stories"), data.map { Fmt.num(it.withoutStories().toDouble(), lang) })
            CountRow("Story", data.map { Fmt.num((it["STORY"] ?: 0).toDouble(), lang) })
        }
        OutlinedButton(onClick = onOpen) { Text(tr("Lihat & urutkan semua konten ›", "See & sort all posts ›")) }
    }
}

@Composable
private fun CountRow(label: String, values: List<String>, header: Boolean = false) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        FitText(label, style = MaterialTheme.typography.bodyMedium, color = Neutral.TextSecondary, modifier = Modifier.weight(1.6f))
        values.forEachIndexed { i, v ->
            FitText(
                v, style = if (header) MaterialTheme.typography.labelMedium else MaterialTheme.typography.bodyMedium,
                color = if (header) Neutral.TextSecondary else Neutral.Text, textAlign = TextAlign.End,
                fontWeight = if (i == values.lastIndex) FontWeight.SemiBold else null, modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
fun SheetCta(month: MonthData) {
    val lang = LocalLang.current
    val ctx = LocalContext.current
    val url = month.sheetUrl ?: return
    SectionCard {
        SectionTitle(
            tr("Rekap lengkap", "Full recap"),
            tr("Semua konten tayang ", "Every published post for ") + Fmt.ym(month.ym, lang) + tr(" ada di Campaign Tracker.", " is in the Campaign Tracker."),
        )
        OutlinedButton(onClick = { Links.openSheet(ctx, url) }) {
            Text(tr("Buka ", "Open ") + "Campaign Tracker ${month.ym}" + tr(" di Google Sheets ↗", " in Google Sheets ↗"))
        }
    }
}

@Suppress("unused")
private val previewLang = Lang.ID
