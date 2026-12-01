import io.github.duduferaso.halocalassistant.home.Planta
import io.github.duduferaso.halocalassistant.home.PlantaEditor
import org.json.JSONObject

// Editor da planta (PlantaEditor): montar a casa à mão, sem escrever JSON.
fun main() {
    var falhas = 0
    fun ok(c: Boolean, m: String) { if (!c) falhas++; println((if (c) "PASSOU " else "FALHOU ") + m) }
    fun near(a: Double, b: Double) = Math.abs(a - b) < 0.001
    fun rect(r: DoubleArray, x1: Double, y1: Double, x2: Double, y2: Double) = near(r[0], x1) && near(r[1], y1) && near(r[2], x2) && near(r[3], y2)

    // ---- começando do zero
    val e = PlantaEditor(null)
    ok(e.casa() == null && e.problemas().isEmpty(), "sem cômodos = sem planta (só o personagem)")
    val sala = e.adicionar("sala")
    ok(sala.nome == "Sala" && sala.id == "sala" && rect(sala.partes[0], 0.0, 0.0, 4.0, 4.0), "primeiro cômodo na origem, tamanho do tipo")
    ok(sala.luzes.size == 1 && near(sala.luzes[0][0], 2.0), "cômodo novo já tem um ponto de luz no meio")
    val coz = e.adicionar("cozinha")
    ok(rect(coz.partes[0], 4.0, 0.0, 7.0, 3.0), "o próximo entra à direita, encostado")
    val q1 = e.adicionar("quarto")
    val q2 = e.adicionar("quarto")
    ok(q1.nome == "Quarto" && q2.nome == "Quarto 2" && q2.id == "quarto_2", "nomes e ids sem repetir")
    ok(e.adicionar("corredor").mostrarNome == false, "corredor sem nome desenhado")
    ok(e.adicionar("cozinha", "Área gourmet").id == "area_gourmet", "id a partir do nome, sem acento")

    // ---- paredes automáticas
    val e2 = PlantaEditor(null)
    val a = e2.adicionar("sala")          // 0,0 – 4,4
    val b = e2.adicionar("cozinha")       // 4,0 – 7,3
    val paredes = e2.paredes()
    ok(paredes.any { near(it[0], 4.0) && near(it[2], 4.0) && it[1] < 0.001 && it[3] > 2.999 }, "parede entre sala e cozinha sai sozinha")
    ok(paredes.any { near(it[1], 0.0) && near(it[3], 0.0) && near(it[0], 0.0) && near(it[2], 7.0) }, "contorno de cima vira uma parede só")

    // integrados
    ok(e2.alternarIntegrado(a.id, b.id) && e2.integrado(b.id, a.id), "integrar sala e cozinha")
    ok(e2.paredes().none { near(it[0], 4.0) && near(it[2], 4.0) && it[1] < 2.9 }, "integrados: some a parede entre eles")
    ok(e2.alternarIntegrado(a.id, b.id) && !e2.integrado(a.id, b.id), "integrar de novo devolve a parede")
    val longe = e2.adicionar("banheiro")  // 7,0 – 9,2.5: encosta só na cozinha
    ok(!e2.alternarIntegrado(a.id, longe.id), "não integra cômodos que não se encostam")
    ok(e2.vizinhos(b.id).map { it.id }.toSet() == setOf(a.id, longe.id), "vizinhos da cozinha")

    // ---- portas: toque na parede
    ok(e2.alternarPorta(4.05, 1.5, 0.3) == PlantaEditor.Porta.CRIADA, "toque na parede abre porta")
    val p = e2.portas.last()
    ok(near(p[0], 4.0) && near(p[2], 4.0) && near(p[3] - p[1], 0.8) && near((p[1] + p[3]) / 2, 1.5), "porta de 0,8 m centrada no toque")
    ok(e2.paredes().none { near(it[0], 4.0) && it[1] < 1.5 && it[3] > 1.5 }, "a porta abre o vão na parede")
    ok(e2.alternarPorta(4.0, 1.6, 0.3) == PlantaEditor.Porta.REMOVIDA && e2.portas.isEmpty(), "toque na porta fecha")
    ok(e2.alternarPorta(4.0, 0.1, 0.3) == PlantaEditor.Porta.CRIADA && e2.portas.last()[1] >= -0.001, "porta perto do canto não sai da parede")
    ok(e2.alternarPorta(2.0, 2.0, 0.3) == PlantaEditor.Porta.NENHUMA, "toque no meio do cômodo não faz porta")

    // ---- mover e redimensionar
    val e3 = PlantaEditor(null)
    val s3 = e3.adicionar("sala")      // 0,0 – 4,4
    val c3 = e3.adicionar("cozinha")   // 4,0 – 7,3
    ok(!e3.mover(c3.id, -1.0, 0.0), "não move por cima de outro cômodo")
    ok(e3.mover(c3.id, 0.26, 1.1) && rect(c3.partes[0], 4.5, 1.0, 7.5, 4.0), "move na grade de 0,5 m")
    ok(near(c3.luzes[0][0], 6.0) && near(c3.luzes[0][1], 2.5), "a luz vai junto")
    ok(!e3.redimensionar(c3.id, 0, 0, 3.0, 1.0), "não estica por cima da sala")
    ok(e3.redimensionar(c3.id, 0, 2, 9.2, 6.1) && rect(c3.partes[0], 4.5, 1.0, 9.0, 6.0), "estica pelo canto de baixo à direita")
    ok(e3.redimensionar(c3.id, 0, 2, 3.0, 0.0) && rect(c3.partes[0], 4.5, 1.0, 5.0, 1.5), "não fica menor que 0,5 × 0,5 m")
    ok(c3.contem(c3.luzes[0][0], c3.luzes[0][1]), "luz que ficou de fora volta para dentro")
    ok(e3.cantoEm(s3.id, 3.9, 3.9, 0.3) == (0 to 2), "acha o canto perto do toque")

    // porta acompanha o cômodo que se move
    val e4 = PlantaEditor(null)
    val s4 = e4.adicionar("sala"); val q4 = e4.adicionar("quarto")
    e4.alternarPorta(4.0, 2.0, 0.3)          // parede comum
    e4.alternarPorta(2.0, 0.0, 0.3)          // parede de fora, só da sala
    e4.mover(s4.id, 0.0, 2.0)
    ok(e4.portas.any { near(it[1], 2.0) && near(it[3], 2.0) }, "porta da parede de fora acompanha a sala")

    // ---- estender (cômodo em L) e tirar parte
    val e5 = PlantaEditor(null)
    val s5 = e5.adicionar("sala")
    val i = e5.estender(s5.id)
    ok(i == 1 && rect(s5.partes[1], 4.0, 0.0, 6.0, 2.0), "estender junta um bloco 2 × 2 encostado")
    ok(e5.paredes().none { near(it[0], 4.0) && near(it[2], 4.0) && it[1] < 1.9 }, "entre partes do mesmo cômodo não há parede")
    ok(e5.problemas().isEmpty(), "cômodo em L é válido")
    ok(e5.removerParte(s5.id, 1) && s5.partes.size == 1, "tira a parte extra")
    ok(!e5.removerParte(s5.id, 0), "não tira a última parte")

    // ---- luzes
    val e6 = PlantaEditor(null)
    val s6 = e6.adicionar("sala")
    ok(e6.luzEm(2.1, 1.9, 0.4) == (s6.id to 0), "acha o ponto de luz perto do toque")
    ok(e6.moverLuz(s6.id, 0, 1.03, 3.0) && near(s6.luzes[0][0], 1.0), "arrasta a luz")
    ok(!e6.moverLuz(s6.id, 0, 5.0, 3.0), "luz não sai do cômodo")

    // ---- editar nome e tipo (o id fica)
    val base = Planta.fromJson(JSONObject(java.io.File("../examples/planta.json").readText()))
    val e7 = PlantaEditor(base)
    val quarto = e7.comodo("quarto")!!
    ok(quarto.nomesFalados.contains("quarto"), "planta de exemplo carregada")
    ok(e7.editar("quarto", "Suíte", "quarto", true) && quarto.id == "quarto" && quarto.nome == "Suíte", "renomear mantém o id")
    ok(quarto.nomesFalados.contains("suíte") && quarto.nomesFalados.contains("quarto de casal") && !quarto.nomesFalados.contains("quarto"),
        "o nome falado igual ao antigo acompanha; os outros ficam")
    ok(!e7.editar("quarto", "  ", "quarto", true), "nome vazio não vale")

    // ---- desfazer
    val e8 = PlantaEditor(base)
    ok(!e8.mudou && !e8.podeDesfazer, "abre sem mudanças")
    e8.remover("cozinha")
    ok(e8.comodo("cozinha") == null && e8.mudou, "apaga cômodo")
    ok(e8.desfazer() && e8.comodo("cozinha") != null, "desfazer traz de volta")
    ok(e8.integrado("sala", "cozinha"), "desfazer traz os integrados também")
    e8.inicioGesto(); e8.mover("escritorio", 1.0, 0.0); e8.mover("escritorio", 0.5, 0.0)
    ok(e8.desfazer() && rect(e8.comodo("escritorio")!!.partes[0], 6.0, 5.0, 8.0, 8.0), "um arrasto inteiro se desfaz de uma vez")
    e8.remover("sala")
    ok(e8.integrados.none { it.first == "sala" || it.second == "sala" }, "apagar cômodo tira os integrados dele")

    // ---- salvar
    val e9 = PlantaEditor(null)
    val s9 = e9.adicionar("sala")
    e9.mover(s9.id, -2.0, -1.0)         // foi para o negativo
    e9.adicionar("cozinha")
    e9.alternarPorta(-1.0, -1.0, 0.3)
    val c9 = e9.casa()!!
    val r0 = c9.andares[0].comodos[0].partes[0]
    ok(rect(r0, 0.0, 0.0, 4.0, 4.0), "ao salvar, a planta começa em 0, 0")
    ok(c9.andares[0].portas.all { it.all { v -> v >= -0.001 } }, "portas deslocadas junto")
    ok(Planta.validar(c9).isEmpty(), "planta salva é válida")
    val volta = Planta.fromJson(JSONObject(Planta.toJson(c9).toString()))
    ok(volta.andares[0].comodos.size == 2 && Planta.paredes(volta.andares[0]).isNotEmpty(), "planta.json de ida e volta")
    // porta que ficou solta (a parede sumiu) não vai para o arquivo
    val e10 = PlantaEditor(null)
    val x = e10.adicionar("sala"); val y = e10.adicionar("cozinha")
    e10.alternarPorta(4.0, 1.5, 0.3)
    e10.alternarIntegrado(x.id, y.id)
    ok(e10.casa()!!.andares[0].portas.isEmpty(), "porta entre integrados é descartada ao salvar")
    // a planta de exemplo passa pelo editor sem mudar
    val e11 = PlantaEditor(base)
    val c11 = e11.casa()!!
    ok(Planta.paredes(c11.andares[0]).size == Planta.paredes(base.andares[0]).size, "abrir e salvar sem mexer mantém as paredes")
    ok(c11.andares[0].portas.size == base.andares[0].portas.size, "e as portas")
    ok(c11.andares[0].comodos.map { it.entidades } == base.andares[0].comodos.map { it.entidades }, "e as luzes escolhidas")

    println(if (falhas == 0) "TODOS OS TESTES PASSARAM" else "$falhas FALHARAM")
}
