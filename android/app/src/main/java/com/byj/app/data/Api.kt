package com.byj.app.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

class ApiException(val code: Int, override val message: String) : Exception(message)

/** 本地会话：token + BaseURL，落在 SharedPreferences。 */
object Session {
    private const val PREF = "byj_session"
    private lateinit var sp: android.content.SharedPreferences

    var baseUrl: String = "http://13.14.52:0000"
    var token: String? = null
        private set

    /** 401 回调：由 UI 注册，用于把登录态切回登录页。 */
    var onUnauthorized: (() -> Unit)? = null

    fun init(ctx: Context) {
        sp = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        baseUrl = sp.getString("baseUrl", baseUrl) ?: baseUrl
        token = sp.getString("token", null)
    }

    fun saveToken(t: String?) {
        token = t
        sp.edit().putString("token", t).apply()
    }

    fun saveBaseUrl(url: String) {
        baseUrl = url.trim().trimEnd('/')
        sp.edit().putString("baseUrl", baseUrl).apply()
    }

    fun clear() {
        token = null
        sp.edit().remove("token").apply()
    }

    val loggedIn: Boolean get() = !token.isNullOrBlank()
}

/** HTTP 层：OkHttp + kotlinx JSON，无 Retrofit。 */
object Api {
    private val media = "application/json; charset=utf-8".toMediaType()
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    suspend fun envelope(
        method: String,
        path: String,
        query: Map<String, String?> = emptyMap(),
        body: JsonElement? = null
    ): JsonObject = withContext(Dispatchers.IO) {
        val url = buildUrl(path, query)
        val rb = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("User-Agent", "ByjNative/1.0 (Android)")
        Session.token?.let { rb.header("Authorization", "Bearer $it") }
        when (method.uppercase()) {
            "GET" -> rb.get()
            "DELETE" -> rb.delete()
            "POST" -> rb.post((body?.toString() ?: "{}").toRequestBody(media))
            "PUT" -> rb.put((body?.toString() ?: "{}").toRequestBody(media))
            else -> rb.method(method.uppercase(), null)
        }
        client.newCall(rb.build()).execute().use { resp ->
            val text = resp.body?.string().orEmpty()
            val el = runCatching { json.parseToJsonElement(text) }.getOrElse {
                throw ApiException(resp.code, "响应格式异常: " + text.take(160))
            }
            val obj = el as? JsonObject ?: throw ApiException(resp.code, "响应格式异常")
            val code = obj["code"]?.jsonPrimitive?.intOrNull ?: resp.code
            if (code != 200) {
                if (code == 401) {
                    Session.clear()
                    Session.onUnauthorized?.invoke()
                }
                throw ApiException(code, obj["msg"]?.jsonPrimitive?.contentOrNull ?: "请求失败($code)")
            }
            obj
        }
    }

    suspend fun data(
        method: String,
        path: String,
        query: Map<String, String?> = emptyMap(),
        body: JsonElement? = null
    ): JsonElement {
        val env = envelope(method, path, query, body)
        return env["data"] ?: JsonNull
    }

    suspend fun uploadFile(
        path: String,
        field: String,
        filename: String,
        mime: String,
        bytes: ByteArray,
    ): JsonElement = withContext(Dispatchers.IO) {
        val multipart = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart(field, filename, bytes.toRequestBody(mime.toMediaType()))
            .build()
        val rb = Request.Builder()
            .url(Session.baseUrl.trimEnd('/') + "/api" + path)
            .header("Accept", "application/json")
            .header("User-Agent", "ByjNative/1.2 (Android)")
            .post(multipart)
        Session.token?.let { rb.header("Authorization", "Bearer $it") }
        client.newCall(rb.build()).execute().use { resp ->
            val text = resp.body?.string().orEmpty()
            val el = runCatching { json.parseToJsonElement(text) }.getOrElse {
                throw ApiException(resp.code, "响应格式异常: " + text.take(160))
            }
            val obj = el as? JsonObject ?: throw ApiException(resp.code, "响应格式异常")
            val code = obj["code"]?.jsonPrimitive?.intOrNull ?: resp.code
            if (code != 200) {
                if (code == 401) {
                    Session.clear()
                    Session.onUnauthorized?.invoke()
                }
                throw ApiException(code, obj["msg"]?.jsonPrimitive?.contentOrNull ?: "上传失败($code)")
            }
            obj["data"] ?: JsonNull
        }
    }

    private fun buildUrl(path: String, query: Map<String, String?>): String {
        val q = query.entries
            .filter { !it.value.isNullOrEmpty() }
            .joinToString("&") { "${enc(it.key)}=${enc(it.value!!)}" }
        val base = Session.baseUrl.trimEnd('/') + "/api" + path
        return if (q.isEmpty()) base else "$base?$q"
    }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
}

// ------------------------------------------------------------------ JSON 工具

fun JsonElement?.obj(): JsonObject = this as? JsonObject ?: JsonObject(emptyMap<String, JsonElement>())
fun JsonElement?.arr(): List<JsonElement> = (this as? kotlinx.serialization.json.JsonArray)?.toList() ?: emptyList()
fun JsonObject.str(k: String): String? = (this[k] as? JsonPrimitive)?.contentOrNull
fun JsonObject.num(k: String): Double? = (this[k] as? JsonPrimitive)?.doubleOrNull
fun JsonObject.int(k: String): Int? = (this[k] as? JsonPrimitive)?.intOrNull
fun JsonObject.bool(k: String): Boolean? = (this[k] as? JsonPrimitive)?.booleanOrNull
fun JsonObject.list(k: String): List<JsonElement> = this[k].arr()
fun JsonObject.obj(k: String): JsonObject? = this[k] as? JsonObject

fun jsonOf(vararg pairs: Pair<String, JsonElement>): JsonObject =
    JsonObject(pairs.toMap())

fun strJson(s: String): JsonElement = JsonPrimitive(s)
