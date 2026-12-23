package com.packo.api.db

import com.packo.api.config.AppConfig
import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import org.flywaydb.core.Flyway
import java.sql.Connection
import java.sql.PreparedStatement
import java.sql.ResultSet
import javax.sql.DataSource

/*
 * ÜYE 4 — Veritabanı erişimi
 *
 * ORM (Exposed, Hibernate gibi) kullanmadık, doğrudan JDBC ve SQL yazdık. Sebebi:
 * projenin zor kısmı SQL seviyesindeki kilitler ve kısıtlar. SQL'i kendimiz
 * yazınca hangi satırın ne zaman kilitlendiğini tam olarak kontrol ediyor ve
 * hocaya net gösterebiliyoruz.
 *
 * Bağlantı havuzu (HikariCP): her istekte yeni bağlantı açmak yavaş. Havuz,
 * açık bağlantıları hazır tutup sırayla dağıtır.
 */
class Database(private val dataSource: DataSource) {

    /**
     * Verilen bloğu TEK BİR veritabanı işlemi (transaction) içinde çalıştırır.
     *  - Blok sorunsuz biterse commit: yapılan her değişiklik kalıcı olur.
     *  - Blok içinde herhangi bir hata fırlarsa rollback: hiçbir değişiklik kalmaz.
     * Eşleşmede "kaydı ekle + eşleşmeyi yaz + iki durumu güncelle" adımlarının
     * ya hepsinin ya hiçbirinin olması bu sayede garanti.
     *
     * İzolasyon seviyesi PostgreSQL'in varsayılanı olan READ COMMITTED'dır. Yarış
     * durumlarını bu seviyeye güvenerek değil, kilitler ve kısıtlarla çözdük.
     */
    fun <T> tx(block: (Connection) -> T): T {
        dataSource.connection.use { connection ->
            connection.autoCommit = false
            try {
                val result = block(connection)
                connection.commit()
                return result
            } catch (e: Throwable) {
                runCatching { connection.rollback() }
                throw e
            }
        }
    }

    companion object {
        fun createDataSource(config: AppConfig): HikariDataSource {
            val hikari = HikariConfig().apply {
                jdbcUrl = config.jdbcUrl
                username = config.dbUser
                password = config.dbPassword
                maximumPoolSize = 10
            }
            return HikariDataSource(hikari)
        }

        /** db/migration klasöründeki SQL dosyalarını sırayla çalıştırır. */
        fun migrate(dataSource: DataSource) {
            Flyway.configure()
                .dataSource(dataSource)
                .locations("classpath:db/migration")
                // Üyeler migration numaralarını paralel aldığı için sırasız uygulamaya izin var.
                .outOfOrder(true)
                .load()
                .migrate()
        }
    }
}

/*
 * Aşağıdaki iki küçük yardımcı fonksiyon, her sorguda tekrar tekrar
 * PreparedStatement yazmamak için var. Parametreler her zaman "?" ile bağlanır,
 * yani kullanıcıdan gelen değer SQL metnine hiçbir zaman doğrudan eklenmez.
 * Bu, SQL injection saldırısına karşı temel korumadır.
 */

/** SELECT çalıştırır, her satırı verilen fonksiyonla bir nesneye çevirir. */
fun <T> Connection.select(sql: String, vararg params: Any?, map: (ResultSet) -> T): List<T> =
    prepareStatement(sql).use { statement ->
        statement.bind(params)
        statement.executeQuery().use { rs ->
            val rows = mutableListOf<T>()
            while (rs.next()) rows += map(rs)
            rows
        }
    }

/** INSERT, UPDATE veya DELETE çalıştırır, etkilenen satır sayısını döner. */
fun Connection.update(sql: String, vararg params: Any?): Int =
    prepareStatement(sql).use { statement ->
        statement.bind(params)
        statement.executeUpdate()
    }

private fun PreparedStatement.bind(params: Array<out Any?>) {
    params.forEachIndexed { index, value -> setObject(index + 1, value) }
}
