package com.kargoroo.api.http

import io.ktor.server.application.ApplicationCall
import io.ktor.server.request.receiveText
import kotlinx.serialization.SerializationException
import java.util.UUID

/*
 * ÜYE 2 — Gelen verinin doğrulanması
 *
 * Kural: istemciden gelen hiçbir şeye güvenmeyiz. Yol parametresi, başlık ve gövde
 * işlemin en başında kontrol edilir; hatalıysa servise hiç gitmeden 400 döneriz.
 */

private val UUID_PATTERN =
    Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$")

/** Standart UUID biçimini ister. Değilse 400 INVALID_REQUEST. */
fun parseUuid(text: String?): UUID {
    if (text == null || !UUID_PATTERN.matches(text)) throw invalidRequest()
    return UUID.fromString(text)
}

/**
 * Talep ve teklif oluşturma gövdesi: {"carrierId": "<uuid>"}.
 * Fazladan alan, eksik alan veya bozuk JSON gelirse 400 döner.
 */
suspend fun readCarrierSelection(call: ApplicationCall): UUID {
    val selection = try {
        AppJson.decodeFromString<CarrierSelection>(call.receiveText())
    } catch (e: SerializationException) {
        throw invalidRequest()
    } catch (e: IllegalArgumentException) {
        throw invalidRequest()
    }
    return parseUuid(selection.carrierId)
}


suspend fun readPickupDetails(call: ApplicationCall): PickupDetailsDto {
    val details = try {
        AppJson.decodeFromString<PickupDetailsDto>(call.receiveText())
    } catch (e: SerializationException) {
        throw invalidRequest()
    } catch (e: IllegalArgumentException) {
        throw invalidRequest()
    }

    if (details.trackingCode.isBlank() ||
        details.trackingCode.length > 128 ||
        details.pickupCode.isBlank() ||
        details.pickupCode.length > 128 ||
        (details.notes?.length ?: 0) > 500
    ) throw invalidRequest()

    return details.copy(
        trackingCode = details.trackingCode.trim(),
        pickupCode = details.pickupCode.trim(),
        notes = details.notes?.trim()?.takeIf { it.isNotEmpty() }
    )
}
