package com.marva.meowdex

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

private enum class Layar { BERANDA, KAMERA, HASIL, KOLEKSI, DETAIL, PENGATURAN }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { AplikasiMeowDex() }
    }
}

@Composable
private fun AplikasiMeowDex() {
    val context = LocalContext.current
    val dao = remember { MeowDatabase.ambil(context).dao() }
    val daftar by dao.semua().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()

    var layar by remember { mutableStateOf(Layar.BERANDA) }
    var pesan by remember { mutableStateOf<String?>(null) }
    var memproses by remember { mutableStateOf(false) }
    var hasilTerakhir by remember { mutableStateOf<Tangkapan?>(null) }
    var bonusQuest by remember { mutableStateOf(false) }
    var dipilih by remember { mutableStateOf<Tangkapan?>(null) }

    var izinKamera by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val mintaIzin = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { diberikan ->
        izinKamera = diberikan
        if (diberikan) layar = Layar.KAMERA
        else pesan = "Camera permission denied. MeowDex needs the camera to snap cats!"
    }

    fun bukaKamera() {
        if (izinKamera) layar = Layar.KAMERA
        else mintaIzin.launch(Manifest.permission.CAMERA)
    }

    fun prosesFoto(bitmap: Bitmap) {
        memproses = true
        pesan = null
        scope.launch {
            val kucing = periksaKucing(bitmap)
            if (!kucing) {
                memproses = false
                layar = Layar.BERANDA
                pesan = "Hmm... that's not a cat! Quest progress unchanged. Go find a real cat out there!"
                return@launch
            }
            val info = ApiKucing.identifikasi(context, bitmap) ?: ApiKucing.fallback()
            val jalur = simpanFoto(context, bitmap)
            val hariIniSebelum = AturanGame.jumlahHariIni(daftar)
            val xpDasar = AturanGame.xpKelangkaan(info.kelangkaan)
            val dapatBonus = hariIniSebelum + 1 == AturanGame.TARGET_QUEST
            val tangkapan = Tangkapan(
                jalurFoto = jalur,
                waktu = System.currentTimeMillis(),
                ras = info.ras,
                keyakinan = info.keyakinan,
                ciri = info.ciri,
                sifat = info.sifat,
                fakta = info.fakta,
                kelangkaan = info.kelangkaan,
                xp = xpDasar + if (dapatBonus) AturanGame.BONUS_QUEST else 0,
                sumber = info.sumber
            )
            val id = withContext(Dispatchers.IO) { dao.tambah(tangkapan) }
            hasilTerakhir = tangkapan.copy(id = id)
            bonusQuest = dapatBonus
            memproses = false
            layar = Layar.HASIL
        }
    }

    Box(Modifier.fillMaxSize().background(Pixel.Latar)) {
        Column(Modifier.fillMaxSize()) {
            KepalaPixel("MEOWDEX", "Pixel Cat Quest — go outside, catch cats!")
            Box(Modifier.weight(1f)) {
                when (layar) {
                    Layar.BERANDA -> LayarBeranda(
                        daftar = daftar,
                        pesan = pesan,
                        onKamera = { bukaKamera() },
                        onKoleksi = { layar = Layar.KOLEKSI },
                        onPengaturan = { layar = Layar.PENGATURAN }
                    )
                    Layar.KAMERA -> LayarKamera(
                        onFoto = { prosesFoto(it) },
                        onBatal = { layar = Layar.BERANDA }
                    )
                    Layar.HASIL -> hasilTerakhir?.let { t ->
                        LayarHasil(
                            t = t,
                            bonus = bonusQuest,
                            onKameraLagi = { bukaKamera() },
                            onKoleksi = { layar = Layar.KOLEKSI },
                            onBeranda = { layar = Layar.BERANDA }
                        )
                    }
                    Layar.KOLEKSI -> LayarKoleksi(
                        daftar = daftar,
                        onPilih = { dipilih = it; layar = Layar.DETAIL },
                        onKembali = { layar = Layar.BERANDA }
                    )
                    Layar.DETAIL -> dipilih?.let { t ->
                        LayarDetail(t = t, onKembali = { layar = Layar.KOLEKSI })
                    }
                    Layar.PENGATURAN -> LayarPengaturan(
                        onKembali = { layar = Layar.BERANDA }
                    )
                }
                if (memproses) {
                    Column(
                        Modifier.fillMaxSize().background(Pixel.Latar),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        SpriteKucing()
                        Spacer(Modifier.height(12.dp))
                        CircularProgressIndicator(color = Pixel.Sedang)
                        Spacer(Modifier.height(12.dp))
                        TeksPixel("Checking... is that a cat?", tebal = true)
                        TeksPixel("ML Kit + AI at work", ukuran = 12)
                    }
                }
            }
        }
    }
}

