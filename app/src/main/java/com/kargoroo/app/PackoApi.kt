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

    private suspend fun request(
        method: String,
        path: String,
        token: String? = null,
        body: JSONObject? = null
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
