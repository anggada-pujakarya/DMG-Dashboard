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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import net.pujakarya.dmgdashboard.AppViewModel
import net.pujakarya.dmgdashboard.PostFilter
import net.pujakarya.dmgdashboard.UiState
import net.pujakarya.dmgdashboard.data.Creators
import net.pujakarya.dmgdashboard.data.Platforms
import net.pujakarya.dmgdashboard.data.Post
import net.pujakarya.dmgdashboard.data.PostTag
import net.pujakarya.dmgdashboard.ui.Fmt
import net.pujakarya.dmgdashboard.ui.Links
import net.pujakarya.dmgdashboard.ui.LocalLang
import net.pujakarya.dmgdashboard.ui.components.DropdownPill
import net.pujakarya.dmgdashboard.ui.components.EmptyState
import net.pujakarya.dmgdashboard.ui.components.NoteBanner
import net.pujakarya.dmgdashboard.ui.components.PaidPill
import net.pujakarya.dmgdashboard.ui.components.Pill
import net.pujakarya.dmgdashboard.ui.components.ScreenHeader
import net.pujakarya.dmgdashboard.ui.components.SectionCard
import net.pujakarya.dmgdashboard.ui.theme.DedyPalette
import net.pujakarya.dmgdashboard.ui.theme.Neutral
import net.pujakarya.dmgdashboard.ui.theme.StatusColors
import net.pujakarya.dmgdashboard.ui.theme.paletteFor
import net.pujakarya.dmgdashboard.ui.tr

/** Every search word must appear in the description or collab partner; the other filters must match exactly. */
private fun PostFilter.accepts(p: Post, words: List<String>): Boolean {
    if (creator != "ALL" && p.creator != creator) return false
    if (status != "ALL" && (status == "PAID") != p.paid) return false
    if (platform != "ALL" && p.platform != platform) return false
    return words.all { p.desc.contains(it, ignoreCase = true) || p.collab?.contains(it, ignoreCase = true) == true }
}

/** Search published posts and tag them Organic / Paid Boost. Tags are written to the Campaign Tracker. */
@Composable
fun PostsScreen(state: UiState, vm: AppViewModel, expanded: Boolean) {
    BackHandler { vm.closePosts() }
    val lang = LocalLang.current
    val f = state.postFilter
    val yms = state.postMonths
    LaunchedEffect(yms, state.index?.generatedAt) { vm.loadPostMonths() }
    var query by remember(f.opened) { mutableStateOf(f.query) }
    var limit by rememberSaveable(f.opened) { mutableIntStateOf(30) }
    val data = yms.mapNotNull { state.monthData(it) }
    val found = remember(data, f) {
        val words = f.query.split(Regex("\\s+")).filter { it.isNotBlank() }
        data.flatMap { it.posts }.filter { f.accepts(it, words) }.sortedByDescending { it.date ?: "" }
    }
    val loading = yms.any { it in state.compareLoading }
    val missing = yms.filter { state.monthData(it) == null }
    val pal = if (f.creator == Creators.ANYA) paletteFor(Creators.ANYA) else DedyPalette
    val set = { next: PostFilter -> limit = 30; vm.setPostFilter(next) }
    val allMonths = tr("Semua bulan", "All months")

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(
            title = tr("Konten Tayang", "Published Posts"),
            subtitle = tr("Cari konten dan tandai Organik atau Paid Boost", "Search posts and tag them Organic or Paid Boost"),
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
            item(key = "filter", span = { GridItemSpan(maxLineSpan) }) {
                val focus = LocalFocusManager.current
                SectionCard {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it; set(f.copy(query = it)) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(50),
                        placeholder = { Text(tr("Cari kata di deskripsi konten…", "Search words in post descriptions…"), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        trailingIcon = {
                            if (query.isNotEmpty()) IconButton(onClick = { query = ""; set(f.copy(query = "")) }) {
                                Icon(Icons.Default.Clear, contentDescription = tr("Hapus pencarian", "Clear search"))
                            }
                        },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
                    )
                    ChipRow(listOf("ALL" to tr("Semua kreator", "All creators"), Creators.DEDY to "Dedy Irvan", Creators.ANYA to "Anya"), f.creator, pal) { set(f.copy(creator = it)) }
                    ChipRow(listOf("ALL" to tr("Organik & Paid", "Organic & Paid"), "ORGANIC" to tr("Organik", "Organic"), "PAID" to "Paid Boost"), f.status, pal) { set(f.copy(status = it)) }
                    ChipRow(listOf("ALL" to tr("Semua platform", "All platforms")) + (Platforms.own + "PARTNER").map { it to Fmt.platform(it) }, f.platform, pal) { set(f.copy(platform = it)) }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(tr("Bulan: ", "Month: "), style = MaterialTheme.typography.labelLarge, color = Neutral.TextSecondary)
                        DropdownPill(
                            label = if (f.month == "ALL") allMonths else Fmt.ym(yms.firstOrNull(), lang),
                            options = listOf("ALL") + state.index?.months.orEmpty().map { it.ym },
                            optionLabel = { if (it == "ALL") allMonths else Fmt.ym(it, lang) },
                            onSelect = { set(f.copy(month = it)) },
                        )
                    }
                    NoteBanner(
                        tr(
                            "Pilih Organik atau Paid Boost di kartu konten, lalu ketuk Simpan. Pilihan ini mengubah kolom METRIC STATUS di Campaign Tracker, dan rata-rata ER langsung dihitung ulang.",
                            "Choose Organic or Paid Boost on a post, then tap Save. This changes the METRIC STATUS column in the Campaign Tracker, and the average ER is recalculated right away.",
                        ),
                    )
                }
            }
            item(key = "count", span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tr("${found.size} konten ditemukan", "${found.size} posts found"), style = MaterialTheme.typography.labelLarge, color = Neutral.TextSecondary)
                    if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
                    else if (missing.isNotEmpty()) {
                        NoteBanner(tr("Belum bisa dimuat: ", "Couldn't load: ") + missing.joinToString { Fmt.ym(it, lang) }, warn = true)
                        OutlinedButton(onClick = { vm.loadPostMonths() }) { Text(tr("Coba lagi", "Try again")) }
                    }
                }
            }
            if (found.isEmpty() && !loading && missing.isEmpty()) {
                item(key = "empty", span = { GridItemSpan(maxLineSpan) }) {
                    SectionCard {
                        EmptyState(
                            tr("Tidak ada konten", "No posts"),
                            if (f.month != "ALL") tr("Coba kata lain, atau pilih \"Semua bulan\".", "Try another word, or choose \"All months\".")
                            else tr("Tidak ada konten yang cocok dengan pencarian ini.", "No posts match this search."),
                        )
                    }
                }
            }
            items(found.take(limit), key = { it.id }) { p ->
                TagCard(p, state.postTags[p.id]?.takeIf { it.matches(p) }, enabled = !state.savingTags) { vm.tagPost(p, it) }
            }
            if (found.size > limit) {
                item(key = "more", span = { GridItemSpan(maxLineSpan) }) {
                    OutlinedButton(onClick = { limit += 30 }, modifier = Modifier.fillMaxWidth()) {
                        Text(tr("Tampilkan lebih banyak (${found.size - limit} lagi)", "Show more (${found.size - limit} more)"))
                    }
                }
            }
        }
        if (state.postTags.isNotEmpty()) {
            HorizontalDivider(color = Neutral.Border)
            Row(
                Modifier.fillMaxWidth().background(Neutral.Surface).padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    if (state.savingTags) tr("Menyimpan ke sheet…", "Saving to the sheet…")
                    else tr("${state.postTags.size} tanda belum disimpan", "${state.postTags.size} unsaved tag(s)"),
                    style = MaterialTheme.typography.labelLarge, color = Neutral.Text, modifier = Modifier.weight(1f),
                )
                TextButton(onClick = vm::discardPostTags, enabled = !state.savingTags) { Text(tr("Batal", "Discard")) }
                Button(onClick = vm::savePostTags, enabled = !state.savingTags) { Text(tr("Simpan ke sheet", "Save to sheet")) }
            }
        }
    }
}

