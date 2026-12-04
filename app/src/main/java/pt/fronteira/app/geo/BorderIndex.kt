package pt.fronteira.app.geo

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sqrt

/**
 * Índice offline das fronteiras de países FORA da zona de roaming.
 * Os dados (assets/borders.json) vêm do Natural Earth 1:10m, já recortados a ~60 km
 * da zona e simplificados (~100 m), por isso cabem em ~150 KB e respondem em milissegundos.
 */
class BorderIndex private constructor(private val polys: List<Poly>) {

    class Poly(
        val code: String,
        val name: String,
        val outer: DoubleArray,          // lon,lat,lon,lat,... (anel fechado)
        val holes: List<DoubleArray>,
        val minLon: Double, val minLat: Double, val maxLon: Double, val maxLat: Double,
    )

    data class Nearest(val code: String, val name: String, val distanceKm: Double, val inside: Boolean)

    /** Território fora da zona mais próximo do ponto (ou aquele onde o ponto está). */
    fun nearest(lat: Double, lon: Double): Nearest? {
        val ky = KM_PER_DEG
        val kx = KM_PER_DEG * cos(Math.toRadians(lat))
        var best: Nearest? = null
        var bestD = Double.MAX_VALUE
        for (p in polys) {
            val dx = when {
                lon < p.minLon -> p.minLon - lon
                lon > p.maxLon -> lon - p.maxLon
                else -> 0.0
            }
            val dy = when {
                lat < p.minLat -> p.minLat - lat
                lat > p.maxLat -> lat - p.maxLat
                else -> 0.0
            }
            if (hypot(dx * kx, dy * ky) >= bestD) continue
            if (ringContains(p.outer, lon, lat) && p.holes.none { ringContains(it, lon, lat) }) {
                return Nearest(p.code, p.name, 0.0, true)
            }
            var d2 = ringDist2(p.outer, lon, lat, kx, ky)
            for (h in p.holes) d2 = minOf(d2, ringDist2(h, lon, lat, kx, ky))
            val d = sqrt(d2)
            if (d < bestD) {
                bestD = d
                best = Nearest(p.code, p.name, d, false)
            }
        }
        return best
    }

    companion object {
        private const val KM_PER_DEG = 111.195

        @Volatile private var instance: BorderIndex? = null

        fun get(context: Context): BorderIndex =
            instance ?: synchronized(this) {
                instance ?: load(context.applicationContext).also { instance = it }
            }

        private fun load(context: Context): BorderIndex {
            val text = context.assets.open("borders.json").bufferedReader().use { it.readText() }
            val countries = JSONObject(text).getJSONArray("countries")
            val out = ArrayList<Poly>()
            for (i in 0 until countries.length()) {
                val c = countries.getJSONObject(i)
                val code = c.getString("code")
                val name = c.getString("name")
                val polys = c.getJSONArray("polys")
                for (j in 0 until polys.length()) {
                    val pj = polys.getJSONObject(j)
                    val outer = pj.getJSONArray("o").toDoubles()
                    val holesJson = pj.optJSONArray("h") ?: JSONArray()
                    val holes = (0 until holesJson.length()).map { holesJson.getJSONArray(it).toDoubles() }
                    var minX = Double.MAX_VALUE; var minY = Double.MAX_VALUE
                    var maxX = -Double.MAX_VALUE; var maxY = -Double.MAX_VALUE
                    var k = 0
                    while (k < outer.size) {
                        val x = outer[k]; val y = outer[k + 1]
                        if (x < minX) minX = x
                        if (x > maxX) maxX = x
                        if (y < minY) minY = y
                        if (y > maxY) maxY = y
                        k += 2
                    }
                    out += Poly(code, name, outer, holes, minX, minY, maxX, maxY)
                }
            }
            return BorderIndex(out)
        }

        private fun JSONArray.toDoubles(): DoubleArray = DoubleArray(length()) { getDouble(it) }

        /** Ray casting. */
        internal fun ringContains(r: DoubleArray, x: Double, y: Double): Boolean {
            val n = r.size / 2
            var inside = false
            var j = n - 1
            for (i in 0 until n) {
                val xi = r[2 * i]; val yi = r[2 * i + 1]
                val xj = r[2 * j]; val yj = r[2 * j + 1]
                if ((yi > y) != (yj > y) && x < (xj - xi) * (y - yi) / (yj - yi) + xi) inside = !inside
                j = i
            }
            return inside
        }

        /** Menor distância² (km²) do ponto a qualquer segmento do anel, em projeção local. */
        internal fun ringDist2(r: DoubleArray, x: Double, y: Double, kx: Double, ky: Double): Double {
            var best = Double.MAX_VALUE
            val n = r.size / 2
            for (i in 0 until n - 1) {
                val ax = (r[2 * i] - x) * kx
                val ay = (r[2 * i + 1] - y) * ky
                val bx = (r[2 * i + 2] - x) * kx
                val by = (r[2 * i + 3] - y) * ky
                val dx = bx - ax
                val dy = by - ay
                val l2 = dx * dx + dy * dy
                val t = if (l2 == 0.0) 0.0 else (-(ax * dx + ay * dy) / l2).coerceIn(0.0, 1.0)
                val px = ax + t * dx
                val py = ay + t * dy
                val d2 = px * px + py * py
                if (d2 < best) best = d2
            }
            return best
        }
    }
}
