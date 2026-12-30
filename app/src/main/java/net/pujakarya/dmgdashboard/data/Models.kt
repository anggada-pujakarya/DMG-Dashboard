package net.pujakarya.dmgdashboard.data

import net.pujakarya.dmgdashboard.ui.Lang
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Shared JSON config: tolerant to engine changes (unknown keys, nulls, missing fields). */
val AppJson = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
    coerceInputValues = true
    isLenient = true
}

/** Bilingual text produced by the engine (Gemini) — "id" = Bahasa Indonesia, "en" = English. */
@Serializable
data class Bi(val id: String = "", val en: String = "")

@Serializable
data class Quota(val date: String = "", val used: Int = 0, val limit: Int = 2, val remaining: Int = 2)

@Serializable
data class JobInfo(
    val running: Boolean = false,
    val trigger: String? = null,
    val startedAt: String? = null,
    val step: String? = null,
    val progress: String? = null,
)

@Serializable
data class LastRun(val at: String? = null, val trigger: String? = null, val status: String? = null) {
    /** What to say when this update didn't finish everything, else null. */
    fun incompleteText(lang: Lang): String? = when (status) {
        "FAILED" -> if (lang == Lang.EN) "The last update failed. The data shown may not be the latest." else "Pembaruan terakhir gagal. Data yang tampil mungkin belum yang terbaru."
        "PARTIAL" -> if (lang == Lang.EN) "The last update was incomplete. Some data may not be the latest. Details are in the Update Log." else "Pembaruan terakhir belum lengkap. Sebagian data mungkin belum yang terbaru. Rinciannya ada di Update Log."
        else -> null
    }
}

@Serializable
data class MonthRef(
    val ym: String,
    val labelId: String = "",
    val labelEn: String = "",
    val sheetUrl: String? = null,
    val fileName: String? = null,
    val contents: Int = 0,
    val stories: Int = 0,
    val measured: Int = 0,
    val pending: Int = 0,
    val updatedAt: String? = null,
)

@Serializable
data class Folders(val trackers: String? = null, val ideas: String? = null)

/** One year of published posts: its counts by creator and type, and when its post file last changed. */
@Serializable
data class LibraryYear(val year: String, val updatedAt: String? = null, val counts: Map<String, Map<String, Int>> = emptyMap())

@Serializable
data class LibraryRef(val years: List<LibraryYear> = emptyList())

@Serializable
data class IndexResponse(
    val ok: Boolean = false,
    val error: String? = null,
    val engineVersion: String? = null,
    val generatedAt: String? = null,
    val currentYm: String? = null,
    val latestYm: String? = null,
    val months: List<MonthRef> = emptyList(),
    /** Null on engines older than 1.5.0. */
    val library: LibraryRef? = null,
    val lastRun: LastRun? = null,
    val nextAutoRun: String? = null,
    val quota: Quota? = null,
    val job: JobInfo? = null,
    val folders: Folders? = null,
    val aiEnabled: Boolean = false,
    val model: String? = null,
) {
    /** Years with data, newest first. */
    val years: List<String> get() = months.map { it.ym.take(4) }.distinct().sortedDescending()

    /** Published content by type for a year or "ALL", straight from the index. Null on engines older than 1.5.0. */
    fun typeCounts(year: String, creator: String = "ALL"): Map<String, Int>? = library?.let { lib ->
        val out = mutableMapOf<String, Int>()
        lib.years.filter { year == "ALL" || it.year == year }
            .flatMap { y -> y.counts.filterKeys { creator == "ALL" || it == creator }.values }
            .forEach { c -> c.forEach { (t, n) -> out[t] = (out[t] ?: 0) + n } }
        out
    }
}

@Serializable
data class Metrics(
    val contents: Int = 0,
    val stories: Int = 0,
    val measured: Int = 0,
    val pending: Int = 0,
    val paid: Int = 0,
    val views: Double? = null,
    val likes: Double? = null,
    val comments: Double? = null,
    val shares: Double? = null,
    val saves: Double? = null,
    val engagements: Double? = null,
    val avgEr: Double? = null,
    val overallEr: Double? = null,
    val organic: Metrics? = null,
    val paidBoost: Metrics? = null,
)

