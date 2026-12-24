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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import net.pujakarya.dmgdashboard.AppViewModel
import net.pujakarya.dmgdashboard.PostFilter
import net.pujakarya.dmgdashboard.UiState
import net.pujakarya.dmgdashboard.data.Creators
import net.pujakarya.dmgdashboard.data.Gadgets
import net.pujakarya.dmgdashboard.data.Platforms
import net.pujakarya.dmgdashboard.data.Post
import net.pujakarya.dmgdashboard.data.PostTag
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
import net.pujakarya.dmgdashboard.ui.components.NoteBanner
import net.pujakarya.dmgdashboard.ui.components.Pill
import net.pujakarya.dmgdashboard.ui.components.ScreenHeader
import net.pujakarya.dmgdashboard.ui.components.SectionCard
import net.pujakarya.dmgdashboard.ui.components.TextLink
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
private fun PostFilter.accepts(p: Post, words: List<String>, anyGadget: Boolean = false): Boolean {
    if (period != "ALL" && !p.id.startsWith(period)) return false
    if (creator != "ALL" && p.creator != creator) return false
    if (status != "ALL" && (status == "PAID") != p.paid) return false
    if (platform != "ALL" && p.platform != platform) return false
    if (!anyGadget && gadgets.isNotEmpty() && Gadgets.of(p).none { it in gadgets }) return false
    return words.all { p.desc.contains(it, ignoreCase = true) || p.collab?.contains(it, ignoreCase = true) == true }
}

