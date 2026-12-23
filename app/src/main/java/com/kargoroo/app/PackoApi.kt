package com.kargoroo.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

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
    private val onSessionExpired: (String) -> Unit = {}
) {

    private val baseUrl = "http://10.0.2.2:8080"

    suspend fun login(
        studentNumber: String,
        password: String
    ): String {
        val body = JSONObject()
            .put("studentNumber", studentNumber)
            .put("password", password)

        val response = request("POST", "/dev/login", body = body)

        return JSONObject(response).getString("accessToken")
    }

    suspend fun carriers(token: String): List<Carrier> {
        val response = request("GET", "/v1/carriers", token)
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
        val path = if (offer) "/v1/help-offers"
                   else "/v1/pickup-requests"

        val body = JSONObject()
            .put("carrierId", carrierId)

        val response = request(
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
        val path = if (offer) "/v1/help-offers"
                   else "/v1/pickup-requests"

        val result = JSONArray(
            request("GET", "$path/active/$carrierId", token)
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
        val path = if (offer) "/v1/help-offers"
                   else "/v1/pickup-requests"

        val result = JSONObject(
            request("GET", "$path/$entryId", token)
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
            request("GET", "/v1/matches/$matchId", token)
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
            request("PUT", "/v1/matches/$matchId/pickup-details", token, body)
        )
    }

    suspend fun getPickupDetails(
        token: String,
        matchId: String
    ): PickupDetails? {
        return try {
            parsePickupDetails(
                request("GET", "/v1/matches/$matchId/pickup-details", token)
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

    private suspend fun request(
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
            connection.connectTimeout = 8000
            connection.readTimeout = 8000
            connection.setRequestProperty("Accept", "application/json")

            token?.let {
                connection.setRequestProperty(
                    "Authorization", "Bearer $it"
                )
            }

            idempotencyKey?.let {
                connection.setRequestProperty(
                    "Idempotency-Key", it
                )
            }

            body?.let {
                connection.doOutput = true
                connection.setRequestProperty(
                    "Content-Type", "application/json"
                )
                connection.outputStream.use { stream ->
                    stream.write(it.toString().toByteArray())
                }
            }

            val status = connection.responseCode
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

            connection.inputStream.bufferedReader().use {
                it.readText()
            }

        } finally {
            connection.disconnect()
        }
    }
}