@Composable
private fun LayarBeranda(
    daftar: List<Tangkapan>,
    pesan: String?,
    onKamera: () -> Unit,
    onKoleksi: () -> Unit,
    onPengaturan: () -> Unit
) {
    val totalXp = daftar.sumOf { it.xp }
    val level = AturanGame.levelDariXp(totalXp)
    val hariIni = AturanGame.jumlahHariIni(daftar)
    val streak = AturanGame.streakHari(daftar)
    val questSelesai = hariIni >= AturanGame.TARGET_QUEST

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        SpriteKucing()
        Spacer(Modifier.height(8.dp))
        KotakPixel(Modifier.fillMaxWidth()) {
            Column {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TeksPixel("LEVEL $level", tebal = true)
                    TeksPixel("$totalXp XP", tebal = true)
                }
                Spacer(Modifier.height(6.dp))
                BarXp(AturanGame.progresLevel(totalXp))
                Spacer(Modifier.height(6.dp))
                TeksPixel(
                    "Collection: ${daftar.size} cats   Streak: $streak days",
                    ukuran = 12
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        KotakPixel(Modifier.fillMaxWidth()) {
            Column {
                TeksPixel("TODAY'S QUEST", tebal = true, warna = Pixel.Merah)
                Spacer(Modifier.height(6.dp))
                TeksPixel("Snap ${AturanGame.TARGET_QUEST} cats outside!")
                Spacer(Modifier.height(8.dp))
                Row {
                    repeat(AturanGame.TARGET_QUEST) { i ->
                        Box(
                            Modifier.size(34.dp)
                                .background(if (i < hariIni) Pixel.Kuning else Pixel.Krem)
                                .border(2.dp, Pixel.Gelap),
                            contentAlignment = Alignment.Center
                        ) {
                            TeksPixel(if (i < hariIni) "🐾" else "?", tebal = true)
                        }
                        Spacer(Modifier.size(8.dp))
                    }
                    TeksPixel(
                        "  $hariIni/${AturanGame.TARGET_QUEST}",
                        tebal = true,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
                Spacer(Modifier.height(8.dp))
                TeksPixel(
                    if (questSelesai) "Quest complete! Bonus +${AturanGame.BONUS_QUEST} XP added. New quest tomorrow!"
                    else "Complete it for a +${AturanGame.BONUS_QUEST} XP bonus",
                    ukuran = 12
                )
            }
        }
        if (pesan != null) {
            Spacer(Modifier.height(14.dp))
            KotakPixel(Modifier.fillMaxWidth()) { TeksPixel(pesan) }
        }
        Spacer(Modifier.height(18.dp))
        TombolPixel("📷  SNAP A CAT!", Modifier.fillMaxWidth(), warna = Pixel.Merah) { onKamera() }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth()) {
            TombolPixel("COLLECTION", Modifier.weight(1f)) { onKoleksi() }
            Spacer(Modifier.size(10.dp))
            TombolPixel("SETTINGS", Modifier.weight(1f), warna = Pixel.Biru) { onPengaturan() }
        }
    }
}

@Composable
private fun LayarKamera(onFoto: (Bitmap) -> Unit, onBatal: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var menjepret by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        KotakPixel(Modifier.fillMaxWidth()) {
            TeksPixel("Point at a cat and snap! ML Kit will make sure it's really a cat.")
        }
        Spacer(Modifier.height(12.dp))
        Box(
            Modifier.fillMaxWidth().weight(1f).border(3.dp, Pixel.Gelap)
        ) {
            AndroidView(
                factory = { ctx ->
                    val previewView = PreviewView(ctx)
                    val future = ProcessCameraProvider.getInstance(ctx)
                    future.addListener({
                        val provider = future.get()
                        val preview = Preview.Builder().build().also {
                            it.setSurfaceProvider(previewView.surfaceProvider)
                        }
                        val capture = ImageCapture.Builder()
                            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                            .build()
                        imageCapture = capture
                        try {
                            provider.unbindAll()
                            provider.bindToLifecycle(
                                lifecycleOwner,
                                CameraSelector.DEFAULT_BACK_CAMERA,
                                preview,
                                capture
                            )
                        } catch (e: Exception) {
                            // Kamera tidak tersedia; tombol jepret tidak akan menghasilkan foto.
                        }
                    }, ContextCompat.getMainExecutor(ctx))
                    previewView
                },
                modifier = Modifier.fillMaxSize()
            )
        }
        Spacer(Modifier.height(12.dp))
        TombolPixel(
            if (menjepret) "SNAPPING..." else "● SNAP!",
            Modifier.fillMaxWidth(),
            warna = Pixel.Merah,
            aktif = !menjepret && imageCapture != null
        ) {
            val capture = imageCapture ?: return@TombolPixel
            menjepret = true
            scope.launch {
                try {
                    val bitmap = jepret(capture, context)
                    onFoto(bitmap)
                } catch (e: Exception) {
                    menjepret = false
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        TombolPixel("CANCEL", Modifier.fillMaxWidth(), warna = Pixel.Sedang) { onBatal() }
    }
}

private suspend fun jepret(capture: ImageCapture, context: android.content.Context): Bitmap =
    suspendCancellableCoroutine { cont ->
        capture.takePicture(
            ContextCompat.getMainExecutor(context),
            object : ImageCapture.OnImageCapturedCallback() {
                override fun onCaptureSuccess(image: ImageProxy) {
                    try {
                        val buffer = image.planes[0].buffer
                        val bytes = ByteArray(buffer.remaining())
                        buffer.get(bytes)
                        var bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                        val rotasi = image.imageInfo.rotationDegrees
                        if (rotasi != 0) {
                            val matrix = Matrix().apply { postRotate(rotasi.toFloat()) }
                            bitmap = Bitmap.createBitmap(
                                bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true
                            )
                        }
                        image.close()
                        cont.resume(bitmap)
                    } catch (e: Exception) {
                        image.close()
                        cont.resumeWithException(e)
                    }
                }

                override fun onError(exception: ImageCaptureException) {
                    cont.resumeWithException(exception)
                }
            }
        )
    }

private suspend fun periksaKucing(bitmap: Bitmap): Boolean =
    suspendCancellableCoroutine { cont ->
        val labeler = ImageLabeling.getClient(ImageLabelerOptions.DEFAULT_OPTIONS)
        labeler.process(InputImage.fromBitmap(bitmap, 0))
            .addOnSuccessListener { labels ->
                val kucing = labels.any { label ->
                    val teks = label.text.lowercase()
                    label.confidence >= 0.5f &&
                        (teks.contains("cat") || teks.contains("kitten") || teks.contains("felidae"))
                }
                cont.resume(kucing)
            }
            .addOnFailureListener { cont.resume(false) }
    }

private suspend fun simpanFoto(context: android.content.Context, bitmap: Bitmap): String =
    withContext(Dispatchers.IO) {
        val folder = File(context.filesDir, "foto").apply { mkdirs() }
        val berkas = File(folder, "kucing_${System.currentTimeMillis()}.jpg")
        FileOutputStream(berkas).use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 85, out)
        }
        berkas.absolutePath
    }

@Composable
private fun FotoKucing(jalur: String, modifier: Modifier = Modifier) {
    val bitmap = remember(jalur) {
        try { BitmapFactory.decodeFile(jalur) } catch (e: Exception) { null }
    }
    if (bitmap != null) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = "Cat photo",
            contentScale = ContentScale.Crop,
            modifier = modifier
        )
    } else {
        Box(modifier.background(Pixel.Terang), contentAlignment = Alignment.Center) {
            SpriteKucing(Modifier.size(72.dp))
        }
    }
}

