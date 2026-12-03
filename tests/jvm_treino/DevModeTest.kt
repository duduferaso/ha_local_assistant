import io.github.duduferaso.halocalassistant.commands.DevMode
import io.github.duduferaso.halocalassistant.network.AiClient
import org.json.JSONObject

// Modo desenvolvedor (DevMode, puro) e o formato das IAs (AiClient, sem rede).
fun main() {
    var falhas = 0
    fun ok(c: Boolean, m: String) { if (!c) falhas++; println((if (c) "PASSOU " else "FALHOU ") + m) }

    // ---- entrar e sair por voz
    for (f in listOf("modo desenvolvedor", "Modo desenvolvedor.", "ativa o modo desenvolvedor", "entra no modo dev",
            "liga o modo de desenvolvimento", "modo programador", "vamos para o modo desenvolvedor",
            "ativar modo dev", "Ative o modo dev.", "habilita o modo desenvolvedor", "habilitar modo dev",
            "começa o modo dev", "inicie o modo desenvolvedor", "ligue o modo dev", "entre no modo dev"))
        ok(DevMode.pedido(f) == DevMode.Pedido.ENTRAR, "entra: “$f”")
    for (f in listOf("sai do modo desenvolvedor", "Desliga o modo dev.", "desativa o modo desenvolvedor", "volta ao normal",
            "modo normal", "encerra o modo de desenvolvimento", "cancelar modo dev", "Cancela o modo desenvolvedor.",
            "cancele o modo dev", "para o modo desenvolvedor", "finaliza o modo dev",
            "desabilita o modo dev", "desabilitar modo desenvolvedor", "desative o modo dev", "desligue o modo dev", "saia do modo dev"))
        ok(DevMode.pedido(f) == DevMode.Pedido.SAIR, "sai: “$f”")
    for (f in listOf("liga a luz da sala", "o que é o modo desenvolvedor do android", "modo noite", "desenvolvedor", "",
            "cancela o timer", "cancela", "para o alarme"))
        ok(DevMode.pedido(f) == null, "não é troca de modo: “$f”")

    val sem = DevMode.Ia()
    val maq = DevMode.Ia(DevMode.MAQUINA, "192.0.2.10:8787", "", "chave-pareamento")
    ok(!sem.configurada && DevMode.falaEntrar(sem).contains("sem IA"), "sem IA: avisa onde configurar")
    ok(maq.configurada && DevMode.falaEntrar(maq).contains("Claude Code"), "máquina configurada: fala do Claude Code")
    ok(maq.enderecoFinal == "http://192.0.2.10:8787", "endereço da ponte ganha http://")
    ok(DevMode.Ia(DevMode.MAQUINA, "192.0.2.10:8787", "", "").configurada.not(), "máquina sem chave de pareamento não vale")
    ok(DevMode.Ia(DevMode.OPENAI, "http://192.0.2.5:11434/v1", "llama3.2", "").configurada, "Ollama na rede: sem chave")
    ok(!DevMode.Ia(DevMode.OPENAI, "", "gpt", "").configurada, "OpenAI na nuvem sem chave não vale")
    ok(!DevMode.Ia(DevMode.ANTHROPIC, "", "", "sk").configurada, "Anthropic sem modelo não vale")
    ok(DevMode.Ia(DevMode.ANTHROPIC, "", "m", "sk").enderecoFinal == "https://api.anthropic.com/v1", "endereço padrão da Anthropic")

    // ---- issues
    ok(DevMode.issue("anota uma issue: o alarme não para quando eu chamo") == "o alarme não para quando eu chamo", "issue com texto")
    ok(DevMode.issue("Registra um bug que o bipe toca duas vezes.") == "o bipe toca duas vezes", "bug com “que”")
    ok(DevMode.issue("abre uma ichu sobre a planta") == "a planta", "Whisper escrevendo “ichu”")
    ok(DevMode.issue("anota isso: a tela pisca") == "a tela pisca", "Whisper escrevendo “isso”")
    ok(DevMode.issue("abre uma issue") == "", "issue sem texto: pede o relato")
    ok(DevMode.issue("nova ideia: botão de soneca") == "botão de soneca", "ideia")
    ok(DevMode.issue("isso não funciona") == null, "“isso” sem verbo não é issue")
    ok(DevMode.issue("liga a luz da sala") == null, "comando da casa não é issue")
    ok(DevMode.issue("coloca leite na lista de compras") == null, "lista não é issue")
    ok(DevMode.cancelar("Cancela.") && !DevMode.cancelar("cancela o alarme"), "cancelar a issue")

    val i1 = DevMode.montarIssue("o alarme não para quando eu chamo", "Alarme não para por voz\n\n## O que acontece\nO toque continua.", 1L, "2.0.0 · Redmi")
    ok(i1.titulo == "Alarme não para por voz" && i1.corpo.startsWith("## O que acontece"), "título e corpo da IA")
    ok(i1.corpo.contains("2.0.0 · Redmi") && i1.corpo.contains("Ditado por voz"), "rodapé com versão e aparelho")
    val i2 = DevMode.montarIssue("o alarme não para quando eu chamo pelo nome várias vezes seguidas na cozinha", null, 1L, "")
    ok(i2.titulo == "O alarme não para quando eu chamo pelo nome várias…" && i2.corpo.contains("na cozinha"), "sem IA: título das primeiras palavras")
    val i3 = DevMode.montarIssue("tela pisca", "# **Título:** Tela pisca ao acordar\n\nCorpo", 1L, "")
    ok(i3.titulo == "Tela pisca ao acordar", "limpa # e ** do título")
    val url = DevMode.urlIssue("dono/repo", DevMode.Issue("Bug & teste", "linha 1\nlinha 2 ção", 1L))
    ok(url.startsWith("https://github.com/dono/repo/issues/new?title=Bug%20%26%20teste&body=linha%201%0Alinha%202%20"), "endereço da issue nova codificado")
    val lista = DevMode.guardar(DevMode.decodeIssues(DevMode.encodeIssues(listOf(i2))), i1)
    ok(lista.size == 2 && lista[0].titulo == i1.titulo && lista[1].titulo == i2.titulo, "guarda a mais nova primeiro (ida e volta)")
    ok(DevMode.guardar((1..25).map { DevMode.Issue("t$it", "", 0) }, i1).size == 20, "no máximo 20 issues")
    ok(DevMode.decodeIssues("lixo").isEmpty(), "lista estragada vira vazia")

    // ---- conversa
    ok(DevMode.pergunta("Como eu ligo a luz pela API?") && DevMode.pergunta("por que o detector falhou") && DevMode.pergunta("explica o PlantaEditor"),
        "perguntas vão direto para a IA")
    ok(!DevMode.pergunta("liga a luz da sala") && !DevMode.pergunta("refatora o corretor"), "ordens seguem o caminho normal")
    val fala = DevMode.paraFala("## Resposta\n\n**Use** o `PlantaStore`.\n\n```kotlin\nval x = 1\n```\n- item um\n1. passo")
    ok(!fala.contains("#") && !fala.contains("*") && !fala.contains("`") && fala.contains("(o código está na tela)") && fala.contains("Use o PlantaStore."),
        "tira Markdown e código da fala: $fala")
    ok(DevMode.paraFala("Veja speak_ha e voice_file.") == "Veja speak_ha e voice_file.", "não estraga nomes com _ (speak_ha)")
    val longa = DevMode.paraFala("Primeira frase. ".repeat(80), 120)
    ok(longa.length <= 120 && longa.endsWith("."), "corta a fala num fim de frase")
    ok(DevMode.continua("Quer que eu rode os testes?") && !DevMode.continua("Feito."), "pergunta de volta reabre o microfone")
    ok(DevMode.sistema("v2").contains("4 frases") && DevMode.personalidadeMaquina().contains("Markdown"), "personalidade pede respostas curtas e faláveis")

    // memória curta
    DevMode.Memoria.limpar()
    DevMode.Memoria.adicionar("p1", "r1", 1000L)
    DevMode.Memoria.sessao = "s1"
    ok(DevMode.Memoria.recentes(2000L).size == 2 && DevMode.Memoria.sessao == "s1", "lembra a conversa")
    for (k in 2..6) DevMode.Memoria.adicionar("p$k", "r$k", 3000L)
    ok(DevMode.Memoria.recentes(3000L).size == 8 && DevMode.Memoria.recentes(3000L)[0].texto == "p3", "guarda só as 8 últimas mensagens")
    ok(DevMode.Memoria.recentes(3000L + 11 * 60_000L).isEmpty() && DevMode.Memoria.sessao == null, "esquece depois de 10 minutos parada")

    // ---- formatos das IAs (sem rede)
    val hist = listOf(DevMode.Msg("user", "oi"), DevMode.Msg("assistant", "olá"))
    val oa = AiClient.corpoOpenAi("llama3.2", "sis", hist, "pergunta", 300)
    ok(oa.optJSONArray("messages")!!.length() == 4 && oa.optJSONArray("messages")!!.getJSONObject(0).optString("role") == "system", "OpenAI: system + histórico + pergunta")
    val an = AiClient.corpoAnthropic("m", "sis", hist, "pergunta", 300)
    ok(an.optString("system") == "sis" && an.optJSONArray("messages")!!.length() == 3 && an.optInt("max_tokens") == 300, "Anthropic: system à parte")
    ok(AiClient.lerOpenAi("""{"choices":[{"message":{"role":"assistant","content":" Feito. "}}]}""") == "Feito.", "lê resposta OpenAI")
    ok(AiClient.lerAnthropic("""{"content":[{"type":"text","text":"Parte 1. "},{"type":"tool_use"},{"type":"text","text":"Parte 2."}]}""") == "Parte 1. Parte 2.", "lê resposta Anthropic")
    val pronto = AiClient.lerPonte("""{"estado":"pronto","resposta":"Ok.","sessao":"s9","id":"a"}""")
    ok(pronto.texto == "Ok." && pronto.sessao == "s9" && pronto.tarefa == null, "ponte: pronto")
    val trab = AiClient.lerPonte("""{"estado":"trabalhando","id":"abc"}""")
    ok(trab.texto == null && trab.tarefa == "abc", "ponte: trabalhando com id")
    val erro = try { AiClient.lerPonte("""{"estado":"erro","resposta":"Not logged in"}"""); null } catch (e: AiClient.Falha) { e.message }
    ok(erro == "Not logged in", "ponte: erro vira falha com a mensagem")
    ok(AiClient.explicarErro(DevMode.MAQUINA, 401, "{}").contains("pareamento"), "401 da ponte fala da chave de pareamento")
    ok(AiClient.explicarErro(DevMode.ANTHROPIC, 401, """{"error":{"message":"invalid x-api-key"}}""") == "a IA recusou a chave (invalid x-api-key)", "401 da IA com detalhe")
    ok(AiClient.explicarErro(DevMode.MAQUINA, 409, "{}").contains("ocupado"), "409: ainda ocupado")

    println(if (falhas == 0) "TODOS OS TESTES PASSARAM" else "$falhas FALHARAM")
}
