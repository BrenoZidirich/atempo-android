package com.atempo.assistant.net

import android.content.Context
import android.util.Log
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Cliente HTTP para o servidor ATEMPO v2.
 */
class AtempoClient private constructor(ctx: Context) {

    private val prefs = ctx.getSharedPreferences("atempo", Context.MODE_PRIVATE)
    val salonId: String = prefs.getString("salon_id", null)
        ?: java.util.UUID.randomUUID().toString().also {
            prefs.edit().putString("salon_id", it).apply()
        }

    private val baseUrl: String = prefs.getString("base_url", DEFAULT_BASE_URL) ?: DEFAULT_BASE_URL

    private val http = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        // Connection pool: reutiliza ligações TCP (mais rápido)
        .connectionPool(okhttp3.ConnectionPool(5, 5, TimeUnit.MINUTES))
        // Retry automático em falhas de rede
        .retryOnConnectionFailure(true)
        .addInterceptor { chain ->
            val req = chain.request().newBuilder()
                .header("ngrok-skip-browser-warning", "true")
                .header("User-Agent", "ATEMPO-Android/2.1")
                .header("Connection", "keep-alive")
                .build()
            chain.proceed(req)
        }
        .build()

    // ── Resposta enriquecida ──────────────────────────
    data class IncomingResult(
        val reply: String?,
        val pending: Boolean,
        val sentiment: String?,
        val escalate: Boolean,
    )

    fun sendIncomingMessage(
        contactName: String,
        text: String,
        onResult: (IncomingResult) -> Unit
    ) {
        val body = JSONObject().apply {
            put("salonId", salonId)
            put("contactName", contactName)
            put("text", text)
            put("timestamp", System.currentTimeMillis())
        }.toString().toRequestBody(JSON)

        val req = Request.Builder()
            .url("$baseUrl/v1/messages/incoming")
            .post(body)
            .build()

        http.newCall(req).enqueue(object : Callback {
            override fun onFailure(call: Call, e: java.io.IOException) {
                Log.e(TAG, "send failed: ${e.message}")
                onResult(IncomingResult(null, false, null, false))
            }
            override fun onResponse(call: Call, response: Response) {
                response.use {
                    val txt = it.body?.string().orEmpty()
                    if (!it.isSuccessful) {
                        Log.w(TAG, "server ${it.code}: $txt")
                        onResult(IncomingResult(null, false, null, false))
                        return
                    }
                    try {
                        val j = JSONObject(txt)
                        onResult(
                            IncomingResult(
                                reply = j.optString("reply").takeIf { s -> s.isNotBlank() && s != "null" },
                                pending = j.optBoolean("pending", false),
                                sentiment = j.optString("sentiment").takeIf { s -> s.isNotBlank() },
                                escalate = j.optBoolean("escalate", false),
                            )
                        )
                    } catch (t: Throwable) {
                        Log.e(TAG, "parse failed: $txt", t)
                        onResult(IncomingResult(null, false, null, false))
                    }
                }
            }
        })
    }

    fun heartbeat() {
        val req = Request.Builder()
            .url("$baseUrl/v1/salons/$salonId/heartbeat")
            .post("".toRequestBody(JSON))
            .build()
        http.newCall(req).enqueue(object : Callback {
            override fun onFailure(call: Call, e: java.io.IOException) {}
            override fun onResponse(call: Call, response: Response) { response.close() }
        })
    }

    // ── Config ────────────────────────────────────────
    fun getConfig(onResult: (JSONObject?) -> Unit) {
        val req = Request.Builder()
            .url("$baseUrl/v1/salons/$salonId/config")
            .get()
            .build()
        http.newCall(req).enqueue(object : Callback {
            override fun onFailure(call: Call, e: java.io.IOException) { onResult(null) }
            override fun onResponse(call: Call, response: Response) {
                response.use {
                    val txt = it.body?.string().orEmpty()
                    onResult(if (it.isSuccessful) try { JSONObject(txt) } catch (_: Throwable) { null } else null)
                }
            }
        })
    }

