import io.github.duduferaso.halocalassistant.commands.Microfone

// Quando o microfone pode ficar aberto (bug: aberto com o assistente desligado).
fun main() {
    var falhas = 0
    fun ok(c: Boolean, m: String) { if (!c) falhas++; println((if (c) "PASSOU " else "FALHOU ") + m) }
    fun p(voz: Boolean = true, manual: Boolean = false, ocioso: Boolean = true, dormindo: Boolean = false, pausado: Boolean = false) =
        Microfone.precisa(voz, manual, ocioso, dormindo, pausado)

    ok(p(), "ativar por voz ligado: microfone aberto esperando o “Hey Tony”")
    ok(!p(voz = false), "ativar por voz desligado e nada acontecendo: microfone FECHADO (antes ficava aberto)")
    ok(p(voz = false, manual = true), "sem ativar por voz, um toque no rosto abre o microfone")
    ok(p(voz = false, ocioso = false), "sem ativar por voz, fica aberto enquanto o comando acontece")
    ok(!p(dormindo = true), "assistente desligado: fechado")
    ok(!p(dormindo = true, manual = true), "assistente desligado: um toque não abre (antes religava o assistente de vez)")
    ok(!p(dormindo = true, ocioso = false, manual = true), "desligado vence qualquer outro motivo")
    ok(!p(pausado = true, manual = true), "treino com o microfone: o serviço não abre o dele")
    ok(Microfone.toqueDormindo(false, false).contains("Toque e segure") && Microfone.toqueDormindo(false, false).contains("desligado"),
        "toque com o assistente desligado: explica como ligar")
    ok(Microfone.toqueDormindo(true, false).startsWith("Hibernando") && Microfone.toqueDormindo(false, true).startsWith("Em pausa"),
        "hibernando e em pausa: a mesma regra, com a frase de cada um")
    println(if (falhas == 0) "TODOS OS TESTES PASSARAM" else "$falhas FALHARAM")
}
