package com.gonzalowebdev.mix.data

import kotlin.math.sqrt

/** Cara lista para agrupar. personId: > 0 ya tiene persona, 0 sin agrupar. */
class FaceItem(
    val id: Long,
    val imageId: Int,
    val personId: Long,
    val quality: Float,
    val emb: FloatArray
)

/**
 * Agrupa por persona priorizando que NO se mezclen:
 *  - empieza por las caras de mejor calidad (así las referencias son buenas);
 *  - una cara solo entra a un grupo si se parece al promedio Y a alguna cara concreta del grupo;
 *  - si dudás entre dos grupos, crea uno nuevo;
 *  - dos caras de la misma foto nunca son la misma persona;
 *  - los grupos nuevos se limpian de caras que desentonan.
 * Es preferible que una persona quede en dos grupos a que se mezclen dos personas.
 */
object FaceClusterer {
    private const val EMB = 192

    /** Parecido mínimo con el promedio del grupo. */
    const val ASSIGN_CENTROID = 0.62f

    /** Parecido mínimo con alguna cara concreta del grupo. */
    const val ASSIGN_BEST = 0.70f

    /** Diferencia mínima con el segundo grupo más parecido. */
    const val MARGIN = 0.06f

    /** Una cara de un grupo nuevo se descarta si se parece menos que esto al promedio final. */
    const val OUTLIER = 0.50f

    private const val MAX_EXEMPLARS = 25

    private class C(val personId: Long) {
        val sum = FloatArray(EMB)
        val unit = FloatArray(EMB)
        val exemplars = ArrayList<FloatArray>()
        val images = HashSet<Int>()
        val added = ArrayList<FaceItem>()

        fun add(f: FaceItem) {
            for (i in 0 until EMB) sum[i] += f.emb[i]
            if (exemplars.size < MAX_EXEMPLARS) exemplars += f.emb
            images += f.imageId
            var s = 0f
            for (x in sum) s += x * x
            val inv = if (s > 0f) 1f / sqrt(s) else 0f
            for (i in 0 until EMB) unit[i] = sum[i] * inv
        }
    }

    private fun dot(a: FloatArray, b: FloatArray): Float {
        var s = 0f
        for (i in 0 until EMB) s += a[i] * b[i]
        return s
    }

    /**
     * @param reuseExisting true: se respetan los grupos que ya existen y solo se ubican las caras sin grupo.
     *                      false: se agrupa todo de cero (se conservan los nombres cuando se puede).
     */
    fun run(faces: List<FaceItem>, reuseExisting: Boolean): List<FaceGroup> {
        val sorted = faces.sortedByDescending { it.quality }
        val clusters = ArrayList<C>()
        val byPerson = HashMap<Long, C>()

        if (reuseExisting) {
            for (f in sorted) {
                if (f.personId > 0) {
                    byPerson.getOrPut(f.personId) { C(f.personId).also { clusters += it } }.add(f)
                }
            }
        }

        val todo = sorted.filter { it.personId == 0L || (!reuseExisting && it.personId > 0) }
        for (f in todo) {
            var best: C? = null
            var bestSim = -1f
            var second = -1f
            for (c in clusters) {
                val s = dot(c.unit, f.emb)
                if (s > bestSim) {
                    second = bestSim
                    bestSim = s
                    best = c
                } else if (s > second) {
                    second = s
                }
            }
            var target: C? = null
            if (best != null && bestSim >= ASSIGN_CENTROID && bestSim - second >= MARGIN && f.imageId !in best.images) {
                var top = -1f
                for (ex in best.exemplars) {
                    val s = dot(ex, f.emb)
                    if (s > top) top = s
                }
                if (top >= ASSIGN_BEST) target = best
            }
            if (target == null) {
                target = C(0L)
                clusters += target
            }
            target.add(f)
            target.added += f
        }

        val groups = ArrayList<FaceGroup>()
        val usedPeople = HashSet<Long>()
        // los grupos nuevos, de mayor a menor, para repartir bien los nombres ya existentes
        val fresh = ArrayList<List<FaceItem>>()
        for (c in clusters) {
            if (c.personId > 0) {
                if (c.added.isNotEmpty()) groups += FaceGroup(c.personId, c.added.map { it.id })
            } else {
                var members: List<FaceItem> = c.added
                if (members.size >= 3) members = members.filter { dot(c.unit, it.emb) >= OUTLIER }
                if (members.size >= 2) fresh += members
            }
        }
        for (members in fresh.sortedByDescending { it.size }) {
            var pid = 0L
            if (!reuseExisting) {
                val counts = HashMap<Long, Int>()
                for (m in members) if (m.personId > 0) counts[m.personId] = (counts[m.personId] ?: 0) + 1
                val pick = counts.entries.filter { it.key !in usedPeople }.maxByOrNull { it.value }
                if (pick != null) {
                    pid = pick.key
                    usedPeople += pid
                }
            }
            groups += FaceGroup(pid, members.map { it.id })
        }
        return groups
    }
}
