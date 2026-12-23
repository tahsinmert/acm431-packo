package com.packo.api

import com.packo.api.config.AppConfig
import com.packo.api.http.accountRoutes
import com.packo.api.http.adminRoutes
import com.packo.api.http.authRoutes
import com.packo.api.security.Mailer
import com.packo.api.security.OidcVerifier
import com.packo.api.service.AuthService
import com.packo.api.service.ProfileService
import com.packo.api.service.StandingService
import com.packo.api.db.Database
import com.packo.api.db.DevData
import com.packo.api.http.carrierRoutes
import com.packo.api.http.configureErrorHandling
import com.packo.api.http.entryRoutes
import com.packo.api.http.matchRoutes
import com.packo.api.http.pickupDetailsRoutes
import com.packo.api.security.DetailsCipher
import com.packo.api.service.PickupDetailsService
import com.packo.api.security.PasswordHasher
import com.packo.api.security.TokenService
import com.packo.api.security.configureSecurity
import com.packo.api.security.devLoginRoute
import com.packo.api.service.EntryKind
import com.packo.api.service.EntryService
import com.packo.api.service.IdempotencyStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import io.ktor.http.ContentType
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.auth.authenticate
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.route
import io.ktor.server.routing.routing
import javax.sql.DataSource

/*
 * ÜYE 1 — Sunucunun başlangıç noktası
 *
 * Program buradan başlar. Sırayla şunları yapar:
 *   1. Ortam değişkenlerinden ayarları okur (AppConfig).
 *   2. PostgreSQL bağlantı havuzunu açar ve migration'ları çalıştırır.
 *   3. Ktor sunucusunu açar ve uç noktaları (route) bağlar.
 *
 * Neden module(config, dataSource) ayrı bir fonksiyon? Testlerde gerçek sunucuyu
 * açmadan aynı uygulamayı, test veritabanıyla birlikte ayağa kaldırabilmek için.
 *
 * Hocaya anlatırken: "İstek sırası şöyle: CallId (istek numarası) -> StatusPages
 * (hata yakalama) -> Authentication (token kontrolü) -> route -> service -> SQL."
 */
fun main() {
    val config = AppConfig.fromEnv()
    val dataSource = Database.createDataSource(config)
    embeddedServer(Netty, port = config.port) {
        module(config, dataSource)
    }.start(wait = true)
}

fun Application.module(
    config: AppConfig,
    dataSource: DataSource,
    mailer: Mailer? = null,
    oidc: OidcVerifier? = oidcFrom(config),
) {
    Database.migrate(dataSource)
    val db = Database(dataSource)

    // Geliştirme ortamında hazır öğrenci ve firma kayıtları açılır.
    if (config.seedDevData) {
        DevData.seed(db)
    }

    // Gelen ve giden gövdeleri JSON olarak okuyup yazar.
    install(ContentNegotiation) {
        json(com.packo.api.http.AppJson)
    }
    configureErrorHandling()

    val tokens = TokenService(config)
    configureSecurity(tokens)

    val entryService = EntryService(db, config)
    val pickupDetailsService = PickupDetailsService(
        db, DetailsCipher(config.pickupDetailsKey)
    )

    val authService = AuthService(db, tokens, config.devMode, config.emailDomain, mailer, oidc)
    val profileService = ProfileService(db)
    val standingService = StandingService(db)

    launch(Dispatchers.IO) {
        while (isActive) {
            try {
                val removed = IdempotencyStore.cleanupExpired(db)
                if (removed > 0) {
                    environment.log.info("Removed $removed expired idempotency keys")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                environment.log.warn("Idempotency cleanup failed", e)
            }
            delay(config.idempotencyCleanupIntervalSeconds * 1000)
        }
    }

    routing {
        // Sunucunun ayakta olup olmadığını görmek için. Token istemez.
        get("/health") {
            // JDBC bloklayıcı olduğu için diğer sorgular gibi IO havuzunda çalışır.
            withContext(Dispatchers.IO) {
                db.tx { c -> c.createStatement().use { it.execute("SELECT 1") } }
            }
            call.respondText("""{"status":"ok"}""", ContentType.Application.Json)
        }

        // Sadece geliştirme modunda açık, test hesabı için token verir.
        if (config.devMode) {
            devLoginRoute(db, tokens, PasswordHasher)
        }

        authRoutes(authService)
        config.adminApiKey?.let { adminRoutes(standingService, it) }

        // /v1 altındaki her şey geçerli bir erişim token'ı ister.
        authenticate("jwt") {
            route("/v1") {
                carrierRoutes(entryService)
                entryRoutes(EntryKind.REQUEST, "/pickup-requests", entryService)
                entryRoutes(EntryKind.OFFER, "/help-offers", entryService)
                matchRoutes(entryService)
                pickupDetailsRoutes(pickupDetailsService)
                accountRoutes(profileService, standingService)
            }
        }
    }
}

/** Üç OIDC ayarı da verilmediyse üniversite girişi kapalıdır. */
fun oidcFrom(config: AppConfig): OidcVerifier? {
    val issuer = config.oidcIssuer ?: return null
    val audience = config.oidcAudience ?: return null
    val jwks = config.oidcJwksUrl ?: return null
    return OidcVerifier(issuer, audience, jwks)
}
