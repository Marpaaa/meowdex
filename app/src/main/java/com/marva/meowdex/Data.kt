package com.marva.meowdex

import android.content.Context
import androidx.room.Dao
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
        "legendaris" -> 100
        "epik" -> 50
        "langka" -> 25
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

    fun streakHari(daftar: List<Tangkapan>): Int {
        if (daftar.isEmpty()) return 0
        val hari = daftar.map { awalHari(it.waktu) }.toSortedSet()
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
