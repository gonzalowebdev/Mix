package com.gonzalowebdev.mix.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

/** Imagen ya analizada (así no se vuelve a procesar). */
@Entity(tableName = "scanned")
data class ScannedEntity(@PrimaryKey val imageKey: String, val nFaces: Int)

/** Un rostro encontrado: posición normalizada (0..1) dentro de la imagen y su huella numérica. */
@Entity(tableName = "faces", indices = [Index("personId"), Index("imageKey")])
data class FaceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val imageKey: String,
    val l: Float,
    val t: Float,
    val r: Float,
    val b: Float,
    val emb: ByteArray,
    val personId: Long
)

@Entity(tableName = "people")
data class PersonEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String? = null
)

data class FaceRow(
    val id: Long,
    val imageKey: String,
    val personId: Long,
    val l: Float,
    val t: Float,
    val r: Float,
    val b: Float
)

class EmbRow(val personId: Long, val emb: ByteArray)

/** Lo que muestra la pantalla Personas. */
data class PersonUi(
    val id: Long,
    val name: String?,
    val photoKeys: List<String>,
    val coverKey: String,
    val l: Float,
    val t: Float,
    val r: Float,
    val b: Float
)

@Dao
interface FacesDao {
    @Query("SELECT imageKey FROM scanned")
    suspend fun scannedKeys(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertScanned(s: ScannedEntity)

    @Insert
    suspend fun insertFace(f: FaceEntity): Long

    @Insert
    suspend fun insertPerson(p: PersonEntity): Long

    @Query("DELETE FROM faces WHERE imageKey = :key")
    suspend fun deleteFacesOf(key: String)

    @Query("SELECT id, imageKey, personId, l, t, r, b FROM faces")
    fun faceRows(): Flow<List<FaceRow>>

    @Query("SELECT * FROM people")
    fun people(): Flow<List<PersonEntity>>

    @Query("SELECT * FROM people")
    suspend fun peopleOnce(): List<PersonEntity>

    @Query("SELECT personId, emb FROM faces")
    suspend fun embeddings(): List<EmbRow>

    @Query("UPDATE people SET name = :name WHERE id = :id")
    suspend fun rename(id: Long, name: String?)

    @Query("UPDATE faces SET personId = :to WHERE personId = :from")
    suspend fun moveFaces(from: Long, to: Long)

    @Query("DELETE FROM people WHERE id = :id")
    suspend fun deletePerson(id: Long)

    @Query("DELETE FROM faces")
    suspend fun deleteAllFaces()

    @Query("DELETE FROM people")
    suspend fun deleteAllPeople()

    @Query("DELETE FROM scanned")
    suspend fun deleteAllScanned()
}

@Database(
    entities = [ScannedEntity::class, FaceEntity::class, PersonEntity::class],
    version = 1,
    exportSchema = false
)
abstract class FacesDb : RoomDatabase() {
    abstract fun dao(): FacesDao

    companion object {
        fun create(context: Context): FacesDb =
            Room.databaseBuilder(context, FacesDb::class.java, "faces.db").build()
    }
}