@Serializable
data class PlatformCounts(val platform: String, val counts: Map<String, Int> = emptyMap())

@Serializable
data class Volume(val total: Map<String, Int> = emptyMap(), val byPlatform: List<PlatformCounts> = emptyList())

@Serializable
data class PlatformMetrics(val platform: String, val metrics: Metrics = Metrics())

@Serializable
data class MetricsBlock(val total: Metrics = Metrics(), val byPlatform: List<PlatformMetrics> = emptyList())

@Serializable
data class Ranking(
    val platform: String,
    val avgEr: Double? = null,
    val gap: Double? = null,
    val basis: String? = null,
    val poolSize: Int = 0,
    val top: List<String> = emptyList(),
    val bottom: List<String> = emptyList(),
)

@Serializable
data class Followers(val platform: String, val start: Double? = null, val end: Double? = null)

@Serializable
data class CreatorBlock(
    val key: String,
    val summary: Bi? = null,
    val volume: Volume = Volume(),
    val metrics: MetricsBlock = MetricsBlock(),
    val rankings: List<Ranking> = emptyList(),
    val followers: List<Followers> = emptyList(),
)

@Serializable
data class Post(
    val id: String,
    val date: String? = null,
    val creator: String? = null,
    val platform: String? = null,
    val sub: String? = null,
    val type: String = "OTHER",
    val paid: Boolean = false,
    val link: String? = null,
    val desc: String = "",
    val collab: String? = null,
    val followers: Double? = null,
    val views: Double? = null,
    val likes: Double? = null,
    val comments: Double? = null,
    val shares: Double? = null,
    val saves: Double? = null,
    val eng: Double? = null,
    val er: Double? = null,
    val pending: Boolean = false,
)

/** Every published post of one year (compact file, engine 1.5.0+). */
@Serializable
data class LibraryData(
    val ok: Boolean = false,
    val error: String? = null,
    val year: String = "",
    val updatedAt: String? = null,
    val posts: List<Post> = emptyList(),
)

@Serializable
data class Insight(val postId: String, val what: Bi? = null, val why: Bi? = null, val tip: Bi? = null)

@Serializable
data class Check(val sheetViews: Double? = null, val computedViews: Double? = null, val match: Boolean? = null)

@Serializable
data class MonthData(
    val ok: Boolean = false,
    val error: String? = null,
    val ym: String = "",
    val labelId: String = "",
    val labelEn: String = "",
    val sheetUrl: String? = null,
    val fileName: String? = null,
    val sourceUpdatedAt: String? = null,
    val generatedAt: String? = null,
    val summary: Bi? = null,
    val totals: Metrics = Metrics(),
    val creators: List<CreatorBlock> = emptyList(),
    val posts: List<Post> = emptyList(),
    val unassigned: List<Post> = emptyList(),
    val insights: List<Insight> = emptyList(),
    val check: Check? = null,
) {
    fun creator(key: String): CreatorBlock? = creators.firstOrNull { it.key == key }
    fun post(id: String): Post? = posts.firstOrNull { it.id == id }
    fun insight(id: String): Insight? = insights.firstOrNull { it.postId == id }
}

@Serializable
data class IdeaLink(val platform: String? = null, val url: String)

/** A reference the team pasted for an idea (not its post): kind is IMAGE, VIDEO or LINK. */
@Serializable
data class IdeaRef(val platform: String? = null, val kind: String? = null, val host: String? = null, val url: String)

@Serializable
data class Idea(
    val id: String,
    val creator: String,
    val proposedYm: String? = null,
    val title: String = "",
    val rubric: String? = null,
    val format: String? = null,
    val angle: String? = null,
    val sheetStatus: String? = null,
    val status: String = "PENDING",
    val executedYm: String? = null,
    val links: List<IdeaLink> = emptyList(),
    val refs: List<IdeaRef> = emptyList(),
    val gear: List<String> = emptyList(), // "YouTube Shop Tag / Gear" column, engine 1.6.0+
    val note: Bi? = null,
    val source: String? = null,
    val sourceUrl: String? = null,
)

@Serializable
data class IdeasResponse(
    val ok: Boolean = false,
    val error: String? = null,
    val generatedAt: String? = null,
    val ideas: List<Idea> = emptyList(),
)