@Composable
private fun KartuKucing(t: Tangkapan) {
    KotakPixel(Modifier.fillMaxWidth()) {
        Column {
            FotoKucing(
                t.jalurFoto,
                Modifier.fillMaxWidth().aspectRatio(4f / 3f).border(2.dp, Pixel.Gelap)
            )
            Spacer(Modifier.height(10.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TeksPixel(t.ras.uppercase(), ukuran = 18, tebal = true)
                LencanaKelangkaan(t.kelangkaan)
            }
            if (t.keyakinan.isNotBlank() && t.keyakinan != "—") {
                TeksPixel("AI confidence: ${t.keyakinan}", ukuran = 12)
            }
            Spacer(Modifier.height(8.dp))
            TeksPixel("TRAITS: ${t.ciri}")
            Spacer(Modifier.height(4.dp))
            TeksPixel("PERSONALITY: ${t.sifat}")
            Spacer(Modifier.height(4.dp))
            TeksPixel("FUN FACT: ${t.fakta}")
            Spacer(Modifier.height(8.dp))
            TeksPixel(
                "+${t.xp} XP" + if (t.sumber == "fallback") "  (offline card)" else "",
                tebal = true, warna = Pixel.Merah
            )
        }
    }
}

@Composable
private fun LayarHasil(
    t: Tangkapan,
    bonus: Boolean,
    onKameraLagi: () -> Unit,
    onKoleksi: () -> Unit,
    onBeranda: () -> Unit
) {
    var tampil by remember { mutableStateOf(false) }
    var kedip by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        tampil = true
        repeat(6) { delay(280); kedip = !kedip }
        kedip = true
    }
    val skala by animateFloatAsState(
        targetValue = if (tampil) 1f else 0.6f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "skalaKartu"
    )

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (kedip) {
            TeksPixel("★ CAUGHT! ★", ukuran = 26, tebal = true, warna = Pixel.Merah)
        } else {
            Spacer(Modifier.height(32.dp))
        }
        if (bonus) {
            Spacer(Modifier.height(4.dp))
            TeksPixel("QUEST COMPLETE! BONUS +${AturanGame.BONUS_QUEST} XP", tebal = true, warna = Pixel.Sedang)
        }
        Spacer(Modifier.height(12.dp))
        AnimatedVisibility(
            visible = tampil,
            enter = fadeIn() + scaleIn(initialScale = 0.6f)
        ) {
            Box(Modifier.graphicsLayer(scaleX = skala, scaleY = skala)) {
                KartuKucing(t)
            }
        }
        Spacer(Modifier.height(16.dp))
        TombolPixel("SNAP ANOTHER", Modifier.fillMaxWidth(), warna = Pixel.Merah) { onKameraLagi() }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth()) {
            TombolPixel("COLLECTION", Modifier.weight(1f)) { onKoleksi() }
            Spacer(Modifier.size(10.dp))
            TombolPixel("HOME", Modifier.weight(1f), warna = Pixel.Biru) { onBeranda() }
        }
    }
}

