import io.github.duduferaso.halocalassistant.commands.Hibernate
import io.github.duduferaso.halocalassistant.commands.ScreenRules
import java.time.LocalDateTime

// "Hey Tony, boa noite" hiberna: frases, horário de acordar e tela.
fun main() {
    var falhas = 0
    fun ok(c: Boolean, m: String) { if (!c) falhas++; println((if (c) "PASSOU " else "FALHOU ") + m) }

    val sim = listOf("Boa noite", "boa noite.", "Boa noite, Tony", "Boa noite pra você", "boa noite a todos",
        "Hora de dormir", "Vamos dormir", "Bom descanso", "Até amanhã", "pode hibernar", "Tá, boa noite")
    val nao = listOf("boa noite, liga a luz do quarto", "desliga a luz, boa noite", "boa noite apaga tudo",
        "que noite boa", "noite", "boa", "liga a luz da sala", "qual a previsão pra noite", "boa tarde", "bom dia")
    for (f in sim) ok(Hibernate.isGoodNight(f), "hiberna com “$f”")
    for (f in nao) ok(!Hibernate.isGoodNight(f), "não hiberna com “$f”")

    val ajuste = Hibernate.Ajuste(acordarSozinho = true, hora = 6, minuto = 30)
    val noite = LocalDateTime.of(2026, 11, 30, 23, 10)
    ok(Hibernate.nextWake(noite, ajuste) == LocalDateTime.of(2026, 12, 1, 6, 30), "às 23h10 acorda amanhã às 6h30 (vira o mês)")
    val madrugada = LocalDateTime.of(2026, 12, 1, 2, 0)
    ok(Hibernate.nextWake(madrugada, ajuste) == LocalDateTime.of(2026, 12, 1, 6, 30), "às 2h acorda no mesmo dia às 6h30")
    ok(Hibernate.nextWake(LocalDateTime.of(2026, 12, 1, 6, 30), ajuste) == LocalDateTime.of(2026, 12, 2, 6, 30), "na hora exata: só amanhã (não acorda na hora)")
    ok(Hibernate.nextWake(noite, Hibernate.Ajuste(acordarSozinho = false)) == null, "sem acordar sozinho: só com toque")
    ok(Hibernate.speech(LocalDateTime.of(2026, 12, 1, 6, 30)) == "Boa noite! Vou descansar e acordo às 6h30.", "fala com o horário")
    ok(Hibernate.speech(LocalDateTime.of(2026, 12, 1, 7, 0)).endsWith("acordo às 7h."), "hora cheia sem minutos")
    ok(Hibernate.speech(null).contains("toque e segure"), "sem horário: explica como acordar")

    val agora = 1_000_000L
    ok(ScreenRules.dim(false, agora, agora - 1, quiet = true, workoutActive = false, ringing = false, hibernating = true),
        "hibernando: tela no mínimo mesmo de dia")
    ok(!ScreenRules.dim(false, agora, agora + 5000, quiet = true, workoutActive = false, ringing = false, hibernating = true),
        "hibernando: um toque acende a tela por um tempo")
    ok(!ScreenRules.dim(false, agora, agora - 1, quiet = true, workoutActive = false, ringing = true, hibernating = true),
        "hibernando com alarme tocando: tela acesa")

    println(if (falhas == 0) "TODOS OS TESTES PASSARAM" else "$falhas FALHA(S)")
}
