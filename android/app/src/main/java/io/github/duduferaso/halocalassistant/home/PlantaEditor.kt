package io.github.duduferaso.halocalassistant.home

import io.github.duduferaso.halocalassistant.network.TextCorrector
import org.json.JSONObject

/**
 * Rascunho da planta enquanto a pessoa monta a casa no editor (lógica pura, testada em
 * tests/jvm_planta/PlantaEditorTest.kt). Edita o primeiro andar; os outros (fase 2) passam intactos.
 *
 * Cômodos são retângulos numa grade de 0,5 m (um cômodo em L tem duas partes). As paredes não
 * são desenhadas: saem dos cômodos (Planta.paredes). Portas são vãos de 0,8 m numa parede;
 * "integrados" tira a parede entre dois cômodos (sala e cozinha americana).
 *
 * Durante a edição as medidas podem ir para o negativo (arrastar para a esquerda); ao salvar,
 * tudo é deslocado para começar em 0, 0.
 */
class PlantaEditor(casa: Planta.Casa?) {

    class Tipo(val id: String, val nome: String, val largura: Double, val fundo: Double)

    class Ed(
        val id: String,
        var nome: String,
        var tipo: String,
        val partes: MutableList<DoubleArray>,
        val luzes: MutableList<DoubleArray>,
        var rotulo: DoubleArray?,
        val entidades: List<String>,
        val nomesFalados: MutableList<String>,
        val palavrasLuz: List<String>,
        val evitarPalavras: List<String>,
        var mostrarNome: Boolean
    ) {
        fun contem(x: Double, y: Double) = partes.any { x >= it[0] && x <= it[2] && y >= it[1] && y <= it[3] }
        fun maiorParte(): Int = partes.indices.maxByOrNull { area(partes[it]) } ?: 0
    }

    enum class Porta { CRIADA, REMOVIDA, NENHUMA }

    companion object {
        const val GRADE = 0.5
        const val PORTA = 0.8
        const val MIN = 0.5
        private const val EPS = 0.01
        private const val MAX_DESFAZER = 40

        val TIPOS = listOf(
            Tipo("sala", "Sala", 4.0, 4.0), Tipo("cozinha", "Cozinha", 3.0, 3.0), Tipo("quarto", "Quarto", 3.5, 3.5),
            Tipo("banheiro", "Banheiro", 2.0, 2.5), Tipo("varanda", "Varanda", 3.0, 1.5), Tipo("escritorio", "Escritório", 3.0, 3.0),
            Tipo("garagem", "Garagem", 3.0, 5.0), Tipo("corredor", "Corredor", 1.0, 3.0), Tipo("lavanderia", "Lavanderia", 2.0, 2.0),
            Tipo("outro", "Cômodo", 3.0, 3.0))

        fun tipo(id: String): Tipo = TIPOS.firstOrNull { it.id == id } ?: TIPOS.last()

        fun snap(v: Double): Double = Math.round(v / GRADE) * GRADE

        fun area(r: DoubleArray) = (r[2] - r[0]) * (r[3] - r[1])

        fun sobrepoem(a: DoubleArray, b: DoubleArray) =
            minOf(a[2], b[2]) - maxOf(a[0], b[0]) > EPS && minOf(a[3], b[3]) - maxOf(a[1], b[1]) > EPS

        private fun copia(r: DoubleArray) = r.copyOf()
    }

    var nomeCasa: String = casa?.nome ?: "Minha casa"
    private var andarId = casa?.andares?.firstOrNull()?.id?.ifEmpty { null } ?: "terreo"
    private var andarNome = casa?.andares?.firstOrNull()?.nome?.ifEmpty { null } ?: "Térreo"
    private val outrosAndares: List<Planta.Andar> = casa?.andares?.drop(1) ?: emptyList()

    val comodos = ArrayList<Ed>()
    /** Pares de ids sem parede entre si, sempre com o menor id primeiro. */
    val integrados = LinkedHashSet<Pair<String, String>>()
    val portas = ArrayList<DoubleArray>()

    private val historico = ArrayList<String>()
    /** Mudou desde que abriu (para perguntar antes de sair sem salvar). */
    var mudou = false; private set

    init { carregar(casa?.andares?.firstOrNull()) }

