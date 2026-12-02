package io.github.duduferaso.halocalassistant.network

import io.github.duduferaso.halocalassistant.commands.DevMode
import io.github.duduferaso.halocalassistant.domain.JLog
import org.json.JSONObject

/**
 * Conversa do modo desenvolvedor: pergunta à IA e issue ditada. Usada pelas duas sessões de voz,
 * a do Home Assistant (perfil Casa + IA, a resposta sai na voz do HA) e a da ponte (perfil IA, a voz
 * do Android). Aqui só se decide o que dizer; quem fala é a sessão. Só JVM, sem Android.
 */
class DevConversa(private val ia: DevMode.Ia) {

    /** O que dizer e o que mais vai no evento "response". */
    class Resposta(val fala: String, val local: String, val transcrito: String, val tipo: String = "query_answer",
                   val continua: Boolean = false, val tarefa: String? = null) {
        fun eventos(heard: String): List<JSONObject> {
            val r = JSONObject().put("type", "response").put("text", fala).put("response_type", tipo)
                .put("continue_conversation", continua)
            if (tarefa != null) r.put("dev_tarefa", tarefa)
            return listOf(JSONObject().put("type", "transcription").put("text", transcrito).put("heard", heard).put("local", local), r)
        }
    }

    private val maquina get() = ia.provedor == DevMode.MAQUINA

    fun perguntar(texto: String): Resposta {
        val agora = System.currentTimeMillis()
        var tarefa: String? = null
        val fala = try {
            val r = AiClient(ia).conversar(if (maquina) DevMode.personalidadeMaquina() else DevMode.sistema(),
                if (maquina) emptyList() else DevMode.Memoria.recentes(agora), texto,
                sessao = if (maquina) { DevMode.Memoria.recentes(agora); DevMode.Memoria.sessao } else null)
            if (r.sessao != null) DevMode.Memoria.sessao = r.sessao
            if (r.texto != null) {
                DevMode.Memoria.adicionar(texto, r.texto, agora)
                DevMode.paraFala(r.texto)
            } else {
                tarefa = r.tarefa
                DevMode.Memoria.tocar(agora)
                DevMode.falaTrabalhando()
            }
        } catch (e: Exception) {
            JLog.w("IA do modo desenvolvedor", e)
            "Não consegui falar com " + (if (maquina) "a sua máquina" else "a IA") + ": " +
                (e.message?.takeIf { it.isNotBlank() } ?: e.javaClass.simpleName) + "."
        }
        JLog.i("IA: “$texto” → “${fala.take(120)}”" + (tarefa?.let { " (tarefa $it)" } ?: ""))
        return Resposta(fala, "IA", texto, continua = tarefa == null && DevMode.continua(fala), tarefa = tarefa)
    }

    /** "Anota uma issue: …": a IA (se houver) dá título e formato; quem guarda é o serviço (DevMode.onIssue). */
    fun issue(ditado: String): Resposta {
        val agora = System.currentTimeMillis()
        var continua = false
        val fala = when {
            DevMode.Memoria.esperandoIssue && DevMode.cancelar(ditado) -> { DevMode.Memoria.esperandoIssue = false; "Tudo bem, sem issue." }
            ditado.isBlank() -> {
                DevMode.Memoria.esperandoIssue = true
                DevMode.Memoria.tocar(agora)
                continua = true
                DevMode.falaPedirIssue()
            }
            else -> {
                DevMode.Memoria.esperandoIssue = false
                // formatar a issue é rápido: se a máquina não responder em 25 s, vai como foi ditada
                val resposta = if (!ia.configurada) null else try {
                    AiClient(ia).conversar(DevMode.SISTEMA_ISSUE, emptyList(), DevMode.promptIssue(ditado), maxTokens = 700, esperaS = 25).texto
                } catch (e: Exception) { JLog.w("IA não formatou a issue; vai como foi ditada", e); null }
                val issue = DevMode.montarIssue(ditado, resposta, agora)
                try { DevMode.onIssue?.invoke(issue) } catch (e: Exception) { JLog.w("Não guardei a issue", e) }
                JLog.i("Issue ditada: ${issue.titulo}")
                DevMode.falaIssue(issue.titulo)
            }
        }
        return Resposta(fala, "issue", ditado, continua = continua)
    }
}
