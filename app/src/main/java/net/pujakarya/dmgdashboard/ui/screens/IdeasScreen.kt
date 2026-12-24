@file:OptIn(ExperimentalLayoutApi::class)

package net.pujakarya.dmgdashboard.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import net.pujakarya.dmgdashboard.AppViewModel
import net.pujakarya.dmgdashboard.UiState
import net.pujakarya.dmgdashboard.data.Creators
import net.pujakarya.dmgdashboard.data.Idea
import net.pujakarya.dmgdashboard.data.IdeaChange
import net.pujakarya.dmgdashboard.ui.Fmt
import net.pujakarya.dmgdashboard.ui.Links
import net.pujakarya.dmgdashboard.ui.LocalLang
import net.pujakarya.dmgdashboard.ui.components.DropdownPill
import net.pujakarya.dmgdashboard.ui.components.EmptyState
import net.pujakarya.dmgdashboard.ui.components.LegendRow
import net.pujakarya.dmgdashboard.ui.components.NoteBanner
import net.pujakarya.dmgdashboard.ui.components.Pill
import net.pujakarya.dmgdashboard.ui.components.ScreenHeader
import net.pujakarya.dmgdashboard.ui.components.SectionCard
import net.pujakarya.dmgdashboard.ui.components.SectionTitle
import net.pujakarya.dmgdashboard.ui.components.Segment
import net.pujakarya.dmgdashboard.ui.components.StackedBar
import net.pujakarya.dmgdashboard.ui.components.StatusPill
import net.pujakarya.dmgdashboard.ui.text
import net.pujakarya.dmgdashboard.ui.theme.DedyPalette
import net.pujakarya.dmgdashboard.ui.theme.Neutral
import net.pujakarya.dmgdashboard.ui.theme.StatusColors
import net.pujakarya.dmgdashboard.ui.theme.paletteFor
import net.pujakarya.dmgdashboard.ui.tr

private val STATUSES = listOf("PUBLISHED", "ADAPTED", "REJECTED", "PENDING")

private fun statusColor(s: String) = when (s) {
    "PUBLISHED" -> StatusColors.PublishedFg
    "ADAPTED" -> StatusColors.AdaptedFg
    "REJECTED" -> StatusColors.RejectedFg
    else -> androidx.compose.ui.graphics.Color(0xFFCBD5E1)
}

