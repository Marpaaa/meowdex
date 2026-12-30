package com.marva.meowdex

import android.content.Context
import android.graphics.Bitmap
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class InfoKucing(
    val ras: String,
    val keyakinan: String,
    val ciri: String,
    val sifat: String,
    val fakta: String,
    val kelangkaan: String,
    val sumber: String
)

object Pengaturan {
    private const val PREF = "meowdex"
    private const val KUNCI_URL = "url_worker"

    fun urlWorker(context: Context): String =
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .getString(KUNCI_URL, "") ?: ""

    fun simpanUrlWorker(context: Context, url: String) {
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .edit().putString(KUNCI_URL, url.trim().trimEnd('/')).apply()
    }
}

object ApiKucing {

    fun fallback(): InfoKucing = InfoKucing(
        ras = "Kucing Domestik",
        keyakinan = "—",
        ciri = "Kucing kampung/rumahan yang tangguh dan adaptif.",
        sifat = "Mandiri, penasaran, dan jago berburu.",
        fakta = "Kucing bisa tidur 12–16 jam sehari untuk menghemat energi berburu.",
        kelangkaan = "Umum",
        sumber = "fallback"
    )

    /** Kirim foto ke Cloudflare Worker. Null bila belum diatur/offline/kuota habis. */
    suspend fun identifikasi(context: Context, bitmap: Bitmap): InfoKucing? =
        withContext(Dispatchers.IO) {
            val basis = Pengaturan.urlWorker(context)
            if (basis.isBlank()) return@withContext null
            try {
                val kecil = perkecil(bitmap, 768)
                val baos = ByteArrayOutputStream()
                kecil.compress(Bitmap.CompressFormat.JPEG, 80, baos)
                val b64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
                val badan = JSONObject()
                    .put("foto_base64", b64)
                    .put("mime", "image/jpeg")
                    .toString()

                val koneksi = URL("$basis/identifikasi").openConnection() as HttpURLConnection
                koneksi.requestMethod = "POST"
                koneksi.connectTimeout = 15000
                koneksi.readTimeout = 30000
                koneksi.doOutput = true
                koneksi.setRequestProperty("Content-Type", "application/json")
                koneksi.outputStream.use { it.write(badan.toByteArray(Charsets.UTF_8)) }

                if (koneksi.responseCode != 200) return@withContext null
                val teks = koneksi.inputStream.bufferedReader().use { it.readText() }
                val j = JSONObject(teks)
                InfoKucing(
                    ras = j.optString("ras_dugaan", "Kucing Domestik"),
                    keyakinan = j.optString("keyakinan", "—"),
                    ciri = j.optString("ciri", ""),
                    sifat = j.optString("sifat", ""),
                    fakta = j.optString("fakta", ""),
                    kelangkaan = j.optString("kelangkaan", "Umum"),
                    sumber = "ai"
                )
            } catch (e: Exception) {
                null
            }
        }

    private fun perkecil(bitmap: Bitmap, maks: Int): Bitmap {
        val sisi = maxOf(bitmap.width, bitmap.height)
        if (sisi <= maks) return bitmap
        val skala = maks.toFloat() / sisi
        return Bitmap.createScaledBitmap(
            bitmap,
            (bitmap.width * skala).toInt().coerceAtLeast(1),
            (bitmap.height * skala).toInt().coerceAtLeast(1),
            true
        )
    }
}
