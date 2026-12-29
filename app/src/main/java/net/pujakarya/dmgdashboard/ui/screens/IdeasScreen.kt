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
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import net.pujakarya.dmgdashboard.AppViewModel
import net.pujakarya.dmgdashboard.UiState
import net.pujakarya.dmgdashboard.data.Creators
import net.pujakarya.dmgdashboard.data.Idea
import net.pujakarya.dmgdashboard.data.IdeaChange
import net.pujakarya.dmgdashboard.ui.Fmt
import net.pujakarya.dmgdashboard.ui.Lang
import net.pujakarya.dmgdashboard.ui.Links
import net.pujakarya.dmgdashboard.ui.LocalLang
import net.pujakarya.dmgdashboard.ui.components.ActiveFilter
import net.pujakarya.dmgdashboard.ui.components.ActiveFilters
import net.pujakarya.dmgdashboard.ui.components.ChoiceField
import net.pujakarya.dmgdashboard.ui.components.DropdownPill
import net.pujakarya.dmgdashboard.ui.components.EmptyState
import net.pujakarya.dmgdashboard.ui.components.FilterButton
import net.pujakarya.dmgdashboard.ui.components.FilterSheet
import net.pujakarya.dmgdashboard.ui.components.LegendRow
import net.pujakarya.dmgdashboard.ui.components.NoteBanner
import net.pujakarya.dmgdashboard.ui.components.Pill
import net.pujakarya.dmgdashboard.ui.components.ScreenHeader
import net.pujakarya.dmgdashboard.ui.components.SearchField
import net.pujakarya.dmgdashboard.ui.components.SectionCard
import net.pujakarya.dmgdashboard.ui.components.SectionTitle
import net.pujakarya.dmgdashboard.ui.components.Segment
import net.pujakarya.dmgdashboard.ui.components.StackedBar
import net.pujakarya.dmgdashboard.ui.components.StatusPill
import net.pujakarya.dmgdashboard.ui.components.TextLink
import net.pujakarya.dmgdashboard.ui.text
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

/** Every search word must appear somewhere in the idea's own text. The website searches the same fields. */
private fun Idea.has(words: List<String>, lang: Lang): Boolean {
    if (words.isEmpty()) return true
    val text = (listOf(title, rubric, format, angle, note.text(lang)) + gear).filterNotNull().joinToString(" ")
    return words.all { text.contains(it, ignoreCase = true) }
}

@Composable
fun IdeasScreen(state: UiState, vm: AppViewModel, expanded: Boolean) {
    val lang = LocalLang.current
    val ideas = state.ideas?.ideas.orEmpty()
    var creator by rememberSaveable { mutableStateOf("ALL") }
    var month by rememberSaveable { mutableStateOf("ALL") }
    var status by rememberSaveable { mutableStateOf("ALL") }
    var query by rememberSaveable { mutableStateOf("") }
    var limit by rememberSaveable { mutableIntStateOf(40) }
    var sheet by rememberSaveable { mutableStateOf(false) }
    val allMonthsLabel = tr("Semua bulan", "All months")
    val months = listOf("ALL") + ideas.mapNotNull { it.proposedYm }.distinct().sortedDescending()
    val base = ideas.filter { (creator == "ALL" || it.creator == creator) && (month == "ALL" || it.proposedYm == month) }
    val words = query.split(Regex("\\s+")).filter { it.isNotBlank() }
    val filtered = base.filter { (status == "ALL" || it.status == status) && it.has(words, lang) }
        .sortedWith(compareByDescending<Idea> { it.proposedYm ?: "" }.thenBy { STATUSES.indexOf(it.status) })
    // keeps the search words
    val clear = { creator = "ALL"; month = "ALL"; status = "ALL"; limit = 40 }
    val on = buildList {
        if (month != "ALL") add(ActiveFilter(Fmt.ym(month, lang)) { month = "ALL"; limit = 40 })
        if (creator != "ALL") add(ActiveFilter(Fmt.creator(creator)) { creator = "ALL"; limit = 40 })
        if (status != "ALL") add(ActiveFilter("Status: " + Fmt.ideaStatus(status, lang)) { status = "ALL"; limit = 40 })
    }

    if (sheet) {
        FilterSheet(tr("Lihat ${filtered.size} ide", "Show ${filtered.size} ideas"), clear, { sheet = false }) {
            ChoiceField(tr("Kreator", "Creator"), creator, listOf("ALL" to tr("Semua kreator", "All creators")) + Creators.all.map { it to Fmt.creator(it) }) { creator = it; limit = 40 }
            ChoiceField(tr("Bulan usulan", "Proposed month"), month, months.map { it to if (it == "ALL") allMonthsLabel else Fmt.ym(it, lang) }) { month = it; limit = 40 }
            ChoiceField(tr("Status tayang", "Publishing status"), status, listOf("ALL" to tr("Semua status", "All statuses")) + STATUSES.map { it to Fmt.ideaStatus(it, lang) }) { status = it; limit = 40 }
        }
    }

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
                val focus = LocalFocusManager.current
                SectionCard {
                    SearchField(query, tr("Cari ide…", "Search ideas…")) { query = it; limit = 40 }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        FilterButton(on.size) { focus.clearFocus(); sheet = true }
                        Text(
                            if (filtered.size == ideas.size) tr("${ideas.size} ide", "${ideas.size} ideas") else tr("${filtered.size} dari ${ideas.size} ide", "${filtered.size} of ${ideas.size} ideas"),
                            style = MaterialTheme.typography.bodySmall, color = Neutral.TextSecondary, modifier = Modifier.align(Alignment.CenterVertically),
                        )
                    }
                    ActiveFilters(on, clear)
                    if (state.ideasLoading) LinearProgressIndicator(Modifier.fillMaxWidth())
                }
            }
            if (words.isEmpty() && state.matches.isNotEmpty()) item(span = { GridItemSpan(maxLineSpan) }) { MatchReminder(state.matches.size, vm::openMatches) }
            // While searching the summary steps aside, so the matches sit right below the search box.
            if (words.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) { IdeaSummary(base) }
            if (ideas.isEmpty() && !state.ideasLoading) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    SectionCard { EmptyState(tr("Belum ada data ide", "No idea data yet"), tr("Engine belum memproses file Content Ideas.", "The engine hasn't processed the Content Ideas files yet.")) }
                }
            }
            if (ideas.isNotEmpty() && filtered.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    SectionCard {
                        EmptyState(
                            tr("Tidak ada ide", "No ideas"),
                            when {
                                words.isEmpty() -> tr("Tidak ada ide yang cocok dengan filter ini.", "No ideas match these filters.")
                                on.isNotEmpty() -> tr("Coba kata lain, atau hapus filter.", "Try another word, or remove the filters.")
                                else -> tr("Tidak ada ide yang cocok dengan pencarian ini.", "No ideas match this search.")
                            },
                        )
                    }
                }
            }
            items(filtered.take(limit), key = { it.id }) { idea ->
                IdeaCard(
                    idea, state.ideaEdits[idea.id],
                    showAngle = idea.angle?.let { a -> words.any { a.contains(it, ignoreCase = true) } } == true,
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
        NoteBanner(tr("Diisi oleh tim PUJAKARYA lewat kolom Status di sheet Content Ideas.", "Filled in by the PUJAKARYA team in the Status column of the Content Ideas sheets."))
    }
}

