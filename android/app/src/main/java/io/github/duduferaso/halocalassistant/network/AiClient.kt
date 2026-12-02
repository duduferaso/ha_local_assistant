package io.github.duduferaso.halocalassistant.network

import io.github.duduferaso.halocalassistant.commands.DevMode
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Conversa com a IA do modo desenvolvedor. Três destinos:
 *  - "maquina": a ponte no computador de quem programa (tools/ponte-dev/ponte.py), que chama o
 *    Claude Code já logado ali. Sem chave de API; a tarefa pode demorar, então a ponte devolve um id
 *    e o app pergunta depois ([tarefa]).
 *  - "openai": /chat/completions (OpenAI, Ollama, LM Studio, OpenRouter…).
 *  - "anthropic": /messages, com chave de API (cobrada à parte da assinatura).
 * Só JVM, sem Android: testado contra a ponte de verdade com um "claude" falso (tests/).
 */
class AiClient(private val ia: DevMode.Ia) {

    class Falha(msg: String) : IOException(msg)

    /** [texto] pronto, ou [tarefa] ainda rodando na máquina. [sessao] continua a conversa no Claude Code. */
    class Resposta(val texto: String?, val tarefa: String? = null, val sessao: String? = null)

    /** Manda a pergunta e devolve a resposta (ou a tarefa em andamento). Bloqueante; lança [IOException]. */
    fun conversar(sistema: String, historico: List<DevMode.Msg>, pergunta: String, sessao: String? = null,
                  maxTokens: Int = 500, esperaS: Int = 20): Resposta {
        if (!ia.configurada) throw Falha("IA não configurada")
        return when (ia.provedor) {
            DevMode.MAQUINA -> {
                val corpo = JSONObject().put("texto", pergunta).put("espera", esperaS).put("personalidade", sistema)
                if (!sessao.isNullOrBlank()) corpo.put("sessao", sessao)
                lerPonte(http("POST", ia.enderecoFinal + "/perguntar", corpo, (esperaS + 15) * 1000))
            }
            DevMode.ANTHROPIC -> Resposta(lerAnthropic(http("POST", ia.enderecoFinal + "/messages",
                corpoAnthropic(ia.modelo, sistema, historico, pergunta, maxTokens), 45000)))
            else -> Resposta(lerOpenAi(http("POST", ia.enderecoFinal + "/chat/completions",
                corpoOpenAi(ia.modelo, sistema, historico, pergunta, maxTokens), 45000)))
        }
    }

    /** Como está uma tarefa da máquina. Resposta com [Resposta.tarefa] = ainda trabalhando. */
    fun tarefa(id: String): Resposta = lerPonte(http("GET", ia.enderecoFinal + "/tarefa/" + id, null, 15000))

