package io.github.duduferaso.halocalassistant.settings

import io.github.duduferaso.halocalassistant.network.TextCorrector

/**
 * Organização da tela de configurações (pura, testável na JVM).
 *
 * Um menu com poucas categorias; cada categoria abre uma página com as suas seções.
 * A busca procura em todas as seções ao mesmo tempo, pelo texto dos campos, pelo título
 * da seção, pela categoria e por sinônimos (quem procura “senha” acha o token).
 */
object MenuConfig {

    class Categoria(val id: String, val titulo: String, val resumo: String, val icone: String)

    class Secao(val titulo: String, val categoria: String, val sinonimos: String = "")

    val CATEGORIAS = listOf(
        Categoria("conexao", "Conexão", "Perfil (casa, IA ou os dois), Home Assistant e token", "⌂"),
        Categoria("voz", "Voz", "“Hey Tony”, treino de voz, volume e aprendizado", "◉"),
        Categoria("funcoes", "Funções", "Luzes, listas, agenda, avisos e treino físico", "✦"),
        Categoria("tela", "Tela", "Tela inicial, noite, hibernar e o aparelho", "▣"),
        Categoria("sistema", "Sistema", "Manual, atualizações, backup, modo desenvolvedor e diagnóstico", "⚙")
    )

    /** Na ordem em que aparecem em cada página. */
    val SECOES = listOf(
        Secao("Perfil de uso", "conexao", "perfil uso casa ia programar programacao desenvolvedor sem home assistant dois assistentes celular"),
        Secao("Home Assistant", "conexao", "endereco ip url servidor rede token senha chave acesso pipeline assistente testar conexao"),
        Secao("Avançado", "conexao", "orquestrador terminal porta 8765 direto"),

        Secao("Chamada: “Hey Tony”", "voz", "wake word palavra de ativacao chamar acordar sensibilidade exigencia limiar " +
            "detector ativa sozinho falso disparo microfone assistente ligado desligado treinar voz exemplos " +
            "silero vad v4 v6 modelo detector de fala barulho ruido"),
        Secao("Escuta e resposta", "voz", "volume som alto baixo bipe beep silencio fim da fala ouvir resposta"),
        Secao("Aprendizado", "voz", "reforco aprender correcoes esquecer nao era isso"),

        Secao("Luzes", "funcoes", "lampada interruptor rele acender apagar ligar desligar treinar comandos"),
        Secao("Entender melhor os comandos", "funcoes", "corretor correcao nomes vocabulario palavras whisper entender errado"),
        Secao("Listas de compras e de tarefas", "funcoes", "lista mercado compras tarefas todo afazeres"),
        Secao("Agenda", "funcoes", "calendario compromisso lembrete evento marcar consulta"),
        Secao("Avisos do Home Assistant", "funcoes", "aviso anuncio notificacao automacao falar input text"),
        Secao("Treino físico", "funcoes", "exercicio serie academia intervalado workout musculacao"),

        Secao("Tela inicial", "tela", "mostrar relogio clima tempo previsao luzes compromissos agenda"),
        Secao("Planta da casa", "tela", "planta casa comodos paredes portas editor montar desenhar editar 3d isometrica"),
        Secao("Alerta do servidor", "tela", "temperatura cpu processador disco sensor homelab"),
        Secao("Noite", "tela", "modo noite noturno escuro madrugada dormir horario volume baixo brilho avisos"),
        Secao("Boa noite: hibernar", "tela", "hibernar dormir economia economizar bateria consumo descansar acordar despertar horario microfone desligado"),
        Secao("Aparelho", "tela", "manter tela ligada brilho minimo animacoes iniciar boot ligar celular terminal tela inicial launcher home"),

        Secao("Ajuda", "sistema", "ajuda manual tutorial como usar comandos de voz o que posso pedir duvida instrucoes guia"),
        Secao("Atualizações", "sistema", "atualizar versao update nova github instalar"),
        Secao("Pacote de configuração", "sistema", "backup copia exportar importar restaurar outro celular arquivo"),
        Secao("Jarvis Home (app antigo)", "sistema", "jarvis antigo trocar pausa transicao"),
        Secao("Modo desenvolvedor", "sistema", "desenvolvedor dev programar programacao codigo ia claude code ponte maquina computador " +
            "openai ollama anthropic chave api issue github terminal"),
        Secao("Diagnóstico", "sistema", "logs erro falha problema microfone nivel alto falante teste bateria xiaomi miui ultimos comandos")
    )

    fun categoria(id: String): Categoria? = CATEGORIAS.firstOrNull { it.id == id }

    fun secao(titulo: String): Secao? = SECOES.firstOrNull { it.titulo == titulo }

    fun secoesDe(categoria: String): List<Secao> = SECOES.filter { it.categoria == categoria }

    /** Palavras que não ajudam a achar nada. */
    private val VAZIAS = setOf("a", "o", "as", "os", "de", "da", "do", "das", "dos", "e", "em", "no", "na", "um", "uma",
        "para", "pra", "com", "por", "que", "como", "eu", "meu", "minha")

    /** As palavras da busca, normalizadas (sem acento, minúsculas), sem as vazias. */
    fun termos(consulta: String): List<String> =
        TextCorrector.normalize(consulta).split(" ").filter { it.isNotEmpty() && it !in VAZIAS }

    /** Texto em que a busca procura uma linha da seção: a linha, a seção, os sinônimos e a categoria. */
    fun palheiro(secao: Secao, textoLinha: String): String =
        TextCorrector.normalize(listOf(textoLinha, secao.titulo, secao.sinonimos, categoria(secao.categoria)?.titulo ?: "")
            .joinToString(" "))

    /** A linha aparece se cada palavra da busca estiver em algum lugar (o começo de uma palavra basta: “hiber”). */
    fun combina(consulta: String, secao: Secao, textoLinha: String): Boolean {
        val t = termos(consulta)
        if (t.isEmpty()) return true
        val p = " " + palheiro(secao, textoLinha)
        return t.all { p.contains(" $it") }
    }
}
