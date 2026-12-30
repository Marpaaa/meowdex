// Uji logika Worker dengan mock fetch Gemini (tanpa jaringan, tanpa kunci asli).
import worker, { normalisasiKartu, ambilJsonDariTeks } from "../src/index.js";

let lulus = 0, gagal = 0;
function cek(nama, kondisi) {
  if (kondisi) { lulus++; console.log("OK  ", nama); }
  else { gagal++; console.log("GAGAL", nama); }
}

// Mock fetch global = Gemini
let panggilanTerakhir = null;
globalThis.fetch = async (url, opsi) => {
  panggilanTerakhir = { url, opsi };
  return {
    ok: true,
    status: 200,
    json: async () => ({
      candidates: [{
        content: {
          parts: [{
            text: JSON.stringify({
              ras_dugaan: "British Shorthair",
              keyakinan: "72%",
              ciri: "Thick grey fur, round cheeks.",
              sifat: "Calm and independent.",
              fakta: "This breed inspired the Cheshire Cat.",
              kelangkaan: "epic",
            }),
          }],
        },
      }],
    }),
  };
};

const env = { GEMINI_API_KEY: "kunci-uji-bukan-asli", GEMINI_MODEL: "gemini-2.5-flash-lite" };
const fotoKecil = Buffer.from("foto-palsu").toString("base64");

// 1. Health check
let res = await worker.fetch(new Request("https://x.workers.dev/"), env);
cek("GET / sehat", res.status === 200);

// 2. Identifikasi sukses
res = await worker.fetch(new Request("https://x.workers.dev/identifikasi", {
  method: "POST",
  headers: { "Content-Type": "application/json" },
  body: JSON.stringify({ foto_base64: fotoKecil, mime: "image/jpeg" }),
}), env);
const kartu = await res.json();
cek("POST /identifikasi 200", res.status === 200);
cek("ras terbaca", kartu.ras_dugaan === "British Shorthair");
cek("kelangkaan dinormalisasi", kartu.kelangkaan === "Epic");
cek("kunci dikirim via header, bukan URL",
  panggilanTerakhir.opsi.headers["x-goog-api-key"] === env.GEMINI_API_KEY &&
  !panggilanTerakhir.url.includes(env.GEMINI_API_KEY));

// 3. Tanpa kunci -> 500
res = await worker.fetch(new Request("https://x.workers.dev/identifikasi", {
  method: "POST", body: JSON.stringify({ foto_base64: fotoKecil }),
}), {});
cek("tanpa GEMINI_API_KEY -> 500", res.status === 500);

// 4. Foto kosong -> 400
res = await worker.fetch(new Request("https://x.workers.dev/identifikasi", {
  method: "POST", body: JSON.stringify({}),
}), env);
cek("foto kosong -> 400", res.status === 400);

// 5. Foto kebesaran -> 413
res = await worker.fetch(new Request("https://x.workers.dev/identifikasi", {
  method: "POST", body: JSON.stringify({ foto_base64: "a".repeat(4_000_001) }),
}), env);
cek("foto terlalu besar -> 413", res.status === 413);

// 6. Kuota Gemini habis (429) -> 502 agar aplikasi fallback
globalThis.fetch = async () => ({ ok: false, status: 429, json: async () => ({}) });
res = await worker.fetch(new Request("https://x.workers.dev/identifikasi", {
  method: "POST", body: JSON.stringify({ foto_base64: fotoKecil }),
}), env);
cek("Gemini 429 -> 502 fallback", res.status === 502);

// 7. Parser JSON tahan markdown
cek("ambilJsonDariTeks tahan ```json",
  ambilJsonDariTeks('```json\n{"ras_dugaan":"Persia"}\n```').ras_dugaan === "Persia");
cek("normalisasi kelangkaan aneh -> Common",
  normalisasiKartu({ kelangkaan: "Mythic" }).kelangkaan === "Common");

// 8. Rute tidak dikenal -> 404
res = await worker.fetch(new Request("https://x.workers.dev/ngawur"), env);
cek("rute asing -> 404", res.status === 404);

console.log(`\n${lulus} lulus, ${gagal} gagal`);
process.exit(gagal ? 1 : 0);
