package net.pujakarya.dmgdashboard

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import net.pujakarya.dmgdashboard.data.AppJson
import net.pujakarya.dmgdashboard.data.DiskCache
import net.pujakarya.dmgdashboard.data.EngineClient
import net.pujakarya.dmgdashboard.data.EngineException
import net.pujakarya.dmgdashboard.data.Gadgets
import net.pujakarya.dmgdashboard.data.Goals
import net.pujakarya.dmgdashboard.data.IdeaChange
import net.pujakarya.dmgdashboard.data.IdeaMatch
import net.pujakarya.dmgdashboard.data.IdeasResponse
import net.pujakarya.dmgdashboard.data.IndexResponse
import net.pujakarya.dmgdashboard.data.LibraryData
import net.pujakarya.dmgdashboard.data.LogResponse
import net.pujakarya.dmgdashboard.data.MatchAnswer
import net.pujakarya.dmgdashboard.data.MatchPost
import net.pujakarya.dmgdashboard.data.MatchesResponse
import net.pujakarya.dmgdashboard.data.MonthData
import net.pujakarya.dmgdashboard.data.Post
import net.pujakarya.dmgdashboard.data.PostTag
import net.pujakarya.dmgdashboard.data.Prefs
import net.pujakarya.dmgdashboard.data.RefreshResponse
import net.pujakarya.dmgdashboard.data.SetIdeasRequest
import net.pujakarya.dmgdashboard.data.SetIdeasResponse
import net.pujakarya.dmgdashboard.data.SetMatchesRequest
import net.pujakarya.dmgdashboard.data.SetMatchesResponse
import net.pujakarya.dmgdashboard.data.SetPostTagsRequest
import net.pujakarya.dmgdashboard.data.SetPostTagsResponse
import net.pujakarya.dmgdashboard.data.StatusResponse
import net.pujakarya.dmgdashboard.data.UpdateInfo
import net.pujakarya.dmgdashboard.data.Updater
import net.pujakarya.dmgdashboard.data.postRaw
import net.pujakarya.dmgdashboard.data.previousYm
import net.pujakarya.dmgdashboard.ui.Lang

enum class Tab { HOME, POSTS, COMPARE, IDEAS, SETTINGS }

/**
 * Filters of the Posts screen. period: "ALL" = lifetime, "2026" = a year, "202612" = a month.
 * type "ALL" leaves Stories out (they have no metrics); sort is one of PostSort's keys.
 */
data class PostFilter(
    val creator: String = "ALL",
    val status: String = "ALL", // ALL | ORGANIC | PAID
    val platform: String = "ALL",
    val type: String = "ALL",
    val period: String = "ALL",
    val gadgets: Set<String> = emptySet(), // GadgetRule keys; a post matches when it has any of them
    val sort: String = "DATE",
    val query: String = "",
    val opened: Int = 0, // goes up when the filters are set from another screen, so the search box resets
)

/** An answer to a suggested match that isn't saved yet: published with these posts, or (published = false) none of them. */
data class MatchDraft(val published: Boolean, val posts: List<MatchPost>)

data class UpdateUi(
    val checking: Boolean = false,
    val info: UpdateInfo? = null,
    val checked: Boolean = false,
    val progress: Float? = null,
    val downloaded: File? = null,
    val error: String? = null,
)