    private fun carregar(a: Planta.Andar?) {
        comodos.clear(); integrados.clear(); portas.clear()
        if (a == null) return
        for (c in a.comodos) comodos.add(Ed(c.id, c.nome, c.tipo, c.partes.map { copia(it) }.toMutableList(),
            c.luzes.map { copia(it) }.toMutableList(), c.rotulo?.let { copia(it) }, c.entidades,
            c.nomesFalados.toMutableList(), c.palavrasLuz, c.evitarPalavras, c.mostrarNome))
        for ((x, y) in a.integrados) integrados.add(par(x, y))
        for (p in a.portas) portas.add(copia(p))
    }

    private fun par(a: String, b: String) = if (a <= b) a to b else b to a

    fun comodo(id: String): Ed? = comodos.firstOrNull { it.id == id }

    /** O andar como está agora (sem deslocar nem limpar), para desenhar. */
    fun andar(): Planta.Andar = Planta.Andar(andarId, andarNome, comodos.map { c ->
        Planta.Comodo(c.id, c.nome, c.tipo, c.partes.map { copia(it) }, c.luzes.map { copia(it) }, c.rotulo?.let { copia(it) },
            c.entidades, c.nomesFalados.toList(), c.palavrasLuz, c.evitarPalavras, c.mostrarNome)
    }, integrados.toList(), portas.map { copia(it) })

    fun paredes(): List<DoubleArray> = Planta.paredes(andar())

    /** Onde poderia haver parede (sem tirar as portas): é aí que uma porta pode ficar. */
    fun paredesSemPortas(): List<DoubleArray> {
        val a = andar()
        return Planta.paredes(Planta.Andar(a.id, a.nome, a.comodos, a.integrados, emptyList()))
    }

    /** Limites do desenho (x1, y1, x2, y2); null sem cômodos. */
    fun limites(): DoubleArray? {
        val ps = comodos.flatMap { it.partes }
        if (ps.isEmpty()) return null
        return doubleArrayOf(ps.minOf { it[0] }, ps.minOf { it[1] }, ps.maxOf { it[2] }, ps.maxOf { it[3] })
    }

    // ------------------------------------------------------------------ desfazer

    private fun fotografar() {
        historico.add(Planta.toJson(Planta.Casa(nomeCasa, listOf(andar()))).toString())
        if (historico.size > MAX_DESFAZER) historico.removeAt(0)
        mudou = true
    }

    /** Chame no começo de um arrasto: o arrasto inteiro se desfaz de uma vez. */
    fun inicioGesto() = fotografar()

    /** No fim de um arrasto que não mudou nada, tira a foto inútil. */
    fun gestoSemEfeito() { if (historico.isNotEmpty()) historico.removeAt(historico.size - 1) }

    val podeDesfazer get() = historico.isNotEmpty()

    fun desfazer(): Boolean {
        if (historico.isEmpty()) return false
        val o = JSONObject(historico.removeAt(historico.size - 1))
        carregar(Planta.fromJson(o).andares.firstOrNull())
        return true
    }

    // ------------------------------------------------------------------ cômodos

    private fun livre(r: DoubleArray, ignorarComodo: Ed? = null, ignorarParte: DoubleArray? = null): Boolean =
        comodos.all { c -> c.partes.all { p -> p === ignorarParte || (c === ignorarComodo && ignorarParte == null) || !sobrepoem(p, r) } }

    private fun idNovo(nome: String): String {
        val base = TextCorrector.normalize(nome).replace(' ', '_').ifEmpty { "comodo" }
        if (comodo(base) == null) return base
        var i = 2
        while (comodo("${base}_$i") != null) i++
        return "${base}_$i"
    }

    /** Nome sugerido para um cômodo novo do tipo: "Quarto", depois "Quarto 2"… */
    fun nomeSugerido(tipoId: String): String {
        val base = tipo(tipoId).nome
        val nomes = comodos.map { TextCorrector.normalize(it.nome) }.toSet()
        if (TextCorrector.normalize(base) !in nomes) return base
        var i = 2
        while (TextCorrector.normalize("$base $i") in nomes) i++
        return "$base $i"
    }

