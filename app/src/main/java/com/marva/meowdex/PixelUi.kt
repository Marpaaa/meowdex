package com.marva.meowdex

import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Palet retro Game Boy / Pokemon generasi awal.
object Pixel {
    val Gelap = Color(0xFF0F380F)
    val Sedang = Color(0xFF306230)
    val Terang = Color(0xFF8BAC0F)
    val Latar = Color(0xFFE0F8D0)
    val Krem = Color(0xFFF8F8E8)
    val Merah = Color(0xFFD82800)
    val Kuning = Color(0xFFF8C800)
    val Biru = Color(0xFF2850A8)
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
        TeksPixel(teks, ukuran = 15, warna = Pixel.Krem, tebal = true)
    }
}

/** Bar XP pixel: 10 kotak, terisi sesuai progres. */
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

// Sprite kucing pixel digambar dengan kode (bukan aset berhak cipta).
// . = kosong, # = gelap, o = oranye, w = putih, p = pink
private val SPRITE_KUCING = listOf(
    "..##..........##..",
    ".#oo#........#oo#.",
    ".#opo#......#opo#.",
    ".#ooo######ooo#...",
    "..#oooooooooo#....",
    ".#oooooooooooo#...",
    "#oo##oooooo##oo#..",
    "#oo##oooooo##oo#..",
    "#oooooooooooooo#..",
    ".#ooowwwwwwooo#...",
    "..#owwpwwpwwwo#...",
    "...#owwwwwwwwo#...",
    "....##########....",
    "..##..........##.."
)

@Composable
fun SpriteKucing(modifier: Modifier = Modifier, skalaWarna: Color = Color(0xFFF0A030)) {
    Canvas(modifier.size(144.dp)) {
        val baris = SPRITE_KUCING.size
        val kolom = SPRITE_KUCING.maxOf { it.length }
        val sel = minOf(size.width / kolom, size.height / baris)
        SPRITE_KUCING.forEachIndexed { y, garis ->
            garis.forEachIndexed { x, c ->
                val warna = when (c) {
                    '#' -> Pixel.Gelap
                    'o' -> skalaWarna
                    'w' -> Pixel.Krem
                    'p' -> Color(0xFFF080A0)
                    else -> null
                }
                if (warna != null) {
                    drawRect(
                        color = warna,
                        topLeft = Offset(x * sel, y * sel),
                        size = Size(sel + 1f, sel + 1f)
                    )
                }
            }
        }
    }
}

@Composable
fun LencanaKelangkaan(kelangkaan: String) {
    val warna = when (kelangkaan.lowercase()) {
        "legendaris" -> Pixel.Kuning
        "epik" -> Color(0xFFA848C8)
        "langka" -> Pixel.Biru
        else -> Pixel.Terang
    }
    Box(
        Modifier
            .background(warna)
            .border(2.dp, Pixel.Gelap)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        TeksPixel("★ ${kelangkaan.uppercase()}", ukuran = 11, warna = Pixel.Krem, tebal = true)
    }
}

@Composable
fun KepalaPixel(judul: String, sub: String) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(Pixel.Gelap)
            .padding(16.dp)
    ) {
        TeksPixel(judul, ukuran = 24, warna = Pixel.Latar, tebal = true)
        Spacer(Modifier.height(2.dp))
        TeksPixel(sub, ukuran = 12, warna = Pixel.Terang)
    }
}