data class UiState(
    val configured: Boolean = false,
    val lang: Lang = Lang.ID,
    val engineUrl: String = "",
    val accessCode: String = "",
    val connecting: Boolean = false,
    val connectError: String? = null,
    val index: IndexResponse? = null,
    val indexLoading: Boolean = false,
    val selectedYm: String? = null,
    val month: MonthData? = null,
    val monthLoading: Boolean = false,
    val ideas: IdeasResponse? = null,
    val ideasLoading: Boolean = false,
    val log: LogResponse? = null,
    val logLoading: Boolean = false,
    val error: String? = null,
    val polling: Boolean = false,
    val requestingRefresh: Boolean = false,
    val message: String? = null,
    val update: UpdateUi = UpdateUi(),
    val tab: Tab = Tab.HOME,
    val creatorDetail: String? = null,
    val compareA: String? = null,
    val compareB: String? = null,
    val compareMonths: Map<String, MonthData> = emptyMap(),
    val compareLoading: Set<String> = emptySet(),
    val ideaEdits: Map<String, IdeaChange> = emptyMap(),
    val savingIdeas: Boolean = false,
    val matches: List<IdeaMatch> = emptyList(), // waiting for an answer; empty with an engine before 1.8.0
    val matchDrafts: Map<String, MatchDraft> = emptyMap(),
    val savingMatches: Boolean = false,
    val matchesOpen: Boolean = false,
    val library: Map<String, LibraryData> = emptyMap(), // year -> all its posts
    val postFilter: PostFilter = PostFilter(),
    val postTags: Map<String, PostTag> = emptyMap(),
    val savingTags: Boolean = false,
) {
    /**
     * Files behind the chosen period: one compact file per year, or months (ym) for a single month
     * whose year isn't loaded yet and for engines older than 1.5.0.
     */
    val postSources: List<String>
        get() = sourcesFor(postFilter.period)

    fun sourcesFor(period: String): List<String> {
        val years = index?.library?.years?.map { it.year }
        if (period.length == 6) return listOf(period.take(4).takeIf { years != null && it in years && it in library } ?: period)
        return (years ?: index?.months?.map { it.ym }.orEmpty()).filter { period == "ALL" || it.startsWith(period) }
    }

    /** Posts of a year or month file, null while it isn't loaded. */
    fun sourcePosts(key: String): List<Post>? = if (key.length == 4) library[key]?.posts else monthData(key)?.posts

    fun monthData(ym: String): MonthData? = compareMonths[ym] ?: month?.takeIf { it.ym == ym }
}

private fun List<Post>.withTags(sent: Map<String, PostTag>) =
    map { p -> sent[p.id]?.let { t -> p.copy(paid = t.status == "PAID") } ?: p }

class AppViewModel(app: Application) : AndroidViewModel(app) {

    private val prefs = Prefs(app)
    private val cache = DiskCache(app)
    private val engine = EngineClient()
    val updater = Updater(app)

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    private var pollJob: Job? = null
    private var lastIndexFetch = 0L

    init {
        Gadgets.load(app)
        Goals.load(app)
        val url = prefs.engineUrl
        val code = prefs.accessCode
        val lang = if (prefs.langEn) Lang.EN else Lang.ID
        val cachedIndex = decode(cache.read("index"), IndexResponse.serializer())
        val cachedIdeas = decode(cache.read("ideas"), IdeasResponse.serializer())
        val cachedMatches = decode(cache.read("matches"), MatchesResponse.serializer())
        val cachedLog = decode(cache.read("log"), LogResponse.serializer())
        val ym = pickMonth(cachedIndex, null)
        val cachedMonth = ym?.let { decode(cache.read("month_$it"), MonthData.serializer()) }
        _state.value = UiState(
            configured = url.isNotBlank() && code.isNotBlank(),
            lang = lang,
            engineUrl = url,
            accessCode = code,
            index = cachedIndex,
            selectedYm = ym,
            month = cachedMonth,
            ideas = cachedIdeas,
            matches = cachedMatches?.matches.orEmpty(),
            log = cachedLog,
        )
        if (_state.value.configured) { refreshAll(); ym?.let { loadPreviousMonth(it) } }
    }

    private fun t(id: String, en: String) = if (_state.value.lang == Lang.EN) en else id

    private fun <T> decode(raw: String?, s: KSerializer<T>): T? =
        raw?.let { runCatching { AppJson.decodeFromString(s, it) }.getOrNull() }

    private fun pickMonth(index: IndexResponse?, current: String?): String? {
        val months = index?.months?.map { it.ym } ?: return current
        if (current != null && current in months) return current
        val now = index.currentYm
        return if (now != null && now in months) now else index.latestYm ?: months.firstOrNull()
    }