    fun putConfig(config: JSONObject, onResult: (Boolean) -> Unit) {
        val body = JSONObject().put("config", config)
            .toString().toRequestBody(JSON)
        val req = Request.Builder()
            .url("$baseUrl/v1/salons/$salonId/config")
            .put(body)
            .build()
        http.newCall(req).enqueue(object : Callback {
            override fun onFailure(call: Call, e: java.io.IOException) { onResult(false) }
            override fun onResponse(call: Call, response: Response) {
                response.use { onResult(it.isSuccessful) }
            }
        })
    }

    // ── Briefing ──────────────────────────────────────
    fun getBriefing(onResult: (JSONObject?) -> Unit) {
        val req = Request.Builder()
            .url("$baseUrl/v1/salons/$salonId/briefing")
            .get()
            .build()
        http.newCall(req).enqueue(object : Callback {
            override fun onFailure(call: Call, e: java.io.IOException) { onResult(null) }
            override fun onResponse(call: Call, response: Response) {
                response.use {
                    val txt = it.body?.string().orEmpty()
                    onResult(if (it.isSuccessful) try { JSONObject(txt) } catch (_: Throwable) { null } else null)
                }
            }
        })
    }

    // ── Conversations ─────────────────────────────────
    fun listConversations(onResult: (JSONArray?) -> Unit) {
        val req = Request.Builder()
            .url("$baseUrl/v1/salons/$salonId/conversations")
            .get()
            .build()
        http.newCall(req).enqueue(object : Callback {
            override fun onFailure(call: Call, e: java.io.IOException) { onResult(null) }
            override fun onResponse(call: Call, response: Response) {
                response.use {
                    val txt = it.body?.string().orEmpty()
                    onResult(
                        if (it.isSuccessful)
                            try { JSONObject(txt).optJSONArray("conversations") } catch (_: Throwable) { null }
                        else null
                    )
                }
            }
        })
    }

    // ── Pending approvals ─────────────────────────────
    fun listPending(onResult: (JSONArray?) -> Unit) {
        val req = Request.Builder()
            .url("$baseUrl/v1/salons/$salonId/pending")
            .get()
            .build()
        http.newCall(req).enqueue(object : Callback {
            override fun onFailure(call: Call, e: java.io.IOException) { onResult(null) }
            override fun onResponse(call: Call, response: Response) {
                response.use {
                    val txt = it.body?.string().orEmpty()
                    onResult(
                        if (it.isSuccessful)
                            try { JSONObject(txt).optJSONArray("pending") } catch (_: Throwable) { null }
                        else null
                    )
                }
            }
        })
    }

    fun approve(pendingId: String, approved: Boolean, editedText: String?, onResult: (Boolean) -> Unit) {
        val body = JSONObject().apply {
            put("pendingId", pendingId)
            put("approved", approved)
            if (editedText != null) put("editedText", editedText)
        }.toString().toRequestBody(JSON)
        val req = Request.Builder()
            .url("$baseUrl/v1/salons/$salonId/approve")
            .post(body)
            .build()
        http.newCall(req).enqueue(object : Callback {
            override fun onFailure(call: Call, e: java.io.IOException) { onResult(false) }
            override fun onResponse(call: Call, response: Response) {
                response.use { onResult(it.isSuccessful) }
            }
        })
    }

    companion object {
        private const val TAG = "ATEMPO/Client"
        private const val DEFAULT_BASE_URL = "https://atempo-pc0w.onrender.com"
        private val JSON = "application/json; charset=utf-8".toMediaType()

        @Volatile private var INSTANCE: AtempoClient? = null
        fun get(ctx: Context): AtempoClient =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: AtempoClient(ctx.applicationContext).also { INSTANCE = it }
            }
    }
}
