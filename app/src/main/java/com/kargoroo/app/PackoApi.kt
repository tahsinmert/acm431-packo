package com.kargoroo.app

import org.json.JSONArray
import org.json.JSONObject

data class Carrier(
    val carrierId: String,
    val name: String
)

data class PickupStatus(
    val status: String,
    val matchId: String?
)

data class PickupMatch(
    val matchId: String,
    val status: String,
    val viewerRole: String
)

data class PickupDetails(
    val trackingCode: String,
    val pickupCode: String,
    val notes: String? = null
)

class PackoApi(
    baseUrl: String = BuildConfig.API_BASE_URL,
    onSessionExpired: (String) -> Unit = {}
) {

    private val client = ApiClient(baseUrl, onSessionExpired)

    private fun entryPath(offer: Boolean) =
        if (offer) "/v1/help-offers" else "/v1/pickup-requests"

    suspend fun login(
        studentNumber: String,
        password: String
    ): String {
        val body = JSONObject()
            .put("studentNumber", studentNumber)
            .put("password", password)

        val response = client.request("POST", "/dev/login", body = body)

        return JSONObject(response).getString("accessToken")
    }

    suspend fun carriers(token: String): List<Carrier> {
        val response = client.request("GET", "/v1/carriers", token)
        val array = JSONArray(response)

        return List(array.length()) { index ->
            val item = array.getJSONObject(index)

            Carrier(
                carrierId = item.getString("carrierId"),
                name = item.getString("name")
            )
        }
    }

    suspend fun createEntry(
        token: String,
        offer: Boolean,
        carrierId: String,
        idempotencyKey: String
    ): String {
        val path = entryPath(offer)

        val body = JSONObject()
            .put("carrierId", carrierId)

        val response = client.request(
            "POST",
            path,
            token,
            body,
            idempotencyKey
        )

        return JSONObject(response).getString(
            if (offer) "offerId" else "requestId"
        )
    }

    suspend fun activeEntries(
        token: String,
        offer: Boolean,
        carrierId: String
    ): List<String> {
        val path = entryPath(offer)

        val result = JSONArray(
            client.request("GET", "$path/active/$carrierId", token)
        )

        return List(result.length()) {
            result.getString(it)
        }
    }

    suspend fun getEntryStatus(
        token: String,
        offer: Boolean,
        entryId: String
    ): PickupStatus {
        val path = entryPath(offer)

        val result = JSONObject(
            client.request("GET", "$path/$entryId", token)
        )

        return PickupStatus(
            status = result.getString("status"),
            matchId = if (result.isNull("matchId")) null
                      else result.getString("matchId")
        )
    }

    suspend fun getMatch(
        token: String,
        matchId: String
    ): PickupMatch {
        val result = JSONObject(
            client.request("GET", "/v1/matches/$matchId", token)
        )

        return PickupMatch(
            matchId = result.getString("matchId"),
            status = result.getString("status"),
            viewerRole = result.getString("viewerRole")
        )
    }

    suspend fun savePickupDetails(
        token: String,
        matchId: String,
        details: PickupDetails
    ): PickupDetails {
        val body = JSONObject()
            .put("trackingCode", details.trackingCode)
            .put("pickupCode", details.pickupCode)
            .put("notes", details.notes ?: JSONObject.NULL)

        return parsePickupDetails(
            client.request("PUT", "/v1/matches/$matchId/pickup-details", token, body)
        )
    }

    suspend fun getPickupDetails(
        token: String,
        matchId: String
    ): PickupDetails? {
        return try {
            parsePickupDetails(
                client.request("GET", "/v1/matches/$matchId/pickup-details", token)
            )
        } catch (e: PackoApiException) {
            if (e.statusCode == 404) null else throw e
        }
    }

    private fun parsePickupDetails(response: String): PickupDetails {
        val result = JSONObject(response)
        return PickupDetails(
            trackingCode = result.getString("trackingCode"),
            pickupCode = result.getString("pickupCode"),
            notes = if (result.isNull("notes")) null
                    else result.getString("notes")
        )
    }
}
