# CineVerse

Filmleri, oyuncuları ve üye yorumlarını bir araya getiren film kataloğu. Her film kendi renklerini taşır: afiş yüklenince sunucu baskın renkleri çıkarır ve bütün arayüz seçili filmin renklerine bürünür.

- Film sahnesi, tür süzgeci, "Bana bir film seç", tam ekran arama (`/` ya da `Ctrl+K`)
- Film ve oyuncu sayfaları, fragman, yorumlar
- Üyelik: kayıt, giriş, profil, fotoğraf, parola, hesabı kapatma
- Yönetim paneli: film, oyuncu, tür, dil ve üyeler

## Yapı

```
backend/    REST API: Java 25, Spring Boot 4.2, MongoDB
frontend/   Arayüz: Nuxt 4, Vue 3, TypeScript, Tailwind CSS 4
deploy/     docker-compose.yaml ve .env.example
docs/       api.md: backend ile frontend arasındaki sözleşme
data/       Görseller ve veritabanı (git'e girmez, kurulumda oluşturulur)
```

Dışarıya yalnızca frontend'in portu açılır; `/api` ve `/media` isteklerini backend'e o iletir.

## Docker ile kurulum

Docker ve Compose eklentisi yeterlidir. Örnekte uygulama `/cineverse` klasöründedir.

```bash
# Kök dizinde klasör açmak yönetici yetkisi ister; sonrasında klasör sizin olur.
sudo mkdir -p /cineverse
sudo chown "$(id -u):$(id -g)" /cineverse
git clone https://github.com/sefaunal/CineVerse.git /cineverse
cd /cineverse

# Kalıcı verinin duracağı klasörler. Görselleri 1000:1000 kullanıcısı yazar.
mkdir -p data/images data/mongo
sudo chown 1000:1000 data/images

cp deploy/.env.example deploy/.env
```

`deploy/.env` dosyasını açıp şunları doldurun:

| Değişken | Değer |
|---|---|
| `MONGO_PASSWORD` | `openssl rand -hex 24` çıktısı |
| `CINEVERSE_REMEMBER_ME_KEY` | `openssl rand -hex 32` çıktısı |
| `CINEVERSE_ADMIN_USERNAME`, `_EMAIL`, `_PASSWORD` | İlk yöneticinin bilgileri |

Diğer ayarların açıklaması dosyanın içindedir. Sonra başlatın:

```bash
docker compose -f deploy/docker-compose.yaml up -d --build
```

Site `http://localhost:3000` adresinde açılır. Portu `CINEVERSE_PORT` ile değiştirebilirsiniz.

Başlamazsa `docker compose -f deploy/docker-compose.yaml logs backend` nedenini söyler. Sık görülenler: klasörler oluşturulmamıştır, `data/images` klasörünün sahibi `CINEVERSE_UID:CINEVERSE_GID` ile aynı değildir ya da `.env` içinde zorunlu bir değer boştur.

### İlk yönetici

Üç `CINEVERSE_ADMIN_*` değeri de doluysa ve veritabanında hiç yönetici yoksa hesap açılışta oluşturulur. Hesap oluştuktan sonra parolayı `.env` dosyasından silebilirsiniz. Giriş yapınca önce tür ve dil, sonra ilk filmi ekleyin.

### HTTPS

Siteyi internete açarken önüne nginx ya da Caddy gibi bir ters vekil koyun ve `deploy/.env` içinde şunları ayarlayın:

```
CINEVERSE_COOKIE_SECURE=true
CINEVERSE_TRUST_PROXY=true
CINEVERSE_PUBLIC_URL=https://film.ornek.com
```

Uygulama kendi betik ve stil dosyalarını sıkıştırılmış olarak sunar ama HTML ve API yanıtlarını sıkıştırmaz. Bunu ters vekilde açın (Caddy: `encode zstd gzip`, nginx: `gzip on` ve `gzip_types application/json application/problem+json`).

