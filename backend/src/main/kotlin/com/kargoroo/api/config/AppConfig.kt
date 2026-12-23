package com.kargoroo.api.config

import java.util.Base64
import java.security.MessageDigest

/*
 * ÜYE 1 — Ayarlar
 *
 * Tüm ayarlar ortam değişkenlerinden gelir. Şifre ve gizli anahtarları koda
 * yazmamak için böyle yaptık: kod GitHub'da herkese açık, ama .env dosyası değil.
 *
 * Geliştirme modunda (DEV_MODE=true) eksik değerlerin varsayılanı vardır, böylece
 * projeyi indiren biri ayar yapmadan çalıştırabilir. Canlı ortamda ise JWT_SECRET
 * verilmezse program başlamaz. Varsayılan gizli anahtarla canlıya çıkmak büyük bir
 * güvenlik açığı olurdu.
 */
data class AppConfig(
    val port: Int,
    val jdbcUrl: String,
    val dbUser: String,
    val dbPassword: String,
    val jwtSecret: String,
    val jwtIssuer: String,
    val jwtAudience: String,
    val jwtTtlSeconds: Long,
    val devMode: Boolean,
    val seedDevData: Boolean,
    // Idempotency-Key kaç saat saklanacak. Bu süre ekipçe açık bir karar,
    // demo için 24 saat seçtik.
    val idempotencyHours: Long,
    val pickupDetailsKey: ByteArray,
    val idempotencyCleanupIntervalSeconds: Long = 3600,
) {
    init {
        require(idempotencyCleanupIntervalSeconds in 1L..86400L) {
            "Cleanup interval must be between 1 and 86400 seconds."
        }
    }

    companion object {
        private const val DEV_SECRET = "sadece-gelistirme-icin-gizli-anahtar-degistir"

        fun fromEnv(env: Map<String, String> = System.getenv()): AppConfig {
            val devMode = env["DEV_MODE"]?.toBoolean() ?: false
            val secret = env["JWT_SECRET"] ?: if (devMode) DEV_SECRET else
                error("JWT_SECRET tanımlı değil. Canlı ortamda zorunludur.")
            require(secret.length >= 32) { "JWT_SECRET en az 32 karakter olmalı." }

            val detailsKey = env["PICKUP_DETAILS_KEY"]?.let {
                Base64.getDecoder().decode(it)
            } ?: if (devMode) demoDetailsKey()
            else error("PICKUP_DETAILS_KEY is required.")

            require(detailsKey.size == 32) {
                "PICKUP_DETAILS_KEY must decode to 32 bytes."
            }

            return AppConfig(
                port = env["PORT"]?.toInt() ?: 8080,
                jdbcUrl = env["DATABASE_URL"] ?: "jdbc:postgresql://localhost:5432/kargoroo",
                dbUser = env["DB_USER"] ?: "kargoroo",
                dbPassword = env["DB_PASSWORD"] ?: "kargoroo_dev",
                jwtSecret = secret,
                jwtIssuer = "kargoroo-api",
                jwtAudience = "kargoroo-app",
                jwtTtlSeconds = 3600,
                devMode = devMode,
                seedDevData = env["SEED_DEV_DATA"]?.toBoolean() ?: devMode,
                idempotencyHours = 24,
                pickupDetailsKey = detailsKey,
                idempotencyCleanupIntervalSeconds =
                    env["IDEMPOTENCY_CLEANUP_INTERVAL_SECONDS"]?.toLong()
                        ?: 3600,
            )
        }

        // Testlerde kullanılan sabit ayarlar. Veritabanı bilgisi testte ayrıca verilir.
        private fun demoDetailsKey(): ByteArray =
            MessageDigest.getInstance("SHA-256")
                .digest("packo-local-demo-details-only".toByteArray())

        fun forTests() = AppConfig(
            port = 0,
            jdbcUrl = "",
            dbUser = "",
            dbPassword = "",
            jwtSecret = "test-icin-uretilmis-en-az-32-karakterlik-anahtar",
            jwtIssuer = "kargoroo-api",
            jwtAudience = "kargoroo-app",
            jwtTtlSeconds = 3600,
            devMode = true,
            seedDevData = true,
            idempotencyHours = 24,
            pickupDetailsKey = demoDetailsKey(),
        )
    }
}
