package com.atempo.assistant.ota

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.core.content.FileProvider
import com.atempo.assistant.BuildConfig
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/**
 * Sistema OTA — verifica, descarrega e instala novas versões do APK
 * sem depender do Google Play.
 *
 * Fluxo:
 *   1. checkForUpdates() consulta /v1/version no servidor
 *   2. Se versionCode > BuildConfig.VERSION_CODE → há update
 *   3. downloadAndInstall() faz download para cache interna
 *   4. Lança Intent.ACTION_VIEW com FileProvider → Android pede confirmação
 *      ao utilizador → APK é instalado
 *
 * Permissões necessárias:
 *   • REQUEST_INSTALL_PACKAGES (no Manifest)
 *   • Utilizador autoriza "Install unknown apps" para ATEMPO (uma vez)
 */
class UpdateManager(private val ctx: Context) {

    data class Manifest(
        val versionName: String,
        val versionCode: Int,
        val url: String,
        val changelog: String,
        val mandatory: Boolean,
    )

    private val http = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        // Para downloads de APK podemos demorar
        .build()

    private val baseUrl: String by lazy {
        val prefs = ctx.getSharedPreferences("atempo", Context.MODE_PRIVATE)
        prefs.getString("base_url", DEFAULT_BASE_URL) ?: DEFAULT_BASE_URL
    }

    fun currentVersionName(): String = BuildConfig.VERSION_NAME
    fun currentVersionCode(): Int = BuildConfig.VERSION_CODE

    /** Verifica servidor. Callback com Manifest se há update, null caso contrário. */
    fun checkForUpdates(onResult: (Manifest?) -> Unit) {
        val req = Request.Builder()
            .url("$baseUrl/v1/version")
            .get()
            .build()

        thread {
            try {
                http.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        onResult(null); return@thread
                    }
                    val j = JSONObject(resp.body!!.string())
                    val m = Manifest(
                        versionName = j.optString("versionName"),
                        versionCode = j.optInt("versionCode"),
                        url = j.optString("url"),
                        changelog = j.optString("changelog"),
                        mandatory = j.optBoolean("mandatory", false),
                    )
                    Log.i(TAG, "version check: current=${currentVersionCode()} server=${m.versionCode}")
                    if (m.versionCode > currentVersionCode()) {
                        onResult(m)
                    } else {
                        onResult(null)
                    }
                }
            } catch (t: Throwable) {
                Log.e(TAG, "version check failed", t)
                onResult(null)
            }
        }
    }

    /** Verifica se o utilizador autorizou instalar APKs fora do Play Store. */
    fun canInstallApks(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            ctx.packageManager.canRequestPackageInstalls()
        } else true
    }

    /** Abre as definições para o utilizador autorizar "Instalar apps desconhecidas". */
    fun openInstallPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${ctx.packageName}")
            )
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            ctx.startActivity(intent)
        }
    }

    /**
     * Descarrega o APK e lança o instalador do sistema.
     * onProgress: 0..100. onResult(true) quando o instalador é lançado.
     */
    fun downloadAndInstall(
        manifest: Manifest,
        onProgress: (Int) -> Unit,
        onResult: (Boolean, String?) -> Unit,
    ) {
        thread {
            try {
                val apkDir = File(ctx.cacheDir, "apk").apply { mkdirs() }
                // Limpa APKs antigos para não encher disco
                apkDir.listFiles()?.forEach { it.delete() }

                val apkFile = File(apkDir, "atempo-${manifest.versionCode}.apk")

                Log.i(TAG, "downloading ${manifest.url} → ${apkFile.absolutePath}")
                val req = Request.Builder().url(manifest.url).get().build()
                http.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        onResult(false, "Servidor respondeu ${resp.code}")
                        return@thread
                    }
                    val body = resp.body ?: run {
                        onResult(false, "Resposta vazia"); return@thread
                    }
                    val total = body.contentLength().takeIf { it > 0 } ?: -1L
                    val input = body.byteStream()
                    val output = apkFile.outputStream()
                    val buf = ByteArray(64 * 1024)
                    var read = 0L
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        output.write(buf, 0, n)
                        read += n
                        if (total > 0) {
                            val pct = ((read * 100) / total).toInt().coerceIn(0, 100)
                            onProgress(pct)
                        }
                    }
                    output.flush()
                    output.close()
                    input.close()
                }

                Log.i(TAG, "download done (${apkFile.length()} bytes), launching install…")

                val uri = FileProvider.getUriForFile(
                    ctx, "${ctx.packageName}.fileprovider", apkFile
                )
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, "application/vnd.android.package-archive")
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION
                }
                ctx.startActivity(intent)
                onResult(true, null)
            } catch (t: Throwable) {
                Log.e(TAG, "download/install failed", t)
                onResult(false, t.message)
            }
        }
    }

    companion object {
        private const val TAG = "ATEMPO/OTA"
        private const val DEFAULT_BASE_URL = "https://atempo-pc0w.onrender.com"
    }
}
