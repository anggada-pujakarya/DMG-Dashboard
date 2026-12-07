package net.pujakarya.dmgdashboard.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import net.pujakarya.dmgdashboard.BuildConfig
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

/** Thrown when the engine answers but the content is not what we expect. */
class EngineException(val code: String, message: String) : IOException(message)

val Http: OkHttpClient by lazy {
    OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()
}

/** Talks to the Apps Script web app. All requests are GET with the access code. */
class EngineClient(private val http: OkHttpClient = Http) {

    suspend fun fetchRaw(baseUrl: String, code: String, params: Map<String, String>): String =
        withContext(Dispatchers.IO) {
            val base = baseUrl.trim().toHttpUrlOrNull() ?: throw EngineException("BAD_URL", "Invalid engine URL")
            val url = base.newBuilder().apply {
                addQueryParameter("code", code.trim())
                params.forEach { (k, v) -> addQueryParameter(k, v) }
            }.build()
            val req = Request.Builder().url(url).header("Accept", "application/json").get().build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw EngineException("HTTP_${resp.code}", "HTTP ${resp.code}")
                val body = resp.body?.string().orEmpty()
                val trimmed = body.trimStart()
                if (!trimmed.startsWith("{")) throw EngineException("NOT_JSON", "Engine did not return JSON")
                body
            }
        }
}

/** JSON POST (used for writes). Apps Script answers with a redirect that OkHttp follows as GET. */
suspend fun EngineClient.postRaw(baseUrl: String, body: String, http: OkHttpClient = Http): String =
    withContext(Dispatchers.IO) {
        val url = baseUrl.trim().toHttpUrlOrNull() ?: throw EngineException("BAD_URL", "Invalid engine URL")
        val req = Request.Builder().url(url).post(body.toRequestBody("application/json".toMediaType())).build()
        http.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw EngineException("HTTP_${resp.code}", "HTTP ${resp.code}")
            val text = resp.body?.string().orEmpty()
            if (!text.trimStart().startsWith("{")) throw EngineException("NOT_JSON", "Engine did not return JSON")
            text
        }
    }

/** Tiny file cache so the app opens instantly and works offline with the last data. */
class DiskCache(context: Context) {
    private val dir = File(context.filesDir, "engine_cache").apply { mkdirs() }

    fun read(key: String): String? = runCatching { File(dir, "$key.json").takeIf { it.exists() }?.readText() }.getOrNull()

    fun write(key: String, value: String) {
        runCatching {
            val tmp = File(dir, "$key.json.tmp")
            tmp.writeText(value)
            tmp.renameTo(File(dir, "$key.json"))
        }
    }

    fun clear() {
        dir.listFiles()?.forEach { it.delete() }
    }
}

/** Simple persisted settings. */
class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("dmg_prefs", Context.MODE_PRIVATE)

    var engineUrl: String
        get() = sp.getString("engineUrl", null)?.takeIf { it.isNotBlank() } ?: BuildConfig.ENGINE_URL
        set(v) = sp.edit().putString("engineUrl", v.trim()).apply()

    var accessCode: String
        get() = sp.getString("accessCode", "") ?: ""
        set(v) = sp.edit().putString("accessCode", v.trim().uppercase()).apply()

    var langEn: Boolean
        get() = sp.getBoolean("langEn", false)
        set(v) = sp.edit().putBoolean("langEn", v).apply()

    var lastUpdateCheck: Long
        get() = sp.getLong("lastUpdateCheck", 0L)
        set(v) = sp.edit().putLong("lastUpdateCheck", v).apply()
}
