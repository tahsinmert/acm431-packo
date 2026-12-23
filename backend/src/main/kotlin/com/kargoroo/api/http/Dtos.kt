package com.kargoroo.api.http

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/*
 * ÜYE 2 — İstek ve yanıt şekilleri
 *
 * Buradaki her sınıf, docs/openapi.yaml dosyasındaki bir şemanın karşılığıdır.
 * Alan adları sözleşmeyle birebir aynı olmak zorunda (requestId, carrierId ...);
 * Android ekibi bu adlara göre kod yazacak.
 *
 * UUID alanlarını String tuttuk ve gelen değerleri kendimiz doğruluyoruz
 * (bkz. Validation.kt). Çünkü Java'nın UUID.fromString fonksiyonu "1-1-1-1-1"
 * gibi bozuk yazımları da kabul ediyor, biz sadece standart biçimi istiyoruz.
 */

/** JSON ayarı. Bilmediği alan gelirse hata verir: sözleşmede additionalProperties=false. */
val AppJson = Json {
    ignoreUnknownKeys = false
    explicitNulls = true
}

@Serializable
data class ApiError(val code: String, val requestId: String)

@Serializable
data class CarrierDto(val carrierId: String, val name: String)

@Serializable
data class CarrierSelection(val carrierId: String)

@Serializable
data class PickupRequestCreated(val requestId: String)

@Serializable
data class HelpOfferCreated(val offerId: String)

// matchId açık kayıtta null olmalı. explicitNulls=true olduğu için JSON'da "matchId": null yazılır.
@Serializable
data class PickupRequestDto(
    val requestId: String,
    val carrierId: String,
    val status: String,
    val matchId: String?,
)

@Serializable
data class HelpOfferDto(
    val offerId: String,
    val carrierId: String,
    val status: String,
    val matchId: String?,
)

@Serializable
data class MatchDto(
    val matchId: String,
    val carrierId: String,
    val status: String,
    val viewerRole: String,
)

// Geliştirme girişi (security/DevLoginRoute.kt) için
@Serializable
data class LoginRequest(val studentNumber: String, val password: String)

@Serializable
data class LoginResponse(val accessToken: String, val tokenType: String, val expiresInSeconds: Long)


@Serializable
data class PickupDetailsDto(
    val trackingCode: String,
    val pickupCode: String,
    val notes: String? = null,
)
