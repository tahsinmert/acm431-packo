package com.kargoroo.api.matching

import com.kargoroo.api.db.select
import com.kargoroo.api.db.update
import com.kargoroo.api.service.EntryKind
import java.sql.Connection
import java.util.UUID

/*
 * ÜYE 3 — Eşleşme motoru (projenin en kritik kısmı)
 *
 * Kural: Aynı firmayı seçmiş, farklı iki öğrenciden birinin talebi, diğerinin
 * teklifi OPEN ise eşleşirler. Her talep ve her teklif EN FAZLA BİR eşleşmede yer
 * alabilir. Bu kural aynı anda yüzlerce istek gelse bile bozulmamalı.
 *
 * Bu dosyadaki iki fonksiyon, EntryService.create() içinde ve aynı transaction'ın
 * parçası olarak çağrılır:
 *
 *    lockCarrier()  ->  kendi kaydını ekle  ->  matchIfPossible()
 *
 * ---------------------------------------------------------------------------
 * Hocanın sorabileceği soru: "FOR UPDATE yetmiyor muydu, neden ayrıca kilit var?"
 *
 * Yetmiyordu. Şu senaryoyu düşünün: Ayşe'nin talebi ile Burak'ın teklifi AYNI ANDA
 * geliyor ve ortada başka kayıt yok.
 *   - Ayşe'nin işlemi talebini ekler ama henüz commit etmemiştir. Burak'ın işlemi
 *     bu talebi GÖREMEZ. Burak'ın teklifini ekleyip "açık talep var mı?" diye bakar,
 *     bulamaz.
 *   - Aynı şekilde Ayşe'nin işlemi de Burak'ın teklifini göremez.
 *   - İkisi de commit eder; talep ve teklif sonsuza kadar OPEN kalır, hiç eşleşmez.
 * Bu hataya "write skew" (yazma çarpıklığı) deniyor. FOR UPDATE sadece mevcut
 * satırları kilitler; henüz commit edilmemiş satırı kilitleyemez.
 *
 * Çözüm: Aynı firmaya ait işlemleri sıraya dizmek. pg_advisory_xact_lock(firma)
 * ile firma başına bir kilit alıyoruz. İkinci işlem, birincisi commit edene kadar
 * bu satırda bekler; devam ettiğinde birincinin kaydını artık görebilir.
 * Kilit transaction bitince (commit veya rollback) otomatik bırakılır.
 *
 * Bedeli: aynı firma için istekler tek tek işlenir. Bu ölçekte (kampüs, birkaç
 * firma) sorun değil; farklı firmalar birbirini beklemez.
 * ---------------------------------------------------------------------------
 *
 * Güvence katmanları (biri çalışmazsa diğeri durdurur):
 *   1) Firma kilidi         -> eşleşmeleri sıraya dizer.
 *   2) FOR UPDATE           -> seçtiğimiz adayı başka işlem değiştiremez.
 *   3) UPDATE ... status='OPEN' koşulu ve satır sayısı kontrolü.
 *   4) matches.request_id / offer_id UNIQUE -> veritabanı çift atamayı reddeder.
 */
object MatchingEngine {

    /**
     * Bu firma için eşleşme sırasını kilitler. Kilit, işlem bitince kendiliğinden kalkar.
     * Kendi kaydımızı eklemeden ÖNCE çağrılmalı.
     */
    fun lockCarrier(c: Connection, carrierId: UUID) {
        // hashtextextended: firma UUID'sini kilit numarası olarak kullanılabilecek bir sayıya çevirir.
        c.select("SELECT pg_advisory_xact_lock(hashtextextended(?, 0))", carrierId.toString()) { }
    }

    /**
     * Yeni eklenen kayıt için uygun bir karşı taraf arar. Varsa eşleşmeyi yazar ve
     * eşleşme kimliğini döner; yoksa null döner (kayıt OPEN olarak bekler).
     */
    fun matchIfPossible(
        c: Connection,
        kind: EntryKind,
        entryId: UUID,
        studentId: UUID,
        carrierId: UUID,
    ): UUID? {
        val other = kind.opposite()

        // Aday: aynı firma, hâlâ OPEN, farklı öğrenci. En eski olanı seçeriz ki
        // önce gelen önce eşleşsin. FOR UPDATE satırı bu işlem bitene kadar kilitler.
        // SKIP LOCKED: başka işlem tarafından kilitlenmiş adayı beklemeden atlar.
        val candidate = c.select(
            """
            SELECT id, student_id FROM ${other.table}
            WHERE carrier_id = ? AND status = 'OPEN' AND student_id <> ?
            ORDER BY created_at, id
            LIMIT 1
            FOR UPDATE SKIP LOCKED
            """.trimIndent(),
            carrierId, studentId,
        ) { rs ->
            rs.getObject("id", UUID::class.java) to rs.getObject("student_id", UUID::class.java)
        }.firstOrNull() ?: return null

        // Hangi taraf talep, hangisi teklif? Yazım sırası buna göre değişir.
        val requestId = if (kind == EntryKind.REQUEST) entryId else candidate.first
        val offerId = if (kind == EntryKind.REQUEST) candidate.first else entryId
        val requesterId = if (kind == EntryKind.REQUEST) studentId else candidate.second
        val helperId = if (kind == EntryKind.REQUEST) candidate.second else studentId

        val matchId = c.select(
            """
            INSERT INTO matches (request_id, offer_id, carrier_id, requester_id, helper_id)
            VALUES (?, ?, ?, ?, ?)
            RETURNING id
            """.trimIndent(),
            requestId, offerId, carrierId, requesterId, helperId,
        ) { it.getObject(1, UUID::class.java) }.single()

        markMatched(c, EntryKind.REQUEST, requestId)
        markMatched(c, EntryKind.OFFER, offerId)
        return matchId
    }

    // Kaydı OPEN'dan MATCHED'a çevirir. Tam 1 satır güncellenmediyse bir şeyler ters
    // gitmiştir; sessizce devam etmek yerine hata fırlatıp tüm işlemi geri alırız.
    private fun markMatched(c: Connection, kind: EntryKind, id: UUID) {
        val updated = c.update(
            "UPDATE ${kind.table} SET status = 'MATCHED', updated_at = now() WHERE id = ? AND status = 'OPEN'",
            id,
        )
        check(updated == 1) { "${kind.table} kaydı ($id) OPEN değildi, eşleşme geri alındı." }
    }
}
