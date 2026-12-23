# Kargoroo backend

Talep, teklif ve eşleşme API'si. Sözleşme: [`docs/openapi.yaml`](../docs/openapi.yaml) (0.1.0-draft).
Veritabanı şeması: ekip dokümanındaki "Kargoroo Backend Veritabanı Şeması".

**Kapsam:** firma listesi, talep, teklif, eşleşme, paket bilgileri ve geliştirme girişi.
Fotoğraf, buluşma ve QR teslim henüz yok; bunların endpoint'leri sözleşmeye eklenince kodlanacak.

## Kullanılan teknolojiler

| Konu | Seçim |
| --- | --- |
| Dil ve sunucu | Kotlin, Ktor (Netty) |
| Veritabanı | PostgreSQL 16, doğrudan JDBC + SQL, HikariCP bağlantı havuzu |
| Şema yönetimi | Flyway (`src/main/resources/db/migration`) |
| Giriş | JWT (HS256), parolalar Argon2id ile hash'li |
| Test | JUnit 5, Ktor test host, gerçek PostgreSQL (Zonky embedded, Docker gerekmez) |

## Çalıştırma

PostgreSQL'i başlatın (Docker gerekir):

```bash
cd backend
docker compose up -d
```

Sunucuyu geliştirme modunda başlatın. Hazır test öğrencileri ve firmalar otomatik eklenir:

```bash
DEV_MODE=true ./gradlew run
```

Deneme (test öğrencisi A, parola `test1234`):

```bash
TOKEN=$(curl -s -X POST localhost:8080/dev/login \
  -H 'Content-Type: application/json' \
  -d '{"studentNumber":"20260001","password":"test1234"}' | sed 's/.*"accessToken":"\([^"]*\)".*/\1/')

curl -s localhost:8080/v1/carriers -H "Authorization: Bearer $TOKEN"
```

Testler (Docker gerekmez):

```bash
./gradlew test
```

## Klasör yapısı ve kim neyi anlatıyor

| Üye | Konu | Dosyalar |
| --- | --- | --- |
| Üye 1 | Sunucu, ayarlar, giriş (JWT), hata yönetimi | `Main.kt`, `config/AppConfig.kt`, `security/*`, `http/ApiErrors.kt`, `http/ErrorHandling.kt` |
| Üye 2 | API uç noktaları, doğrulama, Idempotency-Key | `http/Dtos.kt`, `http/Validation.kt`, `http/*Routes.kt`, `service/EntryService.kt`, `service/IdempotencyStore.kt`, `service/EntryKind.kt` |
| Üye 3 | Eşleşme motoru, eşzamanlılık | `matching/MatchingEngine.kt`, `MatchingConcurrencyTest.kt` |
| Üye 4 | Veritabanı şeması, SQL erişimi, test verisi | `db/migration/V1__baslangic_semasi.sql`, `db/Database.kt`, `db/DevData.kt`, `TestDatabase.kt`, `SchemaRulesTest.kt` |

Her dosyanın başındaki yorum, o dosyanın ne işe yaradığını ve neden öyle yazıldığını anlatır.
Sunuma hazırlanırken [`SUNUM-REHBERI.md`](SUNUM-REHBERI.md) dosyasına bakın.

## Bilinen sınırlar

- Giriş şimdilik geliştirme amaçlı (`/dev/login`). Üniversite girişi (OpenID Connect) kararlaştırılınca değişecek.
- Token yenileme (refresh token) yok. İstek sınırlama sadece girişte var: 15 dakikada 5 yanlış deneme.
- Idempotency anahtarları 24 saat saklanır. Süresi dolan anahtarlar sunucu açıldığında ve varsayılan olarak her saat otomatik temizlenir. Temizlik aralığı IDEMPOTENCY_CLEANUP_INTERVAL_SECONDS ile ayarlanabilir.
- Sözleşmede olmayan `500 INTERNAL_ERROR` yanıtı eklendi.
- Faz 2 ve 3 tabloları (fotoğraf, buluşma, QR teslim) migration olarak henüz eklenmedi.
