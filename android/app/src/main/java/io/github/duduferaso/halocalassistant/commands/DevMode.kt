package io.github.duduferaso.halocalassistant.commands

import io.github.duduferaso.halocalassistant.network.TextCorrector
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

/**
 * Modo desenvolvedor (lógica pura, testada em tests/jvm_treino/DevModeTest.kt).
 *
 * "Hey Tony, modo desenvolvedor" troca o rosto para o de terminal e a personalidade para a de um
 * colega programador: o que os comandos da casa não resolvem vai para a IA. O padrão é a máquina de
 * quem programa: a ponte (tools/ponte-dev) chama o Claude Code já instalado e logado ali, com acesso
 * ao projeto e sem chave de API (usa a assinatura da pessoa). Alternativas: OpenAI ou compatível
 * (Ollama na rede de casa) e Anthropic com chave de API (cobrada à parte).
 * Também dita issues: "anota uma issue: o alarme não para quando eu chamo".
 */
object DevMode {

    const val MAQUINA = "maquina"
    const val OPENAI = "openai"
    const val ANTHROPIC = "anthropic"

    /**
     * Onde fica a IA. provedor: "maquina" (ponte no computador de quem programa, com o Claude Code),
     * "openai" (OpenAI ou compatível: Ollama, LM Studio, OpenRouter…) ou "anthropic" (chave de API).
     * Na máquina, [chave] é a chave de pareamento que a ponte mostra ao iniciar.
     */
    class Ia(val provedor: String = MAQUINA, val endereco: String = "", val modelo: String = "", val chave: String = "") {
        val enderecoFinal: String get() {
            val e = endereco.trim().trimEnd('/')
            if (provedor == MAQUINA) return if (e.isEmpty() || e.contains("://")) e else "http://$e"
            return e.ifEmpty { if (provedor == ANTHROPIC) "https://api.anthropic.com/v1" else "https://api.openai.com/v1" }
        }
        /** Dá para chamar? Máquina: endereço e chave de pareamento. Nuvem: modelo e chave (Ollama na rede de casa não pede chave). */
        val configurada: Boolean get() = when (provedor) {
            MAQUINA -> endereco.isNotBlank() && chave.isNotBlank()
            ANTHROPIC -> modelo.isNotBlank() && chave.isNotBlank()
            else -> modelo.isNotBlank() && (chave.isNotBlank() || endereco.isNotBlank())
        }
        val nome: String get() = when (provedor) {
            MAQUINA -> "Claude Code na sua máquina"
            ANTHROPIC -> "Anthropic (chave de API)"
            else -> "OpenAI ou compatível"
        }
    }

    /** [perfil] e [trocaPorVoz] vêm do perfil de uso (commands/Perfil): só o Casa + IA troca de modo por voz. */
    class Ajuste(val ativo: Boolean = false, val ia: Ia = Ia(), val repo: String = "",
                 val perfil: String = Perfil.CASA_IA, val trocaPorVoz: Boolean = true)

    enum class Pedido { ENTRAR, SAIR }

    class Issue(val titulo: String, val corpo: String, val quando: Long)

    class Msg(val papel: String, val texto: String)   // papel: "user" ou "assistant"

    /** Versão do app e aparelho, para o rodapé das issues (o serviço preenche ao iniciar). */
    @Volatile var appInfo: String = ""

    /** O serviço guarda a issue ditada (Configurações → Sistema → Modo desenvolvedor). */
    @Volatile var onIssue: ((Issue) -> Unit)? = null

    // ------------------------------------------------------------------ entrar e sair