    private fun errorText(e: Throwable): String = when {
        e is EngineException && e.code == "UNAUTHORIZED" -> t("Kode akses salah atau sudah diganti.", "Wrong or changed access code.")
        e is EngineException && e.code == "BAD_URL" -> t("URL engine tidak valid.", "Invalid engine URL.")
        e is EngineException && e.code == "NOT_JSON" -> t("Engine tidak mengembalikan data. Cek URL deployment Apps Script.", "The engine returned no data. Check the Apps Script deployment URL.")
        e is EngineException && e.code == "UNKNOWN_ACTION" -> t("Engine belum diperbarui, jadi perubahan ini belum bisa disimpan. Perbarui Code.gs di Apps Script.", "The engine hasn't been updated yet, so this change can't be saved. Update Code.gs in Apps Script.")
        e is EngineException && e.code == "BUSY" -> t("Engine sedang sibuk. Coba lagi sebentar.", "The engine is busy. Try again in a moment.")
        e is EngineException && e.code.startsWith("HTTP_") -> t("Engine error (${e.code}).", "Engine error (${e.code}).")
        e is java.net.UnknownHostException || e is java.net.SocketTimeoutException || e is java.net.ConnectException ->
            t("Tidak ada koneksi internet. Menampilkan data tersimpan.", "No internet connection. Showing saved data.")
        else -> t("Gagal memuat: ", "Failed to load: ") + (e.message ?: e.javaClass.simpleName)
    }

    private suspend fun <T> call(params: Map<String, String>, s: KSerializer<T>, cacheKey: String?): T {
        val st = _state.value
        val raw = engine.fetchRaw(st.engineUrl, st.accessCode, params)
        val obj = withContext(Dispatchers.Default) { AppJson.decodeFromString(s, raw) }
        val err = when (obj) {
            is IndexResponse -> if (!obj.ok) obj.error else null
            is MonthData -> if (!obj.ok) obj.error else null
            is LibraryData -> if (!obj.ok) obj.error else null
            is IdeasResponse -> if (!obj.ok) obj.error else null
            is MatchesResponse -> if (!obj.ok) obj.error else null
            is LogResponse -> if (!obj.ok) obj.error else null
            is StatusResponse -> if (!obj.ok) obj.error else null
            is RefreshResponse -> if (!obj.ok) obj.error else null
            else -> null
        }
        if (err != null) throw EngineException(err, err)
        if (cacheKey != null) cache.write(cacheKey, raw)
        return obj
    }

    /* ---------------- Connection / setup ---------------- */

    fun connect(url: String, code: String) {
        viewModelScope.launch {
            _state.update { it.copy(connecting = true, connectError = null, engineUrl = url.trim(), accessCode = code.trim().uppercase()) }
            try {
                val idx = call(mapOf("action" to "index"), IndexResponse.serializer(), "index")
                prefs.engineUrl = url
                prefs.accessCode = code
                _state.update { it.copy(configured = true, connecting = false, index = idx, selectedYm = pickMonth(idx, it.selectedYm)) }
                lastIndexFetch = System.currentTimeMillis()
                afterIndex(idx, forceMonth = true)
            } catch (e: Throwable) {
                _state.update { it.copy(connecting = false, connectError = errorText(e)) }
            }
        }
    }

    fun disconnect() {
        pollJob?.cancel()
        prefs.accessCode = ""
        cache.clear()
        _state.update { UiState(lang = it.lang, engineUrl = it.engineUrl) }
    }

    /* ---------------- Loading ---------------- */

    fun refreshAll() {
        refreshIndex(forceMonth = true)
        loadIdeas()
        loadMatches()
        loadLog()
    }

    fun onResume() {
        val st = _state.value
        if (st.configured && System.currentTimeMillis() - lastIndexFetch > 2 * 60_000) refreshIndex(forceMonth = false)
        if (System.currentTimeMillis() - prefs.lastUpdateCheck > 12 * 3600_000L) checkUpdate(manual = false)
    }

    fun refreshIndex(forceMonth: Boolean) {
        viewModelScope.launch {
            _state.update { it.copy(indexLoading = true) }
            try {
                val old = _state.value.index
                val idx = call(mapOf("action" to "index"), IndexResponse.serializer(), "index")
                lastIndexFetch = System.currentTimeMillis()
                _state.update { it.copy(index = idx, indexLoading = false, error = null, selectedYm = pickMonth(idx, it.selectedYm)) }
                val changed = old?.generatedAt != idx.generatedAt
                afterIndex(idx, forceMonth = forceMonth || changed)
                if (changed && old != null) {
                    loadIdeas(); loadMatches(); loadLog()
                    // months kept for Compare and Posts that changed on the engine (e.g. tags sent from the website)
                    val before = old.months.associate { it.ym to it.updatedAt }
                    idx.months.filter { it.ym in _state.value.compareMonths && before[it.ym] != it.updatedAt }.forEach { reloadMonth(it.ym) }
                }
            } catch (e: Throwable) {
                _state.update { it.copy(indexLoading = false, error = errorText(e)) }
            }
        }
    }

