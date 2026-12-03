import io.github.duduferaso.halocalassistant.settings.MenuConfig

// Organização e busca das configurações (MenuConfig). Roda a partir de tests/.
fun main() {
    var falhas = 0
    fun ok(c: Boolean, m: String) { if (!c) falhas++; println((if (c) "PASSOU " else "FALHOU ") + m) }

    // ---- organização
    val ids = MenuConfig.CATEGORIAS.map { it.id }
    ok(ids.size == ids.toSet().size, "categorias sem id repetido")
    ok(MenuConfig.CATEGORIAS.size <= 6, "menu curto (${MenuConfig.CATEGORIAS.size} categorias)")
    val titulos = MenuConfig.SECOES.map { it.titulo }
    ok(titulos.size == titulos.toSet().size, "seções sem título repetido")
    ok(MenuConfig.SECOES.all { it.categoria in ids }, "toda seção aponta para uma categoria que existe")
    ok(MenuConfig.CATEGORIAS.all { MenuConfig.secoesDe(it.id).isNotEmpty() }, "nenhuma categoria vazia")

    // Toda seção montada na tela tem lugar no menu (seção esquecida cairia em “Sistema” sem ninguém ver).
    val tela = java.io.File("../android/app/src/main/java/io/github/duduferaso/halocalassistant/ui/SettingsActivity.kt").readText()
    val montadas = Regex("section\\(\"([^\"]+)\"\\)").findAll(tela).map { it.groupValues[1] }.toList()
    ok(montadas.size >= 15, "achou as seções da tela (${montadas.size})")
    for (t in montadas) ok(MenuConfig.secao(t) != null, "seção da tela está no menu: $t")
    for (t in titulos) ok(t in montadas, "seção do menu existe na tela: $t")

    // Coisas que estavam espalhadas ficam juntas
    ok(MenuConfig.secao("Noite")?.categoria == MenuConfig.secao("Boa noite: hibernar")?.categoria, "noite e hibernar na mesma página")
    ok(MenuConfig.secao("Treino físico")?.categoria == "funcoes", "treino físico em Funções (não se confunde com o treino de voz)")

    // ---- busca
    fun onde(q: String): List<String> = MenuConfig.SECOES.filter { MenuConfig.combina(q, it, "") }.map { it.titulo }
    fun acha(q: String, secao: String) = ok(secao in onde(q), "“$q” acha “$secao”")
    fun naoAcha(q: String, secao: String) = ok(secao !in onde(q), "“$q” não traz “$secao”")

    acha("senha", "Home Assistant")
    acha("token", "Home Assistant")
    acha("sensibilidade", "Chamada: “Hey Tony”")
    acha("ativa sozinho", "Chamada: “Hey Tony”")
    acha("backup", "Pacote de configuração")
    acha("hiber", "Boa noite: hibernar")
    acha("BATERIA", "Diagnóstico")
    acha("calendário", "Agenda")
    acha("exercicio", "Treino físico")
    acha("volume", "Escuta e resposta")
    acha("volume", "Noite")
    acha("brilho", "Aparelho")
    acha("brilho", "Noite")
    acha("atualizar", "Atualizações")
    acha("relógio", "Tela inicial")
    acha("paredes", "Planta da casa")
    acha("claude", "Modo desenvolvedor")
    acha("manual", "Ajuda")
    acha("como usar", "Ajuda")
    acha("silero", "Chamada: “Hey Tony”")
    acha("modelo v6", "Chamada: “Hey Tony”")
    acha("issue", "Modo desenvolvedor")
    acha("desenhar planta", "Planta da casa")
    acha("luz", "Luzes")
    naoAcha("senha", "Noite")
    naoAcha("hibernar", "Luzes")
    // várias palavras: todas têm de estar lá
    acha("volume noite", "Noite")
    naoAcha("volume noite", "Escuta e resposta")
    // começo de palavra, não meio (“ora” não acha “hora”)
    naoAcha("ora", "Noite")

    // o texto do próprio campo também conta
    val esc = MenuConfig.secao("Escuta e resposta")!!
    ok(MenuConfig.combina("bipe", esc, "Bipe ao começar a ouvir"), "acha pelo texto do campo")
    ok(MenuConfig.combina("começar ouvir", esc, "Bipe ao começar a ouvir"), "acentos e várias palavras")
    ok(!MenuConfig.combina("token", esc, "Bipe ao começar a ouvir"), "campo de outra coisa fica de fora")
    // categoria conta
    ok(MenuConfig.combina("sistema", MenuConfig.secao("Diagnóstico")!!, ""), "buscar o nome da categoria traz as seções dela")

    // busca vazia ou só com palavras vazias mostra tudo
    ok(MenuConfig.termos("  ").isEmpty() && MenuConfig.combina("", esc, ""), "busca vazia mostra tudo")
    ok(MenuConfig.termos("o de da").isEmpty(), "palavras vazias não contam")
    ok(MenuConfig.termos("Luz da Sala!") == listOf("luz", "sala"), "normaliza a busca")

    println(if (falhas == 0) "TODOS OS TESTES PASSARAM" else "$falhas FALHARAM")
}
