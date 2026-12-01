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
import kotlin.math.min
import kotlin.math.sqrt

/** El detector de rostros de Google todavía no se descargó (hace falta internet la primera vez). */
class ModelUnavailable : RuntimeException("Detector no disponible")

/** Rostro detectado en una imagen: caja normalizada, huella de 192 números y calidad. */
private class FaceData(
    val l: Float,
    val t: Float,
    val r: Float,
    val b: Float,
    val emb: FloatArray,
    val quality: Float
)

/**
 * Analiza fotos para agrupar rostros, todo dentro del teléfono:
 *  1) ML Kit detecta los rostros y los ojos sobre una miniatura grande de la foto.
 *  2) Solo se aceptan rostros grandes, de frente y nítidos: los chicos o borrosos son los que más se confunden.
 *  3) Se alinea cada rostro y MobileFaceNet (TFLite, 5 MB) lo convierte en una huella de 192 números
 *     (se promedia con la imagen espejada, que la vuelve más estable).
 *  4) FaceClusterer junta las huellas de la misma persona, priorizando que no se mezclen.
 */
class FaceScanner(private val ctx: Context, private val dao: FacesDao) {

    companion object {
        private const val MODEL = "mobile_face_net.tflite"
        private const val EMB = 192
        private const val SIZE = 112
        private const val DETECT_SIDE = 1024
        private const val MIN_FACE_PX = 72
        private const val MAX_FACES = 8
        private const val MAX_ANGLE = 30f
        private const val MIN_SHARPNESS = 40f
        private const val REGROUP_EVERY = 1500

        // Posición de los ojos en el rostro alineado de 112x112 (plantilla estándar de ArcFace)
        private val TEMPLATE = floatArrayOf(38.2946f, 51.6963f, 73.5318f, 51.5014f)
    }