    private fun afterIndex(idx: IndexResponse, forceMonth: Boolean) {
        val ym = _state.value.selectedYm
        if (ym != null && (forceMonth || _state.value.month?.ym != ym)) loadMonth(ym)
        ym?.let { loadPreviousMonth(it) }
        if (idx.job?.running == true) startPolling()
    }

    fun selectMonth(ym: String) {
        val cached = decode(cache.read("month_$ym"), MonthData.serializer())
        _state.update { it.copy(selectedYm = ym, month = cached ?: it.month?.takeIf { m -> m.ym == ym }) }
        loadMonth(ym)
        loadPreviousMonth(ym)
    }

    /** Home compares the chosen month with the one before it. */
    private fun loadPreviousMonth(ym: String) {
        val prev = previousYm(ym)
        if (_state.value.index?.months?.any { it.ym == prev } == true) loadCompareMonth(prev)
    }

    private fun loadMonth(ym: String) {
        viewModelScope.launch {
            _state.update { it.copy(monthLoading = true) }
            try {
                val m = call(mapOf("action" to "month", "ym" to ym), MonthData.serializer(), "month_$ym")
                _state.update { if (it.selectedYm == ym) it.copy(month = m, monthLoading = false, error = null) else it.copy(monthLoading = false) }
            } catch (e: Throwable) {
                _state.update { it.copy(monthLoading = false, error = errorText(e)) }
            }
        }
    }

    fun loadIdeas() {
        viewModelScope.launch {
            _state.update { it.copy(ideasLoading = true) }
            try {
                val r = call(mapOf("action" to "ideas"), IdeasResponse.serializer(), "ideas")
                _state.update { it.copy(ideas = r, ideasLoading = false) }
            } catch (e: Throwable) {
                _state.update { it.copy(ideasLoading = false, error = errorText(e)) }
            }
        }
    }

    /** Quiet on errors: an engine before 1.8.0 doesn't know this, and the saved list stays. */
    private fun loadMatches() {
        viewModelScope.launch {
            runCatching { call(mapOf("action" to "matches"), MatchesResponse.serializer(), "matches") }.onSuccess { r ->
                val ids = r.matches.map { it.id }.toSet()
                _state.update { it.copy(matches = r.matches, matchDrafts = it.matchDrafts.filterKeys { k -> k in ids }) }
            }
        }
    }

    fun loadLog() {
        viewModelScope.launch {
            _state.update { it.copy(logLoading = true) }
            try {
                val r = call(mapOf("action" to "log"), LogResponse.serializer(), "log")
                _state.update { it.copy(log = r, logLoading = false) }
            } catch (e: Throwable) {
                _state.update { it.copy(logLoading = false) }
            }
        }
    }

    /* ---------------- Manual refresh (2x/day, shared quota on the engine) ---------------- */

    fun manualRefresh() {
        if (_state.value.requestingRefresh || _state.value.polling) return
        viewModelScope.launch {
            _state.update { it.copy(requestingRefresh = true) }
            try {
                val r = call(mapOf("action" to "refresh"), RefreshResponse.serializer(), null)
                _state.update { st ->
                    st.copy(
                        requestingRefresh = false,
                        index = st.index?.let { i -> i.copy(quota = r.quota ?: i.quota, job = r.job ?: i.job) },
                        message = when {
                            r.accepted -> t("Pembaruan dimulai. Proses berjalan di server, biasanya 1–5 menit.", "Update started. It runs on the server, usually 1–5 minutes.")
                            r.reason == "QUOTA" -> t("Kuota pembaruan manual hari ini habis (2/2). Reset pukul 00:00 WIB.", "Today's manual update quota is used up (2/2). Resets at 00:00 WIB.")
                            r.reason == "RUNNING" || r.reason == "BUSY" -> t("Pembaruan sedang berjalan.", "An update is already running.")
                            else -> t("Pembaruan tidak dapat dimulai.", "Update could not be started.")
                        },
                    )
                }
                if (r.accepted || r.reason == "RUNNING") startPolling()
            } catch (e: Throwable) {
                _state.update { it.copy(requestingRefresh = false, message = errorText(e)) }
            }
        }
    }

