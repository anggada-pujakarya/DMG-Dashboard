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
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.selection.selectable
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import net.pujakarya.dmgdashboard.AppViewModel
import net.pujakarya.dmgdashboard.PostFilter
import net.pujakarya.dmgdashboard.UiState
import net.pujakarya.dmgdashboard.data.Creators
import net.pujakarya.dmgdashboard.data.Platforms
import net.pujakarya.dmgdashboard.data.Post
import net.pujakarya.dmgdashboard.data.PostTag
import net.pujakarya.dmgdashboard.ui.Fmt
import net.pujakarya.dmgdashboard.ui.Lang
import net.pujakarya.dmgdashboard.ui.Links
import net.pujakarya.dmgdashboard.ui.LocalLang
import net.pujakarya.dmgdashboard.ui.components.DropdownPill
import net.pujakarya.dmgdashboard.ui.components.EmptyState
import net.pujakarya.dmgdashboard.ui.components.NoteBanner
import net.pujakarya.dmgdashboard.ui.components.PaidPill
import net.pujakarya.dmgdashboard.ui.components.Pill
import net.pujakarya.dmgdashboard.ui.components.ScreenHeader
import net.pujakarya.dmgdashboard.ui.components.SectionCard
import net.pujakarya.dmgdashboard.ui.components.SectionTitle
import net.pujakarya.dmgdashboard.ui.theme.DedyPalette
import net.pujakarya.dmgdashboard.ui.theme.Neutral
import net.pujakarya.dmgdashboard.ui.theme.StatusColors
import net.pujakarya.dmgdashboard.ui.theme.paletteFor
import net.pujakarya.dmgdashboard.ui.tr

private const val PAGE_SIZE = 25

/** Content types in display order; Stories are always counted apart because they have no metrics. */
val PostTypes = listOf("LONG_VIDEO", "SHORT_VIDEO", "CAROUSEL", "PHOTO", "LIVE", "OTHER")

fun Map<String, Int>.withoutStories(): Int = filterKeys { it != "STORY" }.values.sum()

private enum class PostSort(val id: String, val en: String, val metric: (Post) -> Double?) {
    DATE("Terbaru", "Most recent", { null }),
    ER("ER tertinggi", "Highest ER", { it.er }),
    VIEWS("Views terbanyak", "Most views", { it.views }),
    LIKES("Likes terbanyak", "Most likes", { it.likes }),
    COMMENTS("Komentar terbanyak", "Most comments", { it.comments }),
    SAVES("Saves terbanyak", "Most saves", { it.saves }),
    SHARES("Share & Repost terbanyak", "Most shares & reposts", { it.shares }),
    ENGAGEMENT("Engagement tertinggi", "Highest engagement", { it.eng }),
}