private fun PostFilter.acceptsType(p: Post): Boolean = if (type == "ALL") p.type != "STORY" else p.type == type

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
    // Reads the gadgets of every post ahead of time, so opening the filter never waits for it.
    LaunchedEffect(data) { withContext(Dispatchers.Default) { data.forEach { list -> list.forEach(Gadgets::of) } } }
    val words = remember(f.query) { f.query.split(Regex("\\s+")).filter { it.isNotBlank() } }
    val inScope = remember(data, f) { data.flatten().filter { f.accepts(it, words) } }
    val found = remember(inScope, f.type, sort) {
        // highest first; posts without that number go last, then newest first
        inScope.filter { f.acceptsType(it) }
            .sortedWith(compareByDescending<Post> { sort.metric(it) ?: -1.0 }.thenByDescending { it.date ?: "" })
    }
    val loading = sources.any { it in state.compareLoading }
    val missing = sources.filter { state.sourcePosts(it) == null }
    val counts = remember(inScope, missing, f, state.index) {
        when {
            missing.isEmpty() -> inScope.groupingBy { it.type }.eachCount()
            f.period.length != 6 && f.status == "ALL" && f.platform == "ALL" && f.gadgets.isEmpty() && f.query.isBlank() -> state.index?.typeCounts(f.period, f.creator)
            else -> null
        }
    }
    val pages = maxOf(1, (found.size + PAGE_SIZE - 1) / PAGE_SIZE)
    val current = page.coerceIn(0, pages - 1)
    val shown = found.drop(current * PAGE_SIZE).take(PAGE_SIZE)
    val set = { next: PostFilter -> page = 0; vm.setPostFilter(next) }
    val clear = { set(f.copy(creator = "ALL", status = "ALL", platform = "ALL", period = "ALL", gadgets = emptySet())) }
    var sheet by rememberSaveable { mutableStateOf(false) }
    val periodLabel = when {
        f.period.length == 6 -> Fmt.ym(f.period, lang)
        f.period != "ALL" -> tr("Tahun ", "Year ") + f.period
        else -> state.index?.months?.minOfOrNull { it.ym }?.let { tr("Sejak ", "Since ") + Fmt.ym(it, lang) } ?: tr("Sepanjang waktu", "Lifetime")
    }
    val organic = tr("Organik", "Organic")
    val on = buildList {
        if (f.period != "ALL") add(ActiveFilter(periodLabel) { set(f.copy(period = "ALL")) })
        if (f.creator != "ALL") add(ActiveFilter(Fmt.creator(f.creator)) { set(f.copy(creator = "ALL")) })
        if (f.status != "ALL") add(ActiveFilter(if (f.status == "PAID") "Paid Boost" else organic) { set(f.copy(status = "ALL")) })
        if (f.platform != "ALL") add(ActiveFilter(Fmt.platform(f.platform)) { set(f.copy(platform = "ALL")) })
        f.gadgets.forEach { g -> add(ActiveFilter(gadgetLabel(g, lang)) { set(f.copy(gadgets = f.gadgets - g)) }) }
    }

    if (sheet) {
        FilterSheet(tr("Lihat ${found.size} konten", "Show ${found.size} posts"), clear, { sheet = false }) {
            PostFilterFields(state, f, set)
            val gadgetCounts = remember(data, f) {
                data.flatten().filter { f.accepts(it, words, anyGadget = true) && f.acceptsType(it) }.flatMap(Gadgets::of).groupingBy { it }.eachCount()
            }
            GadgetChoices(gadgetCounts, f.gadgets) { set(f.copy(gadgets = it)) }
        }
    }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(
            title = tr("Konten Tayang", "Published Posts"),
            subtitle = tr("Cari, saring, dan urutkan semua konten", "Search, filter and sort every post"),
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
            item(key = "filter", span = { GridItemSpan(maxLineSpan) }) {
                val focus = LocalFocusManager.current
                SectionCard {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it; set(f.copy(query = it)) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(50),
                        placeholder = { Text(tr("Cari konten…", "Search posts…")) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        trailingIcon = {
                            if (query.isNotEmpty()) IconButton(onClick = { query = ""; set(f.copy(query = "")) }) {
                                Icon(Icons.Default.Clear, contentDescription = tr("Hapus pencarian", "Clear search"))
                            }
                        },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        FilterButton(on.size) { focus.clearFocus(); sheet = true }
                        DropdownPill(
                            label = tr(sort.id, sort.en),
                            options = PostSort.entries.toList(),
                            optionLabel = { if (lang == Lang.EN) it.en else it.id },
                            onSelect = { set(f.copy(sort = it.name)) },
                        )
                    }
                    ActiveFilters(on, clear)
                    if (sort == PostSort.SAVES || sort == PostSort.SHARES) {
                        NoteBanner(tr("Sebagian besar konten YouTube tidak punya data saves dan share, jadi muncul di urutan akhir.", "Most YouTube posts have no saves or shares data, so they come last."))
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                        TypeTab(tr("Semua", "All"), counts?.withoutStories(), f.type == "ALL") { set(f.copy(type = "ALL")) }
                        (PostTypes.filter { (counts?.get(it) ?: 0) > 0 || it == f.type } + "STORY").forEach { t ->
                            TypeTab(Fmt.type(t, lang), counts?.let { it[t] ?: 0 }, f.type == t) { set(f.copy(type = t)) }
                        }
                    }
                }
            }
            item(key = "count", span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column {
                        Text(tr("${found.size} konten", "${found.size} posts") + " · " + periodLabel, style = MaterialTheme.typography.labelLarge, color = Neutral.TextSecondary)
                        if (found.isNotEmpty()) Text(
                            tr("Label Organik / Paid Boost di kartu bisa diketuk untuk mengubahnya.", "Tap the Organic / Paid Boost label on a post to change it."),
                            style = MaterialTheme.typography.bodySmall, color = Neutral.TextMuted,
                        )
                    }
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
                            if (f.period != "ALL") tr("Coba kata lain, atau hapus filter periode.", "Try another word, or remove the period filter.")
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
                    val turn = { to: Int -> page = to; scope.launch { grid.scrollToItem(1) }; Unit } // back to the top of the list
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
                Column(Modifier.weight(1f)) {
                    Text(
                        if (state.savingTags) tr("Menyimpan ke sheet…", "Saving to the sheet…")
                        else tr("${state.postTags.size} tanda belum disimpan", "${state.postTags.size} unsaved tag(s)"),
                        style = MaterialTheme.typography.labelLarge, color = Neutral.Text,
                    )
                    Text(tr("Mengubah METRIC STATUS di Campaign Tracker", "Changes METRIC STATUS in the Campaign Tracker"), style = MaterialTheme.typography.bodySmall, color = Neutral.TextSecondary)
                }
                TextButton(onClick = vm::discardPostTags, enabled = !state.savingTags) { Text(tr("Batal", "Discard")) }
                Button(onClick = vm::savePostTags, enabled = !state.savingTags) { Text(tr("Simpan ke sheet", "Save to sheet")) }
            }
        }
    }
}

