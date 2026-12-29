@file:OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)

package net.pujakarya.dmgdashboard.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import net.pujakarya.dmgdashboard.AppViewModel
import net.pujakarya.dmgdashboard.MatchDraft
import net.pujakarya.dmgdashboard.UiState
import net.pujakarya.dmgdashboard.data.IdeaLink
import net.pujakarya.dmgdashboard.data.IdeaMatch
import net.pujakarya.dmgdashboard.data.MatchPost
import net.pujakarya.dmgdashboard.data.Post
import net.pujakarya.dmgdashboard.ui.Fmt
import net.pujakarya.dmgdashboard.ui.Links
import net.pujakarya.dmgdashboard.ui.LocalLang
import net.pujakarya.dmgdashboard.ui.components.EmptyState
import net.pujakarya.dmgdashboard.ui.components.Pill
import net.pujakarya.dmgdashboard.ui.components.ScreenHeader
import net.pujakarya.dmgdashboard.ui.components.SearchField
import net.pujakarya.dmgdashboard.ui.components.SectionCard
import net.pujakarya.dmgdashboard.ui.components.TextLink
import net.pujakarya.dmgdashboard.ui.theme.Neutral
import net.pujakarya.dmgdashboard.ui.theme.StatusColors
import net.pujakarya.dmgdashboard.ui.theme.paletteFor
import net.pujakarya.dmgdashboard.ui.tr

/** Home and Ideas: how many matches still wait for an answer. Gone when there are none. */
@Composable
fun MatchReminder(count: Int, onOpen: () -> Unit) {
    if (count == 0) return
    SectionCard(container = StatusColors.AdaptedBg, border = StatusColors.AdaptedBg, onClick = onOpen) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    if (count == 1) tr("1 ide menunggu konfirmasi", "1 idea waiting for confirmation") else tr("$count ide menunggu konfirmasi", "$count ideas waiting for confirmation"),
                    style = MaterialTheme.typography.titleSmall, color = StatusColors.AdaptedFg,
                )
                Text(tr("Sepertinya sudah tayang. Cek kontennya.", "Probably published already. Check the posts."), style = MaterialTheme.typography.bodySmall, color = StatusColors.AdaptedFg)
            }
            Text(tr("Periksa ›", "Review ›"), style = MaterialTheme.typography.labelLarge, color = StatusColors.AdaptedFg)
        }
    }
}

/** Ideas that were probably published already: confirm, reject, or choose another post. Answers are saved to the sheets together. */
@Composable
fun MatchesScreen(state: UiState, vm: AppViewModel, expanded: Boolean) {
    BackHandler { vm.closeMatches() }
    val lang = LocalLang.current
    var picking by rememberSaveable { mutableStateOf<String?>(null) }
    val drafts = state.matchDrafts
    state.matches.firstOrNull { it.id == picking }?.let { m ->
        PostPicker(state, vm, m, onClose = { picking = null }) { post -> vm.answerMatch(m.id, MatchDraft(true, listOf(post))); picking = null }
    }
    Column(Modifier.fillMaxSize()) {
        ScreenHeader(
            title = tr("Konfirmasi Ide Tayang", "Confirm Published Ideas"),
            subtitle = tr("${state.matches.size} ide menunggu jawaban", "${state.matches.size} ideas waiting for an answer"),
            lang = lang,
            onLang = vm::setLang,
            onBack = vm::closeMatches,
        )
        LazyVerticalGrid(
            columns = GridCells.Fixed(if (expanded) 2 else 1),
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = if (expanded) 24.dp else 16.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (state.matches.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    SectionCard { EmptyState(tr("Semua sudah dikonfirmasi", "All confirmed"), tr("Kecocokan baru dicari setiap kali data diperbarui.", "New matches are looked for at every update.")) }
                }
            }
            items(state.matches, key = { it.id }) { m ->
                MatchCard(m, drafts[m.id], enabled = !state.savingMatches, onAnswer = { vm.answerMatch(m.id, it) }, onPick = { picking = m.id })
            }
        }
        if (drafts.isNotEmpty()) {
            HorizontalDivider(color = Neutral.Border)
            Row(
                Modifier.fillMaxWidth().background(Neutral.Surface).padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    if (state.savingMatches) tr("Menyimpan ke sheet…", "Saving to the sheets…") else tr("${drafts.size} jawaban belum disimpan", "${drafts.size} unsaved answer(s)"),
                    style = MaterialTheme.typography.labelLarge, color = Neutral.Text, modifier = Modifier.weight(1f),
                )
                TextButton(onClick = vm::discardMatchDrafts, enabled = !state.savingMatches) { Text(tr("Batal", "Discard")) }
                Button(onClick = vm::saveMatches, enabled = !state.savingMatches) { Text(tr("Simpan ke sheet", "Save to sheets")) }
            }
        }
    }
}

