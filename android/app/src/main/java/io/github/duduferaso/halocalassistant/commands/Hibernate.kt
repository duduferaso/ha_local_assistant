package io.github.duduferaso.halocalassistant.commands

import io.github.duduferaso.halocalassistant.network.TextCorrector
import java.time.LocalDateTime

/**
 * "Hey Tony, boa noite": o app hiberna para gastar menos — microfone desligado e tela no mínimo —
 * até o horário de acordar escolhido em Engrenagem → Tela, ou até alguém tocar e segurar no rosto.
 * Lógica pura, testada em tests/jvm_treino/HibernateTest.kt.
 */
object Hibernate {
    class Ajuste(val ligado: Boolean = true, val acordarSozinho: Boolean = true, val hora: Int = 6, val minuto: Int = 0)

    // A frase inteira tem de ser só a despedida ("boa noite, liga a luz" NÃO hiberna: vai para os comandos).
    private val DESPEDIDA = Regex(
        "^(?:(?:tony|ok|entao|bom|ta|tá)\\s+)?" +
        "(?:boa noite|bom descanso|hora de dormir|vamos dormir|vou dormir|pode dormir|vai dormir|ate amanha|hiberna|hibernar|pode hibernar)" +
        "(?:\\s+(?:tony|pra voce|para voce|pra vc|a todos|gente|pessoal|familia|casa))?(?:\\s+tony)?$")

    fun isGoodNight(text: String): Boolean = DESPEDIDA.matches(TextCorrector.normalize(text).trim())

    /** Próximo horário de acordar (hoje, se ainda falta mais de 1 minuto; senão amanhã), ou null se só com toque. */
    fun nextWake(now: LocalDateTime, ajuste: Ajuste): LocalDateTime? {
        if (!ajuste.acordarSozinho) return null
        val hoje = now.toLocalDate().atTime(ajuste.hora.coerceIn(0, 23), ajuste.minuto.coerceIn(0, 59))
        return if (hoje.isAfter(now.plusMinutes(1))) hoje else hoje.plusDays(1)
    }

    fun hora(t: LocalDateTime) = if (t.minute == 0) "${t.hour}h" else "${t.hour}h" + "%02d".format(t.minute)

    fun speech(wake: LocalDateTime?): String =
        if (wake == null) "Boa noite! Vou descansar. Para me acordar, toque e segure no meu rosto."
        else "Boa noite! Vou descansar e acordo às ${hora(wake)}."

    fun status(wake: LocalDateTime?): String =
        if (wake == null) "Hibernando. Toque e segure no rosto para acordar."
        else "Hibernando até as ${hora(wake)}. Toque e segure no rosto para acordar antes."
}