@Composable
fun IdeasScreen(state: UiState, vm: AppViewModel, expanded: Boolean) {
    val lang = LocalLang.current
    val ideas = state.ideas?.ideas.orEmpty()
    var creator by rememberSaveable { mutableStateOf("ALL") }
    var month by rememberSaveable { mutableStateOf("ALL") }
    var status by rememberSaveable { mutableStateOf("ALL") }
    var limit by rememberSaveable { mutableIntStateOf(40) }
    val allMonthsLabel = tr("Semua bulan", "All months")
    val months = listOf("ALL") + ideas.mapNotNull { it.proposedYm }.distinct().sortedDescending()
    val base = ideas.filter { (creator == "ALL" || it.creator == creator) && (month == "ALL" || it.proposedYm == month) }
    val filtered = base.filter { status == "ALL" || it.status == status }
        .sortedWith(compareByDescending<Idea> { it.proposedYm ?: "" }.thenBy { STATUSES.indexOf(it.status) })

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(
            title = "Content Ideas",
            subtitle = tr("Usulan ide untuk Dedy & Anya, dan status eksekusinya", "Ideas proposed for Dedy & Anya, and how they were used"),
            lang = lang,
            onLang = vm::setLang,
        )
        LazyVerticalGrid(
            columns = GridCells.Fixed(if (expanded) 2 else 1),
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = if (expanded) 24.dp else 16.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                SectionCard {
                    SectionTitle(tr("Filter", "Filter"), tr("${filtered.size} dari ${ideas.size} ide", "${filtered.size} of ${ideas.size} ideas"))
                    ChipRow(
                        listOf("ALL" to tr("Semua kreator", "All creators"), Creators.DEDY to "Dedy Irvan", Creators.ANYA to "Anya"),
                        creator, if (creator == Creators.ANYA) paletteFor(Creators.ANYA) else DedyPalette,
                    ) { creator = it; limit = 40 }
                    ChipRow(
                        listOf("ALL" to tr("Semua status", "All statuses")) + STATUSES.map { it to Fmt.ideaStatus(it, lang) },
                        status, if (creator == Creators.ANYA) paletteFor(Creators.ANYA) else DedyPalette,
                    ) { status = it; limit = 40 }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(tr("Bulan usulan: ", "Proposed month: "), style = MaterialTheme.typography.labelLarge, color = Neutral.TextSecondary)
                        DropdownPill(
                            label = if (month == "ALL") tr("Semua bulan", "All months") else Fmt.ym(month, lang),
                            options = months,
                            optionLabel = { if (it == "ALL") allMonthsLabel else Fmt.ym(it, lang) },
                            onSelect = { month = it; limit = 40 },
                        )
                    }
                    if (state.ideasLoading) LinearProgressIndicator(Modifier.fillMaxWidth())
                }
            }
            item(span = { GridItemSpan(maxLineSpan) }) { IdeaSummary(base) }
            if (ideas.isEmpty() && !state.ideasLoading) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    SectionCard { EmptyState(tr("Belum ada data ide", "No idea data yet"), tr("Engine belum memproses file Content Ideas.", "The engine hasn't processed the Content Ideas files yet.")) }
                }
            }
            items(filtered.take(limit), key = { it.id }) { idea ->
                IdeaCard(
                    idea, state.ideaEdits[idea.id],
                    onStatus = { st -> vm.editIdea(idea.id, st, null) },
                    onLink = { l -> vm.editIdea(idea.id, null, l) },
                )
            }
            if (filtered.size > limit) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    OutlinedButton(onClick = { limit += 40 }, modifier = Modifier.fillMaxWidth()) {
                        Text(tr("Tampilkan lebih banyak (${filtered.size - limit} lagi)", "Show more (${filtered.size - limit} more)"))
                    }
                }
            }
        }
        if (state.ideaEdits.isNotEmpty() || state.savingIdeas) {
            HorizontalDivider(color = Neutral.Border)
            Row(
                Modifier.fillMaxWidth().background(Neutral.Surface).padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    if (state.savingIdeas) tr("Menyimpan ke sheet…", "Saving to the sheets…")
                    else tr("${state.ideaEdits.size} perubahan belum disimpan", "${state.ideaEdits.size} unsaved change(s)"),
                    style = MaterialTheme.typography.labelLarge, color = Neutral.Text, modifier = Modifier.weight(1f),
                )
                TextButton(onClick = vm::discardIdeaEdits, enabled = !state.savingIdeas) { Text(tr("Batal", "Discard")) }
                Button(onClick = vm::saveIdeaEdits, enabled = !state.savingIdeas) { Text(tr("Simpan ke sheet", "Save to sheets")) }
            }
        }
    }
}

@Composable
private fun IdeaSummary(ideas: List<Idea>) {
    val lang = LocalLang.current
    SectionCard {
        SectionTitle(tr("Konversi ide", "Idea conversion"), tr("Berapa ide yang dipublikasi, disesuaikan, ditolak, atau belum dieksekusi", "How many ideas were published, adapted, rejected or not executed yet"))
        Creators.all.forEach { key ->
            val mine = ideas.filter { it.creator == key }
            if (mine.isEmpty()) return@forEach
            val counts = STATUSES.associateWith { s -> mine.count { it.status == s } }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row {
                    Text(Fmt.creator(key), style = MaterialTheme.typography.labelLarge, color = paletteFor(key).onContainer, modifier = Modifier.weight(1f))
                    Text("${mine.size} " + tr("ide", "ideas"), style = MaterialTheme.typography.labelMedium, color = Neutral.TextSecondary)
                }
                StackedBar(STATUSES.map { Segment((counts[it] ?: 0).toFloat(), statusColor(it)) }, height = 16.dp)
                Text(STATUSES.joinToString(" · ") { "${Fmt.ideaStatus(it, lang)} ${counts[it]}" }, style = MaterialTheme.typography.bodySmall, color = Neutral.TextSecondary)
            }
        }
        LegendRow(STATUSES.map { Fmt.ideaStatus(it, lang) to statusColor(it) })
        NoteBanner(tr("Status diambil langsung dari kolom Status di sheet ide: Published / Adapted / Rejected (atau Dipublikasi / Disesuaikan / Ditolak). Kosong = Belum Dieksekusi. Link di kolom \"Hasil Pertimbangan / Link Tayang\" jadi tombol buka konten.", "Status comes straight from the idea sheet's Status column: Published / Adapted / Rejected (or Dipublikasi / Disesuaikan / Ditolak). Blank = Pending. A link in the \"Hasil Pertimbangan / Link Tayang\" column becomes the open-post button."))
    }
}

