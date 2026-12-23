package com.kargoroo.api.service

import com.kargoroo.api.db.Database
import com.kargoroo.api.db.select
import com.kargoroo.api.db.update
import com.kargoroo.api.http.ApiException
import com.kargoroo.api.http.ErrorCodes
import io.ktor.http.HttpStatusCode
import java.sql.Connection
import java.util.UUID

/*
 * ÜYE 2 — Tekrar denemede çift kayıt olmasın (Idempotency-Key)
 *
 * Sorun: Telefon zayıf internette talebi gönderir, yanıt gelmez, uygulama tekrar
 * dener. Sunucu ilk isteği zaten işlemişse ikinci kez talep açmamalı.
 *
 * Çözüm: Android her kullanıcı eylemi için bir UUID üretir ve Idempotency-Key
 * başlığında gönderir; tekrar denemede aynı anahtarı kullanır. Biz anahtarı
 * idempotency_keys tablosuna yazarız. Aynı anahtar tekrar gelirse yeni kayıt açmaz,
 * ilk seferde verdiğimiz kimliği döneriz.
 *
 * İki istek AYNI ANDA gelirse ne olur? Tablonun birincil anahtarı
 * (student_id, operation, key). İki işlem aynı satırı eklemeye çalışırsa
 * PostgreSQL ikincisini birincisi bitene kadar bekletir. Birincisi commit edince
 * "ON CONFLICT DO NOTHING" ikincisini sessizce durdurur ve ikincisi ilk kaydı okur.
 * Yani yarış durumu veritabanı tarafından çözülür, bizim kodumuz sadece sonucu okur.
 */
object IdempotencyStore {

    fun cleanupExpired(db: Database): Int = db.tx { c ->
        c.update(
            "DELETE FROM idempotency_keys WHERE expires_at < now()"
        )
    }


    /**
     * Anahtarı bu işlem için ayırmaya çalışır.
     * Dönüş: null ise anahtar yeni ayrıldı (kayıt açılabilir).
     *        UUID ise bu bir tekrar denemedir; bu kimlik ilk yanıttaki kimliktir.
     * Aynı anahtar farklı firmayla gelmişse 409 fırlatır.
     */
    fun claim(
        c: Connection,
        studentId: UUID,
        kind: EntryKind,
        key: UUID,
        carrierId: UUID,
        newResourceId: UUID,
        retentionHours: Long,
    ): UUID? {
        // Saklama süresi dolmuş eski anahtar varsa önce temizlenir; yeniden kullanılabilir.
        c.update(
            "DELETE FROM idempotency_keys WHERE student_id = ? AND operation = ? AND key = ? AND expires_at < now()",
            studentId, kind.operation, key,
        )

        val inserted = c.update(
            """
            INSERT INTO idempotency_keys (student_id, operation, key, carrier_id, resource_id, expires_at)
            VALUES (?, ?, ?, ?, ?, now() + ? * interval '1 hour')
            ON CONFLICT DO NOTHING
            """.trimIndent(),
            studentId, kind.operation, key, carrierId, newResourceId, retentionHours,
        )
        if (inserted == 1) return null

        val existing = c.select(
            "SELECT carrier_id, resource_id FROM idempotency_keys WHERE student_id = ? AND operation = ? AND key = ?",
            studentId, kind.operation, key,
        ) { rs ->
            rs.getObject("carrier_id", UUID::class.java) to rs.getObject("resource_id", UUID::class.java)
        }.single()

        if (existing.first != carrierId) {
            throw ApiException(HttpStatusCode.Conflict, ErrorCodes.IDEMPOTENCY_KEY_REUSED)
        }
        return existing.second
    }
}
