# Sunum rehberi

Her üye kendi bölümünü kendi cümleleriyle anlatabilmeli. Aşağıda her bölüm için
anlatılacak ana fikir ve hocanın sorabileceği sorular var. Cevapları ezberlemeyin;
ilgili dosyayı açıp kodu okuyun, sonra kendi sözlerinizle anlatın.

Önce hep birlikte şu akışı anlayın (bir talep oluşturma isteği):

```
Android --POST /v1/pickup-requests--> Ktor
  1. CallId        isteğe "req_..." numarası verir                  (Üye 1)
  2. Authentication token'ı doğrular, öğrenciyi bulur               (Üye 1)
  3. Route         başlık ve gövdeyi doğrular                       (Üye 2)
  4. EntryService  tek transaction başlatır                         (Üye 2)
  5. Idempotency   aynı istek daha önce geldi mi?                   (Üye 2)
  6. MatchingEngine firma kilidi, kayıt ekleme, eşleşme             (Üye 3)
  7. PostgreSQL    UNIQUE / CHECK / FOREIGN KEY son güvence         (Üye 4)
```

## Üye 1 — Sunucu, giriş ve hata yönetimi

Anlatılacaklar: uygulamanın nasıl ayağa kalktığı, token ile kimlik doğrulama, hataların tek yerden yönetilmesi.

- **Öğrenci kimliğini neden istek gövdesinden değil token'dan alıyoruz?** Gövdeden alsaydık herkes başkası adına talep açabilirdi.
- **JWT nedir, çalınırsa ne olur?** İçinde öğrenci kimliği ve bitiş süresi var, imzalı. Süre 1 saat. Çalınan token süresi dolana kadar kullanılabilir; bu yüzden canlıda HTTPS şart. Refresh token henüz yok.
- **Parola neden Argon2id?** Veritabanı sızsa bile parolalar geri çözülemesin; yavaş ve bellek isteyen bir algoritma kaba kuvveti zorlaştırıyor.
- **401 ile 403 farkı?** 401: kimliğin doğrulanamadı (token yok/bozuk). 403: kim olduğunu biliyoruz ama bu işlem için uygun değilsin (`is_eligible=false`).
- **Neden 500 hatasında ayrıntı vermiyoruz?** İç yapıyı dışarıya sızdırmamak için. Ayrıntı loga yazılıyor, istemci sadece `requestId` görüyor.
- **`DEV_MODE` ne işe yarıyor?** `/dev/login` ve test verisi sadece geliştirmede açık; canlıda yok.

- **Parolayı sürekli deneyen biri olursa?** Aynı öğrenci numarası ve IP için 15 dakikada 5 yanlış denemeden sonra 429 döner (`LoginThrottle`). Sayaç bellekte; sunucu yeniden başlarsa sıfırlanır. Farklı numaraları sırayla denemeyi engellemez.
- **Uygulama hataları nasıl gösteriyor?** `PackoErrors.kt` sunucunun `code` alanını okur; yanlış şifre, internet yokluğu ve sunucu hatası ayrı mesajlardır.
- **Oturum telefonda nasıl saklanıyor?** Token AES-GCM ile şifreli, anahtar Android Keystore'da. "Log Out" telefondan siler; sunucu süresi dolana kadar token'ı kabul eder.
- **CI ne yapıyor?** Her push ve PR'da backend testleri, Android testleri ve derleme çalışır (`.github/workflows/ci.yml`).
- **Gerçek kullanıcı doğrulaması var mı?** Henüz yok. Kayıt ve üniversite girişi bağlı değil; `/dev/login` sadece geliştirme içindir.

## Üye 2 — API uç noktaları ve Idempotency-Key

Anlatılacaklar: sözleşmedeki 6 endpoint'in kodda nasıl karşılandığı, gelen verinin doğrulanması, tekrar denemede çift kayıt olmaması.

- **Idempotency-Key nedir, neden gerekli?** Zayıf internette uygulama isteği tekrar gönderebilir. Aynı anahtar gelirse ikinci kayıt açılmaz, ilk kaydın kimliği döner.
- **İki istek tam aynı anda gelirse?** Anahtar tablosunun birincil anahtarı çakışır; PostgreSQL ikincisini bekletir, ilki bitince ikincisi mevcut kaydı okur.
- **Başkasının kaydını isteyene neden 403 değil 404?** Kaydın var olduğunu bile belli etmemek için.
- **UUID'yi neden kendimiz doğruluyoruz?** Java'nın `UUID.fromString` fonksiyonu `1-1-1-1-1` gibi bozuk yazımı kabul ediyor.
- **Route ve service neden ayrı?** Route sadece HTTP ile ilgilenir; iş kuralı HTTP'siz de test edilebilsin diye service'te.
- **`withContext(Dispatchers.IO)` neden?** JDBC çağrıları bloklayıcı; sunucunun ana iş parçacıklarını tutmasın.

