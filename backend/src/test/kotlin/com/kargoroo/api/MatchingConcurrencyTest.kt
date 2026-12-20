package com.kargoroo.api

import com.kargoroo.api.config.AppConfig
import com.kargoroo.api.db.Database
import com.kargoroo.api.db.DevData
import com.kargoroo.api.service.EntryKind
import com.kargoroo.api.service.EntryService
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import java.util.UUID
import java.util.concurrent.Callable
import java.util.concurrent.CountDownLatch
import java.util.concurrent.CyclicBarrier
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import javax.sql.DataSource
import kotlin.test.assertEquals

/*
 * ÜYE 3 — Eşzamanlılık testleri
 *
 * Bu testler eşleşme motorunun asıl iddiasını kanıtlar: aynı anda onlarca istek
 * gelse bile
 *   - hiçbir talep veya teklif iki kez eşleşmez,
 *   - eşleşebilecek kayıt açıkta kalmaz.
 *
 * Nasıl: 16 iş parçacığı bir başlangıç kapısında bekler, kapı açılınca hepsi aynı
 * anda talep veya teklif oluşturmaya başlar. Sonra sonucu doğrudan veritabanına
 * sayarak kontrol ederiz.
 *
 * Kilidin gerekli olduğunu gösteren test "simultaneousPairIsNeverMissed" testidir.
 * EntryService içindeki MatchingEngine.lockCarrier() satırını yorum satırı yapıp
 * bu testi çalıştırdığımızda test başarısız olur (aynı anda gelen talep ve teklif
 * birbirini göremez, eşleşme oluşmaz). Satırı geri koyunca geçer. Hocaya bunu
 * canlı göstermek, kilidi sözle anlatmaktan daha ikna edicidir.
 * (Diğer iki büyük test bu hatayı her çalıştırmada yakalamayabilir, çünkü
 * hata zamanlamaya bağlıdır; bu yüzden 150 tekrarlı ayrı bir test yazdık.)
 */
class MatchingConcurrencyTest {

    private fun setup(): Pair<DataSource, EntryService> {
        val ds = TestDatabase.fresh()
        Database.migrate(ds)
        val db = Database(ds)
        DevData.seed(db)
        return ds to EntryService(db, AppConfig.forTests())
    }

    /** Verilen işleri aynı anda başlatır ve hepsinin bitmesini bekler. */
    private fun runAtOnce(service: EntryService, jobs: List<Pair<EntryKind, UUID>>, carrier: UUID) {
        val pool = Executors.newFixedThreadPool(16)
        val gate = CountDownLatch(1)
        try {
            val futures = jobs.map { (kind, student) ->
                pool.submit(Callable {
                    gate.await()
                    service.create(student, kind, carrier, UUID.randomUUID())
                })
            }
            gate.countDown()
            futures.forEach { it.get(60, TimeUnit.SECONDS) } // hata olduysa burada fırlar
        } finally {
            pool.shutdownNow()
        }
    }

    @Test
    @DisplayName("20 talep ve 20 teklif aynı anda gelince 20 eşleşme olur, açıkta kayıt kalmaz")
    fun equalNumbersAllGetMatched() {
        val (ds, service) = setup()
        val requesters = List(20) { ds.insertStudent() }
        val helpers = List(20) { ds.insertStudent() }
        val jobs = (requesters.map { EntryKind.REQUEST to it } + helpers.map { EntryKind.OFFER to it }).shuffled()

        runAtOnce(service, jobs, DevData.carrierA)

        assertEquals(20, ds.count("SELECT count(*) FROM matches"))
        assertEquals(0, ds.count("SELECT count(*) FROM pickup_requests WHERE status = 'OPEN'"))
        assertEquals(0, ds.count("SELECT count(*) FROM help_offers WHERE status = 'OPEN'"))
        // Her talep ve her teklif tam bir eşleşmede yer alıyor.
        assertEquals(20, ds.count("SELECT count(DISTINCT request_id) FROM matches"))
        assertEquals(20, ds.count("SELECT count(DISTINCT offer_id) FROM matches"))
    }

    @Test
    @DisplayName("30 talep ve 20 teklif gelince tam 20 eşleşme olur, 10 talep açıkta kalır")
    fun surplusStaysOpen() {
        val (ds, service) = setup()
        val requesters = List(30) { ds.insertStudent() }
        val helpers = List(20) { ds.insertStudent() }
        val jobs = (requesters.map { EntryKind.REQUEST to it } + helpers.map { EntryKind.OFFER to it }).shuffled()

        runAtOnce(service, jobs, DevData.carrierA)

        assertEquals(20, ds.count("SELECT count(*) FROM matches"))
        assertEquals(10, ds.count("SELECT count(*) FROM pickup_requests WHERE status = 'OPEN'"))
        assertEquals(0, ds.count("SELECT count(*) FROM help_offers WHERE status = 'OPEN'"))
    }

    @Test
    @DisplayName("Aynı Idempotency-Key ile 10 eşzamanlı istek tek kayıt oluşturur")
    fun sameKeyInParallelCreatesOneRecord() {
        val (ds, service) = setup()
        val student = ds.insertStudent()
        val key = UUID.randomUUID()

        val pool = Executors.newFixedThreadPool(10)
        val gate = CountDownLatch(1)
        val ids = try {
            val futures = List(10) {
                pool.submit(Callable {
                    gate.await()
                    service.create(student, EntryKind.REQUEST, DevData.carrierA, key)
                })
            }
            gate.countDown()
            futures.map { it.get(60, TimeUnit.SECONDS) }
        } finally {
            pool.shutdownNow()
        }

        assertEquals(1, ids.toSet().size)
        assertEquals(1, ds.count("SELECT count(*) FROM pickup_requests"))
    }

    @Test
    @DisplayName("Aynı anda gelen tek talep ve tek teklif, 150 denemenin hiçbirinde açıkta kalmaz")
    fun simultaneousPairIsNeverMissed() {
        val (ds, service) = setup()
        val rounds = 150
        val pool = Executors.newFixedThreadPool(2)
        try {
            repeat(rounds) { round ->
                // Her turda yeni bir firma açıyoruz ki turlar birbirini etkilemesin.
                val carrier = UUID.randomUUID()
                ds.withConnection { c ->
                    c.prepareStatement("INSERT INTO carriers (id, name) VALUES (?, ?)").use {
                        it.setObject(1, carrier); it.setString(2, "Deneme firması $round"); it.executeUpdate()
                    }
                }
                val requester = ds.insertStudent()
                val helper = ds.insertStudent()

                // İki iş parçacığı bariyerde buluşur, ikisi aynı anda başlar.
                val barrier = CyclicBarrier(2)
                val futures = listOf(EntryKind.REQUEST to requester, EntryKind.OFFER to helper).map { (kind, student) ->
                    pool.submit(Callable {
                        barrier.await()
                        service.create(student, kind, carrier, UUID.randomUUID())
                    })
                }
                futures.forEach { it.get(30, TimeUnit.SECONDS) }
            }
        } finally {
            pool.shutdownNow()
        }

        // Kilit yoksa bazı turlarda iki taraf birbirini göremez ve eşleşme hiç oluşmaz.
        assertEquals(rounds.toLong(), ds.count("SELECT count(*) FROM matches"))
    }
}
