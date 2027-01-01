# CineVerse sözleşmesi

Backend, frontend ve testler bu belgeye göre yazılır. Davranış değişirse önce bu belge güncellenir.

## Mimari

```
tarayıcı ──> frontend (Nuxt, dışarı açık tek port)
                ├── /api/**   ──proxy──> backend (Spring Boot, :8080)
                └── /media/** ──proxy──> backend
backend ──> mongo
backend ──> /data/images   (makinedeki klasör, bind mount)
```

- Her şey tek origin'dedir; CORS açılmaz.
- SSR isteklerinde Nuxt, gelen çerezleri backend'e iletir.

## Ortam değişkenleri (backend)

| Değişken | Açıklama |
|---|---|
| `SPRING_MONGODB_URI` (Boot 4'teki güncel özellik adıyla) | MongoDB bağlantısı, veritabanı adı `CineVerse` |
| `CINEVERSE_DATA_DIR` | Görsel kök klasörü. Konteynerde `/data`, görseller `/data/images` altında |
| `CINEVERSE_REMEMBER_ME_KEY` | Zorunlu, en az 32 karakter. Yoksa uygulama açılmaz |
| `CINEVERSE_COOKIE_SECURE` | HTTPS arkasında `true`. Varsayılan `false` |
| `CINEVERSE_ADMIN_USERNAME`, `_EMAIL`, `_PASSWORD` | Üçü de doluysa ve hiç ADMIN yoksa ilk yönetici oluşturulur |

## Genel kurallar

- Kök: `/api/v1`. JSON, alan adları camelCase. Kimlikler string.
- Sayfalı yanıt: `{ "items": [], "page": 0, "size": 20, "totalItems": 0, "totalPages": 0 }`. `page` 0'dan başlar; negatifse 400. `size` varsayılan 20, 1-100 dışıysa 400.
- Hata: RFC 9457 `application/problem+json` (`type`, `title`, `status`, `detail`). Doğrulama hatası 400 ve ek olarak `errors: { "alan": "mesaj" }`. Mesajlar Türkçe. İç ayrıntı (istisna adı, stack) sızmaz.
- 401 oturum yok, 403 yetki yok ya da CSRF eksik, 404 kayıt yok, 409 çakışma, 413 dosya büyük, 415 görsel türü desteklenmiyor, 429 çok fazla parola denemesi, 503 görsel işleme ya da parola doğrulama sırası dolu (`Retry-After` ile).
- Kimlikler yalnızca 24 haneli küçük harfli hex olarak kabul edilir. Başka biçim yolda 404, gövdede ya da sorgu süzgecinde 400.
- Herkese açık GET uçları HEAD isteğini de kabul eder.
- Entity hiçbir zaman istek ya da yanıt gövdesi olmaz; ayrı DTO (record) kullanılır. Parola özeti hiçbir yanıtta yer almaz.
- Arama metni regex olarak yorumlanmaz (kaçışlanır), büyük/küçük harf duyarsızdır, parçalı eşleşir.

## Oturum ve CSRF

- Sunucu oturumu, HttpOnly + SameSite=Lax çerez. `rememberMe: true` ise 7 günlük remember-me çerezi.
- CSRF: `XSRF-TOKEN` çerezi (JS okuyabilir), değiştiren her istekte `X-XSRF-TOKEN` başlığı. Giriş ve kayıt dahil.
- `GET /api/v1/auth/csrf` → 204, çerezi bırakır.
- Parola denemesi sınırı: aynı kullanıcı adı + istemci IP'si için 15 dakikada 10 hatalı denemeden sonra 429 ve `Retry-After`. Var olmayan kullanıcı adları da aynı sayılır, başarılı giriş sayacı sıfırlar. `/me` altındaki parola doğrulamaları da (kullanıcı başına) aynı sınıra tabidir. Kullanıcı adı tek başına kilitlenmez. IPv6 adresleri ilk 64 bitiyle sayılır. Kayıt da IP başına 15 dakikada en çok 20 başarılı hesapla sınırlıdır (429).
- Parola değişince değişikliği yapan oturum sürer, kullanıcının diğer tüm oturumları ve remember-me çerezleri geçersiz olur.
- İstemci IP'si frontend vekilinin yazdığı `X-Forwarded-For` başlığından alınır.
- Girişte oturum kimliği yenilenir. Engellenen, kapatılan ya da rolü değişen kullanıcının açık oturumu bir sonraki istekte yeni durumu görür (engelli/kapalı → oturum düşer, 401).

| Uç | Erişim | Açıklama |
|---|---|---|
| `POST /auth/register` | herkes | `{firstName, lastName, username, email, password}` → 201 `UserMe`. Giriş yaptırmaz. Kullanıcı adı ya da e-posta alınmışsa 409 ve `errors` |
| `POST /auth/login` | herkes | `{username, password, rememberMe}` → 200 `UserMe`. Hatalıysa 401, tek tip mesaj (hesap var mı, engelli mi belli olmaz) |
| `POST /auth/logout` | herkes | 204 |
| `GET /auth/me` | herkes | 200 `{ "user": UserMe \| null }` |

Kurallar: ad ve soyad 1-75, kullanıcı adı 2-75 (`[A-Za-z0-9._-]`), e-posta geçerli ve en çok 75, parola 8-72 bayt (bcrypt sınırı). Kullanıcı adı ve e-posta benzersizliği büyük/küçük harf duyarsızdır ve veritabanında benzersiz indeksle korunur.

`UserMe`: `{id, firstName, lastName, username, email, role: "USER"|"ADMIN", avatarUrl|null, createdAt}`

## Hesabım (oturum gerekir)

| Uç | Açıklama |
|---|---|
| `PUT /me` | `{firstName, lastName, email, password}` → 200 `UserMe`. Parola yanlışsa 400, `errors.password` |
| `PUT /me/password` | `{currentPassword, newPassword}` → 204. Yanlışsa 400, `errors.currentPassword` |
| `PUT /me/avatar` | multipart `image` → 200 `UserMe` |
| `POST /me/deactivate` | `{password}` → 204, oturum kapanır. Son etkin yönetici kendini kapatamaz (409) |

## Katalog (herkes okur)

| Uç | Açıklama |
|---|---|
| `GET /movies?q=&genreId=&actorId=&page=&size=&sort=` | Sayfalı `MovieCard`. `q` film adı, oyuncu adı ve tür adında arar. Süzgeçler VE ile birleşir. `sort`: `newest` (eklenme, yeniden eskiye, varsayılan), `release` (yeniden eskiye), `rating` (yüksekten düşüğe), `title` (Türkçe alfabe) |
| `GET /movies/random?exclude=` | `MovieCard`, hiç film yoksa 404. Tek film hariç tutulansa yine o döner |
| `GET /movies/{id}` | `MovieDetail` |
| `GET /movies/{id}/similar` | Ortak türü olan en çok 4 `MovieCard` |
| `GET /movies/{id}/comments?page=&size=` | Sayfalı `Comment`, yeniden eskiye |
| `POST /movies/{id}/comments` | Oturum gerekir. `{text}` 1-1200, boşluk kırpılır → 201 `Comment` |
| `DELETE /comments/{id}` | Yazan ya da ADMIN → 204, başkası 403 |
| `GET /actors?q=&page=&size=` | Sayfalı `Actor`, ada göre |
| `GET /actors/{id}` | `Actor` |
| `GET /genres`, `GET /languages` | `[{id, name}]`, ada göre |

- `Theme`: `{bg, ink, accent, accentInk}`, `#rrggbb`. Afiş yüklenince backend çıkarır. `ink`/`bg` ve `accentInk`/`accent` karşıtlığı en az 4.5:1 olmak zorunda.
- `MovieCard`: `{id, title, description, releaseDate: "yyyy-MM-dd", rating: number, posterUrl, posterThumbUrl, theme, genres: [{id,name}], languages: [{id,name}]}`
- `MovieDetail`: `MovieCard` + `{trailerUrl|null, actors: [Actor]}`
- `Actor`: `{id, name, gender: "FEMALE"|"MALE"|"OTHER", photoUrl|null, photoThumbUrl|null}`
- `Comment`: `{id, text, createdAt, author: {id, username, avatarUrl|null}}`. Yazar bilgisi yorumun içine kopyalanmaz, kimlikle bağlanır. Hesap kapatılmışsa yazar yine görünür.

## Yönetim (`/api/v1/admin/**`, yalnızca ADMIN)

| Uç | Açıklama |
|---|---|
| `POST /admin/movies`, `PUT /admin/movies/{id}` | multipart: `data` (JSON) + `image` (oluşturmada zorunlu, güncellemede isteğe bağlı) → 201/200 `MovieDetail` |
| `DELETE /admin/movies/{id}` | 204. Yorumları ve afiş dosyası da silinir |
| `POST /admin/actors`, `PUT /admin/actors/{id}` | multipart `data` `{name, gender}` + isteğe bağlı `image`. Güncellemede görsel gönderilmezse eskisi KORUNUR |
| `DELETE /admin/actors/{id}` | Bir filmde kullanılıyorsa 409 |
| `POST/PUT/DELETE /admin/genres[/{id}]`, `/admin/languages[/{id}]` | `{name}` 1-75. 201/200/204. Kullanılıyorsa silme 409 |
| `GET /admin/users?q=&role=&status=&page=&size=` | Sayfalı `AdminUser` = `UserMe` + `{status: "ACTIVE"\|"BANNED"\|"DEACTIVATED"}` |
| `PUT /admin/users/{id}/role` | `{role}` → 200 `AdminUser` |
| `PUT /admin/users/{id}/status` | `{status: "ACTIVE"\|"BANNED"}` → 200 `AdminUser` |

- Film `data`: `{title 1-200, description 1-5000, releaseDate, rating 0-10, trailerUrl|null (yalnızca http/https), genreIds 1+, languageIds 1+, actorIds}`. Bilinmeyen kimlik 400. Silme ile aynı anda kaydetme, filmde silinmiş bir oyuncu, tür ya da dil bırakamaz.
- Aynı ad (film, oyuncu, tür, dil; büyük/küçük harf duyarsız) 409.
- Yönetici kendi rolünü ve durumunu değiştiremez: 409.

## Görseller

- JPEG ve PNG, en çok 15 MB ve 40 megapiksel. 20'den fazla taraması (SOS) olan JPEG 415. Aynı anda en çok 2 görsel, kullanıcı başına 1 görsel işlenir; sıra dolarsa 503.
- Avatar sunucuda en çok 512 piksel kenara küçültülüp yeniden kodlanır. Afiş ve oyuncu fotoğraflarından EXIF/GPS, yorum ve benzeri üst veriler ile dosya sonuna eklenmiş veriler atılır. Her durumda fotoğrafın EXIF yönü korunarak doğru görünür.
- Afiş ve oyuncu fotoğrafı için ayrıca genişliği en çok 480 piksel olan küçük bir sürüm üretilir (`posterThumbUrl`, `photoThumbUrl`). Asıl dosyayla birlikte silinir. Listeler ve raflar küçük sürümü kullanır.
- Tür içerikten anlaşılır, istemcinin başlığına güvenilmez; çözülemeyen dosya 415.
- Dosya adı sunucuda üretilir (UUID); istemcinin verdiği ad hiç kullanılmaz. Kayıt geçici dosya + atomik taşıma ile yapılır.
- `GET /media/images/{dosya}` → görsel, `Cache-Control: public, max-age=31536000, immutable`, `X-Content-Type-Options: nosniff`. Kök klasör dışına çıkılamaz.
- Yanıtlardaki adresler görelidir: `/media/images/....jpg`.
- Görsel değişince ya da kayıt silinince eski dosya, veritabanı kaydı başarılı olduktan sonra silinir. Veritabanı kaydı başarısızsa yeni dosya silinir.

## Sağlık

`GET /actuator/health` → 200. Diğer actuator uçları kapalıdır. Frontend bu ucu dışarı vekillemez.
