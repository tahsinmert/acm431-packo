// Backend, Android uygulamasından ayrı bir Gradle projesidir.
// Böylece Android SDK kurmadan da sadece `./gradlew test` ile çalıştırılabilir.

plugins {
    kotlin("jvm") version "2.2.0"
    kotlin("plugin.serialization") version "2.2.0"
    application
}

repositories {
    mavenCentral()
}

// Android tarafı JDK 17 kullandığı için backend de 17 için derlenir.
java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}
kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

application {
    mainClass.set("com.kargoroo.api.MainKt")
}

val ktorVersion = "3.2.5"

dependencies {
    // Web sunucusu (Ktor) ve JSON desteği
    implementation("io.ktor:ktor-server-core:$ktorVersion")
    implementation("io.ktor:ktor-server-netty:$ktorVersion")
    implementation("io.ktor:ktor-server-content-negotiation:$ktorVersion")
    implementation("io.ktor:ktor-serialization-kotlinx-json:$ktorVersion")

    // Giriş (JWT), hata yönetimi (StatusPages), istek numarası (CallId), loglama
    implementation("io.ktor:ktor-server-auth:$ktorVersion")
    implementation("io.ktor:ktor-server-auth-jwt:$ktorVersion")
    implementation("io.ktor:ktor-server-status-pages:$ktorVersion")
    implementation("io.ktor:ktor-server-call-id:$ktorVersion")
    implementation("io.ktor:ktor-server-call-logging:$ktorVersion")
    implementation("ch.qos.logback:logback-classic:1.5.18")

    // Veritabanı: PostgreSQL sürücüsü, bağlantı havuzu, migration aracı
    implementation("org.postgresql:postgresql:42.7.7")
    implementation("com.zaxxer:HikariCP:6.3.0")
    implementation("org.flywaydb:flyway-core:11.10.0")
    implementation("org.flywaydb:flyway-database-postgresql:11.10.0")

    // Parola hash'lemek için Argon2id (BouncyCastle içinde hazır geliyor)
    implementation("org.bouncycastle:bcprov-jdk18on:1.81")

    // Testler. Gerçek bir PostgreSQL'i Docker olmadan başlatan kütüphane kullanıyoruz.
    testImplementation("io.ktor:ktor-server-test-host:$ktorVersion")
    testImplementation("org.jetbrains.kotlin:kotlin-test-junit5")
    testImplementation(enforcedPlatform("io.zonky.test.postgres:embedded-postgres-binaries-bom:17.5.0"))
    testImplementation("io.zonky.test:embedded-postgres:2.1.0")
}

tasks.test {
    useJUnitPlatform()
    testLogging {
        events("passed", "failed", "skipped")
        showStandardStreams = false
    }
}