@Composable
private fun IdeaCard(idea: Idea, edit: IdeaChange?, onStatus: (String) -> Unit, onLink: (String) -> Unit) {
    val lang = LocalLang.current
    val ctx = LocalContext.current
    val pal = paletteFor(idea.creator)
    SectionCard(padding = 16.dp) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Pill(Fmt.creatorShort(idea.creator), pal.containerStrong, pal.onContainer)
            StatusPill(idea.status)
            listOfNotNull(idea.format).forEach { Pill(it, Neutral.Track, Neutral.TextSecondary) }
        }
        Text(idea.title, style = MaterialTheme.typography.titleSmall, color = Neutral.Text)
        idea.rubric?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = pal.strong) }
        Text(
            tr("Diusulkan: ", "Proposed: ") + Fmt.ym(idea.proposedYm, lang, short = true) +
                (idea.executedYm?.let { tr("  →  Tayang: ", "  →  Published: ") + Fmt.ym(it, lang, short = true) } ?: ""),
            style = MaterialTheme.typography.labelMedium, color = Neutral.TextSecondary,
        )
        idea.note.text(lang)?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Neutral.Text) }
        val shown = edit?.status ?: idea.status
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(tr("Ubah status:", "Set status:"), style = MaterialTheme.typography.labelMedium, color = Neutral.TextSecondary)
            DropdownPill(Fmt.ideaStatus(shown, lang), STATUSES, { Fmt.ideaStatus(it, lang) }, onStatus)
            if (edit != null) Pill(tr("Belum disimpan", "Unsaved"), StatusColors.AdaptedBg, StatusColors.AdaptedFg)
        }
        if (shown == "PUBLISHED" || shown == "ADAPTED") {
            OutlinedTextField(
                value = edit?.link ?: "", onValueChange = onLink, singleLine = true,
                label = { Text(tr("Link konten (opsional)", "Post link (optional)")) },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (idea.links.isNotEmpty()) {
            LinkBox(tr("Link tayang", "Published link"), StatusColors.PublishedFg, StatusColors.PublishedBg, StatusColors.PublishedBg, pal.strong, idea.links.map { Fmt.platform(it.platform) to it.url })
        }
        if (idea.refs.isNotEmpty()) {
            val image = tr("Gambar", "Image")
            LinkBox(
                tr("Link referensi", "Reference link"), Neutral.TextSecondary, Color.White, Neutral.Border, pal.strong,
                idea.refs.map { r ->
                    val label = when {
                        r.platform != null -> Fmt.platform(r.platform)
                        r.kind == "IMAGE" -> image
                        r.kind == "VIDEO" -> "Video"
                        else -> r.host ?: "Link"
                    }
                    label to r.url
                },
            )
        }
        idea.sourceUrl?.let { url ->
            TextButton(onClick = { Links.openSheet(ctx, url) }, contentPadding = PaddingValues(0.dp)) {
                Text(tr("Sumber: ", "Source: ") + (idea.source ?: "Sheet") + " ↗", style = MaterialTheme.typography.labelSmall, color = Neutral.TextMuted, modifier = Modifier.width(320.dp))
            }
        }
    }
}

/** Published and reference links each get their own titled box, so they can't be mistaken for one another. */
@Composable
private fun LinkBox(title: String, titleColor: Color, bg: Color, border: Color, linkColor: Color, items: List<Pair<String, String>>) {
    val ctx = LocalContext.current
    val shape = RoundedCornerShape(12.dp)
    Column(Modifier.fillMaxWidth().background(bg, shape).border(1.dp, border, shape).padding(start = 12.dp, end = 12.dp, top = 10.dp)) {
        Text(title, style = MaterialTheme.typography.labelMedium, color = titleColor)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            items.forEach { (label, url) ->
                TextButton(onClick = { Links.openUrl(ctx, url) }, contentPadding = PaddingValues(0.dp)) { Text("$label ↗", color = linkColor) }
            }
        }
    }
}
