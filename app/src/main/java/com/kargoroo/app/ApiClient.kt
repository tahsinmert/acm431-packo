package com.kargoroo.app

import kotlinx.coroutines.Dispatchers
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

    suspend fun request(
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
            // Token ile 401 geldiyse oturum süresi dolmuştur. Token'sız 401 (giriş) farklı.
            if (status == 401 && token != null) {
                withContext(Dispatchers.Main.immediate) {
                    onSessionExpired(token)
                }
            }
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
