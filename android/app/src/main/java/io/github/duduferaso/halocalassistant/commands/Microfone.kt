package io.github.duduferaso.halocalassistant.commands

/**
 * Quando o microfone pode ficar aberto (lógica pura, testada em tests/jvm_treino/MicrofoneTest.kt).
 *
 * Bug de dezembro/2026: com o assistente desligado, um toque simples no rosto (ou "Simular ativação" nas
 * configurações) religava o assistente de vez e o microfone ficava aberto. E com "Ativar por voz" desligado,
 * o microfone ficava aberto o tempo todo sem ter o que detectar. Agora:
 *  - desligado (repouso, hibernação, pausa total): microfone fechado; só "toque e segure" (ou a chave) liga;
 *  - sem ativar por voz: fechado em repouso; abre no toque, ouve o comando e fecha de novo.
 */
object Microfone {

    /**
     * O microfone precisa estar aberto agora?
     * [ouvirPorVoz]: "Ativar por voz" ligado; [pedidoManual]: alguém tocou no rosto (ou o app reabriu para
     * uma resposta); [ocioso]: sem comando em andamento; [dormindo]: assistente desligado/hibernando/em pausa;
     * [pausado]: o treino pegou o microfone para ele.
     */
    fun precisa(ouvirPorVoz: Boolean, pedidoManual: Boolean, ocioso: Boolean, dormindo: Boolean, pausado: Boolean): Boolean =
        !dormindo && !pausado && (ouvirPorVoz || pedidoManual || !ocioso)

    /** Toque simples com o assistente desligado: não liga nada, só lembra como ligar. */
    fun toqueDormindo(hibernando: Boolean, emPausa: Boolean): String = when {
        emPausa -> "Em pausa total. Toque e segure no rosto para voltar."
        hibernando -> "Hibernando. Toque e segure no rosto para acordar."
        else -> "Assistente desligado. Toque e segure no rosto para ligar."
    }
}