    private fun startPolling() {
        if (pollJob?.isActive == true) return
        pollJob = viewModelScope.launch {
            _state.update { it.copy(polling = true) }
            var finished = false
            var attempts = 0
            while (!finished && attempts < 90) {
                attempts++
                delay(8_000)
                try {
                    val s = call(mapOf("action" to "status"), StatusResponse.serializer(), null)
                    _state.update { st ->
                        st.copy(index = st.index?.let { i ->
                            i.copy(quota = s.quota ?: i.quota, job = s.job, lastRun = s.lastRun ?: i.lastRun, nextAutoRun = s.nextAutoRun ?: i.nextAutoRun)
                        })
                    }
                    if (s.job == null) finished = true
                } catch (_: Throwable) { /* keep polling */ }
            }
            _state.update { it.copy(polling = false) }
            if (finished) {
                _state.update { it.copy(message = it.index?.lastRun?.incompleteText(it.lang) ?: t("Pembaruan selesai. Data terbaru sudah dimuat.", "Update finished. Latest data loaded."), compareMonths = emptyMap()) }
                refreshAll()
            }
        }
    }

    /* ---------------- Compare (any 2 months) ---------------- */

    fun openCompare() {
        val months = _state.value.index?.months?.map { it.ym }.orEmpty() // newest first
        val st = _state.value
        val b = st.compareB ?: months.firstOrNull { ym -> st.index?.months?.firstOrNull { it.ym == ym }?.measured ?: 0 > 0 } ?: months.firstOrNull()
        val a = st.compareA ?: b?.let { months.getOrNull(months.indexOf(it) + 1) }
        _state.update { it.copy(tab = Tab.COMPARE, creatorDetail = null, compareA = a, compareB = b) }
        a?.let { loadCompareMonth(it) }
        b?.let { loadCompareMonth(it) }
    }

    fun setCompare(a: String?, b: String?) {
        _state.update { it.copy(compareA = a, compareB = b) }
        a?.let { loadCompareMonth(it) }
        b?.let { loadCompareMonth(it) }
    }

    private fun loadCompareMonth(ym: String) {
        val st = _state.value
        if (st.compareMonths.containsKey(ym) || ym in st.compareLoading) return
        val fromState = st.month?.takeIf { it.ym == ym } ?: decode(cache.read("month_$ym"), MonthData.serializer())
        if (fromState != null) _state.update { it.copy(compareMonths = it.compareMonths + (ym to fromState)) }
        viewModelScope.launch {
            _state.update { it.copy(compareLoading = it.compareLoading + ym) }
            try {
                val m = call(mapOf("action" to "month", "ym" to ym), MonthData.serializer(), "month_$ym")
                _state.update { it.copy(compareMonths = it.compareMonths + (ym to m), compareLoading = it.compareLoading - ym) }
            } catch (e: Throwable) {
                _state.update { it.copy(compareLoading = it.compareLoading - ym, error = if (fromState == null) errorText(e) else it.error) }
            }
        }
    }

    /** Fetches a month again and refreshes it everywhere it is shown. */
    private fun reloadMonth(ym: String) {
        viewModelScope.launch {
            try {
                val m = call(mapOf("action" to "month", "ym" to ym), MonthData.serializer(), "month_$ym")
                _state.update { it.copy(compareMonths = it.compareMonths + (ym to m), month = if (it.selectedYm == ym) m else it.month) }
            } catch (e: Throwable) {
                _state.update { it.copy(error = errorText(e)) }
            }
        }
    }

    /* ---------------- Posts: search & Organic / Paid Boost tags (written to the Campaign Tracker) ---------------- */

    /** From the Paid Boost average ER: that creator's paid posts of the month on screen (creator "ALL" = both). */
    fun openPaidPosts(creator: String) = _state.update {
        it.copy(tab = Tab.POSTS, postFilter = PostFilter(creator = creator, status = "PAID", period = it.selectedYm ?: "ALL", opened = it.postFilter.opened + 1))
    }

