package io.github.duduferaso.halocalassistant.wakeword

/**
 * Modelos do detector de fala (Silero VAD) e onde fica o treino de cada um. Lógica pura, testada em
 * tests/jvm_treino/DetectorFalaTest.kt.
 *
 * O Silero recorta a fala antes da comparação com os exemplos (ao vivo e no treino). Exemplos recortados
 * por um modelo só valem com o mesmo modelo, então cada um tem o seu treino, o seu limiar e os seus
 * aprendidos. Trocar de modelo não apaga nada: dá para voltar.
 *
 * Comparação com as gravações da casa (dezembro/2026, decisão real do app, limiar 0,20):
 * v4 reconheceu 4 de 13 tentativas com exaustor/barulho e a v6, 7 de 13; a fala mais parecida com a
 * chamada ficou bem mais longe com a v6 (folga 0,073 contra 0,035). A v5 perdeu o começo das falas baixas
 * e ficou de fora.
 */
object DetectorFala {

    class Modelo(val id: String, val nome: String, val descricao: String, val asset: String, val pasta: String) {
        /** Exemplos treinados (dentro de filesDir). */
        val exemplos: String get() = "$pasta/vozes.tpl"
        /** Chamadas aprendidas no uso (reforço). */
        val aprendidos: String get() = "$pasta/aprendidos.tpl"
    }

    const val V4 = "v4"
    const val V6 = "v6"

    val MODELOS = listOf(
        // a v4 fica nos caminhos de sempre: o treino feito antes do seletor continua valendo
        Modelo(V4, "Silero v4", "o de sempre; bom com fala baixa e distante", "personal/silero_vad.onnx", "personal"),
        Modelo(V6, "Silero v6", "novo; melhor com barulho (TV, exaustor) e menos risco de ativar sozinho", "personal/silero_vad_v6.onnx", "personal/v6")
    )

    val PADRAO: Modelo get() = MODELOS[0]

    fun modelo(id: String?): Modelo = MODELOS.firstOrNull { it.id == id } ?: PADRAO

    /**
     * O modelo que roda de fato: o escolhido, a não ser que a v6 não tenha carregado neste aparelho
     * (aí volta para a v4 até a pessoa escolher a v6 de novo).
     */
    fun ativo(escolhido: String?, v6Falhou: Boolean): Modelo {
        val m = modelo(escolhido)
        return if (m.id == V6 && v6Falhou) PADRAO else m
    }

    /** Frase curta para as configurações: "Silero v6 · 12 exemplos". */
    fun resumo(m: Modelo, exemplos: Int): String =
        m.nome + " · " + (if (exemplos == 0) "sem treino" else if (exemplos == 1) "1 exemplo" else "$exemplos exemplos")
}
