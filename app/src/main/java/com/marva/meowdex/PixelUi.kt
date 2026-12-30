package com.marva.meowdex

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Palet mengikuti maskot kucing belang tiga: badan putih, kuping cokelat
// dan oranye, pipi merah muda, garis luar hitam. Rasa dialog Pokemon:
// latar krem hangat, kotak berbingkai hitam tebal, aksen oranye.
object Pixel {
    val Gelap = Color(0xFF1A1512)   // garis luar hitam maskot
    val Sedang = Color(0xFF784927)  // cokelat kuping
    val Terang = Color(0xFFEF9C99)  // merah muda pipi
    val Latar = Color(0xFFFFF1DE)   // krem hangat
    val Krem = Color(0xFFFFFDF8)    // putih badan
    val Merah = Color(0xFFD96C00)   // oranye kuping, digelapkan agar terbaca
    val Kuning = Color(0xFFF09450)  // oranye kuping asli maskot
    val Biru = Color(0xFF5C3A21)    // cokelat tua
}

/** Kotak dialog pixel berbingkai ganda, sudut kotak tanpa membulat. */
@Composable
fun KotakPixel(
    modifier: Modifier = Modifier,
    warnaLatar: Color = Pixel.Krem,
    isi: @Composable () -> Unit
) {
    Box(
        modifier
            .background(warnaLatar)
            .border(3.dp, Pixel.Gelap)
            .padding(3.dp)
            .border(1.dp, Pixel.Gelap)
            .padding(12.dp)
    ) { isi() }
}

@Composable
fun TeksPixel(
    teks: String,
    ukuran: Int = 14,
    warna: Color = Pixel.Gelap,
    tebal: Boolean = false,
    modifier: Modifier = Modifier
) {
    Text(
        text = teks,
        fontFamily = FontFamily.Monospace,
        fontSize = ukuran.sp,
        fontWeight = if (tebal) FontWeight.Bold else FontWeight.Normal,
        color = warna,
        modifier = modifier
    )
}

@Composable
fun TombolPixel(
    teks: String,
    modifier: Modifier = Modifier,
    warna: Color = Pixel.Sedang,
    aktif: Boolean = true,
    onKlik: () -> Unit
) {
    Box(
        modifier
            .background(if (aktif) warna else Pixel.Terang)
            .border(3.dp, Pixel.Gelap)
            .clickable(enabled = aktif) { onKlik() }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        TeksPixel(
            teks,
            ukuran = 15,
            warna = if (aktif) Pixel.Krem else Pixel.Gelap,
            tebal = true
        )
    }
}

/** Bar XP pixel: 10 kotak oranye, terisi sesuai progres. */
@Composable
fun BarXp(progres: Float, modifier: Modifier = Modifier) {
    Row(modifier) {
        val terisi = (progres.coerceIn(0f, 1f) * 10).toInt()
        repeat(10) { i ->
            Box(
                Modifier
                    .size(width = 14.dp, height = 12.dp)
                    .background(if (i < terisi) Pixel.Kuning else Pixel.Krem)
                    .border(1.dp, Pixel.Gelap)
            )
            Spacer(Modifier.width(2.dp))
        }
    }
}

/**
 * Maskot kucing belang tiga pixel kiriman Marva
 * (res/drawable-nodpi/kucing_maskot.png). FilterQuality.None menjaga
 * pixelnya tetap tajam saat diperbesar, tidak buram.
 */
@Composable
fun SpriteKucing(modifier: Modifier = Modifier) {
    Image(
        bitmap = ImageBitmap.imageResource(R.drawable.kucing_maskot),
        contentDescription = "MeowDex mascot cat",
        contentScale = ContentScale.Fit,
        filterQuality = FilterQuality.None,
        modifier = modifier.size(width = 144.dp, height = 180.dp)
    )
}

@Composable
fun LencanaKelangkaan(kelangkaan: String) {
    val warna = when (kelangkaan.lowercase()) {
        "legendary" -> Color(0xFFF8C800)
        "epic" -> Color(0xFFA848C8)
        "rare" -> Color(0xFF2850A8)
        else -> Pixel.Terang
    }
    // Lencana terang (Common pink, Legendary kuning) memakai teks gelap
    // agar tetap terbaca; Epic/Rare memakai teks krem.
    val warnaTeks = when (kelangkaan.lowercase()) {
        "epic", "rare" -> Pixel.Krem
        else -> Pixel.Gelap
    }
    Box(
        Modifier
            .background(warna)
            .border(2.dp, Pixel.Gelap)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        TeksPixel("★ ${kelangkaan.uppercase()}", ukuran = 11, warna = warnaTeks, tebal = true)
    }
}

@Composable
fun KepalaPixel(judul: String, sub: String) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(Pixel.Sedang)
            .border(3.dp, Pixel.Gelap)
            .padding(16.dp)
    ) {
        TeksPixel(judul, ukuran = 24, warna = Pixel.Krem, tebal = true)
        Spacer(Modifier.height(2.dp))
        TeksPixel(sub, ukuran = 12, warna = Pixel.Terang)
    }
}