@Composable
private fun MatchCard(m: IdeaMatch, draft: MatchDraft?, enabled: Boolean, onAnswer: (MatchDraft?) -> Unit, onPick: () -> Unit) {
    val lang = LocalLang.current
    val pal = paletteFor(m.creator)
    var checked by remember(m) { mutableStateOf(setOf(0)) } // the engine puts the best one first
    val several = m.posts.size > 1
    SectionCard(padding = 16.dp) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Pill(Fmt.creatorShort(m.creator), pal.containerStrong, pal.onContainer)
            Pill(tr("Ide ", "Idea ") + Fmt.ym(m.proposedYm, lang, short = true), Neutral.Track, Neutral.TextSecondary)
        }
        Text(m.title, style = MaterialTheme.typography.titleSmall, color = Neutral.Text)
        if (draft == null) {
            Text(
                if (several) tr("Kemungkinan sudah tayang sebagai (centang yang cocok):", "Probably published as (tick what matches):") else tr("Kemungkinan sudah tayang sebagai:", "Probably published as:"),
                style = MaterialTheme.typography.labelMedium, color = Neutral.TextSecondary,
            )
            m.posts.forEachIndexed { i, p ->
                PostBox(p, m.creator, if (several) i in checked else null) { on -> checked = if (on) checked + i else checked - i }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { onAnswer(MatchDraft(true, m.posts.filterIndexed { i, _ -> i in checked })) }, enabled = enabled && checked.isNotEmpty()) { Text(tr("Ya, sudah tayang", "Yes, published")) }
                OutlinedButton(onClick = { onAnswer(MatchDraft(false, m.posts)) }, enabled = enabled) { Text(tr("Tidak cocok", "Not a match")) }
            }
            if (enabled) TextLink(tr("Pilih konten lain ›", "Choose another post ›"), pal.strong, onClick = onPick)
        } else {
            if (draft.published) draft.posts.forEach { PostBox(it, m.creator, null) {} }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.Start) {
                    if (draft.published) Pill(tr("Akan ditandai tayang", "Will be marked published"), StatusColors.PublishedBg, StatusColors.PublishedFg)
                    else Pill(tr("Tidak cocok, tidak ditawarkan lagi", "Not a match, won't be suggested again"), Neutral.Track, Neutral.TextSecondary)
                }
                if (enabled) TextLink(tr("Ubah jawaban", "Change"), pal.strong) { onAnswer(null) }
            }
        }
    }
}

/** A published post: date, description and its links. checked = null shows no checkbox. */
@Composable
private fun PostBox(p: MatchPost, creator: String, checked: Boolean?, onClick: (() -> Unit)? = null, onChecked: (Boolean) -> Unit) {
    val lang = LocalLang.current
    val ctx = LocalContext.current
    val pal = paletteFor(creator)
    val shape = RoundedCornerShape(12.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(pal.container).border(1.dp, pal.containerStrong, shape)
            .then(if (checked != null) Modifier.toggleable(checked, role = Role.Checkbox, onValueChange = onChecked) else Modifier)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (checked != null) Checkbox(checked = checked, onCheckedChange = null)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(Fmt.date(p.date, lang), style = MaterialTheme.typography.labelMedium, color = Neutral.TextSecondary)
            Text(p.desc, style = MaterialTheme.typography.bodyMedium, color = Neutral.Text)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                p.links.forEach { l -> TextLink("${Fmt.platform(l.platform)} ↗", pal.strong) { Links.openUrl(ctx, l.url) } }
            }
            if (onClick != null) OutlinedButton(onClick = onClick) { Text(tr("Pilih konten ini", "Choose this post")) }
        }
    }
}

/** Every published post of the idea's creator, newest first; the same content on several platforms is one entry. */
@Composable
private fun PostPicker(state: UiState, vm: AppViewModel, m: IdeaMatch, onClose: () -> Unit, onPick: (MatchPost) -> Unit) {
    val sources = state.sourcesFor("ALL")
    LaunchedEffect(sources) { vm.loadPosts(sources) }
    val data = sources.mapNotNull { state.sourcePosts(it) }
    val posts = remember(data, m.creator) {
        data.flatten().filter { it.creator == m.creator && it.type != "STORY" && it.link != null }.groupBy { it.date to it.desc.trim() }.values
            .map { same -> MatchPost(same[0].date, same[0].desc, same.map { IdeaLink(linkPlatform(it), it.link!!) }.distinctBy { it.url }) }
            .sortedByDescending { it.date ?: "" }
    }
    ModalBottomSheet(onDismissRequest = onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = Neutral.Surface, dragHandle = null) {
        PostPickerPanel(m, posts, loading = sources.any { it in state.compareLoading }, onClose, onPick)
    }
}

private fun linkPlatform(p: Post): String? = p.platform.takeIf { it != "PARTNER" }

/** What the picker shows, apart from the sheet around it. */
@Composable
fun ColumnScope.PostPickerPanel(m: IdeaMatch, posts: List<MatchPost>, loading: Boolean, onClose: () -> Unit, onPick: (MatchPost) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var limit by remember(query) { mutableStateOf(30) }
    val words = query.split(Regex("\\s+")).filter { it.isNotBlank() }
    val found = remember(posts, query) { posts.filter { p -> words.all { p.desc.contains(it, ignoreCase = true) } } }
    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(tr("Pilih konten yang tayang", "Choose the published post"), style = MaterialTheme.typography.titleLarge, color = Neutral.Text)
            Text(tr("Untuk ide: ", "For the idea: ") + m.title, style = MaterialTheme.typography.bodySmall, color = Neutral.TextSecondary)
        }
        IconButton(onClick = onClose) { Icon(Icons.Default.Close, contentDescription = tr("Tutup", "Close"), tint = Neutral.Text) }
    }
    Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SearchField(query, tr("Cari deskripsi konten…", "Search post descriptions…")) { query = it }
        Text(tr("${found.size} konten ", "${found.size} posts by ") + Fmt.creatorShort(m.creator), style = MaterialTheme.typography.bodySmall, color = Neutral.TextSecondary)
        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
    }
    LazyColumn(
        Modifier.weight(1f).navigationBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (found.isEmpty() && !loading) item { EmptyState(tr("Tidak ada konten", "No posts"), tr("Coba kata lain.", "Try another word.")) }
        items(found.take(limit)) { p -> PostBox(p, m.creator, null, onClick = { onPick(p) }) {} }
        if (found.size > limit) item {
            OutlinedButton(onClick = { limit += 30 }, modifier = Modifier.fillMaxWidth()) { Text(tr("Tampilkan lebih banyak (${found.size - limit} lagi)", "Show more (${found.size - limit} more)")) }
        }
    }
}
