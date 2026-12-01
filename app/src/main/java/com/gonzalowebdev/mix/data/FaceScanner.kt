package com.gonzalowebdev.mix.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.net.Uri
import android.os.Build
import android.util.Size
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.common.MlKitException
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.google.mlkit.vision.face.FaceLandmark
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.tensorflow.lite.Interpreter
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.ExecutionException
import kotlin.math.abs
import kotlin.math.sqrt

/** El detector de rostros de Google todavía no se descargó (hace falta internet la primera vez). */
class ModelUnavailable : RuntimeException("Detector no disponible")

/** Rostro detectado en una imagen: caja normalizada y huella de 192 números. */
private class FaceData(val l: Float, val t: Float, val r: Float, val b: Float, val emb: FloatArray)

/**
 * Analiza fotos para agrupar rostros, todo dentro del teléfono:
 *  1) ML Kit detecta los rostros y los ojos sobre una miniatura (rápido, no se abre la foto completa).
 *  2) Se alinea cada rostro y MobileFaceNet (TFLite, 5 MB) lo convierte en una huella de 192 números.
 *  3) Las huellas parecidas se agrupan en la misma persona.
 */
class FaceScanner(private val ctx: Context, private val dao: FacesDao) {

    companion object {
        private const val MODEL = "mobile_face_net.tflite"
        private const val EMB = 192
        private const val SIZE = 112
        private const val DETECT_SIDE = 640
        private const val MIN_FACE_PX = 48
        private const val MAX_FACES = 8

        /** Similitud (coseno) mínima para sumar un rostro a una persona existente. */
        const val ASSIGN = 0.55f

        /** Similitud mínima entre dos personas para unirlas al final del análisis. */
        const val MERGE = 0.65f

        // Posición de los ojos en el rostro alineado de 112x112 (plantilla estándar de ArcFace)
        private val TEMPLATE = floatArrayOf(38.2946f, 51.6963f, 73.5318f, 51.5014f)
    }

