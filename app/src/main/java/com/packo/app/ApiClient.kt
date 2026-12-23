package com.packo.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/*
 * ÜYE 1 — API bağlantı altyapısı
 *
 * Sunucuya giden bütün istekler buradan geçer: adres, token, Idempotency-Key,
 * zaman aşımı ve hata kodları tek yerde. Hangi adrese ne gönderileceği ise
 * PackoApi.kt içinde.
 */
class ApiClient(
    baseUrl: String,
    private val onSessionExpired: (String) -> Unit = {}
) {
    private val baseUrl = baseUrl.trimEnd('/')

    /** 401 gelince yeni erişim token'ı almayı dener; alamazsa null döner. */
    var renew: (suspend (String) -> String?)? = null
    private val renewed = java.util.concurrent.ConcurrentHashMap<String, String>()
    private val renewing = Mutex()

    suspend fun request(
        method: String,
        path: String,
        token: String? = null,
        body: JSONObject? = null,
        idempotencyKey: String? = null
    ): String {
        // Ekranlar oturumun ilk token'ını tutar; güncel karşılığı burada bulunur.
        val used = token?.let { latest(it) }
        return try {
            once(method, path, used, body, idempotencyKey)
        } catch (e: PackoApiException) {
            if (e.statusCode != 401 || token == null || used == null) throw e
            val fresh = renewing.withLock {
                val current = latest(token)
                if (current != used) current
                else renew?.invoke(used)?.also { if (it != used) renewed[used] = it }
            }
            if (fresh == null) {
                withContext(Dispatchers.Main.immediate) { onSessionExpired(token) }
                throw e
            }
            once(method, path, fresh, body, idempotencyKey)
        }
    }

    private fun latest(token: String): String {
        var current = token
        while (true) current = renewed[current] ?: return current
    }

    private suspend fun once(
        method: String,
        path: String,
        token: String? = null,
        body: JSONObject? = null,
        idempotencyKey: String? = null
    ): String = withContext(Dispatchers.IO) {

        val connection = URL(baseUrl + path)
            .openConnection() as HttpURLConnection

        try {
            connection.requestMethod = method
            connection.instanceFollowRedirects = false
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            connection.setRequestProperty("Accept", "application/json")

            token?.let {
                connection.setRequestProperty("Authorization", "Bearer $it")
            }
            idempotencyKey?.let {
                connection.setRequestProperty("Idempotency-Key", it)
            }
            body?.let {
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json")
                connection.outputStream.use { stream ->
                    stream.write(it.toString().toByteArray())
                }
            }

            val status = connection.responseCode
            if (status !in 200..299) {
                throw parseApiError(
                    status,
                    connection.errorStream?.bufferedReader()?.use { it.readText() }
                )
            }

            connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    private companion object {
        const val TIMEOUT_MS = 8000
    }
}
