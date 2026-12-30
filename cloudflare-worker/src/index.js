// MeowDex API — Cloudflare Worker
// POST /identifikasi { foto_base64, mime } -> kartu info kucing dari Gemini (tier gratis).
// Kunci GEMINI_API_KEY disimpan sebagai secret wrangler, tidak pernah ada di kode/APK.

const KELANGKAAN = ["Umum", "Langka", "Epik", "Legendaris"];
const MAKS_BASE64 = 4_000_000; // ±3 MB foto

const PROMPT = `Kamu adalah ensiklopedia kucing di game MeowDex. Lihat foto ini.
Foto ini sudah dipastikan berisi kucing. Tebak dugaan rasnya dengan jujur:
kucing jalanan/rumahan tanpa ciri ras jelas adalah "Kucing Domestik".
Jawab HANYA JSON valid tanpa markdown, format persis:
{
  "ras_dugaan": "nama ras atau Kucing Domestik",
  "keyakinan": "persentase seperti 70%",
  "ciri": "ciri fisik yang terlihat, 1 kalimat Bahasa Indonesia",
  "sifat": "sifat umum ras ini, 1 kalimat Bahasa Indonesia",
  "fakta": "satu fakta seru tentang ras/kucing ini, 1 kalimat Bahasa Indonesia",
  "kelangkaan": "salah satu dari: Umum, Langka, Epik, Legendaris (kucing domestik = Umum, ras murni langka = Epik/Legendaris)"
}`;

function json(data, status = 200) {
  return new Response(JSON.stringify(data), {
    status,
    headers: {
      "Content-Type": "application/json",
      "Access-Control-Allow-Origin": "*",
      "Access-Control-Allow-Methods": "GET, POST, OPTIONS",
      "Access-Control-Allow-Headers": "Content-Type",
    },
  });
}

export function normalisasiKartu(mentah) {
  const kartu = typeof mentah === "object" && mentah !== null ? mentah : {};
  let kelangkaan = String(kartu.kelangkaan || "Umum").trim();
  kelangkaan =
    KELANGKAAN.find((k) => k.toLowerCase() === kelangkaan.toLowerCase()) || "Umum";
  return {
    ras_dugaan: String(kartu.ras_dugaan || "Kucing Domestik").slice(0, 80),
    keyakinan: String(kartu.keyakinan || "—").slice(0, 20),
    ciri: String(kartu.ciri || "").slice(0, 300),
    sifat: String(kartu.sifat || "").slice(0, 300),
    fakta: String(kartu.fakta || "").slice(0, 300),
    kelangkaan,
  };
}

export function ambilJsonDariTeks(teks) {
  const bersih = String(teks || "")
    .replace(/```json/gi, "")
    .replace(/```/g, "")
    .trim();
  const awal = bersih.indexOf("{");
  const akhir = bersih.lastIndexOf("}");
  if (awal === -1 || akhir === -1) throw new Error("Tidak ada JSON");
  return JSON.parse(bersih.slice(awal, akhir + 1));
}

async function identifikasi(request, env) {
  if (!env.GEMINI_API_KEY) {
    return json({ error: "GEMINI_API_KEY belum diatur di Worker" }, 500);
  }
  let badan;
  try {
    badan = await request.json();
  } catch {
    return json({ error: "Badan permintaan bukan JSON" }, 400);
  }
  const foto = badan?.foto_base64;
  const mime = badan?.mime || "image/jpeg";
  if (typeof foto !== "string" || foto.length === 0) {
    return json({ error: "foto_base64 kosong" }, 400);
  }
  if (foto.length > MAKS_BASE64) {
    return json({ error: "Foto terlalu besar" }, 413);
  }
  if (!/^image\/(jpeg|png|webp)$/.test(mime)) {
    return json({ error: "mime tidak didukung" }, 400);
  }

  const model = env.GEMINI_MODEL || "gemini-2.5-flash-lite";
  const jawaban = await fetch(
    `https://generativelanguage.googleapis.com/v1beta/models/${model}:generateContent`,
    {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        "x-goog-api-key": env.GEMINI_API_KEY,
      },
      body: JSON.stringify({
        contents: [
          {
            parts: [
              { text: PROMPT },
              { inline_data: { mime_type: mime, data: foto } },
            ],
          },
        ],
        generationConfig: { temperature: 0.4, responseMimeType: "application/json" },
      }),
    }
  );

  if (!jawaban.ok) {
    // 429 = kuota gratis harian habis; aplikasi akan memakai kartu fallback.
    return json({ error: "Gemini menolak", status: jawaban.status }, 502);
  }
  const data = await jawaban.json();
  const teks = data?.candidates?.[0]?.content?.parts?.map((p) => p.text || "").join("") || "";
  try {
    return json(normalisasiKartu(ambilJsonDariTeks(teks)));
  } catch {
    return json({ error: "Jawaban AI tidak bisa dibaca" }, 502);
  }
}

export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    if (request.method === "OPTIONS") return json({ ok: true });
    if (url.pathname === "/" && request.method === "GET") {
      return json({ ok: true, layanan: "MeowDex API", endpoint: "POST /identifikasi" });
    }
    if (url.pathname === "/identifikasi" && request.method === "POST") {
      return identifikasi(request, env);
    }
    return json({ error: "Tidak ditemukan" }, 404);
  },
};
