# MeowDex API (Cloudflare Worker)

Jembatan aman antara aplikasi MeowDex dan Gemini: aplikasi mengirim foto
terkompresi, Worker yang memegang kunci API dan bertanya ke Gemini
Flash-Lite (vision, tier gratis), lalu mengembalikan kartu info kucing
sebagai JSON. Tanpa database.

## Endpoint

- `GET /` — cek sehat.
- `POST /identifikasi` — badan `{ "foto_base64": "...", "mime": "image/jpeg" }`,
  jawaban `{ ras_dugaan, keyakinan, ciri, sifat, fakta, kelangkaan }`.
  Foto dibatasi ±3 MB; mime yang didukung jpeg/png/webp.
  Gemini menolak/kuota habis = HTTP 502, aplikasi memakai kartu fallback.

## Deploy

1. Buat kunci gratis di Google AI Studio (https://aistudio.google.com/apikey),
   tanpa kartu kredit. Jangan kirim kunci lewat chat.
2. `npx wrangler login`
3. `npx wrangler deploy`
4. `npx wrangler secret put GEMINI_API_KEY` lalu tempel kuncinya saat diminta.
5. Isi alamat Worker (contoh `https://meowdex-api.namamu.workers.dev`)
   di aplikasi MeowDex menu PENGATURAN.

Model diatur lewat var `GEMINI_MODEL` di `wrangler.toml`
(bawaan `gemini-2.5-flash-lite`).

## Uji lokal

```
npm test
```

Menguji logika Worker dengan mock Gemini, tanpa jaringan dan tanpa kunci asli.