## Üye 3 — Eşleşme motoru

Anlatılacaklar: eşleşme kuralı, kilitlerin neden gerekli olduğu, testle nasıl kanıtladığımız. Bu, projenin en zor ve en çok soru çekecek kısmı.

- **Eşleşme kuralı nedir?** Aynı firma, farklı öğrenci, ikisi de OPEN. Her talep ve teklif en fazla bir eşleşmede.
- **Write skew nedir?** İki işlem aynı anda birbirinin henüz commit edilmemiş kaydını göremez ve ikisi de "eşleşecek kimse yok" deyip commit eder. Sonuç: eşleşebilecek iki kayıt sonsuza kadar açık kalır.
- **FOR UPDATE neden yetmedi?** Sadece var olan satırları kilitler, henüz commit edilmemiş satırı kilitleyemez. Bu yüzden firma başına `pg_advisory_xact_lock` ile işlemleri sıraya dizdik.
- **`SKIP LOCKED` ne yapıyor?** Başka işlemin kilitlediği adayı beklemeden atlıyor.
- **Bu kilit yavaşlatmaz mı?** Aynı firmadaki istekler sırayla işlenir, farklı firmalar birbirini beklemez. Kampüs ölçeğinde sorun değil. Kilit veritabanında olduğu için sunucu sayısı artsa da çalışır.
- **Kanıtınız ne?** `simultaneousPairIsNeverMissed` testi 150 kez aynı anda talep+teklif gönderir. Kilit satırı yorum yapılırsa test kırılır, geri konunca geçer. Sunumda bunu canlı gösterebilirsiniz.
- **Başka güvence var mı?** Evet: UPDATE'te `status='OPEN'` koşulu, etkilenen satır sayısı kontrolü ve `matches` tablosundaki UNIQUE kısıtları.

## Üye 4 — Veritabanı ve test altyapısı

Anlatılacaklar: şemanın mantığı, kuralların veritabanına da yazılması, transaction, testlerin gerçek PostgreSQL ile çalışması.

- **Neden ORM kullanmadık?** Projenin zor kısmı kilitler ve kısıtlar. SQL'i kendimiz yazınca neyin ne zaman kilitlendiğini görebiliyoruz.
- **Transaction nedir?** Bir grup işlemin ya hepsinin ya hiçbirinin olması. Eşleşmede "kayıt ekle, eşleşmeyi yaz, iki durumu güncelle" birlikte olmak zorunda. Bkz. `Database.tx`.
- **Kuralları neden veritabanına da yazdık?** Koddaki bir hata yanlış kaydı kalıcı yapabilir. UNIQUE, CHECK ve bileşik yabancı anahtar son güvencedir. `SchemaRulesTest` bunu doğrudan SQL ile deneyip gösteriyor.
- **Bileşik yabancı anahtar ne sağlıyor?** `matches` içindeki firma ve öğrenci bilgisi, talep ve teklif kaydındakiyle aynı olmak zorunda; firması farklı iki kaydı birleştiren eşleşme yazılamaz.
- **Flyway neden?** Şema değişiklikleri versiyonlu dosyalar olarak tutuluyor; herkesin veritabanı aynı adımlardan geçiyor.
- **Testler neden gerçek PostgreSQL ile?** H2 gibi sahte veritabanları PostgreSQL'e özel kilitleri aynı uygulamaz; test geçse bile gerçekte hata olabilir.
- **İzolasyon seviyesi?** PostgreSQL varsayılanı READ COMMITTED. Yarış durumlarını izolasyona güvenerek değil, kilit ve kısıtlarla çözdük.

## Hepsi için ortak sorular

- **Sözleşmede olmayan ne ekledik?** `500 INTERNAL_ERROR`, `/dev/login`, `/health`, ve `COLLECTED`/`DELIVERED`/`CANCELLED` durumları şemada hazır ama API henüz üretmiyor.
- **Eksikler neler?** Fotoğraf, buluşma, QR teslim, üniversite girişi, token yenileme. Bunlar planlı; `README.md` içindeki "Bilinen sınırlar" bölümünde yazıyor.
- **Nasıl doğruluyorsunuz?** backend klasöründe `./gradlew test` (26 backend testi) ve ana klasörde `./gradlew :app:testDebugUnitTest` (12 Android testi). İkisi de CI'da otomatik çalışır.
