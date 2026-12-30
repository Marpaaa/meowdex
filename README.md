# MeowDex — Quest Kucing Pixel

Game Android bertema pixel retro: keluar rumah, selesaikan quest harian
**foto 3 kucing**, dan kumpulkan kartu koleksinya ala Pokedex.

- Kamera + **ML Kit Image Labeling** (offline) memastikan foto benar-benar kucing.
  Bukan kucing = tidak dihitung, ada pesan pixel-nya.
- Sesudah terdeteksi kucing, foto terkompresi dikirim ke **Cloudflare Worker**
  yang bertanya ke **Gemini Flash-Lite** (tier gratis): dugaan ras, ciri, sifat,
  fakta, dan kelangkaan ala game (Common/Rare/Epic/Legendary).
- Kartu koleksi muncul dengan animasi "TERTANGKAP!", tersimpan di Room
  (foto, tanggal, info, XP). Ada halaman Koleksi, detail kartu,
  XP + level + streak hari, dan bonus XP saat quest selesai.
- Alamat Worker publik sudah **tertanam sebagai bawaan di APK**
  (`https://meowdex-api.spk-indah-logistik.workers.dev`), jadi kartu AI
  langsung jalan tanpa isi manual. Yang tertanam hanya URL publik,
  **bukan kunci API** — kunci Gemini tetap secret di Cloudflare.
- Koleksi bisa dihapus (tombol DELETE di detail kartu atau tekan lama
  kartu di grid, dengan konfirmasi): kartu dan file fotonya hilang,
  tetapi XP, level, streak, dan progres quest hari itu tidak turun.
- Ikon aplikasi di launcher memakai maskot kucing belang tiga yang sama.
- Offline / kuota gratis habis? Kartu fallback
  "Domestic Cat" tetap tersimpan dan quest tetap dihitung.
- Tema pixel ala Pokemon mengikuti maskot kucing belang tiga: latar krem
  hangat, aksen oranye kuping, cokelat, merah muda pipi, kotak dialog
  berbingkai hitam ganda, tombol kotak oranye/cokelat, bar XP oranye.

Teks di dalam aplikasi dan kartu AI memakai Bahasa Inggris.

Semua gratis: Android Studio, ML Kit, Cloudflare Workers tier gratis,
dan Gemini API tier gratis (tanpa kartu kredit).

## Cara build APK (Android Studio)

1. Buka folder project ini di Android Studio (Open).
2. Pastikan **Gradle JDK 17**: Settings → Build, Execution, Deployment →
   Build Tools → Gradle → Gradle JDK → pilih JDK 17.
3. Tunggu Gradle sync selesai (butuh internet untuk unduh dependency).
4. Sambungkan HP (USB debugging) lalu Run, atau Build → Build APK(s)
   untuk membuat file APK.
5. Saat pertama membuka aplikasi, izinkan **izin kamera**.

Aplikasi langsung bisa dimainkan dan kartu AI langsung memakai alamat
Worker bawaan yang tertanam di APK, jadi tidak perlu mengisi apa pun.
Menu **SETTINGS** hanya untuk mengganti alamat Worker (misalnya deploy
sendiri); mengosongkan kolomnya lalu SAVE mengembalikan aplikasi ke
alamat bawaan.

## Cara deploy Worker + kunci Gemini gratis

1. Buat kunci Gemini gratis di **Google AI Studio**
   (https://aistudio.google.com/apikey): masuk dengan akun Google,
   klik *Create API key*. Tidak perlu kartu kredit.
   **Jangan kirim kunci itu lewat chat** — kunci hanya dimasukkan
   ke Cloudflare sebagai secret di langkah 3.
2. Masuk folder `cloudflare-worker`, lalu login dan deploy:

   ```
   cd cloudflare-worker
   npx wrangler login
   npx wrangler deploy
   ```

3. Simpan kunci sebagai secret (wrangler akan meminta tempel kuncinya):

   ```
   npx wrangler secret put GEMINI_API_KEY
   ```

4. Bila alamat hasil deploy berbeda dari bawaan APK, isi alamat itu
   di aplikasi menu **SETTINGS** → SAVE. Bila sama, tidak perlu
   mengisi apa pun. Mengosongkan kolom SETTINGS lalu SAVE selalu
   mengembalikan aplikasi ke alamat bawaan.
5. Cek sehat: buka alamat Worker di browser, harus muncul JSON `ok: true`.

Detail Worker ada di `cloudflare-worker/README.md`.

## Catatan tier gratis & batasan

- Gemini tier gratis punya **kuota harian** (ratusan request/hari untuk
  Flash-Lite, cukup untuk main). Kuota habis = request ditolak sampai
  reset, **bukan ditagih**, karena tidak ada metode pembayaran.
  Aplikasi otomatis memakai kartu fallback saat itu.
- Di tier gratis, foto yang dikirim **dapat dipakai Google untuk
  melatih model mereka**. Foto kucing jalanan aman; jangan foto
  yang bersifat pribadi.
- Dugaan ras dari AI **bukan kepastian**: kucing kampung hampir selalu
  "Domestic Cat", dan ras murni pun bisa meleset. Anggap saja
  kartu game, bukan sertifikat silsilah.
- Foto koleksi tersimpan lokal di HP (Room + file internal),
  tidak diunggah ke mana-mana selain foto terkompresi ke Worker
  saat identifikasi.

## Struktur

- `app/` — Android Kotlin + Jetpack Compose + CameraX + ML Kit + Room
  (package `com.marva.meowdex`)
- `cloudflare-worker/` — Worker API identifikasi (tanpa database)