    /** From the counts card on Home: every post, lifetime. */
    fun openAllPosts() = _state.update { it.copy(tab = Tab.POSTS, postFilter = PostFilter(opened = it.postFilter.opened + 1)) }

    /** Back from Posts returns to where the user was (Home or a creator page). */
    fun closePosts() = _state.update { it.copy(tab = Tab.HOME) }

    fun setPostFilter(f: PostFilter) = _state.update { it.copy(postFilter = f) }

    fun loadPosts(sources: List<String> = _state.value.postSources) = sources.forEach { if (it.length == 4) loadLibrary(it) else loadCompareMonth(it) }

    /** Shows the saved copy first and downloads the year only when the index says it changed. */
    private fun loadLibrary(year: String) {
        if (year in _state.value.compareLoading) return
        _state.update { it.copy(compareLoading = it.compareLoading + year) }
        viewModelScope.launch {
            val saved = _state.value.library[year]
                ?: withContext(Dispatchers.IO) { decode(cache.read("library_$year"), LibraryData.serializer()) }
            if (saved != null) _state.update { it.copy(library = it.library + (year to saved)) }
            val current = _state.value.index?.library?.years?.firstOrNull { it.year == year }?.updatedAt
            try {
                if (saved == null || saved.updatedAt != current) {
                    val fresh = call(mapOf("action" to "library", "year" to year), LibraryData.serializer(), "library_$year")
                    _state.update { it.copy(library = it.library + (year to fresh)) }
                }
                _state.update { it.copy(compareLoading = it.compareLoading - year) }
            } catch (e: Throwable) {
                _state.update { it.copy(compareLoading = it.compareLoading - year, error = if (saved == null) errorText(e) else it.error) }
            }
        }
    }

    fun tagPost(p: Post, status: String) = _state.update { st ->
        val unchanged = (status == "PAID") == p.paid
        st.copy(postTags = if (unchanged) st.postTags - p.id else st.postTags + (p.id to PostTag(p, status)))
    }

    fun discardPostTags() = _state.update { it.copy(postTags = emptyMap()) }

    fun savePostTags() {
        val st = _state.value
        if (st.postTags.isEmpty() || st.savingTags) return
        viewModelScope.launch {
            _state.update { it.copy(savingTags = true) }
            var updated = 0
            val failed = mutableListOf<String>()
            val months = mutableSetOf<String>()
            val error = try {
                st.postTags.values.chunked(100).forEach { part -> // the engine takes 100 per call
                    val body = AppJson.encodeToString(SetPostTagsRequest.serializer(), SetPostTagsRequest(st.accessCode, "setPostTags", "APP", part))
                    val raw = engine.postRaw(st.engineUrl, body)
                    val r = withContext(Dispatchers.Default) { AppJson.decodeFromString(SetPostTagsResponse.serializer(), raw) }
                    if (!r.ok) throw EngineException(r.error ?: "ERROR", r.error ?: "ERROR")
                    updated += r.updated
                    months += r.months
                    failed += r.failed.map { f -> (f.title?.ifBlank { null } ?: f.id ?: "?") + " (" + tagError(f.error) + ")" }
                    val failedIds = r.failed.mapNotNull { it.id }.toSet()
                    val sent = part.filter { it.id !in failedIds }.associateBy { it.id }
                    _state.update { s ->
                        s.copy(
                            postTags = s.postTags - sent.keys,
                            // show the new tags right away; the reload below brings the recalculated numbers
                            compareMonths = s.compareMonths.mapValues { (_, m) ->
                                if (m.ym !in r.months) m
                                else m.copy(posts = m.posts.withTags(sent))
                            },
                            library = s.library.mapValues { (year, l) ->
                                if (r.months.none { it.startsWith(year) }) l else l.copy(posts = l.posts.withTags(sent))
                            },
                        )
                    }
                }
                null
            } catch (e: Throwable) {
                errorText(e)
            }
            _state.update {
                it.copy(
                    savingTags = false,
                    message = error ?: (t("Tersimpan ke Campaign Tracker: $updated konten.", "Saved to the Campaign Tracker: $updated posts.") +
                        if (failed.isNotEmpty()) t(" ${failed.size} gagal: ", " ${failed.size} failed: ") + failed.joinToString("; ") else ""),
                )
            }
            if (months.isNotEmpty() && _state.value.index?.library != null) {
                refreshIndex(forceMonth = false) // reloads every month and yearly file that changed, and the log
            } else {
                months.forEach { reloadMonth(it) }
                if (months.isNotEmpty()) loadLog()
            }
        }
    }