    private val detector by lazy {
        FaceDetection.getClient(
            FaceDetectorOptions.Builder()
                .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
                .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_ALL)
                .setMinFaceSize(0.08f)
                .build()
        )
    }

    private val interpreter: Interpreter by lazy {
        val bytes = ctx.assets.open(MODEL).use { it.readBytes() }
        val buf = ByteBuffer.allocateDirect(bytes.size).order(ByteOrder.nativeOrder())
        buf.put(bytes)
        buf.rewind()
        Interpreter(buf, Interpreter.Options().setNumThreads(2))
    }

    private val inputBuf: ByteBuffer =
        ByteBuffer.allocateDirect(SIZE * SIZE * 3 * 4).order(ByteOrder.nativeOrder())

    private class Cluster(val id: Long, var name: String?, val sum: FloatArray, var n: Int) {
        val unit = FloatArray(EMB)

        init {
            refresh()
        }

        fun refresh() {
            var s = 0f
            for (x in sum) s += x * x
            val inv = if (s > 0f) 1f / sqrt(s) else 0f
            for (i in sum.indices) unit[i] = sum[i] * inv
        }

        fun add(e: FloatArray) {
            for (i in sum.indices) sum[i] += e[i]
            n++
            refresh()
        }

        fun absorb(o: Cluster) {
            for (i in sum.indices) sum[i] += o.sum[i]
            n += o.n
            refresh()
        }
    }

    private val clusters = ArrayList<Cluster>()

    private suspend fun loadClusters() {
        clusters.clear()
        val names = dao.peopleOnce().associate { it.id to it.name }
        val sums = HashMap<Long, FloatArray>()
        val counts = HashMap<Long, Int>()
        for (row in dao.embeddings()) {
            val e = fromBytes(row.emb)
            val s = sums.getOrPut(row.personId) { FloatArray(EMB) }
            for (i in e.indices) s[i] += e[i]
            counts[row.personId] = (counts[row.personId] ?: 0) + 1
        }
        for ((id, s) in sums) clusters += Cluster(id, names[id], s, counts[id] ?: 1)
    }

    /** Analiza las imágenes de a tres; la detección corre en paralelo y el agrupado, en orden. */
    suspend fun scan(files: List<MediaFile>, onProgress: (Int) -> Unit) = withContext(Dispatchers.Default) {
        loadClusters()
        var done = 0
        for (batch in files.chunked(3)) {
            ensureActive()
            val results = coroutineScope { batch.map { f -> async { f to detect(f) } }.awaitAll() }
            for ((f, faces) in results) save(f, faces)
            done += batch.size
            onProgress(done)
        }
        consolidate()
    }

    private fun detect(f: MediaFile): List<FaceData> {
        var bmp: Bitmap? = null
        try {
            bmp = ThumbLoader.image(ctx, f.uri, DETECT_SIDE) ?: return emptyList()
            val faces = try {
                Tasks.await(detector.process(InputImage.fromBitmap(bmp, 0)))
            } catch (e: ExecutionException) {
                val c = e.cause
                if (c is MlKitException && c.errorCode == MlKitException.UNAVAILABLE) throw ModelUnavailable()
                throw e
            }
            val w = bmp.width.toFloat()
            val h = bmp.height.toFloat()
            val out = ArrayList<FaceData>()
            val candidates = faces
                .filter { it.boundingBox.width() >= MIN_FACE_PX && it.boundingBox.height() >= MIN_FACE_PX }
                .filter { abs(it.headEulerAngleY) <= 50f }
                .sortedByDescending { it.boundingBox.width() * it.boundingBox.height() }
                .take(MAX_FACES)
            for (face in candidates) {
                val aligned = align(bmp, face) ?: continue
                val emb = embed(aligned)
                aligned.recycle()
                val bb = face.boundingBox
                out += FaceData(bb.left / w, bb.top / h, bb.right / w, bb.bottom / h, emb)
            }
            return out
        } catch (e: ModelUnavailable) {
            throw e
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // una foto dañada no debe frenar todo el análisis
            return emptyList()
        } finally {
            bmp?.recycle()
        }
    }

    /** Rota, escala y recorta el rostro a 112x112 con los ojos en su lugar. */
    private fun align(src: Bitmap, face: Face): Bitmap? {
        val le = face.getLandmark(FaceLandmark.LEFT_EYE)?.position
        val re = face.getLandmark(FaceLandmark.RIGHT_EYE)?.position
        val out = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val m = Matrix()
        if (le != null && re != null) {
            val (a, b) = if (le.x <= re.x) le to re else re to le
            if (abs(b.x - a.x) < 4f) return null
            m.setPolyToPoly(floatArrayOf(a.x, a.y, b.x, b.y), 0, TEMPLATE, 0, 2)
        } else {
            val bb = face.boundingBox
            val side = maxOf(bb.width(), bb.height()) * 1.15f
            val s = SIZE / side
            m.postTranslate(-(bb.exactCenterX() - side / 2f), -(bb.exactCenterY() - side / 2f))
            m.postScale(s, s)
        }
        Canvas(out).drawBitmap(src, m, Paint(Paint.FILTER_BITMAP_FLAG))
        return out
    }

    private fun embed(face: Bitmap): FloatArray {
        val px = IntArray(SIZE * SIZE)
        face.getPixels(px, 0, SIZE, 0, 0, SIZE, SIZE)
        synchronized(interpreter) {
            inputBuf.rewind()
            for (p in px) {
                inputBuf.putFloat((((p shr 16) and 0xFF) - 127.5f) / 128f)
                inputBuf.putFloat((((p shr 8) and 0xFF) - 127.5f) / 128f)
                inputBuf.putFloat(((p and 0xFF) - 127.5f) / 128f)
            }
            inputBuf.rewind()
            val out = Array(1) { FloatArray(EMB) }
            interpreter.run(inputBuf, out)
            val e = out[0]
            var s = 0f
            for (x in e) s += x * x
            val inv = if (s > 0f) 1f / sqrt(s) else 0f
            for (i in e.indices) e[i] *= inv
            return e.copyOf()
        }
    }

    private suspend fun save(f: MediaFile, faces: List<FaceData>) {
        dao.deleteFacesOf(f.key)
        for (fd in faces) {
            val pid = assign(fd.emb)
            dao.insertFace(FaceEntity(imageKey = f.key, l = fd.l, t = fd.t, r = fd.r, b = fd.b, emb = toBytes(fd.emb), personId = pid))
        }
        dao.insertScanned(ScannedEntity(f.key, faces.size))
    }

    private suspend fun assign(e: FloatArray): Long {
        var best: Cluster? = null
        var bestSim = -1f
        for (c in clusters) {
            val s = dot(c.unit, e)
            if (s > bestSim) {
                bestSim = s
                best = c
            }
        }
        if (best != null && bestSim >= ASSIGN) {
            best.add(e)
            return best.id
        }
        val id = dao.insertPerson(PersonEntity())
        clusters += Cluster(id, null, e.copyOf(), 1)
        return id
    }

    /** Une personas casi idénticas que quedaron separadas (misma persona con otra luz o ángulo). */
    private suspend fun consolidate() {
        var merged = true
        while (merged) {
            merged = false
            outer@ for (i in clusters.indices) {
                for (j in i + 1 until clusters.size) {
                    val a = clusters[i]
                    val b = clusters[j]
                    if (a.name != null && b.name != null && a.name != b.name) continue
                    if (dot(a.unit, b.unit) < MERGE) continue
                    val keep = if (a.n >= b.n) a else b
                    val drop = if (keep === a) b else a
                    dao.moveFaces(drop.id, keep.id)
                    if (keep.name == null && drop.name != null) {
                        dao.rename(keep.id, drop.name)
                        keep.name = drop.name
                    }
                    dao.deletePerson(drop.id)
                    keep.absorb(drop)
                    clusters.remove(drop)
                    merged = true
                    break@outer
                }
            }
        }
    }

    private fun dot(a: FloatArray, b: FloatArray): Float {
        var s = 0f
        for (i in a.indices) s += a[i] * b[i]
        return s
    }

    private fun toBytes(e: FloatArray): ByteArray {
        val bb = ByteBuffer.allocate(e.size * 4).order(ByteOrder.LITTLE_ENDIAN)
        bb.asFloatBuffer().put(e)
        return bb.array()
    }

    private fun fromBytes(b: ByteArray): FloatArray {
        val out = FloatArray(b.size / 4)
        ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer().get(out)
        return out
    }
}

/** Carga una miniatura de una imagen (usa las del sistema cuando existen). */
object ThumbLoader {
    fun image(ctx: Context, uri: Uri, side: Int): Bitmap? {
        var bmp: Bitmap? = null
        if (Build.VERSION.SDK_INT >= 29) {
            try {
                bmp = ctx.contentResolver.loadThumbnail(uri, Size(side, side), null)
            } catch (e: Exception) {
                // sin miniatura del sistema
            }
        }
        if (bmp == null) {
            bmp = try {
                val cr = ctx.contentResolver
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                var sample = 1
                while (bounds.outWidth / (sample * 2) >= side || bounds.outHeight / (sample * 2) >= side) sample *= 2
                val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
            } catch (e: Exception) {
                null
            }
        }
        if (bmp == null) return null
        // ML Kit y Canvas necesitan un bitmap de software en ARGB_8888
        if (bmp.config != Bitmap.Config.ARGB_8888 || (Build.VERSION.SDK_INT >= 26 && bmp.config == Bitmap.Config.HARDWARE)) {
            val copy = bmp.copy(Bitmap.Config.ARGB_8888, false)
            bmp.recycle()
            return copy
        }
        return bmp
    }
}