    /**
     * Transcreve na ponte (perfil IA, sem Home Assistant): PCM 16 bits, 16 kHz, mono. A ponte roda o Whisper
     * no computador. Lança [Falha] se a ponte não tiver transcrição instalada.
     */
    fun transcrever(pcm: ByteArray): String {
        if (ia.provedor != DevMode.MAQUINA || !ia.configurada) throw Falha("a transcrição sem Home Assistant precisa da ponte do computador")
        val conn = URL(ia.enderecoFinal + "/transcrever").openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "POST"
            conn.connectTimeout = 6000
            conn.readTimeout = 60000
            conn.doOutput = true
            conn.setRequestProperty("Authorization", "Bearer " + ia.chave)
            conn.setRequestProperty("Content-Type", "application/octet-stream")
            conn.setFixedLengthStreamingMode(pcm.size)
            conn.outputStream.use { it.write(pcm) }
            val code = conn.responseCode
            val txt = (if (code in 200..299) conn.inputStream else conn.errorStream)?.bufferedReader(Charsets.UTF_8)?.readText().orEmpty()
            if (code == 501) throw Falha(lerErro(txt).ifBlank { "a ponte não tem transcrição: instale o faster-whisper no computador" })
            if (code !in 200..299) throw Falha(explicarErro(ia.provedor, code, txt))
            return JSONObject(txt).optString("texto").trim()
        } finally {
            conn.disconnect()
        }
    }

    /** A ponte responde? (para o estado da conexão no perfil IA) */
    fun ponteNoAr(): Boolean = try { JSONObject(http("GET", ia.enderecoFinal + "/saude", null, 5000)).optBoolean("ok") } catch (e: Exception) { false }

    /** Confere a ponte: devolve uma frase curta sobre o que está do outro lado. */
    fun saude(): String {
        val o = JSONObject(http("GET", ia.enderecoFinal + "/saude", null, 8000))
        val claude = o.optString("claude").ifBlank { "versão desconhecida" }
        val transc = o.optString("transcricao").ifBlank { "sem transcrição (perfil IA precisa do faster-whisper)" }
        return "Ponte ok: projeto ${o.optString("projeto")}, nível ${o.optString("nivel")}, Claude Code $claude, transcrição: $transc." +
            (if (o.optBoolean("chave_api_no_ambiente")) " Atenção: a máquina tem ANTHROPIC_API_KEY; a ponte não repassa." else "")
    }

    private fun http(metodo: String, url: String, corpo: JSONObject?, leituraMs: Int): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = metodo
            conn.connectTimeout = 6000
            conn.readTimeout = leituraMs
            when (ia.provedor) {
                DevMode.MAQUINA -> conn.setRequestProperty("Authorization", "Bearer " + ia.chave)
                DevMode.ANTHROPIC -> {
                    conn.setRequestProperty("x-api-key", ia.chave)
                    conn.setRequestProperty("anthropic-version", "2023-06-01")
                }
                else -> if (ia.chave.isNotBlank()) conn.setRequestProperty("Authorization", "Bearer " + ia.chave)
            }
            if (corpo != null) {
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                conn.outputStream.use { it.write(corpo.toString().toByteArray(Charsets.UTF_8)) }
            }
            val code = conn.responseCode
            val txt = (if (code in 200..299) conn.inputStream else conn.errorStream)?.bufferedReader(Charsets.UTF_8)?.readText().orEmpty()
            if (code !in 200..299) throw Falha(explicarErro(ia.provedor, code, txt))
            return txt
        } finally {
            conn.disconnect()
        }
    }

    companion object {
        private fun mensagens(historico: List<DevMode.Msg>, pergunta: String) = JSONArray().apply {
            for (m in historico) put(JSONObject().put("role", m.papel).put("content", m.texto))
            put(JSONObject().put("role", "user").put("content", pergunta))
        }

        fun corpoOpenAi(modelo: String, sistema: String, historico: List<DevMode.Msg>, pergunta: String, maxTokens: Int): JSONObject {
            val msgs = JSONArray().put(JSONObject().put("role", "system").put("content", sistema))
            val resto = mensagens(historico, pergunta)
            for (i in 0 until resto.length()) msgs.put(resto.getJSONObject(i))
            return JSONObject().put("model", modelo).put("messages", msgs).put("max_tokens", maxTokens).put("temperature", 0.4)
        }

        fun corpoAnthropic(modelo: String, sistema: String, historico: List<DevMode.Msg>, pergunta: String, maxTokens: Int): JSONObject =
            JSONObject().put("model", modelo).put("max_tokens", maxTokens).put("system", sistema)
                .put("messages", mensagens(historico, pergunta))

        fun lerOpenAi(txt: String): String {
            val o = JSONObject(txt)
            val msg = o.optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")
            val conteudo = msg?.optString("content").orEmpty().trim()
            if (conteudo.isEmpty()) throw Falha("a IA respondeu vazio")
            return conteudo
        }

        fun lerAnthropic(txt: String): String {
            val partes = JSONObject(txt).optJSONArray("content") ?: throw Falha("a IA respondeu vazio")
            val out = StringBuilder()
            for (i in 0 until partes.length()) {
                val p = partes.optJSONObject(i) ?: continue
                if (p.optString("type") == "text") out.append(p.optString("text"))
            }
            val s = out.toString().trim()
            if (s.isEmpty()) throw Falha("a IA respondeu vazio")
            return s
        }

        /** Resposta da ponte: {"estado": "pronto"|"trabalhando"|"erro", "resposta", "sessao", "id"}. */
        fun lerPonte(txt: String): Resposta {
            val o = JSONObject(txt)
            return when (o.optString("estado")) {
                "pronto" -> {
                    val r = o.optString("resposta").trim()
                    if (r.isEmpty()) throw Falha("o Claude Code respondeu vazio")
                    Resposta(r, null, o.optString("sessao").ifBlank { null })
                }
                "trabalhando" -> Resposta(null, o.optString("id").ifBlank { throw Falha("a ponte não mandou o id da tarefa") })
                else -> throw Falha(o.optString("resposta").ifBlank { o.optString("erro") }.ifBlank { "a ponte respondeu com erro" })
            }
        }

        private fun lerErro(corpo: String): String = try { JSONObject(corpo).optString("erro") } catch (e: Exception) { "" }

        /** Mensagem curta para falar e mostrar quando o outro lado recusa (sem repetir a chave). */
        fun explicarErro(provedor: String, code: Int, corpo: String): String {
            val detalhe = try {
                val o = JSONObject(corpo)
                o.optJSONObject("error")?.optString("message")?.takeIf { it.isNotBlank() }
                    ?: o.optString("erro").takeIf { it.isNotBlank() } ?: o.optString("message")
            } catch (e: Exception) { "" }
            val maquina = provedor == DevMode.MAQUINA
            val base = when (code) {
                401, 403 -> if (maquina) "a ponte recusou a chave de pareamento" else "a IA recusou a chave"
                404 -> if (maquina) "a ponte não reconheceu o pedido" else "endereço ou modelo não encontrado"
                409 -> "o Claude Code ainda está ocupado com a tarefa anterior"
                429 -> if (maquina) "muitas tentativas erradas; a ponte deu uma pausa" else "limite de uso da IA atingido"
                in 500..599 -> if (maquina) "a ponte teve um erro" else "a IA está fora do ar"
                else -> "erro $code"
            }
            return if (detalhe.isNullOrBlank()) base else base + " (" + detalhe.take(140) + ")"
        }
    }
}
