package net.pujakarya.dmgdashboard.data

import android.content.Context
import java.time.YearMonth
import kotlinx.serialization.Serializable

@Serializable
data class Goal(val kind: String, val creator: String? = null, val platform: String? = null, val platforms: List<String> = emptyList(), val target: Double)

@Serializable
data class GoalPeriod(val from: String, val to: String, val id: String, val en: String, val goals: List<Goal> = emptyList())

@Serializable
private data class GoalFile(val periods: List<GoalPeriod> = emptyList())

/** Targets shown on Home. They are web/goals.json, so the app and the website always agree. */
object Goals {
    @Volatile
    private var periods: List<GoalPeriod> = emptyList()

    fun load(context: Context) {
        if (periods.isNotEmpty()) return
        runCatching {
            val json = context.assets.open("goals.json").bufferedReader().use { it.readText() }
            periods = AppJson.decodeFromString(GoalFile.serializer(), json).periods
        }
    }

    fun forMonth(ym: String): GoalPeriod? = periods.firstOrNull { ym >= it.from && ym <= it.to }
}

private fun yearMonth(ym: String) = YearMonth.of(ym.take(4).toInt(), ym.drop(4).toInt())

fun previousYm(ym: String): String = yearMonth(ym).minusMonths(1).let { "%04d%02d".format(java.util.Locale.US, it.year, it.monthValue) }

val MonthData.calendarDays: Int get() = yearMonth(ym).lengthOfMonth()

/** Days the numbers cover: up to the last measured post while the month is running, else the whole month. Same rule as daysCovered in web/app.js. */
val MonthData.daysCovered: Int
    get() {
        val running = generatedAt.orEmpty().take(7).replace("-", "") == ym
        if (!running) return calendarDays
        return posts.filter { it.views != null && it.type != "STORY" }.mapNotNull { it.date }.maxOrNull()?.drop(8)?.take(2)?.toIntOrNull() ?: 0
    }

/** Organic results spread over the days covered, so a running month can be compared with a full one. */
data class Pace(val viewsPerDay: Double?, val viewsPerPost: Double?, val engagementPerDay: Double?, val er: Double?)

fun MonthData.pace(creator: String): Pace? {
    val o = creator(creator)?.metrics?.total?.organic ?: return null
    val days = daysCovered.takeIf { it > 0 } ?: return null
    return Pace(o.views?.div(days), if (o.measured > 0) o.views?.div(o.measured) else null, o.engagements?.div(days), o.overallEr)
}
