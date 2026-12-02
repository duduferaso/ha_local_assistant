import io.github.duduferaso.halocalassistant.wakeword.DetectorFala
import java.io.File

// Modelos do detector de fala (Silero v4/v6), cada um com o seu treino.
fun main() {
    var falhas = 0
    fun ok(c: Boolean, m: String) { if (!c) falhas++; println((if (c) "PASSOU " else "FALHOU ") + m) }

    val v4 = DetectorFala.modelo("v4"); val v6 = DetectorFala.modelo("v6")
    ok(DetectorFala.PADRAO.id == "v4", "o padrão continua sendo o v4")
    ok(DetectorFala.modelo(null).id == "v4" && DetectorFala.modelo("v5").id == "v4", "valor desconhecido ou vazio = v4")
    // o treino feito antes do seletor fica onde estava
    ok(v4.exemplos == "personal/vozes.tpl" && v4.aprendidos == "personal/aprendidos.tpl", "v4 usa os arquivos de sempre (o treino atual não se perde)")
    ok(v6.exemplos == "personal/v6/vozes.tpl" && v6.aprendidos == "personal/v6/aprendidos.tpl", "v6 tem o próprio treino e aprendidos")
    ok(DetectorFala.MODELOS.map { it.exemplos }.toSet().size == DetectorFala.MODELOS.size, "nenhum modelo divide arquivo com outro")
    // escolha × falha
    ok(DetectorFala.ativo("v6", false).id == "v6", "v6 escolhido roda a v6")
    ok(DetectorFala.ativo("v6", true).id == "v4", "v6 que não carregou volta para o v4")
    ok(DetectorFala.ativo("v4", true).id == "v4", "falha da v6 não mexe em quem usa o v4")
    // os modelos existem no app (o build empacota assets/)
    for (m in DetectorFala.MODELOS) {
        val f = File("../android/app/src/main/assets/" + m.asset)
        ok(f.exists() && f.length() > 500_000, "modelo ${m.nome} está no app (${f.length()} bytes)")
    }
    ok(File("../android/app/src/main/assets/personal/silero_vad.onnx").length() == 643854L, "v4 é o mesmo arquivo de antes (não mudou por engano)")
    ok(DetectorFala.resumo(v6, 0) == "Silero v6 · sem treino" && DetectorFala.resumo(v4, 1) == "Silero v4 · 1 exemplo" &&
        DetectorFala.resumo(v4, 12) == "Silero v4 · 12 exemplos", "resumo para as configurações")
    println(if (falhas == 0) "TODOS OS TESTES PASSARAM" else "$falhas FALHARAM")
}