@Composable
private fun IdeaCard(idea: Idea, edit: IdeaChange?, showAngle: Boolean, onStatus: (String) -> Unit, onLink: (String) -> Unit) {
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
        // only when the search matched it, so it's clear why this idea was found
        if (showAngle) idea.angle?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Neutral.TextSecondary) }
        idea.note.text(lang)?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Neutral.Text) }
        val shown = edit?.status ?: idea.status
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(tr("Ubah status:", "Set status:"), modifier = Modifier.align(Alignment.CenterVertically), style = MaterialTheme.typography.labelMedium, color = Neutral.TextSecondary)
            DropdownPill(Fmt.ideaStatus(shown, lang), STATUSES, { Fmt.ideaStatus(it, lang) }, onStatus)
            if (edit != null) Pill(tr("Belum disimpan", "Unsaved"), StatusColors.AdaptedBg, StatusColors.AdaptedFg, Modifier.align(Alignment.CenterVertically))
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
        if (idea.gear.isNotEmpty()) GearBox(idea.gear)
        idea.sourceUrl?.let { url ->
            TextLink(tr("Sumber: ", "Source: ") + (idea.source ?: "Sheet") + " ↗", Neutral.TextMuted, MaterialTheme.typography.labelSmall) { Links.openSheet(ctx, url) }
        }
    }
}

/** Products from the sheet's "YouTube Shop Tag / Gear" column. */
@Composable
private fun GearBox(items: List<String>) {
    Column(
        Modifier.fillMaxWidth().background(Neutral.Track, RoundedCornerShape(12.dp)).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text("YouTube Shop Tag / Gear", style = MaterialTheme.typography.labelMedium, color = Neutral.TextSecondary)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items.forEach {
                Text(it, style = MaterialTheme.typography.bodySmall, color = Neutral.Text, modifier = Modifier.background(Color.White, RoundedCornerShape(8.dp)).padding(horizontal = 9.dp, vertical = 3.dp))
            }
        }
    }
}

/** Published and reference links each get their own titled box, so they can't be mistaken for one another. */
@Composable
private fun LinkBox(title: String, titleColor: Color, bg: Color, border: Color, linkColor: Color, items: List<Pair<String, String>>) {
    val ctx = LocalContext.current
    val shape = RoundedCornerShape(12.dp)
    Column(Modifier.fillMaxWidth().background(bg, shape).border(1.dp, border, shape).padding(horizontal = 12.dp, vertical = 10.dp)) {
        Text(title, style = MaterialTheme.typography.labelMedium, color = titleColor)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            items.forEach { (label, url) ->
                TextLink("$label ↗", linkColor) { Links.openUrl(ctx, url) }
            }
        }
    }
}
