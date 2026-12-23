package com.packo.app

import org.json.JSONArray
import org.json.JSONObject

data class Tokens(val access: String, val refresh: String)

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

    var renew: (suspend (String) -> String?)?
        get() = client.renew
        set(value) { client.renew = value }

    suspend fun send(method: String, path: String, token: String? = null, body: JSONObject? = null): String =
        client.request(method, path, token, body)

    suspend fun login(studentNumber: String, password: String): Tokens =
        tokens("/auth/login", JSONObject().put("studentNumber", studentNumber).put("password", password))

    suspend fun tokens(path: String, body: JSONObject): Tokens {
        val result = JSONObject(client.request("POST", path, body = body))
        return Tokens(result.getString("accessToken"), result.getString("refreshToken"))
    }

    /** Kayıt veya parola kodu ister; geliştirme modunda kod yanıtta gelir. */
    suspend fun requestCode(path: String, body: JSONObject): String? {
        val result = JSONObject(client.request("POST", path, body = body))
        return if (result.isNull("devCode")) null else result.getString("devCode")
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