    /** Põe um cômodo novo à direita do que já existe, alinhado em cima. */
    fun adicionar(tipoId: String, nome: String = nomeSugerido(tipoId)): Ed {
        fotografar()
        val t = tipo(tipoId)
        val lim = limites()
        val x = lim?.get(2) ?: 0.0
        val y = lim?.get(1) ?: 0.0
        val r = doubleArrayOf(x, y, x + t.largura, y + t.fundo)
        val n = nome.trim().ifEmpty { nomeSugerido(tipoId) }
        val c = Ed(idNovo(n), n, t.id, mutableListOf(r), mutableListOf(doubleArrayOf((r[0] + r[2]) / 2, (r[1] + r[3]) / 2)),
            null, emptyList(), mutableListOf(), emptyList(), emptyList(), t.id != "corredor")
        comodos.add(c)
        return c
    }

    /** Troca nome, tipo e se o nome aparece. O id fica (as luzes escolhidas continuam valendo). */
    fun editar(id: String, nome: String, tipoId: String, mostrarNome: Boolean): Boolean {
        val c = comodo(id) ?: return false
        val n = nome.trim()
        if (n.isEmpty()) return false
        fotografar()
        val antigo = TextCorrector.normalize(c.nome)
        // o nome falado igual ao nome antigo acompanha a troca; os outros jeitos de chamar ficam
        for (i in c.nomesFalados.indices) if (TextCorrector.normalize(c.nomesFalados[i]) == antigo) c.nomesFalados[i] = n.lowercase()
        c.nome = n
        c.tipo = tipo(tipoId).id
        c.mostrarNome = mostrarNome
        return true
    }

    fun remover(id: String): Boolean {
        val c = comodo(id) ?: return false
        fotografar()
        comodos.remove(c)
        integrados.removeAll { it.first == id || it.second == id }
        return true
    }

    /** Arrasta o cômodo inteiro (com luzes, nome e portas das bordas dele). Recusa se bater em outro. */
    fun mover(id: String, dx: Double, dy: Double): Boolean {
        val c = comodo(id) ?: return false
        val mx = snap(dx); val my = snap(dy)
        if (Math.abs(mx) < EPS && Math.abs(my) < EPS) return false
        val novas = c.partes.map { doubleArrayOf(it[0] + mx, it[1] + my, it[2] + mx, it[3] + my) }
        if (!novas.all { livre(it, ignorarComodo = c) }) return false
        val minhas = portas.filter { p -> c.partes.any { r -> naBorda(p, r) } }
        for (i in c.partes.indices) c.partes[i] = novas[i]
        for (l in c.luzes) { l[0] += mx; l[1] += my }
        c.rotulo?.let { it[0] += mx; it[1] += my }
        for (p in minhas) { p[0] += mx; p[2] += mx; p[1] += my; p[3] += my }
        mudou = true
        return true
    }

    /** A porta [p] está sobre uma das bordas do retângulo [r]? */
    private fun naBorda(p: DoubleArray, r: DoubleArray): Boolean {
        val s = Planta.Seg.of(p)
        val bordas = listOf(Planta.Seg(true, r[1], r[0], r[2]), Planta.Seg(true, r[3], r[0], r[2]),
            Planta.Seg(false, r[0], r[1], r[3]), Planta.Seg(false, r[2], r[1], r[3]))
        return bordas.any { b -> b.h == s.h && Math.abs(b.c - s.c) < EPS && s.a >= b.a - EPS && s.b <= b.b + EPS }
    }

    /**
     * Arrasta um canto de uma parte (0 = cima-esquerda, 1 = cima-direita, 2 = baixo-direita, 3 = baixo-esquerda)
     * até (x, y), na grade. Mínimo 0,5 m; recusa se bater em outra parte.
     */
    fun redimensionar(id: String, parte: Int, canto: Int, x: Double, y: Double): Boolean {
        val c = comodo(id) ?: return false
        val r = c.partes.getOrNull(parte) ?: return false
        val sx = snap(x); val sy = snap(y)
        val n = r.copyOf()
        when (canto) {
            0 -> { n[0] = minOf(sx, r[2] - MIN); n[1] = minOf(sy, r[3] - MIN) }
            1 -> { n[2] = maxOf(sx, r[0] + MIN); n[1] = minOf(sy, r[3] - MIN) }
            2 -> { n[2] = maxOf(sx, r[0] + MIN); n[3] = maxOf(sy, r[1] + MIN) }
            3 -> { n[0] = minOf(sx, r[2] - MIN); n[3] = maxOf(sy, r[1] + MIN) }
            else -> return false
        }
        if ((0..3).all { Math.abs(n[it] - r[it]) < EPS }) return false
        if (!livre(n, ignorarParte = r)) return false
        val antes = r.copyOf()
        for (i in 0..3) r[i] = n[i]
        // luz que era desta parte e ficou de fora volta para dentro
        for (l in c.luzes) if (dentro(l, antes) && !c.contem(l[0], l[1])) { l[0] = l[0].coerceIn(r[0] + 0.25, r[2] - 0.25); l[1] = l[1].coerceIn(r[1] + 0.25, r[3] - 0.25) }
        c.rotulo?.let { if (!c.contem(it[0], it[1])) c.rotulo = null }
        mudou = true
        return true
    }