/** Every filter except the content type, so the type counts always match the list below them. */
private fun PostFilter.accepts(p: Post, words: List<String>): Boolean {
    if (period != "ALL" && !p.id.startsWith(period)) return false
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
    val sources = state.postSources
    LaunchedEffect(sources, state.index?.generatedAt) { vm.loadPosts() }
    var query by remember(f.opened) { mutableStateOf(f.query) }
    var page by rememberSaveable(f.opened) { mutableIntStateOf(0) }
    val grid = rememberLazyGridState()
    val scope = rememberCoroutineScope()
    val sort = PostSort.entries.firstOrNull { it.name == f.sort } ?: PostSort.DATE
    val data = sources.mapNotNull { state.sourcePosts(it) }
    val inScope = remember(data, f) {
        val words = f.query.split(Regex("\\s+")).filter { it.isNotBlank() }
        data.flatten().filter { f.accepts(it, words) }
    }
    val found = remember(inScope, f.type, sort) {
        // highest first; posts without that number go last, then newest first
        inScope.filter { if (f.type == "ALL") it.type != "STORY" else it.type == f.type }
            .sortedWith(compareByDescending<Post> { sort.metric(it) ?: -1.0 }.thenByDescending { it.date ?: "" })
    }
    val loading = sources.any { it in state.compareLoading }
    val missing = sources.filter { state.sourcePosts(it) == null }
    val counts = remember(inScope, missing, f, state.index) {
        when {
            missing.isEmpty() -> inScope.groupingBy { it.type }.eachCount()
            f.period.length != 6 && f.status == "ALL" && f.platform == "ALL" && f.query.isBlank() -> state.index?.typeCounts(f.period, f.creator)
            else -> null
        }
    }
    val pages = maxOf(1, (found.size + PAGE_SIZE - 1) / PAGE_SIZE)
    val current = page.coerceIn(0, pages - 1)
    val shown = found.drop(current * PAGE_SIZE).take(PAGE_SIZE)
    val pal = if (f.creator == Creators.ANYA) paletteFor(Creators.ANYA) else DedyPalette
    val set = { next: PostFilter -> page = 0; vm.setPostFilter(next) }
    val allMonths = tr("Semua bulan", "All months")

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(
            title = tr("Konten Tayang", "Published Posts"),
            subtitle = tr("Jumlah per jenis, peringkat, dan tanda Organik / Paid Boost", "Counts by type, rankings, and Organic / Paid Boost tags"),
            lang = lang,
            onLang = vm::setLang,
        )
        LazyVerticalGrid(
            state = grid,
            columns = GridCells.Fixed(if (expanded) 2 else 1),
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = if (expanded) 24.dp else 16.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(key = "types", span = { GridItemSpan(maxLineSpan) }) {
                val isMonth = f.period.length == 6
                SectionCard {
                    SectionTitle(
                        tr("Jumlah konten per jenis", "Published content by type"),
                        when {
                            isMonth -> Fmt.ym(f.period, lang)
                            f.period != "ALL" -> tr("Tahun ", "Year ") + f.period
                            else -> state.index?.months?.minOfOrNull { it.ym }?.let { tr("Sejak ", "Since ") + Fmt.ym(it, lang) }
                        },
                    )
                    ChipRow(listOf("ALL" to tr("Sepanjang waktu", "Lifetime")) + state.index?.years.orEmpty().map { it to it }, f.period, DedyPalette) { set(f.copy(period = it)) }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), maxItemsInEachRow = if (expanded) 8 else 3) {
                        val types = PostTypes.filter { (counts?.get(it) ?: 0) > 0 || it == f.type } + "STORY"
                        TypeTile(tr("Semua (di luar Story)", "All (excl. Stories)"), counts?.withoutStories(), f.type == "ALL", Modifier.weight(1f)) { set(f.copy(type = "ALL")) }
                        types.forEach { t -> TypeTile(Fmt.type(t, lang), counts?.let { it[t] ?: 0 }, f.type == t, Modifier.weight(1f)) { set(f.copy(type = t)) } }
                    }
                }
            }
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
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(tr("Urutkan: ", "Sort by: "), style = MaterialTheme.typography.labelLarge, color = Neutral.TextSecondary)
                            DropdownPill(
                                label = tr(sort.id, sort.en),
                                options = PostSort.entries.toList(),
                                optionLabel = { if (lang == Lang.EN) it.en else it.id },
                                onSelect = { set(f.copy(sort = it.name)) },
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(tr("Bulan: ", "Month: "), style = MaterialTheme.typography.labelLarge, color = Neutral.TextSecondary)
                            DropdownPill(
                                label = if (f.period.length == 6) Fmt.ym(f.period, lang) else allMonths,
                                options = listOf("") + state.index?.months.orEmpty().map { it.ym }.filter { f.period == "ALL" || it.startsWith(f.period.take(4)) },
                                optionLabel = { if (it.isEmpty()) allMonths else Fmt.ym(it, lang) },
                                onSelect = { set(f.copy(period = it.ifEmpty { f.period.take(4) })) },
                            )
                        }
                    }
                    if (sort == PostSort.SAVES || sort == PostSort.SHARES) {
                        NoteBanner(tr("Sebagian besar konten YouTube tidak punya data saves dan share, jadi muncul di urutan akhir.", "Most YouTube posts have no saves or shares data, so they come last."))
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
                        NoteBanner(tr("Belum bisa dimuat: ", "Couldn't load: ") + missing.joinToString { if (it.length == 4) it else Fmt.ym(it, lang) }, warn = true)
                        OutlinedButton(onClick = { vm.loadPosts() }) { Text(tr("Coba lagi", "Try again")) }
                    }
                }
            }
            if (found.isEmpty() && !loading && missing.isEmpty()) {
                item(key = "empty", span = { GridItemSpan(maxLineSpan) }) {
                    SectionCard {
                        EmptyState(
                            tr("Tidak ada konten", "No posts"),
                            if (f.period != "ALL") tr("Coba kata lain, atau pilih \"Sepanjang waktu\".", "Try another word, or choose \"Lifetime\".")
                            else tr("Tidak ada konten yang cocok dengan pencarian ini.", "No posts match this search."),
                        )
                    }
                }
            }
            items(shown, key = { it.id }) { p ->
                TagCard(p, sort, state.postTags[p.id]?.takeIf { it.matches(p) }, enabled = !state.savingTags) { vm.tagPost(p, it) }
            }
            if (pages > 1) {
                item(key = "pages", span = { GridItemSpan(maxLineSpan) }) {
                    val turn = { to: Int -> page = to; scope.launch { grid.scrollToItem(2) }; Unit } // back to the top of the list
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { turn(current - 1) }, enabled = current > 0) { Text(tr("Sebelumnya", "Previous")) }
                        val from = current * PAGE_SIZE
                        Text(
                            "${from + 1}–${from + shown.size} ${tr("dari", "of")} ${found.size}\n${tr("Halaman", "Page")} ${current + 1}/$pages",
                            style = MaterialTheme.typography.labelMedium, color = Neutral.TextSecondary, textAlign = TextAlign.Center, modifier = Modifier.weight(1f),
                        )
                        OutlinedButton(onClick = { turn(current + 1) }, enabled = current < pages - 1) { Text(tr("Berikutnya", "Next")) }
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
private fun TypeTile(label: String, count: Int?, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    val color = if (selected) DedyPalette.strong else Neutral.Text
    Column(
        modifier.clip(shape).background(if (selected) DedyPalette.container else Color.White).border(1.dp, if (selected) DedyPalette.strong else Neutral.Border, shape)
            .selectable(selected = selected, onClick = onClick).padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Text(count?.let { Fmt.num(it.toDouble(), LocalLang.current) } ?: "…", style = MaterialTheme.typography.titleLarge, color = color)
        Text(label, style = MaterialTheme.typography.labelSmall, color = if (selected) color else Neutral.TextSecondary)
    }
}

@Composable
private fun TagCard(p: Post, sort: PostSort, edit: PostTag?, enabled: Boolean, onTag: (String) -> Unit) {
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
                MiniMetric("Views", Fmt.num(p.views, lang), sort == PostSort.VIEWS)
                MiniMetric("Likes", Fmt.num(p.likes, lang), sort == PostSort.LIKES)
                MiniMetric(tr("Komentar", "Comments"), Fmt.num(p.comments, lang), sort == PostSort.COMMENTS)
                MiniMetric("Share & Repost", Fmt.num(p.shares, lang), sort == PostSort.SHARES)
                MiniMetric("Saves", Fmt.num(p.saves, lang), sort == PostSort.SAVES)
                MiniMetric("Engagement", Fmt.num(p.eng, lang), sort == PostSort.ENGAGEMENT)
                MiniMetric("ER", Fmt.pct(p.er, lang), sort == PostSort.ER)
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