@Serializable
data class LogEntry(
    val at: String? = null,
    val trigger: String? = null,
    val status: String? = null,
    val summary: Bi? = null,
    val errors: List<String> = emptyList(),
    val aiCalls: Int = 0,
)

@Serializable
data class LogResponse(val ok: Boolean = false, val error: String? = null, val entries: List<LogEntry> = emptyList())

@Serializable
data class StatusResponse(
    val ok: Boolean = false,
    val error: String? = null,
    val quota: Quota? = null,
    val job: JobInfo? = null,
    val lastRun: LastRun? = null,
    val nextAutoRun: String? = null,
)

@Serializable
data class RefreshResponse(
    val ok: Boolean = false,
    val error: String? = null,
    val accepted: Boolean = false,
    val reason: String? = null,
    val quota: Quota? = null,
    val job: JobInfo? = null,
)

@Serializable
data class IdeaChange(val id: String, val status: String, val link: String? = null)

@Serializable
data class SetIdeasRequest(val code: String, val action: String = "setIdeas", val changes: List<IdeaChange>)

@Serializable
data class IdeaFailure(val id: String? = null, val title: String? = null, val error: String? = null)

@Serializable
data class SetIdeasResponse(val ok: Boolean = false, val error: String? = null, val updated: Int = 0, val rows: Int = 0, val failed: List<IdeaFailure> = emptyList())

/** One post the engine found for an idea, with its link on every platform it went to. */
@Serializable
data class MatchPost(val date: String? = null, val desc: String = "", val links: List<IdeaLink> = emptyList())

/** An idea that was probably published already and waits for the team's answer (engine 1.8.0+). */
@Serializable
data class IdeaMatch(
    val id: String,
    val creator: String,
    val title: String = "",
    val proposedYm: String? = null,
    val format: String? = null,
    val angle: String? = null,
    val sourceUrl: String? = null,
    val posts: List<MatchPost> = emptyList(),
)

@Serializable
data class MatchesResponse(val ok: Boolean = false, val error: String? = null, val matches: List<IdeaMatch> = emptyList())

/** published = true: links are the chosen posts. published = false: links are the suggested posts that don't match. */
@Serializable
data class MatchAnswer(val id: String, val published: Boolean, val links: List<String>)

@Serializable
data class SetMatchesRequest(val code: String, val action: String, val changes: List<MatchAnswer>)

@Serializable
data class SetMatchesResponse(val ok: Boolean = false, val error: String? = null, val confirmed: Int = 0, val rejected: Int = 0, val failed: List<IdeaFailure> = emptyList())

/** Organic / Paid Boost tag for one post. Carries the post as the user saw it, because ids are sheet rows and rows can move. */
@Serializable
data class PostTag(
    val id: String,
    val status: String, // ORGANIC | PAID
    val creator: String? = null,
    val platform: String? = null,
    val type: String = "OTHER",
    val date: String? = null,
    val link: String? = null,
    val desc: String = "",
) {
    constructor(p: Post, status: String) : this(p.id, status, p.creator, p.platform, p.type, p.date, p.link, p.desc)

    fun matches(p: Post) = id == p.id && creator == p.creator && link == p.link && desc == p.desc
}

@Serializable
data class SetPostTagsRequest(val code: String, val action: String, val source: String, val changes: List<PostTag>)

@Serializable
data class SetPostTagsResponse(
    val ok: Boolean = false,
    val error: String? = null,
    val updated: Int = 0,
    val months: List<String> = emptyList(),
    val failed: List<IdeaFailure> = emptyList(),
)

/* ---- GitHub Releases (in-app updater) ---- */

@Serializable
data class GhAsset(
    val name: String = "",
    @SerialName("browser_download_url") val url: String = "",
    val size: Long = 0,
)

@Serializable
data class GhRelease(
    @SerialName("tag_name") val tag: String = "",
    val name: String? = null,
    val body: String? = null,
    val assets: List<GhAsset> = emptyList(),
)

object Creators {
    const val DEDY = "DEDY"
    const val ANYA = "ANYA"
    val all = listOf(DEDY, ANYA)
}

object Platforms {
    val own = listOf("YT", "IG", "TT")
}