    private fun dentro(p: DoubleArray, r: DoubleArray) = p[0] >= r[0] - EPS && p[0] <= r[2] + EPS && p[1] >= r[1] - EPS && p[1] <= r[3] + EPS

    /** Junta mais um retângulo de 2 × 2 m ao cômodo (para cômodos em L), encostado na maior parte. Devolve o índice. */
    fun estender(id: String): Int? {
        val c = comodo(id) ?: return null
        val r = c.partes[c.maiorParte()]
        val lado = 2.0
        val opcoes = listOf(
            doubleArrayOf(r[2], r[1], r[2] + lado, r[1] + lado), doubleArrayOf(r[0], r[3], r[0] + lado, r[3] + lado),
            doubleArrayOf(r[0] - lado, r[1], r[0], r[1] + lado), doubleArrayOf(r[0], r[1] - lado, r[0] + lado, r[1]),
            doubleArrayOf(r[2] - lado, r[3], r[2], r[3] + lado), doubleArrayOf(r[2], r[3] - lado, r[2] + lado, r[3]))
        val nova = opcoes.firstOrNull { livre(it) } ?: return null
        fotografar()
        c.partes.add(nova)
        return c.partes.size - 1
    }

    /** Tira uma parte de um cômodo que tem mais de uma. As luzes dela vão para a maior parte que sobrou. */
    fun removerParte(id: String, parte: Int): Boolean {
        val c = comodo(id) ?: return false
        if (c.partes.size < 2 || parte !in c.partes.indices) return false
        fotografar()
        val r = c.partes.removeAt(parte)
        val alvo = c.partes[c.maiorParte()]
        val orfas = c.luzes.filter { dentro(it, r) && !c.contem(it[0], it[1]) }
        c.luzes.removeAll(orfas)
        if (c.luzes.isEmpty()) c.luzes.add(doubleArrayOf((alvo[0] + alvo[2]) / 2, (alvo[1] + alvo[3]) / 2))
        c.rotulo?.let { if (!c.contem(it[0], it[1])) c.rotulo = null }
        return true
    }

    fun comodoEm(x: Double, y: Double): Ed? = comodos.lastOrNull { it.contem(x, y) }

    fun parteEm(c: Ed, x: Double, y: Double): Int = c.partes.indexOfFirst { dentro(doubleArrayOf(x, y), it) }

    /** Canto de alguma parte do cômodo perto de (x, y): par (parte, canto) ou null. */
    fun cantoEm(id: String, x: Double, y: Double, tol: Double): Pair<Int, Int>? {
        val c = comodo(id) ?: return null
        var melhor: Pair<Int, Int>? = null
        var dist = tol
        for ((i, r) in c.partes.withIndex()) {
            val cantos = listOf(r[0] to r[1], r[2] to r[1], r[2] to r[3], r[0] to r[3])
            for ((k, p) in cantos.withIndex()) {
                val d = Math.hypot(p.first - x, p.second - y)
                if (d <= dist) { dist = d; melhor = i to k }
            }
        }
        return melhor
    }

    // ------------------------------------------------------------------ ambientes integrados

    /** Cômodos que encostam neste (onde dá para tirar a parede). */
    fun vizinhos(id: String): List<Ed> {
        val c = comodo(id) ?: return emptyList()
        return comodos.filter { o -> o !== c && c.partes.any { a -> o.partes.any { b -> Planta.bordaComum(a, b).isNotEmpty() } } }
    }

    fun integrado(a: String, b: String) = par(a, b) in integrados

    /** Tira ou devolve a parede entre dois cômodos que se encostam. */
    fun alternarIntegrado(a: String, b: String): Boolean {
        if (a == b || comodo(a) == null || vizinhos(a).none { it.id == b }) return false
        fotografar()
        val p = par(a, b)
        if (!integrados.remove(p)) integrados.add(p)
        return true
    }