private fun gadgetLabel(key: String, lang: Lang): String = Gadgets.rule(key)?.let { if (lang == Lang.EN) it.en else it.id } ?: key

/** Period, creator, platform and Organic/Paid, two per row. */
@Composable
private fun PostFilterFields(state: UiState, f: PostFilter, set: (PostFilter) -> Unit) {
    val lang = LocalLang.current
    val year = tr("Tahun ", "Year ")
    val pair: @Composable (@Composable (Modifier) -> Unit, @Composable (Modifier) -> Unit) -> Unit = { a, b ->
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Bottom) { a(Modifier.weight(1f)); b(Modifier.weight(1f)) }
    }
    pair(
        { m ->
            val periods = listOf("ALL" to tr("Sepanjang waktu", "Lifetime")) + state.index?.years.orEmpty().map { it to year + it } + state.index?.months.orEmpty().map { it.ym to Fmt.ym(it.ym, lang) }
            ChoiceField(tr("Periode", "Period"), f.period, periods, m) { set(f.copy(period = it)) }
        },
        { m -> ChoiceField(tr("Kreator", "Creator"), f.creator, listOf("ALL" to tr("Semua kreator", "All creators")) + Creators.all.map { it to Fmt.creator(it) }, m) { set(f.copy(creator = it)) } },
    )
    pair(
        { m -> ChoiceField("Platform", f.platform, listOf("ALL" to tr("Semua platform", "All platforms")) + (Platforms.own + "PARTNER").map { it to Fmt.platform(it) }, m) { set(f.copy(platform = it)) } },
        { m ->
            val kinds = listOf("ALL" to tr("Organik & Paid", "Organic & Paid"), "ORGANIC" to tr("Organik", "Organic"), "PAID" to "Paid Boost")
            ChoiceField(tr("Organik / Paid", "Organic / Paid"), f.status, kinds, m) { set(f.copy(status = it)) }
        },
    )
}

private const val GADGETS_SHORT = 8

