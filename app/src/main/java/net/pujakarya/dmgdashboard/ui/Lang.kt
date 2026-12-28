package net.pujakarya.dmgdashboard.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import net.pujakarya.dmgdashboard.data.Bi
import java.text.NumberFormat
import java.time.LocalDate
import java.time.OffsetDateTime
import java.util.Locale
import kotlin.math.abs

enum class Lang { ID, EN }

val LocalLang = staticCompositionLocalOf { Lang.ID }

/** Inline bilingual string: tr("Ringkasan", "Summary"). Switches instantly with the ID|EN toggle. */
@Composable
@ReadOnlyComposable
fun tr(id: String, en: String): String = if (LocalLang.current == Lang.EN) en else id

fun Bi?.text(lang: Lang): String? {
    if (this == null) return null
    val v = if (lang == Lang.EN) en.ifBlank { id } else id.ifBlank { en }
    return v.ifBlank { null }?.let { TextNumbers.format(it, lang) }
}

/**
 * Makes numbers inside AI/sheet text readable: 18740500 -> 18.740.500 (ID) / 18,740,500 (EN),
 * 2.26% -> 2,26% (ID). Years (1900-2100), links, handles and model names like "S25" are left alone.
 */
object TextNumbers {
    private val ID = Locale("in", "ID")
    private val plainInt = Regex("""(?<![\p{L}\d.,/@#_-])(\d{4,})(?:([.,])(\d+))?(?![\p{L}\d/_-])""")
    private val pctDecimal = Regex("""(?<![\d.,])(\d+)[.,](\d{1,2})(\s?%)""")
    private val groupedComma = Regex("""(?<![\d.,])\d{1,3}(?:,\d{3})+(?![\d,]|\.\d)""")
    private val groupedDot = Regex("""(?<![\d.,])\d{1,3}(?:\.\d{3})+(?![\d.]|,\d)""")

    fun format(text: String, lang: Lang): String =
        text.split(Regex("(?<=\\s)|(?=\\s)")).joinToString("") { token ->
            if (token.contains("http", ignoreCase = true) || token.contains("www.")) token else formatToken(token, lang)
        }

    private fun formatToken(t: String, lang: Lang): String {
        val dec = if (lang == Lang.EN) "." else ","
        // Thousands written in the other language's style (18,740,500 in Indonesian text, 18.740.500 in English text).
        var out = if (lang == Lang.EN) groupedDot.replace(t) { it.value.replace('.', ',') } else groupedComma.replace(t) { it.value.replace(',', '.') }
        out = pctDecimal.replace(out) { m -> m.groupValues[1] + dec + m.groupValues[2] + m.groupValues[3] }
        out = plainInt.replace(out) { m ->
            val digits = m.groupValues[1]
            val n = digits.toLongOrNull() ?: return@replace m.value
            if (digits.length == 4 && n in 1900..2100) return@replace m.value
            val grouped = NumberFormat.getIntegerInstance(if (lang == Lang.EN) Locale.US else ID).format(n)
            val frac = m.groupValues[3]
            if (frac.isNotEmpty() && frac.length <= 2) grouped + dec + frac else if (frac.isNotEmpty()) m.value else grouped
        }
        return out
    }
}

object Fmt {
    private val ID = Locale("in", "ID")
    private val monthsId = listOf("Jan", "Feb", "Mar", "Apr", "Mei", "Jun", "Jul", "Agu", "Sep", "Okt", "Nov", "Des")
    private val monthsEn = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
    private val monthsIdLong = listOf("Januari", "Februari", "Maret", "April", "Mei", "Juni", "Juli", "Agustus", "September", "Oktober", "November", "Desember")
    private val monthsEnLong = listOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December")
    private val daysId = listOf("Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min")
    private val daysEn = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

    private fun locale(lang: Lang) = if (lang == Lang.EN) Locale.US else ID

    /** Full number with thousands separators, or "-" when the metric is unavailable. */
    fun num(v: Double?, lang: Lang): String {
        if (v == null) return "-"
        return NumberFormat.getIntegerInstance(locale(lang)).format(Math.round(v))
    }

    /** Compact: 18,7 jt / 18.7M, 1,2 rb / 1.2K. */
    fun compact(v: Double?, lang: Lang): String {
        if (v == null) return "-"
        val a = abs(v)
        val (div, suf) = when {
            a >= 1_000_000_000 -> 1_000_000_000.0 to (if (lang == Lang.EN) "B" else " M")
            a >= 1_000_000 -> 1_000_000.0 to (if (lang == Lang.EN) "M" else " jt")
            a >= 10_000 -> 1_000.0 to (if (lang == Lang.EN) "K" else " rb")
            else -> return num(v, lang)
        }
        val nf = NumberFormat.getNumberInstance(locale(lang)).apply { maximumFractionDigits = 1; minimumFractionDigits = 0 }
        return nf.format(v / div) + suf
    }

    fun pct(v: Double?, lang: Lang): String {
        if (v == null) return "-"
        val nf = NumberFormat.getNumberInstance(locale(lang)).apply { maximumFractionDigits = 2; minimumFractionDigits = 2 }
        return nf.format(v) + "%"
    }