    // ------------------------------------------------------------------ portas

    /** Toque numa parede: abre uma porta de 0,8 m ali, ou fecha a porta que já estava. */
    fun alternarPorta(x: Double, y: Double, tol: Double): Porta {
        val existente = portas.firstOrNull { distancia(Planta.Seg.of(it), x, y) <= tol }
        if (existente != null) {
            fotografar()
            portas.remove(existente)
            return Porta.REMOVIDA
        }
        val parede = paredesSemPortas().map { Planta.Seg.of(it) }
            .map { it to distancia(it, x, y) }.filter { it.second <= tol }.minByOrNull { it.second }?.first
            ?: return Porta.NENHUMA
        val len = minOf(PORTA, parede.len())
        val centro = Math.round((if (parede.h) x else y) * 10) / 10.0
        val a = (centro - len / 2).coerceIn(parede.a, parede.b - len)
        val p = Planta.Seg(parede.h, parede.c, a, a + len)
        if (portas.any { val o = Planta.Seg.of(it); o.h == p.h && Math.abs(o.c - p.c) < EPS && o.a < p.b - EPS && o.b > p.a + EPS }) return Porta.NENHUMA
        fotografar()
        portas.add(p.arr())
        return Porta.CRIADA
    }

    private fun distancia(s: Planta.Seg, x: Double, y: Double): Double {
        val (u, v) = if (s.h) x to y else y to x
        val du = when { u < s.a -> s.a - u; u > s.b -> u - s.b; else -> 0.0 }
        return Math.hypot(du, v - s.c)
    }

    // ------------------------------------------------------------------ luzes

    /** Ponto de luz perto de (x, y): par (id do cômodo, índice) ou null. */
    fun luzEm(x: Double, y: Double, tol: Double): Pair<String, Int>? {
        var melhor: Pair<String, Int>? = null
        var dist = tol
        for (c in comodos) for ((i, l) in c.luzes.withIndex()) {
            val d = Math.hypot(l[0] - x, l[1] - y)
            if (d <= dist) { dist = d; melhor = c.id to i }
        }
        return melhor
    }

    /** Arrasta um ponto de luz; ele não sai de dentro do cômodo. */
    fun moverLuz(id: String, i: Int, x: Double, y: Double): Boolean {
        val c = comodo(id) ?: return false
        val l = c.luzes.getOrNull(i) ?: return false
        val nx = Math.round(x * 10) / 10.0; val ny = Math.round(y * 10) / 10.0
        if (!c.contem(nx, ny)) return false
        if (Math.abs(nx - l[0]) < EPS && Math.abs(ny - l[1]) < EPS) return false
        l[0] = nx; l[1] = ny
        mudou = true
        return true
    }

    // ------------------------------------------------------------------ salvar

    /** A planta pronta para gravar: começa em 0, 0 e sem portas soltas. null = sem cômodos (só o personagem). */
    fun casa(): Planta.Casa? {
        if (comodos.isEmpty()) return null
        val lim = limites()!!
        val dx = -lim[0]; val dy = -lim[1]
        fun m(a: DoubleArray) = DoubleArray(a.size) { i -> a[i] + (if (i % 2 == 0) dx else dy) }
        val a = andar()
        val livres = paredesSemPortas().map { Planta.Seg.of(it) }
        val portasValidas = a.portas.filter { p ->
            val s = Planta.Seg.of(p)
            livres.any { w -> w.h == s.h && Math.abs(w.c - s.c) < EPS && s.a >= w.a - EPS && s.b <= w.b + EPS }
        }
        val andar = Planta.Andar(a.id, a.nome, a.comodos.map { c ->
            Planta.Comodo(c.id, c.nome, c.tipo, c.partes.map { m(it) }, c.luzes.map { m(it) }, c.rotulo?.let { m(it) },
                c.entidades, c.nomesFalados, c.palavrasLuz, c.evitarPalavras, c.mostrarNome)
        }, a.integrados, portasValidas.map { m(it) })
        return Planta.Casa(nomeCasa, listOf(andar) + outrosAndares)
    }

    /** Problemas que impedem salvar (vazio = pode salvar). */
    fun problemas(): List<String> = casa()?.let { Planta.validar(it) } ?: emptyList()
}
