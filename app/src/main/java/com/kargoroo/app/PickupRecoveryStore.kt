package com.kargoroo.app

import android.content.Context
import org.json.JSONObject
import java.security.MessageDigest

internal data class SavedPickup(
    val offer: Boolean,
    val carrierId: String,
    val key: String,
    val entryId: String?,
    val createdAt: Long
)

internal class PickupRecoveryStore(
    private val context: Context
) {
    private val preferences by lazy {
        context.getSharedPreferences(
            "pickup_recovery",
            Context.MODE_PRIVATE
        )
    }

    private fun accountKey(studentNumber: String): String {
        return MessageDigest.getInstance("SHA-256")
            .digest(studentNumber.toByteArray(Charsets.UTF_8))
            .joinToString("") {
                "%02x".format(it.toInt() and 0xff)
            }
    }

    fun load(studentNumber: String): SavedPickup? {
        val raw = preferences.getString(
            accountKey(studentNumber), null
        ) ?: return null
        val json = JSONObject(raw)

        return SavedPickup(
            offer = json.getBoolean("offer"),
            carrierId = json.getString("carrierId"),
            key = json.getString("key"),
            entryId = if (json.isNull("entryId")) null
                      else json.getString("entryId"),
            createdAt = json.getLong("createdAt")
        )
    }

    fun save(studentNumber: String, pickup: SavedPickup): Boolean {
        val json = JSONObject()
            .put("offer", pickup.offer)
            .put("carrierId", pickup.carrierId)
            .put("key", pickup.key)
            .put("entryId", pickup.entryId ?: JSONObject.NULL)
            .put("createdAt", pickup.createdAt)

        return preferences.edit()
            .putString(accountKey(studentNumber), json.toString())
            .commit()
    }

    fun clear(studentNumber: String): Boolean {
        return preferences.edit()
            .remove(accountKey(studentNumber))
            .commit()
    }
}