    private const val MODO = "(?:modo|mod) (?:de )?(?:desenvolvedor|desenvolvimento|dev|programador|programacao)"
    private val ENTRAR = Regex("^(?:(?:ativa|ativar|ative|liga|ligar|ligue|entra|entrar|entre|abre|abrir|abra|inicia|iniciar|inicie|habilita|habilitar|habilite|comeca|comecar|comece|vamos para|vai para|muda para|bota|coloca)(?: n?o| em| no)? )?$MODO(?: ativado| ligado| on)?$")
    private val SAIR = Regex("^(?:(?:sai|sair|saia|desliga|desligar|desligue|desativa|desativar|desative|desabilita|desabilitar|desabilite|encerra|encerrar|encerre|fecha|fechar|feche|termina|terminar|termine|cancela|cancelar|cancele|para|parar|pare|finaliza|finalizar|finalize)(?: d?o)? $MODO|$MODO (?:desligado|off)|(?:volta|voltar)(?: para| ao| pro)? (?:o )?(?:modo )?normal|modo normal)$")

    fun pedido(texto: String): Pedido? {
        val t = TextCorrector.normalize(texto)
        return when {
            SAIR.matches(t) -> Pedido.SAIR
            ENTRAR.matches(t) -> Pedido.ENTRAR
            else -> null
        }
    }

    fun falaEntrar(ia: Ia): String = when {
        !ia.configurada -> "Modo desenvolvedor ativado, mas sem IA conectada. Configure em Configurações, Sistema, Modo desenvolvedor."
        ia.provedor == MAQUINA -> "Modo desenvolvedor ativado. Conectado ao Claude Code da sua máquina, pode mandar."
        else -> "Modo desenvolvedor ativado. Terminal aberto, pode mandar o bug."
    }

    /** O Claude Code ainda está trabalhando na máquina: avisa e o serviço acompanha a tarefa. */
    fun falaTrabalhando(): String = "Deixa comigo: o Claude Code está trabalhando no seu computador. Aviso quando terminar."

    fun falaTarefaPronta(resposta: String): String = "Terminei no computador. " + paraFala(resposta)

    /** Personalidade enviada à ponte (vai como --append-system-prompt do Claude Code). */
    fun personalidadeMaquina(): String =
        "Você está sendo usado por voz, pelo Tony, o assistente de parede da casa, no modo desenvolvedor. " +
        "Personalidade: colega programador experiente, direto, técnico e com humor seco. Responda em português do Brasil. " +
        "A resposta vai ser falada em voz alta: no máximo 4 frases curtas, sem Markdown, listas, emojis ou blocos de código. " +
        "Se mudar arquivos, diga em uma frase o que mudou e onde. Se faltar permissão para algo, diga o que precisaria."

    fun falaSair(): String = "Saindo do modo desenvolvedor. De volta para a produção."

    // ------------------------------------------------------------------ issues

    private const val PALAVRA_ISSUE = "(?:issue|issues|ichu|ishu|ixu|isshu|issu|isso|bug|bugue|bugi|ideia|melhoria|problema)"
    private val ISSUE = Regex("^(?:(?:anota|anotar|abre|abrir|registra|registrar|cria|criar|nova|novo|escreve|escrever|reporta|reportar)(?: uma| um)? )$PALAVRA_ISSUE(?: (?:que|sobre|de|dizendo|falando))?(?: (.*))?$")

    /**
     * "anota uma issue: o alarme não para" → "o alarme não para"; "abre uma issue" → "" (pede o texto);
     * frase que não é issue → null. O texto devolvido sai como foi falado (só tira o começo).
     */
    fun issue(texto: String): String? {
        val t = TextCorrector.normalize(texto)
        val m = ISSUE.matchEntire(t) ?: return null
        // "isso" só conta com verbo de issue na frente ("anota isso: …"), e o regex já exige o verbo
        val resto = m.groupValues[1].trim()
        if (resto.isEmpty()) return ""
        // devolve o trecho original (com acentos), a partir de onde o resto começa
        val palavras = resto.split(' ').size
        val orig = texto.trim().split(Regex("\\s+"))
        return orig.takeLast(palavras).joinToString(" ").trim(' ', ':', ',', '.', '-').ifEmpty { resto }
    }