@Composable
private fun TagCard(p: Post, edit: PostTag?, enabled: Boolean, onTag: (String) -> Unit) {
    val lang = LocalLang.current
    val ctx = LocalContext.current
    val pal = paletteFor(p.creator ?: Creators.DEDY)
    val shown = edit?.status ?: if (p.paid) "PAID" else "ORGANIC"
    SectionCard(padding = 16.dp, container = pal.container, border = pal.containerStrong) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Pill(Fmt.creatorShort(p.creator), pal.containerStrong, pal.onContainer)
            PaidPill(p.paid)
            Pill(Fmt.platform(p.platform) + " · " + Fmt.type(p.type, lang), Neutral.Track, Neutral.TextSecondary)
            Pill(Fmt.date(p.date, lang), Neutral.Track, Neutral.TextSecondary)
        }
        Text(p.desc.ifBlank { "-" }, style = MaterialTheme.typography.bodyMedium, color = Neutral.Text, maxLines = 4, overflow = TextOverflow.Ellipsis)
        p.collab?.let { Text(tr("Kolaborasi: ", "Collab: ") + it, style = MaterialTheme.typography.labelSmall, color = Neutral.TextMuted) }
        when {
            p.type == "STORY" -> Text(tr("Story · metrik tidak dihitung (-)", "Story · metrics not tracked (-)"), style = MaterialTheme.typography.labelSmall, color = Neutral.TextSecondary)
            p.pending -> Text(tr("Metrik belum diisi (-)", "Metrics not filled in yet (-)"), style = MaterialTheme.typography.labelSmall, color = Neutral.TextSecondary)
            else -> FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                MiniMetric("Views", Fmt.num(p.views, lang))
                MiniMetric("Engagement", Fmt.num(p.eng, lang))
                MiniMetric("ER", Fmt.pct(p.er, lang))
            }
        }
        p.link?.let { link ->
            TextButton(onClick = { Links.openUrl(ctx, link) }, contentPadding = PaddingValues(0.dp)) { Text(tr("Lihat konten ↗", "View post ↗"), color = pal.strong) }
        }
        HorizontalDivider(color = Neutral.Border)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(tr("Konten ini", "This post is"), style = MaterialTheme.typography.labelLarge, color = Neutral.Text, modifier = Modifier.weight(1f))
            if (edit != null) Pill(tr("Belum disimpan", "Unsaved"), StatusColors.AdaptedBg, StatusColors.AdaptedFg)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TagButton(tr("Organik", "Organic"), shown == "ORGANIC", StatusColors.OrganicFg, enabled, Modifier.weight(1f)) { onTag("ORGANIC") }
            TagButton("Paid Boost", shown == "PAID", StatusColors.PaidFg, enabled, Modifier.weight(1f)) { onTag("PAID") }
        }
    }
}

@Composable
private fun TagButton(label: String, selected: Boolean, color: Color, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier.clip(shape).background(if (selected) color else Color.White).border(1.dp, if (selected) color else Neutral.Border, shape)
            .clickable(enabled = enabled, onClick = onClick).padding(vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) { Text(label, style = MaterialTheme.typography.labelLarge, color = if (selected) Color.White else Neutral.TextSecondary) }
}