Arka arkaya iki vekil varsa (ör. Cloudflare ve nginx) uygulama yalnızca son vekilin yazdığı adresi görür ve bütün ziyaretçileri aynı IP sayar; deneme ve kayıt sınırları da herkes için ortak işler. Böyle bir kurulumda içteki vekili, dıştakinden gelen gerçek ziyaretçi adresini tek değer olarak yazacak şekilde ayarlayın (nginx: `real_ip_header` ve `set_real_ip_from`, ardından `proxy_set_header X-Forwarded-For $remote_addr`).

Ters vekil `X-Forwarded-For` başlığını yazmalı ve en az 16 MB gövdeye izin vermelidir (nginx: `client_max_body_size 16m`). Port da yalnızca vekile açık olmalıdır; `CINEVERSE_TRUST_PROXY=true` iken siteye doğrudan ulaşan biri IP adresini taklit edebilir.

### Yedekleme

Her şey `data/` klasöründedir. En basit yol, servisleri durdurup klasörü kopyalamaktır:

```bash
docker compose -f deploy/docker-compose.yaml stop
sudo tar czf cineverse-yedek.tar.gz data
docker compose -f deploy/docker-compose.yaml start
```

MongoDB çalışırken `data/mongo` klasörünü kopyalamayın, yedek bozuk olabilir. Durdurmadan yedek almak için veritabanını `mongodump` ile, görselleri dosya kopyasıyla alın:

```bash
docker compose -f deploy/docker-compose.yaml exec -T mongo sh -c \
  'mongodump --quiet --archive --gzip -u "$MONGO_INITDB_ROOT_USERNAME" -p "$MONGO_INITDB_ROOT_PASSWORD" --authenticationDatabase admin --db CineVerse' \
  > cineverse-db.gz
tar czf cineverse-gorseller.tar.gz data/images
```

`deploy/.env` dosyasını da saklayın.

Klasör yedeğini geri yüklemek için servisler kapalıyken arşivi açın:

```bash
docker compose -f deploy/docker-compose.yaml down
sudo tar xzf cineverse-yedek.tar.gz
docker compose -f deploy/docker-compose.yaml up -d
```

`mongodump` yedeği servisler çalışırken yüklenir. `--drop`, yedekte bulunan koleksiyonların şimdiki içeriğini siler:

```bash
docker compose -f deploy/docker-compose.yaml exec -T mongo sh -c \
  'mongorestore --archive --gzip --drop -u "$MONGO_INITDB_ROOT_USERNAME" -p "$MONGO_INITDB_ROOT_PASSWORD" --authenticationDatabase admin' \
  < cineverse-db.gz
sudo tar xzf cineverse-gorseller.tar.gz
```

## Geliştirme

Java 25, Node.js 24 ve Docker gerekir.

```bash
# 1. MongoDB
docker run -d --name cineverse-mongo -p 127.0.0.1:27017:27017 mongo:8.0

# 2. Backend, http://localhost:8080 (görseller depo kökündeki data/images klasörüne yazılır)
cd backend
export CINEVERSE_REMEMBER_ME_KEY=yalnizca-gelistirme-icin-uzun-bir-anahtar
export CINEVERSE_ADMIN_USERNAME=admin CINEVERSE_ADMIN_EMAIL=admin@example.com CINEVERSE_ADMIN_PASSWORD=admin-parola
./mvnw spring-boot:run

# 3. Frontend, http://localhost:3000 (ayrı bir terminalde)
cd frontend
npm install
npm run dev
```

Frontend, backend adresini `NUXT_BACKEND_URL` değişkeninden alır; varsayılanı `http://localhost:8080`.

## Testler

```bash
cd backend && ./mvnw test        # Docker ister, MongoDB'yi kendisi başlatır
cd frontend && npm run typecheck
cd frontend && npm test          # birim testleri
cd frontend && npm run test:e2e  # Playwright; çalışan bir site ister
```

## Lisans

[GPL-3.0](LICENSE)