    /** Share of a target with at most one decimal: 99,8% / 99.8%. */
    fun share(v: Double, lang: Lang): String =
        NumberFormat.getNumberInstance(locale(lang)).apply { maximumFractionDigits = 1; minimumFractionDigits = 0 }.format(v) + "%"

    fun signedPts(v: Double, lang: Lang): String {
        val nf = NumberFormat.getNumberInstance(locale(lang)).apply { maximumFractionDigits = 2; minimumFractionDigits = 2 }
        return (if (v >= 0) "+" else "−") + nf.format(abs(v))
    }

    fun signedNum(v: Double, lang: Lang): String = (if (v >= 0) "+" else "−") + compact(abs(v), lang)

    fun date(iso: String?, lang: Lang): String {
        if (iso.isNullOrBlank()) return "-"
        return runCatching {
            val d = LocalDate.parse(iso.take(10))
            "${d.dayOfMonth} ${(if (lang == Lang.EN) monthsEn else monthsId)[d.monthValue - 1]} ${d.year}"
        }.getOrDefault(iso)
    }

    /** "Jum, 11 Des 2026 • 17:00 WIB" */
    fun dateTime(iso: String?, lang: Lang): String {
        if (iso.isNullOrBlank()) return "-"
        return runCatching {
            val t = OffsetDateTime.parse(iso)
            val day = (if (lang == Lang.EN) daysEn else daysId)[t.dayOfWeek.value - 1]
            val mon = (if (lang == Lang.EN) monthsEn else monthsId)[t.monthValue - 1]
            "%s, %d %s %d • %02d:%02d WIB".format(day, t.dayOfMonth, mon, t.year, t.hour, t.minute)
        }.getOrDefault(iso)
    }

    /** "202611" -> "November 2026" / "Nov 2026" */
    fun ym(ym: String?, lang: Lang, short: Boolean = false): String {
        if (ym == null || ym.length != 6) return "-"
        val m = ym.substring(4, 6).toIntOrNull()?.minus(1) ?: return ym
        if (m !in 0..11) return ym
        val names = when {
            short && lang == Lang.EN -> monthsEn
            short -> monthsId
            lang == Lang.EN -> monthsEnLong
            else -> monthsIdLong
        }
        return names[m] + " " + ym.substring(0, 4)
    }

    fun platform(p: String?): String = when (p) {
        "YT" -> "YouTube"
        "IG" -> "Instagram"
        "TT" -> "TikTok"
        "PARTNER" -> "Partner"
        else -> p ?: "-"
    }

    fun type(t: String?, lang: Lang): String = when (t) {
        "SHORT_VIDEO" -> if (lang == Lang.EN) "Short Video" else "Video Pendek"
        "LONG_VIDEO" -> if (lang == Lang.EN) "Long Video" else "Video Panjang"
        "CAROUSEL" -> "Carousel"
        "STORY" -> "Story"
        "LIVE" -> if (lang == Lang.EN) "Live Session" else "Siaran Live"
        "PHOTO" -> if (lang == Lang.EN) "Photo" else "Foto"
        else -> if (lang == Lang.EN) "Other" else "Lainnya"
    }

    fun creator(key: String?): String = when (key) {
        "DEDY" -> "Dedy Irvan"
        "ANYA" -> "Anya (MalaikaGallery)"
        else -> key ?: "-"
    }

    fun creatorShort(key: String?): String = when (key) {
        "DEDY" -> "Dedy"
        "ANYA" -> "Anya"
        else -> key ?: "-"
    }

    fun ideaStatus(s: String?, lang: Lang): String = when (s) {
        "PUBLISHED" -> if (lang == Lang.EN) "Published" else "Sudah Dipublikasi"
        "ADAPTED" -> if (lang == Lang.EN) "Adapted" else "Disesuaikan"
        "REJECTED" -> if (lang == Lang.EN) "Rejected" else "Ditolak"
        else -> if (lang == Lang.EN) "Pending" else "Belum Dieksekusi"
    }

    fun trigger(t: String?, lang: Lang): String = when (t) {
        "AUTO" -> if (lang == Lang.EN) "Auto (Fri 17:00 WIB)" else "Otomatis (Jum 17:00 WIB)"
        "MANUAL" -> "Manual"
        "SETUP" -> if (lang == Lang.EN) "Initial setup" else "Setup awal"
        "CLIENT" -> if (lang == Lang.EN) "Client decisions" else "Keputusan klien"
        "TAGS" -> if (lang == Lang.EN) "Organic/Paid tags" else "Tanda Organik/Paid"
        "IDEAS" -> if (lang == Lang.EN) "Idea status edit" else "Edit status ide"
        else -> t ?: "-"
    }

    fun runStatus(s: String?, lang: Lang): String = when (s) {
        "SUCCESS" -> if (lang == Lang.EN) "Success" else "Berhasil"
        "PARTIAL" -> if (lang == Lang.EN) "Partial" else "Sebagian"
        "FAILED" -> if (lang == Lang.EN) "Failed" else "Gagal"
        else -> s ?: "-"
    }

    val typeOrder = listOf("LONG_VIDEO", "SHORT_VIDEO", "CAROUSEL", "PHOTO", "LIVE", "STORY", "OTHER")
}
