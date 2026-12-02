import io.github.duduferaso.halocalassistant.commands.Perfil

// Perfis de uso: Casa, IA (sem Home Assistant) e Casa + IA.
fun main() {
    var falhas = 0
    fun ok(c: Boolean, m: String) { if (!c) falhas++; println((if (c) "PASSOU " else "FALHOU ") + m) }
    ok(Perfil.PADRAO == "casa_ia" && Perfil.info(null).id == "casa_ia" && Perfil.info("xyz").id == "casa_ia",
        "quem já usava (sem perfil salvo) continua com casa e modo desenvolvedor por voz")
    ok(Perfil.usaCasa("casa") && Perfil.usaCasa("casa_ia") && !Perfil.usaCasa("ia"), "só o perfil IA dispensa o Home Assistant")
    ok(!Perfil.usaIa("casa") && Perfil.usaIa("ia") && Perfil.usaIa("casa_ia"), "IA nos perfis IA e Casa + IA")
    ok(Perfil.devAtivo("ia", false) && !Perfil.devAtivo("casa", true), "IA sempre no modo desenvolvedor; Casa nunca")
    ok(Perfil.devAtivo("casa_ia", true) && !Perfil.devAtivo("casa_ia", false), "Casa + IA: o que a pessoa escolheu")
    ok(Perfil.trocaPorVoz("casa_ia") && !Perfil.trocaPorVoz("casa") && !Perfil.trocaPorVoz("ia"), "troca por voz só no Casa + IA")
    ok(Perfil.falaSemTroca("ia").contains("programação") && Perfil.falaSemTroca("casa").contains("Casa mais IA"), "explica por que não troca")
    ok(Perfil.falta("casa", haOk = true, ponteOk = false) == null, "Casa: basta o HA")
    ok(Perfil.falta("casa_ia", haOk = false, ponteOk = true)?.contains("Home Assistant") == true, "Casa + IA sem HA: pede o HA")
    ok(Perfil.falta("ia", haOk = false, ponteOk = true) == null, "IA: basta a ponte, sem HA")
    ok(Perfil.falta("ia", haOk = true, ponteOk = false)?.contains("ponte") == true, "IA sem ponte: pede a ponte")
    ok(Perfil.rotuloConexao("ia", "DISCONNECTED", "Sem conexão com a casa") == "Sem conexão com o computador", "IA: rótulo fala do computador")
    ok(Perfil.rotuloConexao("casa", "DISCONNECTED", "Sem conexão com a casa") == "Sem conexão com a casa", "Casa: rótulo de sempre")
    println(if (falhas == 0) "TODOS OS TESTES PASSARAM" else "$falhas FALHARAM")
}
