package com.packo.api.service

import com.packo.api.db.Database
import com.packo.api.db.select
import com.packo.api.db.update
import com.packo.api.http.*
import java.util.UUID

/* SAHİPSİZ KISIMLAR (Üye 1): profil, ayarlar, ana ekrandaki kayıtlar ve kargo geçmişi. */
class ProfileService(private val db: Database) {

    fun profile(id: UUID): Profile = db.tx { c ->
        c.select("SELECT * FROM students WHERE id = ?", id) {
            Profile(
                it.getString("student_number"), it.getString("university_email"),
                it.getString("first_name"), it.getString("last_name"),
                it.getString("phone"), it.getString("dorm"), it.getBoolean("notifications_enabled"),
            )
        }.firstOrNull() ?: throw notFound()
    }

    /** Gönderilmeyen alan değişmez. */
    fun update(id: UUID, u: ProfileUpdate): Profile {
        val phone = u.phone?.let { text(it, 20) }
        if (phone != null && !phone.matches(Regex("\\+?[0-9 ]{7,20}"))) throw invalidRequest()
        val dorm = u.dorm?.let { text(it, 80) }
        db.tx { c ->
            c.update(
                "UPDATE students SET phone = COALESCE(?, phone), dorm = COALESCE(?, dorm), " +
                    "notifications_enabled = COALESCE(?::boolean, notifications_enabled), updated_at = now() WHERE id = ?",
                phone, dorm, u.notificationsEnabled, id,
            )
        }
        return profile(id)
    }

    fun activeEntries(id: UUID): List<ActiveEntry> = db.tx { c ->
        c.select(
            """
            SELECT e.id, e.kind, e.status, e.carrier_id, k.name, m.id AS match_id, e.created_at
            FROM (
                SELECT id, 'REQUEST' AS kind, status, carrier_id, created_at FROM pickup_requests WHERE student_id = ?
                UNION ALL
                SELECT id, 'OFFER', status, carrier_id, created_at FROM help_offers WHERE student_id = ?
            ) e
            JOIN carriers k ON k.id = e.carrier_id
            LEFT JOIN matches m ON (e.kind = 'REQUEST' AND m.request_id = e.id) OR (e.kind = 'OFFER' AND m.offer_id = e.id)
            WHERE e.status = 'OPEN' OR (e.status = 'MATCHED' AND m.status IN ('MATCHED', 'COLLECTED'))
            ORDER BY e.created_at DESC
            """.trimIndent(),
            id, id,
        ) {
            ActiveEntry(
                it.getString("id"), it.getString("kind"), it.getString("status"),
                it.getString("carrier_id"), it.getString("name"), it.getString("match_id"), it.iso("created_at")!!,
            )
        }
    }

    fun history(id: UUID): List<HistoryItem> = db.tx { c ->
        c.select(
            """
            SELECT m.id, m.status, m.requester_id, m.updated_at, k.name AS carrier,
                   s.first_name, s.last_name, s.university_email
            FROM matches m
            JOIN carriers k ON k.id = m.carrier_id
            JOIN students s ON s.id = CASE WHEN m.requester_id = ? THEN m.helper_id ELSE m.requester_id END
            WHERE m.requester_id = ? OR m.helper_id = ?
            ORDER BY m.updated_at DESC
            LIMIT 100
            """.trimIndent(),
            id, id, id,
        ) {
            val status = it.getString("status")
            // İptal edilen eşleşmede iletişim bilgisi artık paylaşılmaz.
            val shared = status != "CANCELLED"
            HistoryItem(
                matchId = it.getString("id"),
                carrier = it.getString("carrier"),
                status = status,
                role = if (it.getObject("requester_id") == id) "REQUESTER" else "HELPER",
                partnerName = "${it.getString("first_name")} ${it.getString("last_name")}",
                partnerEmail = if (shared) it.getString("university_email") else null,
                updatedAt = it.iso("updated_at")!!,
            )
        }
    }
}
