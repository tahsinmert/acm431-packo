package com.packo.api.service

import com.packo.api.config.AppConfig
import com.packo.api.db.Database
import com.packo.api.db.select
import com.packo.api.db.update
import com.packo.api.http.ApiException
import com.packo.api.http.CarrierDto
import com.packo.api.http.ErrorCodes
import com.packo.api.matching.MatchingEngine
import io.ktor.http.HttpStatusCode
import java.util.UUID

data class EntryView(val id: UUID, val carrierId: UUID, val status: String, val matchId: UUID?)
data class MatchView(val id: UUID, val carrierId: UUID, val status: String, val viewerRole: String)

/*
 * ÜYE 2 — Talep ve teklif iş mantığı
 *
 * Route katmanı sadece HTTP ile uğraşır (başlık, JSON, durum kodu). Asıl karar
 * verme burada. Bu ayrımı yaptık çünkü iş mantığını HTTP olmadan da test
 * edebiliyoruz (bkz. MatchingConcurrencyTest).
 *
 * create() tek bir veritabanı işlemi (transaction) içinde çalışır. Ya hepsi olur
 * ya hiçbiri: kayıt açıldı ama eşleşme yazılamadıysa her şey geri alınır.
 */
class EntryService(private val db: Database, private val config: AppConfig) {

    fun listEnabledCarriers(): List<CarrierDto> = db.tx { c ->
        c.select("SELECT id, name FROM carriers WHERE is_enabled ORDER BY name") { rs ->
            CarrierDto(rs.getObject("id", UUID::class.java).toString(), rs.getString("name"))
        }
    }

    /**
     * Talep veya teklif oluşturur ve mümkünse hemen eşleştirir.
     * Dönen değer: oluşan kaydın kimliği (ya da tekrar denemede ilk kaydın kimliği).
     */
    fun create(studentId: UUID, kind: EntryKind, carrierId: UUID, key: UUID): UUID = db.tx { c ->
        // 1) Firma var mı? Hiç yoksa idempotency tablosundaki yabancı anahtar patlardı,
        //    o yüzden en başta kontrol edip düzgün bir 400 döneriz.
        val carrierEnabled = c.select("SELECT is_enabled FROM carriers WHERE id = ?", carrierId) {
            it.getBoolean(1)
        }.firstOrNull() ?: throw ApiException(HttpStatusCode.BadRequest, ErrorCodes.CARRIER_UNAVAILABLE)

        // 2) Anahtarı ayır. Tekrar deneme ise ilk kaydın kimliğiyle hemen dön.
        val newId = UUID.randomUUID()
        val replay = IdempotencyStore.claim(c, studentId, kind, key, carrierId, newId, config.idempotencyHours)
        if (replay != null) return@tx replay

        // 3) Firma kapalıysa veya öğrenci uygun değilse reddet. Hata fırlayınca
        //    transaction geri alınır, yani idempotency satırı da silinir.
        if (!carrierEnabled) {
            throw ApiException(HttpStatusCode.BadRequest, ErrorCodes.CARRIER_UNAVAILABLE)
        }
        val eligible = c.select("SELECT is_eligible FROM students WHERE id = ?", studentId) {
            it.getBoolean(1)
        }.firstOrNull() ?: false
        if (!eligible) {
            throw ApiException(HttpStatusCode.Forbidden, ErrorCodes.STUDENT_NOT_ELIGIBLE)
        }

        // 4) Eşleşme motoru (Üye 3): önce firma kilidi, sonra kendi kaydımız, sonra eşleşme.
        AccountGuard.onCreate(c, studentId, kind)
        MatchingEngine.lockCarrier(c, carrierId)
        c.update(
            "INSERT INTO ${kind.table} (id, student_id, carrier_id, created_at) VALUES (?, ?, ?, clock_timestamp())",
            newId, studentId, carrierId,
        )
        MatchingEngine.matchIfPossible(c, kind, newId, studentId, carrierId)

        newId
    }

    /** Kaydı sadece sahibi okuyabilir. Yoksa veya başkasınınsa null (route 404 yapar). */
    fun listActiveEntries(
        studentId: UUID,
        kind: EntryKind,
        carrierId: UUID
    ): List<String> = db.tx { c ->
        c.select(
            """
            SELECT e.id
            FROM ${kind.table} e
            LEFT JOIN matches m
                ON m.${kind.matchColumn} = e.id
            WHERE e.student_id = ?
              AND e.carrier_id = ?
              AND (
                  e.status = 'OPEN'
                  OR (
                      e.status = 'MATCHED'
                      AND m.status IN ('MATCHED', 'COLLECTED')
                  )
              )
            ORDER BY e.created_at DESC, e.id DESC
            """.trimIndent(),
            studentId, carrierId
        ) { rs ->
            rs.getObject("id", UUID::class.java).toString()
        }
    }

    fun getEntry(studentId: UUID, kind: EntryKind, id: UUID): EntryView? = db.tx { c ->
        // matchId kayıt tablosunda tutulmuyor, matches tablosundan LEFT JOIN ile bulunuyor.
        // Eşleşme yoksa m.id boş (null) gelir.
        c.select(
            """
            SELECT e.id, e.carrier_id, e.status, m.id AS match_id
            FROM ${kind.table} e
            LEFT JOIN matches m ON m.${kind.matchColumn} = e.id
            WHERE e.id = ? AND e.student_id = ?
            """.trimIndent(),
            id, studentId,
        ) { rs ->
            EntryView(
                id = rs.getObject("id", UUID::class.java),
                carrierId = rs.getObject("carrier_id", UUID::class.java),
                status = rs.getString("status"),
                matchId = rs.getObject("match_id", UUID::class.java),
            )
        }.firstOrNull()
    }

    /** Eşleşmeyi sadece talep sahibi veya yardım eden okuyabilir. */
    fun getMatch(studentId: UUID, id: UUID): MatchView? = db.tx { c ->
        c.select(
            """
            SELECT id, carrier_id, status, requester_id
            FROM matches
            WHERE id = ? AND (requester_id = ? OR helper_id = ?)
            """.trimIndent(),
            id, studentId, studentId,
        ) { rs ->
            val requesterId = rs.getObject("requester_id", UUID::class.java)
            MatchView(
                id = rs.getObject("id", UUID::class.java),
                carrierId = rs.getObject("carrier_id", UUID::class.java),
                status = rs.getString("status"),
                // requester_id ile helper_id aynı olamaz (veritabanında CHECK var),
                // bu yüzden bu karşılaştırma tek anlamlıdır.
                viewerRole = if (requesterId == studentId) "REQUESTER" else "HELPER",
            )
        }.firstOrNull()
    }
}
