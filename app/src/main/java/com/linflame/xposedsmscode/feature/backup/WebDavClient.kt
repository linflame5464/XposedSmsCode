package com.linflame.xposedsmscode.feature.backup

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

/**
 * Minimal WebDAV client for the single XposedSmsCode data file.
 * OkHttp is used because HttpURLConnection rejects the MKCOL method.
 */
class WebDavClient(
    baseUrl: String,
    private val userName: String,
    private val password: String,
) {
    private val base = baseUrl.trim().trimEnd('/')
    private val folderUrls = listOf("$base/XposedSmsCode/", "$base/XposedSmsCode")
    private val folderFileUrl = "$base/XposedSmsCode/xposedsmscode-all.json"
    private val rootFileUrl = "$base/xposedsmscode-all.json"
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    fun download(): ByteArray? {
        downloadFile(folderFileUrl)?.let { return it }
        return downloadFile(rootFileUrl)
    }

    private fun downloadFile(url: String): ByteArray? {
        val request = baseRequest(url).get().build()
        client.newCall(request).execute().use { response ->
            val code = response.code
            if (code == 404) return null
            if (code !in 200..299) {
                throw IllegalStateException(
                    "WebDAV HTTP $code: ${response.body?.string().orEmpty().take(300)}"
                )
            }
            // Only read the body on success; consuming it for the error text above
            // would close the stream and make bytes() fail with "closed".
            return response.body?.bytes()
        }
    }

    /**
     * 轻量连通性检查：优先 PROPFIND；只有服务器不支持（405/501）时才退回 HEAD，
     * 避免网络不可达时连续等两次超时。
     */
    fun checkConnection(): Boolean {
        fun exec(method: String, withBody: Boolean): Int? {
            return try {
                val builder = baseRequest("$base/")
                if (method == "PROPFIND") builder.header("Depth", "0")
                val body = if (withBody) ByteArray(0).toRequestBody(null) else null
                client.newCall(builder.method(method, body).build()).execute().use { it.code }
            } catch (t: Throwable) {
                null
            }
        }

        val propfind = exec("PROPFIND", true) ?: return false
        if (propfind in 200..399) return true
        if (propfind == 405 || propfind == 501) {
            val head = exec("HEAD", false) ?: return false
            return head in 200..399
        }
        return false
    }

    fun upload(content: ByteArray) {
        val fileUrl = if (ensureFolder()) folderFileUrl else rootFileUrl
        val body = content.toRequestBody(JSON)
        val request = baseRequest(fileUrl).put(body).build()
        client.newCall(request).execute().use { response ->
            if (response.code !in 200..299) {
                throw IllegalStateException(
                    "WebDAV HTTP ${response.code}: ${response.body?.string().orEmpty().take(300)}"
                )
            }
        }
    }

    private fun ensureFolder(): Boolean {
        for (folderUrl in folderUrls) {
            val request = baseRequest(folderUrl)
                .method("MKCOL", ByteArray(0).toRequestBody(null))
                .build()
            client.newCall(request).execute().use { response ->
                when (response.code) {
                    201, 405, 301 -> return true
                    409 -> Unit
                    else -> requireSuccess(response.code, response.body?.string().orEmpty())
                }
            }
        }
        // Some providers expose a writable root but reject MKCOL below it.
        return false
    }

    private fun baseRequest(url: String): Request.Builder {
        val builder = Request.Builder()
            .url(url)
            .header("User-Agent", "XposedSmsCode-WebDAV")
        if (userName.isNotEmpty() || password.isNotEmpty()) {
            builder.header("Authorization", okhttp3.Credentials.basic(userName, password))
        }
        return builder
    }

    private fun requireSuccess(code: Int, detail: String) {
        if (code in 200..299) return
        throw IllegalStateException(
            "WebDAV HTTP $code${if (detail.isBlank()) "" else ": ${detail.take(300)}"}"
        )
    }

    private companion object {
        val JSON = "application/json; charset=utf-8".toMediaType()
    }
}
