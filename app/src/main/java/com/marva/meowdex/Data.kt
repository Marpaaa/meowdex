package com.marva.meowdex

import android.content.Context
import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow
import java.util.Calendar

@Entity(tableName = "tangkapan")
data class Tangkapan(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val jalurFoto: String,
    val waktu: Long,
    val ras: String,
    val keyakinan: String,
    val ciri: String,
    val sifat: String,
    val fakta: String,
    val kelangkaan: String,
    val xp: Int,
    val sumber: String // "ai" atau "fallback"
)

@Dao
interface TangkapanDao {
    @Query("SELECT * FROM tangkapan ORDER BY waktu DESC")
    fun semua(): Flow<List<Tangkapan>>

    @Insert
    suspend fun tambah(t: Tangkapan): Long

    @Delete
    suspend fun hapus(t: Tangkapan)
}

@Database(entities = [Tangkapan::class], version = 1, exportSchema = false)
abstract class MeowDatabase : RoomDatabase() {
    abstract fun dao(): TangkapanDao

    companion object {
        @Volatile private var instansi: MeowDatabase? = null
        fun ambil(context: Context): MeowDatabase =
            instansi ?: synchronized(this) {
                instansi ?: Room.databaseBuilder(
                    context.applicationContext, MeowDatabase::class.java, "meowdex.db"
                ).build().also { instansi = it }
            }
    }
}

object AturanGame {
    const val TARGET_QUEST = 3
    const val BONUS_QUEST = 30

    fun xpKelangkaan(kelangkaan: String): Int = when (kelangkaan.lowercase()) {
        "legendary" -> 100
        "epic" -> 50
        "rare" -> 25
        else -> 10
    }

    fun levelDariXp(xp: Int): Int = xp / 100 + 1
    fun progresLevel(xp: Int): Float = (xp % 100) / 100f

    private fun awalHari(waktu: Long): Long {
        val c = Calendar.getInstance()
        c.timeInMillis = waktu
        c.set(Calendar.HOUR_OF_DAY, 0); c.set(Calendar.MINUTE, 0)
        c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0)
        return c.timeInMillis
    }

    fun jumlahHariIni(daftar: List<Tangkapan>): Int {
        val awal = awalHari(System.currentTimeMillis())
        return daftar.count { it.waktu >= awal }
    }

    fun hariAktifDari(daftar: List<Tangkapan>): Set<Long> =
        daftar.map { awalHari(it.waktu) }.toSet()

    fun streakHari(daftar: List<Tangkapan>): Int = streakDariHari(hariAktifDari(daftar))

    fun streakDariHari(hariAktif: Set<Long>): Int {
        if (hariAktif.isEmpty()) return 0
        val hari = hariAktif.toSortedSet()
        var cursor = awalHari(System.currentTimeMillis())
        if (!hari.contains(cursor)) {
            cursor -= 24L * 60 * 60 * 1000
            if (!hari.contains(cursor)) return 0
        }
        var streak = 0
        while (hari.contains(cursor)) {
            streak++
            cursor -= 24L * 60 * 60 * 1000
        }
        return streak
    }
}

/**
 * Statistik seumur main yang TIDAK ikut turun saat koleksi dihapus:
 * XP/level, progres quest hari ini, dan hari aktif untuk streak.
 * Nilainya disimpan di SharedPreferences dan selalu diambil yang terbesar
 * antara simpanan dan hitungan koleksi, jadi data lama (sebelum fitur
 * hapus ada) tetap terbaca dan menghapus kartu tidak mengurangi hadiah
 * yang sudah diberikan.
 */
object Statistik {
    private const val PREF = "meowdex_statistik"
    private const val KUNCI_XP = "total_xp"
    private const val KUNCI_HARI_QUEST = "hari_quest"
    private const val KUNCI_JUMLAH_QUEST = "jumlah_quest_hari_ini"
    private const val KUNCI_HARI_AKTIF = "hari_aktif"

    private fun awalHariIni(): Long {
        val c = Calendar.getInstance()
        c.set(Calendar.HOUR_OF_DAY, 0); c.set(Calendar.MINUTE, 0)
        c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0)
        return c.timeInMillis
    }

    fun xp(context: Context): Int =
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).getInt(KUNCI_XP, 0)

    fun questHariIni(context: Context): Int {
        val pref = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        return if (pref.getLong(KUNCI_HARI_QUEST, 0L) == awalHariIni())
            pref.getInt(KUNCI_JUMLAH_QUEST, 0) else 0
    }

    fun hariAktif(context: Context): Set<Long> {
        val teks = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .getString(KUNCI_HARI_AKTIF, "") ?: ""
        return teks.split(",").mapNotNull { it.toLongOrNull() }.toSet()
    }

    /** Kunci nilai terbesar dari koleksi saat ini sebelum kartu dihapus. */
    fun amankan(context: Context, daftar: List<Tangkapan>) {
        simpan(
            context,
            xpBaru = maxOf(xp(context), daftar.sumOf { it.xp }),
            questBaru = maxOf(questHariIni(context), AturanGame.jumlahHariIni(daftar)),
            hariBaru = hariAktif(context) + AturanGame.hariAktifDari(daftar)
        )
    }

    /** Catat tangkapan baru: XP dan progres quest naik, hari ini aktif. */
    fun catatTangkapan(context: Context, daftarSebelum: List<Tangkapan>, xpBaru: Int) {
        simpan(
            context,
            xpBaru = maxOf(xp(context), daftarSebelum.sumOf { it.xp }) + xpBaru,
            questBaru = maxOf(
                questHariIni(context), AturanGame.jumlahHariIni(daftarSebelum)
            ) + 1,
            hariBaru = hariAktif(context) + AturanGame.hariAktifDari(daftarSebelum) +
                awalHariIni()
        )
    }

    private fun simpan(context: Context, xpBaru: Int, questBaru: Int, hariBaru: Set<Long>) {
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
            .putInt(KUNCI_XP, xpBaru)
            .putLong(KUNCI_HARI_QUEST, awalHariIni())
            .putInt(KUNCI_JUMLAH_QUEST, questBaru)
            .putString(KUNCI_HARI_AKTIF, hariBaru.sorted().joinToString(","))
            .apply()
    }
}
