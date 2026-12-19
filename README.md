<div align="center">
 
<img src="branding/title_banner.png" alt="Cgrkn's Cosmetics" width="540" />
 
# Cgrkn's Cosmetics
 
**Minecraft için HD skin, HD pelerin ve çok oyunculu kozmetik eşitleme modu.**
 
[![Minecraft](https://img.shields.io/badge/Minecraft-26.4.1-52A535?style=flat-square&logo=minecraft&logoColor=white)](https://fabricmc.net/)
[![Fabric](https://img.shields.io/badge/Fabric-Client--Only-DBD0B4?style=flat-square)](https://fabricmc.net/)
[![Java](https://img.shields.io/badge/Java-25_LTS-ED8B00?style=flat-square&logo=openjdk&logoColor=white)](https://adoptium.net/)
[![License](https://img.shields.io/badge/License-Apache_2.0-3B82F6?style=flat-square)](LICENSE)
 
</div>
 
Vanilla arayüz estetiğini bozmadan karakterini 2048x2048'e kadar HD skinler ve pelerinlerle özelleştir. Sunucuda mod kurulu olmasa bile, modu kullanan oyuncular birbirlerinin kozmetiklerini görür.
 
<div align="center">
  <img src="docs/screenshots/01-hd-skin-gui.png" alt="Skin menüsü" width="760" />
</div>
 
## Özellikler
 
- **HD Skin:** `64x64`'ten `2048x2048`'e kadar skin desteği. Klasik (Steve) ve İnce (Alex) kol modelleri arasında geçiş yapabilirsin.
- **Pelerinler:** 36 resmi Minecraft pelerini ve özel HD pelerin yükleme (`2:1`, OptiFine veya kare `.png`). 3B pelerin ve Elitra önizlemesi dahildir.
- **Sohbet Kafaları:** Her sohbet mesajının başında, gönderenin aktif skinini yansıtan 2B kafa ikonu gösterilir. Özel sunucu sohbet formatları ve Sodium, ImmediatelyFast, TRender ile uyumludur.
- **F5 Nametag ve Rozet:** 3. şahıs kamerasında kendi isim etiketini görebilirsin. Modu kullanan oyuncuların etiketinde ve `TAB` listesinde mod rozeti yer alır.
- **Çok Oyunculu Eşitleme:** Cloudflare Worker + R2 ile her sunucuda çalışır. Aynı dosya iki kez yüklenmez (SHA-256) ve Cloudflare ücretsiz katmanında çalışır.
 
<details>
<summary><b>Daha fazla ekran görüntüsü</b></summary>
<br />
 
| Pelerin Vitrini | F5 Nametag | Sohbet Kafaları |
| :---: | :---: | :---: |
| <img src="docs/screenshots/02-capes-3d-showcase.png" width="260" /> | <img src="docs/screenshots/03-f5-nametag-badge.png" width="260" /> | <img src="docs/screenshots/04-chat-player-heads.png" width="260" /> |
 
<div align="center">
  <img src="docs/screenshots/05-multiplayer-r2-sync.png" alt="Eşitleme ayarları" width="560" />
</div>
 
</details>
 
## Kurulum
 
**Gereksinimler:** Minecraft `26.4.1`, Fabric Loader `0.20.1+`, Fabric API, Java 25.
 
1. Modun `.jar` dosyasını Fabric API ile birlikte `mods` klasörüne kopyala.
2. Oyunda **`K`** tuşuna bas. Tuş, *Ayarlar → Kontroller → Tuş Atamaları* bölümünden değiştirilebilir.
3. **Skin:** `Skinler` sekmesinde **PNG İçe Aktar**'a tıkla veya dosyayı menüye sürükle. Kol tipini seçip **Uygula**'ya bas.
4. **Pelerin:** `Pelerinler` sekmesinden bir pelerin seç ve **Pelerini Tak**'a bas.
 
<details>
<summary><b>Yerel klasör yapısı</b></summary>
 
```text
config/cgrknshdskins/
├── config.json        # Seçili skin, model tipi, pelerin ve ayarlar
├── sync_token.key     # Yerel üretilen eşitleme anahtarı
├── skins/             # İçe aktarılan skinler
├── capes/
│   ├── custom/        # Yüklenen özel pelerinler
│   └── cache/         # İndirilen resmi pelerinler
└── sync_cache/        # Diğer oyuncuların önbelleklenen dokuları
```
 
</details>
 
## Eşitleme Sunucusu (Cloudflare Worker + R2)
 
Kendi eşitleme servisini kurmak için:
 
```bash
cd cloudflare-worker
npx wrangler login
npx wrangler r2 bucket create cgrkns-cosmetics
npx wrangler deploy
```
 
Ardından `https://cgrkns-cosmetics-sync.<hesap>.workers.dev` adresini oyunda **`K` → `Sync & Ayarlar`** ekranına yapıştırıp **Test Et & Eşitle**'ye bas. Adresi herkes için varsayılan yapmak istersen `CloudflareSyncManager.DEFAULT_SYNC_API_URL` sabitini güncelle.
 
## Geliştirme
 
JDK 25 gereklidir.
 
```bash
./gradlew build       # build/libs/cgrknscosmetics-1.0.0.jar
./gradlew runClient   # Geliştirici istemcisini başlatır
```
 
## Yol Haritası
 
- [x] HD skin desteği ve Klasik/İnce model geçişi
- [x] 3B vitrin arayüzü
- [x] Sohbet kafa ikonları
- [x] 36 resmi pelerin, özel pelerin yükleme ve 3B Elitra önizlemesi
- [x] F5 nametag ve mod rozeti
- [x] Cloudflare Worker + R2 eşitleme
- [ ] 3B animasyonlu kanat sistemi (Dragon / Angel Wings, özel Elitra)
 
## Lisans
 
[Apache License 2.0](LICENSE) kapsamında lisanslanmıştır.