/** Gadget checklist, most discussed first. A category without posts only shows while it is ticked. */
@Composable
private fun GadgetChoices(counts: Map<String, Int>, selected: Set<String>, onChange: (Set<String>) -> Unit) {
    val lang = LocalLang.current
    if (Gadgets.rules.isEmpty()) return
    var showAll by rememberSaveable { mutableStateOf(false) }
    val all = Gadgets.rules.filter { (counts[it.key] ?: 0) > 0 || it.key in selected }.sortedByDescending { counts[it.key] ?: 0 }
    val shown = if (showAll) all else all.filterIndexed { i, r -> i < GADGETS_SHORT || r.key in selected }
    Column {
        Text(tr("Gadget yang dibahas", "Gadget discussed"), style = MaterialTheme.typography.labelLarge, color = Neutral.Text)
        Text(
            tr("Bisa pilih lebih dari satu. Dibaca dari deskripsi di Campaign Tracker.", "You can pick more than one. Read from the descriptions in the Campaign Tracker."),
            style = MaterialTheme.typography.bodySmall, color = Neutral.TextSecondary,
        )
        shown.forEach { r ->
            val checked = r.key in selected
            Row(
                Modifier.fillMaxWidth().toggleable(checked, role = Role.Checkbox) { onChange(if (it) selected + r.key else selected - r.key) }.padding(vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Checkbox(checked = checked, onCheckedChange = null)
                Text(gadgetLabel(r.key, lang), style = MaterialTheme.typography.bodyMedium, color = Neutral.Text, modifier = Modifier.weight(1f))
                Text(Fmt.num((counts[r.key] ?: 0).toDouble(), lang), style = MaterialTheme.typography.bodyMedium, color = Neutral.TextMuted)
            }
        }
        if (all.isEmpty()) Text(tr("Tidak ada gadget pada konten ini.", "No gadgets in these posts."), style = MaterialTheme.typography.bodySmall, color = Neutral.TextMuted, modifier = Modifier.padding(top = 8.dp))
        val more = all.size - shown.size
        if (more > 0 || showAll) {
            TextLink(if (showAll) tr("Tampilkan lebih sedikit", "Show fewer") else tr("Tampilkan $more gadget lainnya", "Show $more more gadgets"), MaterialTheme.colorScheme.primary) { showAll = !showAll }
        }
    }
}

/** One content type with its count; the chosen one is underlined. */
@Composable
private fun TypeTab(label: String, count: Int?, selected: Boolean, onClick: () -> Unit) {
    val line = MaterialTheme.colorScheme.primary
    Text(
        buildAnnotatedString {
            append("$label ")
            withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(count?.let { Fmt.num(it.toDouble(), LocalLang.current) } ?: "…") }
        },
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = if (selected) FontWeight.SemiBold else null,
        color = if (selected) line else Neutral.TextSecondary,
        modifier = Modifier.selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .drawBehind { if (selected) drawRect(line, topLeft = Offset(0f, size.height - 2.dp.toPx()), size = Size(size.width, 2.dp.toPx())) }
            .padding(vertical = 10.dp),
    )
}

/** The Organic / Paid Boost label of a post. Tapping it offers the other one. */
@Composable
private fun TagPill(status: String, enabled: Boolean, onTag: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val organic = tr("Organik", "Organic")
    val fg = if (status == "PAID") StatusColors.PaidFg else StatusColors.OrganicFg
    Box {
        Row(
            Modifier.clip(RoundedCornerShape(50)).background(if (status == "PAID") StatusColors.PaidBg else StatusColors.OrganicBg)
                .clickable(enabled = enabled, onClickLabel = tr("Ubah tanda", "Change the tag")) { open = true }
                .padding(start = 10.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(if (status == "PAID") "Paid Boost" else organic, style = MaterialTheme.typography.labelMedium, color = fg)
            Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = fg, modifier = Modifier.size(20.dp))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            listOf("ORGANIC" to organic, "PAID" to "Paid Boost").forEach { (v, l) -> DropdownMenuItem(text = { Text(l) }, onClick = { open = false; onTag(v) }) }
        }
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
            TagPill(shown, enabled, onTag)
            if (edit != null) Pill(tr("Belum disimpan", "Unsaved"), StatusColors.AdaptedBg, StatusColors.AdaptedFg)
        }
        Text(
            listOf(Fmt.date(p.date, lang), Fmt.platform(p.platform), Fmt.type(p.type, lang)).joinToString(" · "),
            style = MaterialTheme.typography.labelMedium, color = Neutral.TextSecondary,
        )
        Text(p.desc.ifBlank { "-" }, style = MaterialTheme.typography.bodyMedium, color = Neutral.Text)
        Gadgets.of(p).takeIf { it.isNotEmpty() }?.let { keys ->
            Text(keys.joinToString(" · ") { gadgetLabel(it, lang) }, style = MaterialTheme.typography.labelMedium, color = pal.strong)
        }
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
        p.link?.let { link -> TextLink(tr("Lihat konten ↗", "View post ↗"), pal.strong) { Links.openUrl(ctx, link) } }
    }
}
