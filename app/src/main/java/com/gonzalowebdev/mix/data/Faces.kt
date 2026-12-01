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
import androidx.room.Transaction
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
    /** > 0: persona; 0: sin agrupar; -1: excluida a mano. */
    val personId: Long,
    /** Qué tan buena es la cara (tamaño y nitidez); las mejores sirven de referencia al agrupar. */
    val quality: Float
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

/** Cara con su huella, para agrupar. */
class FaceFull(val id: Long, val imageKey: String, val personId: Long, val quality: Float, val emb: ByteArray)

/** Resultado del agrupado: estas caras van a esta persona (personId <= 0: persona nueva). */
class FaceGroup(val personId: Long, val faceIds: List<Long>)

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
abstract class FacesDao {
    @Query("SELECT imageKey FROM scanned")
    abstract suspend fun scannedKeys(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertScanned(s: ScannedEntity)

    @Insert
    abstract suspend fun insertFace(f: FaceEntity): Long

    @Insert
    abstract suspend fun insertPerson(p: PersonEntity): Long

    @Query("DELETE FROM faces WHERE imageKey = :key")
    abstract suspend fun deleteFacesOf(key: String)

    @Query("SELECT id, imageKey, personId, l, t, r, b FROM faces")
    abstract fun faceRows(): Flow<List<FaceRow>>

    @Query("SELECT * FROM people")
    abstract fun people(): Flow<List<PersonEntity>>

    @Query("SELECT * FROM people")
    abstract suspend fun peopleOnce(): List<PersonEntity>

    @Query("SELECT id, imageKey, personId, quality, emb FROM faces")
    abstract suspend fun allFaces(): List<FaceFull>

    @Query("SELECT name FROM people WHERE id = :id")
    abstract suspend fun nameOf(id: Long): String?

    @Query("UPDATE people SET name = :name WHERE id = :id")
    abstract suspend fun rename(id: Long, name: String?)

    @Query("UPDATE faces SET personId = :to WHERE personId = :from")
    abstract suspend fun moveFaces(from: Long, to: Long)

    @Query("UPDATE faces SET personId = :personId WHERE id IN (:ids)")
    abstract suspend fun setPerson(ids: List<Long>, personId: Long)

    @Query("UPDATE faces SET personId = 0 WHERE personId > 0")
    abstract suspend fun resetAssignments()

    @Query("UPDATE faces SET personId = -1 WHERE imageKey = :key AND personId = :personId")
    abstract suspend fun excludeFace(key: String, personId: Long)

    @Query("DELETE FROM people WHERE id = :id")
    abstract suspend fun deletePerson(id: Long)

    @Query("DELETE FROM people WHERE id NOT IN (SELECT DISTINCT personId FROM faces)")
    abstract suspend fun deleteOrphanPeople()

    @Query("DELETE FROM faces")
    abstract suspend fun deleteAllFaces()

    @Query("DELETE FROM people")
    abstract suspend fun deleteAllPeople()

    @Query("DELETE FROM scanned")
    abstract suspend fun deleteAllScanned()

    @Transaction
    open suspend fun applyGroups(reset: Boolean, groups: List<FaceGroup>) {
        if (reset) resetAssignments()
        for (g in groups) {
            val pid = if (g.personId > 0) g.personId else insertPerson(PersonEntity())
            for (chunk in g.faceIds.chunked(500)) setPerson(chunk, pid)
        }
        deleteOrphanPeople()
    }

    /** Une dos personas; queda el nombre de la de destino (o el de la otra si no tenía). */
    @Transaction
    open suspend fun mergePeople(from: Long, into: Long) {
        if (nameOf(into) == null) {
            val n = nameOf(from)
            if (n != null) rename(into, n)
        }
        moveFaces(from, into)
        deletePerson(from)
    }
}

@Database(
    entities = [ScannedEntity::class, FaceEntity::class, PersonEntity::class],
    version = 2,
    exportSchema = false
)
abstract class FacesDb : RoomDatabase() {
    abstract fun dao(): FacesDao

    companion object {
        fun create(context: Context): FacesDb =
            Room.databaseBuilder(context, FacesDb::class.java, "faces.db")
                .fallbackToDestructiveMigration()
                .build()
    }
}
