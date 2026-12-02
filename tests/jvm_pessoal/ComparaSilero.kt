import io.github.duduferaso.halocalassistant.wakeword.*
import org.json.JSONArray
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

// Compara modelos do Silero com a decisão REAL do app: exemplos recortados como no treino (TakeTrim),
// limiar automático (PersonalTrainer.choose) e chamada (WakeMatch.decide). Lê a saída de compara_silero.py.
// Uso: java ... ComparaSileroKt <saida> v4 v6 [v4>v6]   ("v4>v6" = exemplos do v4, escuta com o v6)
private fun ld(f: File): FloatArray { if (!f.exists()) return FloatArray(0); val b = ByteBuffer.wrap(f.readBytes()).order(ByteOrder.LITTLE_ENDIAN); return FloatArray(b.remaining() / 4) { b.float } }
private class Fala(val ini: Double, val dur: Double, val antes: FloatArray, val seg: FloatArray)
private fun falas(d: File): List<Fala> {
    val idx = JSONArray(File(d, "indice.json").readText())
    return (0 until idx.length()).map { i -> val o = idx.getJSONObject(i); val k = "%03d".format(o.optInt("k"))
        Fala(o.optDouble("ini"), o.optDouble("dur"), ld(File(d, "${k}_antes.f32")), ld(File(d, "${k}_seg.f32"))) }
}
private fun pastas(d: File) = d.listFiles()?.filter { it.isDirectory }?.sortedBy { it.name }.orEmpty()
private fun crop(t: Fala): FloatArray {
    val pre = if (t.antes.size >= TakeTrim.PRE) t.antes.copyOfRange(t.antes.size - TakeTrim.PRE, t.antes.size) else FloatArray(TakeTrim.PRE - t.antes.size) + t.antes
    return pre + t.seg.copyOf(minOf(t.seg.size, SegmentEnd.WINDOW))
}

fun main(a: Array<String>) {
    val base = File(a[0])
    // [[início, duração], ...]
    val chamadas = Regex("""\[\s*([0-9.]+)\s*,\s*([0-9.]+)\s*]""").findAll(File(base, "chamadas.json").readText())
        .map { it.groupValues[1].toDouble() to it.groupValues[2].toDouble() }.toList()
    fun chamadaDe(t: Fala) = chamadas.indexOfFirst { (s, d) -> t.ini < s + d + 0.2 && t.ini + t.dur > s - 0.2 }
    fun maiores(fs: List<Fala>): Map<Int, Fala> {
        val r = HashMap<Int, Fala>()
        for (t in fs) { val c = chamadaDe(t); if (c >= 0 && t.seg.size >= 4000 && (r[c]?.seg?.size ?: 0) < t.seg.size) r[c] = t }
        return r
    }
    for (par in a.drop(1)) {
        val (mt, m) = if (par.contains(">")) par.split(">").let { it[0] to it[1] } else par to par
        val tplFalas = maiores(pastas(File(base, "$mt/chamadas")).flatMap { falas(it) })
        val escuta = maiores(pastas(File(base, "$m/chamadas")).flatMap { falas(it) })
        val tpl = tplFalas.mapValues { VoiceFeatures.compute(crop(it.value)).frames }
        val negs = pastas(File(base, "$m/negativos")).flatMap { falas(it) }
        val todos = TemplateSet(tpl.values.toMutableList(), 0.20f)
        val auto = PersonalTrainer.choose(todos, emptyList(), negs.map { VoiceFeatures.compute(crop(it)).frames })
        fun dist(set: TemplateSet, n: Int, t: Fala) = WakeMatch.decide(set, n, 1f, crop(t), t.seg).score.distance
        println("\n===== exemplos $mt · escuta $m =====")
        println("  exemplos: ${tpl.size}/${chamadas.size} chamadas · limiar automático %.3f (pior chamada %.3f, negativo mais parecido %.3f)"
            .format(auto.threshold, auto.worstPositive, auto.bestNegative))
        val dc = chamadas.indices.map { c ->
            val t = escuta[c] ?: return@map Float.NaN
            val outros = tpl.filterKeys { it != c }.values.toMutableList()
            dist(TemplateSet(outros, 0.2f), outros.size, t)
        }
        fun ate(l: Float, xs: List<Float>) = xs.count { !it.isNaN() && it <= l }
        println("  chamadas (sem o próprio exemplo): " + dc.joinToString(" ") { if (it.isNaN()) "—" else "%.3f".format(it) })
        println("    reconhecidas: 0,19 → ${ate(0.19f, dc)}/${chamadas.size} · 0,20 → ${ate(0.20f, dc)}/${chamadas.size} · automático → ${ate(auto.threshold, dc)}")
        val dn = negs.map { dist(todos, tpl.size, it) }
        println("  negativos: ${negs.size} falas · menor distância %.3f · disparos a 0,20: ${ate(0.20f, dn)}".format(dn.minOrNull() ?: 9f))
        for (p in pastas(File(base, "$m/ruidosas"))) {
            val dr = falas(p).map { dist(todos, tpl.size, it) }
            println("  ruidosa ${p.name}: " + dr.joinToString(" ") { "%.3f".format(it) } +
                " → 0,19: ${ate(0.19f, dr)} · 0,20: ${ate(0.20f, dr)} · automático: ${ate(auto.threshold, dr)} de ${dr.size}")
        }
    }
}