    fun falaPedirIssue(): String = "Pode falar. Qual é o bug ou a ideia?"

    fun falaIssue(titulo: String): String =
        "Anotei a issue: $titulo. Está em Configurações, Sistema, Modo desenvolvedor, para revisar e abrir no GitHub."

    const val SISTEMA_ISSUE = "Você escreve issues de GitHub claras, curtas e objetivas, em português do Brasil."

    private val CANCELAR = setOf("cancela", "cancelar", "deixa", "deixa pra la", "deixa para la", "esquece", "nada", "nenhum", "nenhuma")

    /** "cancela" quando o app esperava o texto da issue. */
    fun cancelar(texto: String): Boolean = TextCorrector.normalize(texto) in CANCELAR

    /** Instrução para a IA transformar o que foi ditado numa issue. */
    fun promptIssue(ditado: String): String =
        "Transforme o relato abaixo, ditado por voz, numa issue de GitHub em português do Brasil. " +
        "Responda só assim: na primeira linha, um título curto (até 70 caracteres, sem ponto final); " +
        "depois uma linha em branco e a descrição em Markdown com as seções \"O que acontece\", " +
        "\"Como reproduzir\" (se der para saber) e \"O que era esperado\". Não invente detalhes que não estão no relato; " +
        "corrija erros óbvios da transcrição.\n\nRelato: $ditado"

    /** Separa título e corpo da resposta da IA; sem IA (ou resposta estranha), monta a partir do ditado. */
    fun montarIssue(ditado: String, respostaIa: String?, quando: Long, info: String = appInfo): Issue {
        val linhas = respostaIa?.trim()?.lines().orEmpty()
        var titulo = linhas.firstOrNull().orEmpty().replace(Regex("[#*_`]"), " ").trim()
            .replace(Regex("^(?i)t[ií]tulo\\s*:\\s*"), "").trim('"', ' ', '“', '”')
        var corpo = linhas.drop(1).joinToString("\n").trim()
        if (titulo.isEmpty() || titulo.length > 120) {
            val p = ditado.trim().split(Regex("\\s+"))
            titulo = p.take(10).joinToString(" ") + if (p.size > 10) "…" else ""
            corpo = ""
        }
        if (corpo.isEmpty()) corpo = "## O que acontece\n\n" + ditado.trim()
        val rodape = "\n\n---\n_Ditado por voz no modo desenvolvedor" + (if (info.isNotBlank()) " ($info)" else "") + "._"
        return Issue(titulo.replaceFirstChar { it.uppercase() }, corpo + rodape, quando)
    }

    /** Endereço que abre o formulário de issue nova já preenchido (a pessoa revisa e envia). */
    fun urlIssue(repo: String, issue: Issue): String {
        fun enc(s: String) = URLEncoder.encode(s, "UTF-8").replace("+", "%20")
        val corpo = if (issue.corpo.length > 6000) issue.corpo.take(6000) + "…" else issue.corpo
        return "https://github.com/" + repo.trim().trim('/') + "/issues/new?title=" + enc(issue.titulo) + "&body=" + enc(corpo)
    }

    fun encodeIssues(l: List<Issue>): String = JSONArray().apply {
        for (i in l) put(JSONObject().put("titulo", i.titulo).put("corpo", i.corpo).put("quando", i.quando))
    }.toString()

    fun decodeIssues(s: String): List<Issue> = try {
        val a = JSONArray(s.ifBlank { "[]" })
        (0 until a.length()).mapNotNull { a.optJSONObject(it) }.map { Issue(it.optString("titulo"), it.optString("corpo"), it.optLong("quando")) }
    } catch (e: Exception) { emptyList() }

    /** Põe a issue nova no começo e guarda no máximo [max]. */
    fun guardar(l: List<Issue>, nova: Issue, max: Int = 20): List<Issue> = (listOf(nova) + l).take(max)

