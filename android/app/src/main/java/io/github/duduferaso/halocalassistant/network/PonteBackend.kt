package io.github.duduferaso.halocalassistant.network

import io.github.duduferaso.halocalassistant.commands.DevMode
import io.github.duduferaso.halocalassistant.commands.Hibernate
import io.github.duduferaso.halocalassistant.commands.Learning
import io.github.duduferaso.halocalassistant.commands.Perfil
import io.github.duduferaso.halocalassistant.commands.Timers
import io.github.duduferaso.halocalassistant.domain.ConnectionState
import io.github.duduferaso.halocalassistant.domain.JLog
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

/**
 * Sessão de voz do perfil IA (sem Home Assistant): a ponte do computador (tools/ponte-dev) transcreve a
 * fala com o Whisper e o Claude Code responde. A resposta não traz áudio: o serviço fala com a voz do
 * Android. Do app, valem aqui os timers e o "boa noite"; o resto é conversa com a IA.
 *
 * Ordem: transcrição → tira a chamada → alucinação do Whisper → troca de modo (explica que este perfil
 * não troca) → issue ditada → boa noite → timers → IA.
 */
class PonteBackend(
    internal val ia: DevMode.Ia,
    internal val wakeNames: List<String> = listOf("tony"),
    internal val hibernate: Hibernate.Ajuste = Hibernate.Ajuste()
) : Backend {

    override fun health(): ConnectionState = when {
        ia.provedor != DevMode.MAQUINA || !ia.configurada -> ConnectionState.NOT_CONFIGURED
        AiClient(ia).ponteNoAr() -> ConnectionState.CONNECTED
        else -> ConnectionState.DISCONNECTED
    }

    override fun newSession(): Session = PonteSessao(this)

    /** Não há áudio para baixar: a voz é a do Android. */
    override fun download(path: String, dest: File) = throw UnsupportedOperationException("o perfil IA não baixa áudio")
}

private class PonteSessao(private val b: PonteBackend) : Session {
    private val fila = LinkedBlockingQueue<ByteArray>()
    @Volatile override var cancelled = false; private set

    override fun push(pcm: ByteArray) { if (!cancelled) fila.offer(pcm) }
    override fun finish() { fila.offer(FIM) }
    override fun cancel() { cancelled = true; fila.clear(); fila.offer(FIM) }

    private fun erro(code: String, msg: String) = JSONObject().put("type", "error").put("code", code).put("message", msg)

    private fun responder(onEvent: (JSONObject) -> Unit, texto: String, heard: String, local: String, fala: String,
                          tipo: String = "query_answer", continua: Boolean = false, extra: (JSONObject) -> Unit = {}) {
        onEvent(JSONObject().put("type", "transcription").put("text", texto).put("heard", heard).put("local", local))
        onEvent(JSONObject().put("type", "response").put("text", fala).put("response_type", tipo)
            .put("continue_conversation", continua).also(extra))
    }

    override fun run(onEvent: (JSONObject) -> Unit) {
        // junta o áudio até o fim da fala (o VAD do app decide quando) e manda tudo de uma vez
        val audio = ByteArrayOutputStream()
        while (!cancelled) {
            val parte = fila.poll(30, TimeUnit.SECONDS) ?: break
            if (parte === FIM) break
            audio.write(parte)
        }
        if (cancelled) return
        val pcm = audio.toByteArray()
        if (pcm.size < 16000) { onEvent(erro("stt-no-text-recognized", "Não ouvi nada")); return }   // < 0,5 s

        val heard = try {
            AiClient(b.ia).transcrever(pcm)
        } catch (e: Exception) {
            JLog.w("Transcrição na ponte", e)
            onEvent(erro("stt-failed", "Não consegui transcrever no computador: " + (e.message ?: e.javaClass.simpleName)))
            return
        }
        if (cancelled) return
        val texto = TextCorrector.stripWakeWord(heard, b.wakeNames)
        if (texto.isNotBlank() && Learning.isHallucination(texto)) {
            JLog.i("Transcrição descartada: “$heard” (o Whisper inventa isso quando não entende)")
            onEvent(JSONObject().put("type", "transcription").put("text", "").put("heard", heard))
            onEvent(erro("only-wake-word", "Não entendi o comando"))
            return
        }
        if (texto.isBlank()) {
            if (heard.isNotBlank()) onEvent(JSONObject().put("type", "transcription").put("text", "").put("heard", heard))
            onEvent(erro(if (heard.isBlank()) "stt-no-text-recognized" else "only-wake-word", "Não ouvi um comando"))
            return
        }

        // "modo desenvolvedor": neste perfil o assistente já é o de programação
        if (DevMode.pedido(texto) != null) {
            responder(onEvent, texto, heard, "perfil", Perfil.falaSemTroca(Perfil.IA)); return
        }
        val conversa = DevConversa(b.ia)
        DevMode.Memoria.recentes(System.currentTimeMillis())
        val ditado = if (DevMode.Memoria.esperandoIssue) texto else DevMode.issue(texto)
        if (ditado != null) { for (ev in conversa.issue(ditado).eventos(heard)) onEvent(ev); return }

        if (b.hibernate.ligado && Hibernate.isGoodNight(texto)) {
            val acorda = Hibernate.nextWake(java.time.LocalDateTime.now(), b.hibernate)
            responder(onEvent, texto, heard, "hibernar", Hibernate.speech(acorda), "action_done") {
                it.put("confirms", true).put("hibernate", true)
                    .put("hibernate_until", acorda?.atZone(java.time.ZoneId.systemDefault())?.toInstant()?.toEpochMilli() ?: 0L)
            }
            return
        }
        val timer = try { Timers.handle(texto) } catch (e: Exception) { JLog.w("Timer", e); null }
        if (timer != null) {
            responder(onEvent, texto, heard, "timer", timer.speech, if (timer.done) "action_done" else "query_answer", timer.continueConversation)
            return
        }
        for (ev in conversa.perguntar(texto).eventos(heard)) onEvent(ev)
    }

    companion object { private val FIM = ByteArray(0) }
}