    private fun tagError(code: String?): String = when (code) {
        "POST_NOT_FOUND", "ROW_MOVED" -> t("baris di sheet sudah berubah, ketuk Perbarui lalu coba lagi", "the sheet row has changed, tap Update now and try again")
        else -> code ?: ""
    }

    /* ---------------- Idea status edits (batch write to the sheets) ---------------- */

    fun editIdea(id: String, status: String?, link: String?) {
        _state.update { st ->
            val original = st.ideas?.ideas?.firstOrNull { it.id == id }
            val newStatus = status ?: st.ideaEdits[id]?.status ?: original?.status ?: "PENDING"
            val newLink = link ?: st.ideaEdits[id]?.link
            val unchanged = original != null && newStatus == original.status && newLink.isNullOrBlank()
            st.copy(ideaEdits = if (unchanged) st.ideaEdits - id else st.ideaEdits + (id to IdeaChange(id, newStatus, newLink?.trim()?.ifBlank { null })))
        }
    }

    fun discardIdeaEdits() = _state.update { it.copy(ideaEdits = emptyMap()) }

    fun saveIdeaEdits() {
        val st = _state.value
        if (st.ideaEdits.isEmpty() || st.savingIdeas) return
        viewModelScope.launch {
            _state.update { it.copy(savingIdeas = true) }
            var updated = 0
            var rows = 0
            val failed = mutableListOf<String>()
            val error = try {
                st.ideaEdits.values.chunked(100).forEach { part -> // the engine takes 100 per call
                    val raw = engine.postRaw(st.engineUrl, AppJson.encodeToString(SetIdeasRequest.serializer(), SetIdeasRequest(st.accessCode, changes = part)))
                    val r = withContext(Dispatchers.Default) { AppJson.decodeFromString(SetIdeasResponse.serializer(), raw) }
                    if (!r.ok) throw EngineException(r.error ?: "ERROR", r.error ?: "ERROR")
                    updated += r.updated
                    rows += r.rows
                    failed += r.failed.map { f -> (f.title ?: f.id ?: "?") + " (" + (f.error ?: "") + ")" }
                    val done = part.map { it.id }.toSet() - r.failed.mapNotNull { it.id }.toSet()
                    _state.update { it.copy(ideaEdits = it.ideaEdits - done) }
                }
                null
            } catch (e: Throwable) {
                errorText(e)
            }
            _state.update {
                it.copy(
                    savingIdeas = false,
                    message = error ?: (t("Tersimpan ke sheet: $updated ide ($rows baris).", "Saved to the sheets: $updated ideas ($rows rows).") +
                        if (failed.isNotEmpty()) t(" ${failed.size} gagal: ", " ${failed.size} failed: ") + failed.joinToString("; ") else ""),
                )
            }
            if (updated > 0 || error == null) { loadIdeas(); loadMatches(); loadLog() }
        }
    }

    /* ---------------- Likely matches between ideas and published posts ---------------- */

    fun openMatches() = _state.update { it.copy(tab = Tab.IDEAS, creatorDetail = null, matchesOpen = true) }
    fun closeMatches() = _state.update { it.copy(matchesOpen = false) }

    /** draft = null takes the answer back. */
    fun answerMatch(id: String, draft: MatchDraft?) = _state.update {
        it.copy(matchDrafts = if (draft == null) it.matchDrafts - id else it.matchDrafts + (id to draft))
    }

    fun discardMatchDrafts() = _state.update { it.copy(matchDrafts = emptyMap()) }