    // ------------------------------------------------------------------ conversa com a IA

    /** A personalidade do modo desenvolvedor. */
    fun sistema(info: String = appInfo): String =
        "Você é o Tony em modo desenvolvedor: o assistente de voz de uma casa, agora conversando com quem programa o app " +
        "(Home Control, um assistente de voz em Kotlin para Android que fala com o Home Assistant). " +
        "Personalidade: um colega programador experiente, direto, técnico e com humor seco; usa termos de programação " +
        "sem exagero. Responda em português do Brasil, em no máximo 4 frases curtas, porque a resposta vai ser falada " +
        "em voz alta: nada de Markdown, listas, emojis ou blocos de código. Se precisar de código, descreva em palavras " +
        "ou diga o nome exato da função, do arquivo ou do comando. Se não souber, diga que não sabe." +
        (if (info.isNotBlank()) " App: $info." else "")

    /** Perguntas vão direto para a IA, sem passar pelos comandos da casa (uma pergunta técnica não acende a luz). */
    private val PERGUNTA = Regex("^(?:como|por que|porque|pq|o que|oque|qual|quais|quando|onde|quem|quanto|explica|me explica|explique|me fala|me diz|diferenca|vale a pena|e se|existe|tem como|da pra|da para|o que e|e possivel)\\b.*")

    fun pergunta(texto: String): Boolean = PERGUNTA.matches(TextCorrector.normalize(texto))

    /** Tira o que não dá para falar (Markdown, código) e corta num fim de frase. */
    fun paraFala(resposta: String, max: Int = 600): String {
        var t = resposta.replace(Regex("```[\\s\\S]*?```"), " (o código está na tela) ")
        t = t.replace(Regex("`([^`]*)`"), "$1")
            .replace(Regex("(?m)^\\s*#{1,6}\\s*"), "")
            .replace(Regex("(?m)^\\s*[-*•]\\s+"), "")
            .replace(Regex("(?m)^\\s*\\d+[.)]\\s+"), "")
            .replace(Regex("\\*\\*|\\*"), "")
            .replace(Regex("\\[([^]]+)]\\([^)]+\\)"), "$1")
            .replace(Regex("\\s+"), " ").trim()
        if (t.length <= max) return t
        val corte = t.take(max)
        val fim = maxOf(corte.lastIndexOf(". "), corte.lastIndexOf("? "), corte.lastIndexOf("! "))
        return if (fim > max / 3) corte.take(fim + 1) else corte.trimEnd() + "…"
    }

    /** A IA devolveu uma pergunta: reabre o microfone para a pessoa responder sem chamar de novo. */
    fun continua(fala: String): Boolean = fala.trimEnd().endsWith("?")

    /** Memória curta da conversa (some ao sair do modo ou depois de 10 minutos parada). */
    object Memoria {
        private const val MAX = 8
        private const val EXPIRA_MS = 10 * 60_000L
        private val msgs = ArrayList<Msg>()
        private var ultima = 0L
        /** Na máquina, o Claude Code guarda a conversa: basta lembrar a sessão. */
        @Volatile var sessao: String? = null
        /** "abre uma issue" sem texto: a próxima fala é o relato. */
        @Volatile var esperandoIssue = false

        @Synchronized fun recentes(agora: Long): List<Msg> {
            if (agora - ultima > EXPIRA_MS) { msgs.clear(); esperandoIssue = false; sessao = null }
            return msgs.toList()
        }

        @Synchronized fun adicionar(pergunta: String, resposta: String, agora: Long) {
            msgs.add(Msg("user", pergunta)); msgs.add(Msg("assistant", resposta))
            while (msgs.size > MAX) msgs.removeAt(0)
            ultima = agora
        }

        @Synchronized fun tocar(agora: Long) { ultima = agora }

        @Synchronized fun limpar() { msgs.clear(); esperandoIssue = false; ultima = 0L; sessao = null }
    }
}
