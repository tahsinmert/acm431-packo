package com.packo.app

import org.json.JSONException
import org.json.JSONObject
import java.io.IOException

/*
 * ÜYE 1 — Uygulama tarafında hata yönetimi
 *
 * Sunucu hata olunca {"code": "...", "requestId": "..."} gönderiyor. Burada bunu
 * okuyup kullanıcıya anlaşılır bir cümleye çeviriyoruz. Üç durum ayrılıyor:
 *   1) Sunucu bir hata kodu döndü  -> koda göre mesaj
 *   2) Sunucuya hiç ulaşılamadı    -> bağlantı mesajı
 *   3) Sunucu çöktü (5xx)          -> sunucu mesajı + istek numarası
 */
class PackoApiException(
    val statusCode: Int,
    val code: String? = null,
    val requestId: String? = null
) : RuntimeException("API error: $statusCode ${code.orEmpty()}")

fun parseApiError(statusCode: Int, body: String?): PackoApiException {
    // Gövde boş ya da JSON değilse (örneğin aradaki bir proxy'nin HTML sayfası)
    // sadece durum koduyla devam ederiz.
    val json = try {
        body?.let { JSONObject(it) }
    } catch (e: JSONException) {
        null
    }

    return PackoApiException(
        statusCode,
        json?.optString("code")?.ifEmpty { null },
        json?.optString("requestId")?.ifEmpty { null }
    )
}

fun errorMessage(error: Throwable, fallback: String): String {
    if (error is IOException) {
        return "Can't reach the server. Check your internet connection."
    }
    if (error !is PackoApiException) return fallback

    if (error.statusCode >= 500) {
        val reference = error.requestId?.let { " (Ref: $it)" }.orEmpty()
        return "Server error. Please try again.$reference"
    }

    return when (error.code) {
        "CARRIER_UNAVAILABLE" -> "This delivery company is not available right now."
        "STUDENT_NOT_ELIGIBLE" -> "Your account is not allowed to do this."
        "IDEMPOTENCY_KEY_REUSED" -> "This request was already used. Please try again."
        "INVALID_REQUEST" -> "Some information is not valid. Please check and retry."
        "TOO_MANY_ATTEMPTS" -> "Too many attempts. Please wait 15 minutes."
        "ACCOUNT_EXISTS" -> "An account with this mail or student number already exists."
        "INVALID_CODE" -> "The code is wrong or expired. Please request a new one."
        "MAIL_UNAVAILABLE" -> "The server cannot send e-mail yet."
        "NO_CREDITS" -> "You have no request credits left."
        "ACCOUNT_SUSPENDED" -> "Your account is suspended."
        "COLLECTING_PAUSED" -> "Collecting is paused for your account."
        "CASE_EXISTS" -> "You have already sent this."
        "NOT_FOUND" -> "This record could not be found."
        else -> fallback
    }
}

// Girişte 401 "oturum doldu" değil, "bilgiler yanlış" demektir.
fun loginErrorMessage(error: Throwable): String =
    if (error is PackoApiException && error.statusCode == 401) {
        "Wrong student number or password."
    } else {
        errorMessage(error, "Login failed. Please try again.")
    }
