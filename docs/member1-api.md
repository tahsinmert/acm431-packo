# Üye 1 ve sahipsiz kısımların API'si

| Uç | İş | Gövde |
|---|---|---|
| POST /auth/register | Kayıt (kod gönderir) | studentNumber, email, firstName, lastName, password |
| POST /auth/verify | E-postayı doğrula | email, code |
| POST /auth/login | Giriş | studentNumber, password |
| POST /auth/refresh, /auth/logout | Token yenile / çıkış | refreshToken |
| POST /auth/password/forgot, /reset | Parola sıfırlama | email / email, code, newPassword |
| POST /auth/oidc | Üniversite girişi | idToken |
| GET, PATCH/PUT /v1/me | Profil ve ayarlar | phone, dorm, notificationsEnabled |
| GET /v1/me/entries, /history, /standing | My Requests, geçmiş, güven durumu | |
| GET /v1/cases, /v1/cases/{id} | Başvurular | |
| POST /v1/reports, /reports/{id}/reply | Şikâyet ve yanıt | matchId, category, description / reply |
| POST /v1/appeals | İtiraz | sanctionId, explanation |
| POST /v1/credit-exceptions | Kredi istisnası | reason, explanation |
| POST /admin/violations | Ceza ver (X-Admin-Key) | studentNumber, rule |
| GET /admin/cases, POST /admin/cases/{id}/decision | Başvuruları karara bağla | decision, note |

Açık kalanlar: e-posta sağlayıcısı (`Mailer`) yok, bu yüzden DEV_MODE dışında kayıt ve parola
sıfırlama 503 döner; DEV_MODE'da kod yanıtta `devCode` alanında gelir. Şikâyetlerde fotoğraf/belge
eki yok (Üye 3'ün depolamasına bağlı). Buluşmayı kaçırma ve toplayıcı iptali otomatik algılanmıyor;
yönetim ucuyla giriliyor. `docs/openapi.yaml` henüz güncellenmedi.
