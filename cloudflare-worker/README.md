# Cgrkn's Cosmetics — Cloudflare Worker + R2 Sync Servisi

Bu klasör, **Cgrkn's Cosmetics** modunu kullanan tüm oyuncuların hangi sunucuda oynarlarsa oynasınlar birbirlerinin **2048x2048 HD skinlerini, pelerinlerini, sohbet 2B kafa ikonlarını ve isim etiketi (nametag) rozetlerini** görebilmesini sağlayan sıfır maliyetli (Cloudflare Free Tier) R2 + Worker servisidir.

## Kurulum (3 Komut)

1. Cloudflare hesabına giriş yap ve R2 bucket oluştur:
   ```bash
   cd cloudflare-worker
   npx wrangler login
   npx wrangler r2 bucket create cgrkns-cosmetics
   ```
2. Worker'ı yayınla:
   ```bash
   npx wrangler deploy
   ```
3. Çıktıda verilen `https://cgrkns-cosmetics-sync.<hesabin>.workers.dev` adresini oyun içinde **`K` → `Bulut Eşitleme (Cloud Sync)`** kutusuna (veya `config/cgrknshdskins/config.json` içindeki `syncApiUrl` alanına) yapıştır!

> **Not:** Mod yayınlanırken herkesin tek tıkla hazır bağlanması için `CloudflareSyncManager.DEFAULT_SYNC_API_URL` sabitine kendi yayınladığın Worker adresini yazman yeterlidir.
