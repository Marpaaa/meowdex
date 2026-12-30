// MeowDex API — Cloudflare Worker
// POST /identifikasi { foto_base64, mime } -> kartu info kucing dari Gemini (tier gratis).
// Kunci GEMINI_API_KEY disimpan sebagai secret wrangler, tidak pernah ada di kode/APK.

const KELANGKAAN = ["Common", "Rare", "Epic", "Legendary"];
const MAKS_BASE64 = 4_000_000; // ±3 MB foto

const PROMPT = `You are the cat encyclopedia inside the MeowDex game. Look at this photo.
The photo is already confirmed to contain a cat. Guess its breed honestly:
a street or house cat with no clear breed traits is a "Domestic Cat".
Reply with ONLY valid JSON, no markdown, exactly this format:
{
  "ras_dugaan": "breed name or Domestic Cat",
  "keyakinan": "a percentage like 70%",
  "ciri": "visible physical traits, 1 sentence in English",
  "sifat": "typical personality of this breed, 1 sentence in English",
  "fakta": "one fun fact about this breed or cat, 1 sentence in English",
  "kelangkaan": "one of: Common, Rare, Epic, Legendary (domestic cat = Common, rare purebred = Epic/Legendary)"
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
  let kelangkaan = String(kartu.kelangkaan || "Common").trim();
  kelangkaan =
    KELANGKAAN.find((k) => k.toLowerCase() === kelangkaan.toLowerCase()) || "Common";
  return {
    ras_dugaan: String(kartu.ras_dugaan || "Domestic Cat").slice(0, 80),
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
  if (awal === -1 || akhir === -1) throw new Error("No JSON found");
  return JSON.parse(bersih.slice(awal, akhir + 1));
}

async function identifikasi(request, env) {
  if (!env.GEMINI_API_KEY) {
    return json({ error: "GEMINI_API_KEY is not set on the Worker" }, 500);
  }
  let badan;
  try {
    badan = await request.json();
  } catch {
    return json({ error: "Request body is not JSON" }, 400);
  }
  const foto = badan?.foto_base64;
  const mime = badan?.mime || "image/jpeg";
  if (typeof foto !== "string" || foto.length === 0) {
    return json({ error: "foto_base64 is empty" }, 400);
  }
  if (foto.length > MAKS_BASE64) {
    return json({ error: "Photo too large" }, 413);
  }
  if (!/^image\/(jpeg|png|webp)$/.test(mime)) {
    return json({ error: "Unsupported mime type" }, 400);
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
    return json({ error: "Gemini rejected the request", status: jawaban.status }, 502);
  }
  const data = await jawaban.json();
  const teks = data?.candidates?.[0]?.content?.parts?.map((p) => p.text || "").join("") || "";
  try {
    return json(normalisasiKartu(ambilJsonDariTeks(teks)));
  } catch {
    return json({ error: "Could not read the AI answer" }, 502);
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
    return json({ error: "Not found" }, 404);
  },
};
