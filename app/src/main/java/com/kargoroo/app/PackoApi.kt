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

class PackoApi {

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

            if (connection.responseCode !in 200..299) {
                error("API error: ${connection.responseCode}")
            }

            connection.inputStream.bufferedReader().use {
                it.readText()
            }

        } finally {
            connection.disconnect()
        }
    }
}
