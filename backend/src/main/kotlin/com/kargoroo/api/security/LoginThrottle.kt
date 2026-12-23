package com.kargoroo.api.security

import java.time.Duration
import java.time.Instant
import java.util.concurrent.ConcurrentHashMap

/*
 * ÜYE 1 — Giriş denemesi sınırı
 *
 * Biri parolayı deneme yanılmayla bulmaya çalışmasın diye: aynı anahtar için
 * 15 dakikada en fazla 5 başarısız deneme. Başarılı giriş sayacı sıfırlar.
 *
 * Anahtar "öğrenci numarası + IP". Sadece numara olsaydı, kötü niyetli biri
 * başkasının hesabını bilerek kilitleyebilirdi.
 *
 * Sayaçlar bellekte durur: sunucu yeniden başlarsa sıfırlanır ve birden fazla
 * sunucu çalışırsa paylaşılmaz. Demo için yeterli.
 */
class LoginThrottle(
    private val maxAttempts: Int = 5,
    private val window: Duration = Duration.ofMinutes(15),
    private val now: () -> Instant = Instant::now,
) {
    private data class Attempts(val count: Int, val resetAt: Instant)

    private val attempts = ConcurrentHashMap<String, Attempts>()

    /**
     * Denemeyi parola kontrolünden ÖNCE sayar; aynı anda gelen istekler de sınırı
     * aşamaz. İzin varsa null, yoksa kaç saniye beklenmesi gerektiği döner.
     */
    fun tryAcquire(key: String): Long? {
        val time = now()
        // Süresi dolan kayıtlar birikmesin.
        if (attempts.size > CLEANUP_SIZE) attempts.values.removeIf { it.resetAt <= time }

        val current = attempts.compute(key) { _, old ->
            when {
                old == null || old.resetAt <= time -> Attempts(1, time.plus(window))
                // Sınırın bir fazlasında sayacı durduruyoruz.
                else -> old.copy(count = minOf(old.count + 1, maxAttempts + 1))
            }
        }!!

        if (current.count <= maxAttempts) return null
        return Duration.between(time, current.resetAt).seconds.coerceAtLeast(1)
    }

    fun reset(key: String) {
        attempts.remove(key)
    }

    private companion object {
        const val CLEANUP_SIZE = 10_000
    }
}