    private val detector by lazy {
        FaceDetection.getClient(
            FaceDetectorOptions.Builder()
                .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
                .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_ALL)
                .setMinFaceSize(0.06f)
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

    /** Analiza las imágenes de a tres; la detección corre en paralelo. Agrupa cada tanto y al final. */
    suspend fun scan(files: List<MediaFile>, onProgress: (Int) -> Unit) = withContext(Dispatchers.Default) {
        var done = 0
        var lastRegroup = 0
        for (batch in files.chunked(3)) {
            ensureActive()
            val results = coroutineScope { batch.map { f -> async { f to detect(f) } }.awaitAll() }
            for ((f, faces) in results) save(f, faces)
            done += batch.size
            onProgress(done)
            if (done - lastRegroup >= REGROUP_EVERY) {
                regroup(false)
                lastRegroup = done
            }
        }
        regroup(false)
    }

    /**
     * Agrupa las huellas ya guardadas (no vuelve a mirar las fotos).
     * all = false: respeta los grupos existentes y ubica las caras sueltas.
     * all = true: arma todo de nuevo (conserva los nombres cuando puede).
     */
    suspend fun regroup(all: Boolean) = withContext(Dispatchers.Default) {
        val rows = dao.allFaces()
        val imageIds = HashMap<String, Int>()
        val items = rows.filter { it.personId >= 0 }.map {
            FaceItem(it.id, imageIds.getOrPut(it.imageKey) { imageIds.size }, it.personId, it.quality, fromBytes(it.emb))
        }
        val groups = FaceClusterer.run(items, reuseExisting = !all)
        dao.applyGroups(all, groups)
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
                .filter { abs(it.headEulerAngleY) <= MAX_ANGLE && abs(it.headEulerAngleX) <= MAX_ANGLE }
                .sortedByDescending { it.boundingBox.width() * it.boundingBox.height() }
                .take(MAX_FACES)
            for (face in candidates) {
                val aligned = align(bmp, face) ?: continue
                val sharp = sharpness(aligned)
                if (sharp < MIN_SHARPNESS) {
                    aligned.recycle()
                    continue
                }
                val emb = embed(aligned)
                aligned.recycle()
                val bb = face.boundingBox
                val quality = bb.width() * (0.5f + 0.5f * min(1f, sharp / 300f))
                out += FaceData(bb.left / w, bb.top / h, bb.right / w, bb.bottom / h, emb, quality)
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

    /** Rota, escala y recorta el rostro a 112x112 con los ojos en su lugar. Sin ojos no se usa. */
    private fun align(src: Bitmap, face: Face): Bitmap? {
        val le = face.getLandmark(FaceLandmark.LEFT_EYE)?.position ?: return null
        val re = face.getLandmark(FaceLandmark.RIGHT_EYE)?.position ?: return null
        val (a, b) = if (le.x <= re.x) le to re else re to le
        if (abs(b.x - a.x) < 4f) return null
        val m = Matrix()
        m.setPolyToPoly(floatArrayOf(a.x, a.y, b.x, b.y), 0, TEMPLATE, 0, 2)
        val out = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        Canvas(out).drawBitmap(src, m, Paint(Paint.FILTER_BITMAP_FLAG))
        return out
    }

    /** Varianza del laplaciano: baja si la cara está borrosa o es muy chica. */
    private fun sharpness(face: Bitmap): Float {
        val n = SIZE
        val px = IntArray(n * n)
        face.getPixels(px, 0, n, 0, 0, n, n)
        val g = FloatArray(n * n) {
            val p = px[it]
            0.299f * ((p shr 16) and 0xFF) + 0.587f * ((p shr 8) and 0xFF) + 0.114f * (p and 0xFF)
        }
        var sum = 0.0
        var sum2 = 0.0
        var cnt = 0
        for (y in 1 until n - 1) {
            for (x in 1 until n - 1) {
                val i = y * n + x
                val l = -4f * g[i] + g[i - 1] + g[i + 1] + g[i - n] + g[i + n]
                sum += l
                sum2 += l * l
                cnt++
            }
        }
        val mean = sum / cnt
        return (sum2 / cnt - mean * mean).toFloat()
    }

    /** Huella de la cara: promedio entre la imagen y su espejo, normalizada. */
    private fun embed(face: Bitmap): FloatArray {
        val px = IntArray(SIZE * SIZE)
        face.getPixels(px, 0, SIZE, 0, 0, SIZE, SIZE)
        val a = run(px, false)
        val b = run(px, true)
        val e = FloatArray(EMB) { a[it] + b[it] }
        var s = 0f
        for (x in e) s += x * x
        val inv = if (s > 0f) 1f / sqrt(s) else 0f
        for (i in e.indices) e[i] *= inv
        return e
    }

    private fun run(px: IntArray, flip: Boolean): FloatArray = synchronized(interpreter) {
        inputBuf.rewind()
        for (y in 0 until SIZE) {
            for (x in 0 until SIZE) {
                val p = px[y * SIZE + (if (flip) SIZE - 1 - x else x)]
                inputBuf.putFloat((((p shr 16) and 0xFF) - 127.5f) / 128f)
                inputBuf.putFloat((((p shr 8) and 0xFF) - 127.5f) / 128f)
                inputBuf.putFloat(((p and 0xFF) - 127.5f) / 128f)
            }
        }
        inputBuf.rewind()
        val out = Array(1) { FloatArray(EMB) }
        interpreter.run(inputBuf, out)
        out[0]
    }

    private suspend fun save(f: MediaFile, faces: List<FaceData>) {
        dao.deleteFacesOf(f.key)
        for (fd in faces) {
            dao.insertFace(
                FaceEntity(
                    imageKey = f.key, l = fd.l, t = fd.t, r = fd.r, b = fd.b,
                    emb = toBytes(fd.emb), personId = 0L, quality = fd.quality
                )
            )
        }
        dao.insertScanned(ScannedEntity(f.key, faces.size))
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
