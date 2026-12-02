package io.github.duduferaso.halocalassistant.commands

/**
 * Perfil de uso do Home Control (lógica pura, testada em tests/jvm_treino/PerfilTest.kt).
 *
 * Cada celular pode ser um assistente diferente: um na parede para a casa, outro na mesa para programar.
 *  - casa:    Home Assistant (como sempre); sem modo desenvolvedor.
 *  - ia:      sem Home Assistant. A ponte do computador (tools/ponte-dev) transcreve a fala e o Claude Code
 *             responde; a voz é a do Android. Sempre com o rosto de terminal. Timers continuam (são do app).
 *  - casa_ia: os dois. "Hey Tony, modo desenvolvedor" troca por voz.
 */
object Perfil {
    const val CASA = "casa"
    const val IA = "ia"
    const val CASA_IA = "casa_ia"

    class Info(val id: String, val nome: String, val descricao: String)

    val PERFIS = listOf(
        Info(CASA, "Casa", "assistente da casa pelo Home Assistant: luzes, listas, agenda, avisos"),
        Info(IA, "IA para programar", "sem Home Assistant: conversa com o Claude Code do seu computador, pela ponte"),
        Info(CASA_IA, "Casa + IA", "os dois; “Hey Tony, modo desenvolvedor” troca por voz")
    )

    /** Quem já usava o app (antes do perfil) tinha casa e modo desenvolvedor por voz: continua igual. */
    const val PADRAO = CASA_IA

    fun info(id: String?): Info = PERFIS.firstOrNull { it.id == id } ?: PERFIS.first { it.id == PADRAO }

    fun usaCasa(perfil: String?) = info(perfil).id != IA

    fun usaIa(perfil: String?) = info(perfil).id != CASA

    /** O modo desenvolvedor está ligado? No perfil IA, sempre; no Casa, nunca; no Casa + IA, o que a pessoa escolheu. */
    fun devAtivo(perfil: String?, escolhido: Boolean): Boolean = when (info(perfil).id) {
        IA -> true
        CASA -> false
        else -> escolhido
    }

    /** "Modo desenvolvedor" / "sai do modo desenvolvedor" por voz só faz sentido no Casa + IA. */
    fun trocaPorVoz(perfil: String?) = info(perfil).id == CASA_IA

    /** O que responder quando pedem a troca por voz num perfil que não troca. */
    fun falaSemTroca(perfil: String?): String = when (info(perfil).id) {
        IA -> "Neste celular eu sou só o assistente de programação. Para mudar, use Configurações, Conexão, Perfil."
        else -> "O modo desenvolvedor está desligado neste perfil. Para usar, escolha Casa mais IA em Configurações, Conexão, Perfil."
    }

    /** Rótulo da conexão na tela: no perfil IA, o "outro lado" é o computador, não a casa. */
    fun rotuloConexao(perfil: String?, estado: String, padrao: String): String {
        if (info(perfil).id != IA) return padrao
        return when (estado) {
            "NOT_CONFIGURED" -> "Falta configurar a ponte (engrenagem)"
            "DISCONNECTED", "HA_DOWN" -> "Sem conexão com o computador"
            "UNAUTHORIZED" -> "A ponte recusou a chave"
            "CONNECTED" -> "Computador conectado"
            else -> padrao
        }
    }

    /**
     * O que falta para o assistente funcionar neste perfil (vazio = pronto).
     * [haOk]: endereço e token do Home Assistant; [ponteOk]: endereço e chave de pareamento da ponte.
     */
    fun falta(perfil: String?, haOk: Boolean, ponteOk: Boolean): String? = when (info(perfil).id) {
        IA -> if (ponteOk) null else "Perfil IA: configure a ponte do computador em Engrenagem → Sistema → Modo desenvolvedor"
        else -> if (haOk) null else "Toque na engrenagem para configurar o Home Assistant"
    }
}