@Composable
private fun LayarKoleksi(
    daftar: List<Tangkapan>,
    onPilih: (Tangkapan) -> Unit,
    onKembali: () -> Unit
) {
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        TeksPixel("CAT COLLECTION (${daftar.size})", ukuran = 18, tebal = true)
        Spacer(Modifier.height(10.dp))
        if (daftar.isEmpty()) {
            KotakPixel(Modifier.fillMaxWidth()) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    SpriteKucing()
                    Spacer(Modifier.height(8.dp))
                    TeksPixel("No cats caught yet.")
                    TeksPixel("Head outside and finish your first quest!", ukuran = 12)
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(daftar, key = { it.id }) { t ->
                    Column(
                        Modifier.background(Pixel.Krem).border(3.dp, Pixel.Gelap)
                            .clickable { onPilih(t) }.padding(8.dp)
                    ) {
                        FotoKucing(
                            t.jalurFoto,
                            Modifier.fillMaxWidth().aspectRatio(1f).border(2.dp, Pixel.Gelap)
                        )
                        Spacer(Modifier.height(6.dp))
                        TeksPixel("#${t.id} ${t.ras}", ukuran = 12, tebal = true)
                        Spacer(Modifier.height(4.dp))
                        LencanaKelangkaan(t.kelangkaan)
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        TombolPixel("BACK", Modifier.fillMaxWidth()) { onKembali() }
    }
}

@Composable
private fun LayarDetail(t: Tangkapan, onKembali: () -> Unit) {
    val tanggal = remember(t.waktu) {
        SimpleDateFormat("d MMM yyyy, HH:mm", Locale.US).format(Date(t.waktu))
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)
    ) {
        TeksPixel("CAT #${t.id}", ukuran = 18, tebal = true)
        TeksPixel("Caught: $tanggal", ukuran = 12)
        Spacer(Modifier.height(10.dp))
        KartuKucing(t)
        Spacer(Modifier.height(14.dp))
        TombolPixel("BACK TO COLLECTION", Modifier.fillMaxWidth()) { onKembali() }
    }
}

@Composable
private fun LayarPengaturan(onKembali: () -> Unit) {
    val context = LocalContext.current
    var url by remember { mutableStateOf(Pengaturan.urlWorker(context)) }
    var tersimpan by remember { mutableStateOf(false) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)
    ) {
        TeksPixel("SETTINGS", ukuran = 18, tebal = true)
        Spacer(Modifier.height(12.dp))
        KotakPixel(Modifier.fillMaxWidth()) {
            Column {
                TeksPixel("URL CLOUDFLARE WORKER", tebal = true)
                Spacer(Modifier.height(6.dp))
                TeksPixel(
                    "The built-in Worker address is already planted in the app, " +
                        "so AI cards work right away. Change it only if you deploy " +
                        "your own Worker. Clear the field and save to return to the " +
                        "built-in address.",
                    ukuran = 12
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it; tersimpan = false },
                    singleLine = true,
                    label = { Text("Worker URL") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                TombolPixel("SAVE", Modifier.fillMaxWidth()) {
                    Pengaturan.simpanUrlWorker(context, url)
                    tersimpan = true
                }
                if (tersimpan) {
                    Spacer(Modifier.height(8.dp))
                    TeksPixel(
                        if (url.isBlank()) "Saved! Back to the built-in Worker."
                        else "Saved! Your next quest will use AI.",
                        tebal = true, warna = Pixel.Sedang
                    )
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        TombolPixel("BACK", Modifier.fillMaxWidth(), warna = Pixel.Biru) { onKembali() }
    }
}
