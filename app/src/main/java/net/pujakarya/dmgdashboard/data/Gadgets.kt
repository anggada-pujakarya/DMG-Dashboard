package net.pujakarya.dmgdashboard.data

import android.content.Context
import java.util.concurrent.ConcurrentHashMap
import kotlinx.serialization.Serializable

@Serializable
data class GadgetRule(val key: String, val id: String, val en: String, val match: List<String>, val ignore: List<String> = emptyList())

@Serializable
private data class GadgetFile(val categories: List<GadgetRule> = emptyList())

/** Finds the gadgets a post talks about. The rules are web/gadgets.json, so the app and the website always agree. */
object Gadgets {
    private class Compiled(val rule: GadgetRule) {
        val match = rule.match.map { Regex(it, RegexOption.IGNORE_CASE) }
        val ignore = rule.ignore.map { Regex(it, RegexOption.IGNORE_CASE) }
        fun matches(text: String): Boolean {
            val t = ignore.fold(text) { s, r -> r.replace(s, " ") }
            return match.any { it.containsMatchIn(t) }
        }
    }

    @Volatile
    private var compiled: List<Compiled> = emptyList()
    private val cache = ConcurrentHashMap<String, List<String>>() // description -> keys

    val rules: List<GadgetRule> get() = compiled.map { it.rule }

    fun load(context: Context) {
        if (compiled.isNotEmpty()) return
        runCatching {
            val json = context.assets.open("gadgets.json").bufferedReader().use { it.readText() }
            compiled = AppJson.decodeFromString(GadgetFile.serializer(), json).categories.map(::Compiled)
        }
    }

    fun of(p: Post): List<String> = cache.getOrPut(p.desc) { compiled.filter { it.matches(p.desc) }.map { it.rule.key } }

    fun rule(key: String): GadgetRule? = compiled.firstOrNull { it.rule.key == key }?.rule
}