    fun saveMatches() {
        val st = _state.value
        if (st.matchDrafts.isEmpty() || st.savingMatches) return
        viewModelScope.launch {
            _state.update { it.copy(savingMatches = true) }
            var confirmed = 0
            var rejected = 0
            val failed = mutableListOf<String>()
            val error = try {
                st.matchDrafts.map { (id, d) -> MatchAnswer(id, d.published, d.posts.flatMap { p -> p.links.map { it.url } }) }.chunked(100).forEach { part -> // the engine takes 100 per call
                    val raw = engine.postRaw(st.engineUrl, AppJson.encodeToString(SetMatchesRequest.serializer(), SetMatchesRequest(st.accessCode, "setMatches", part)))
                    val r = withContext(Dispatchers.Default) { AppJson.decodeFromString(SetMatchesResponse.serializer(), raw) }
                    if (!r.ok) throw EngineException(r.error ?: "ERROR", r.error ?: "ERROR")
                    confirmed += r.confirmed
                    rejected += r.rejected
                    failed += r.failed.map { f -> (f.title ?: f.id ?: "?") + " (" + (f.error ?: "") + ")" }
                    val done = part.map { it.id }.toSet() - r.failed.mapNotNull { it.id }.toSet()
                    _state.update { it.copy(matches = it.matches.filter { m -> m.id !in done }, matchDrafts = it.matchDrafts - done) }
                }
                null
            } catch (e: Throwable) {
                errorText(e)
            }
            _state.update {
                it.copy(
                    savingMatches = false,
                    message = error ?: (t("Tersimpan: $confirmed ide ditandai tayang, $rejected tidak cocok.", "Saved: $confirmed ideas marked published, $rejected not a match.") +
                        if (failed.isNotEmpty()) t(" ${failed.size} gagal: ", " ${failed.size} failed: ") + failed.joinToString("; ") else ""),
                )
            }
            if (confirmed + rejected > 0) { loadIdeas(); loadMatches(); loadLog() }
        }
    }

    /* ---------------- Navigation & prefs ---------------- */

    fun setLang(lang: Lang) {
        prefs.langEn = lang == Lang.EN
        _state.update { it.copy(lang = lang) }
    }

    fun selectTab(tab: Tab) {
        if (tab == Tab.COMPARE) openCompare() else _state.update { it.copy(tab = tab, creatorDetail = null, matchesOpen = false) }
    }
    fun openCreator(key: String) = _state.update { it.copy(tab = Tab.HOME, creatorDetail = key) }
    fun closeCreator() = _state.update { it.copy(creatorDetail = null) }
    fun consumeMessage() = _state.update { it.copy(message = null) }
    fun showMessage(msg: String) = _state.update { it.copy(message = msg) }

    /* ---------------- App self-update ---------------- */

    fun checkUpdate(manual: Boolean) {
        viewModelScope.launch {
            _state.update { it.copy(update = it.update.copy(checking = true, error = null)) }
            try {
                val info = updater.latest()
                prefs.lastUpdateCheck = System.currentTimeMillis()
                _state.update { it.copy(update = it.update.copy(checking = false, checked = true, info = info?.takeIf { i -> i.isNewer })) }
                if (manual && (info == null || !info.isNewer)) {
                    showMessage(t("Aplikasi sudah versi terbaru.", "The app is up to date."))
                }
            } catch (e: Throwable) {
                _state.update { it.copy(update = it.update.copy(checking = false, error = if (manual) errorText(e) else null)) }
            }
        }
    }

    fun downloadUpdate() {
        val info = _state.value.update.info ?: return
        viewModelScope.launch {
            _state.update { it.copy(update = it.update.copy(progress = 0f, error = null)) }
            try {
                val file = updater.download(info) { p -> _state.update { s -> s.copy(update = s.update.copy(progress = p)) } }
                _state.update { it.copy(update = it.update.copy(progress = null, downloaded = file)) }
                installUpdate()
            } catch (e: Throwable) {
                _state.update { it.copy(update = it.update.copy(progress = null, error = errorText(e))) }
            }
        }
    }

    fun installUpdate() {
        val file = _state.value.update.downloaded ?: return
        if (!updater.canInstall()) {
            showMessage(t("Izinkan \"Instal aplikasi tidak dikenal\" untuk DMG Dashboard, lalu ketuk Instal lagi.", "Allow \"Install unknown apps\" for DMG Dashboard, then tap Install again."))
            updater.openInstallPermissionSettings()
            return
        }
        updater.install(file)
    }
}
