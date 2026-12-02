package io.github.duduferaso.halocalassistant.settings

import android.content.Context

class Prefs(context: Context) {
    private val sp = context.applicationContext.getSharedPreferences("jarvis", Context.MODE_PRIVATE)
    private val secure = SecureStore(context.applicationContext)

    /** true = fala direto com o Home Assistant; false = passa pelo orquestrador opcional. */
    var directMode: Boolean
        get() = sp.getBoolean("direct_mode", true)
        set(v) = sp.edit().putBoolean("direct_mode", v).apply()

    var serverUrl: String
        get() = sp.getString("server_url", DEFAULT_URL) ?: DEFAULT_URL
        set(v) = sp.edit().putString("server_url", normalizeUrl(v, if (directMode) 8123 else 8765)).apply()

    /** Id da pipeline do HA; vazio = pipeline preferida. */
    var pipelineId: String
        get() = sp.getString("pipeline_id", "") ?: ""
        set(v) = sp.edit().putString("pipeline_id", v.trim()).apply()

    var terminalId: String
        get() = sp.getString("terminal_id", "parede") ?: "parede"
        set(v) = sp.edit().putString("terminal_id", v.trim().ifEmpty { "parede" }).apply()

    /** Token (do HA no modo direto, do terminal no orquestrador): cifrado com o Android Keystore. */
    var token: String
        get() = secure.get("terminal_token")
        set(v) = secure.put("terminal_token", cleanToken(v))

    var assistantEnabled: Boolean
        get() = sp.getBoolean("assistant_enabled", true)
        set(v) = sp.edit().putBoolean("assistant_enabled", v).apply()

    var wakeWordEnabled: Boolean
        get() = sp.getBoolean("wake_enabled", true)
        set(v) = sp.edit().putBoolean("wake_enabled", v).apply()

    /** 1 (menos falsos positivos) … 10 (aciona com mais facilidade). */

    /** A chamada é sempre pelo detector pessoal (o modelo em inglês saiu na 1.14.0). */
    val personalDetector: Boolean get() = true

    /** Corrige a transcrição com os nomes da casa ("zoquart" → "quarto"). */
    var correctText: Boolean
        get() = sp.getBoolean("correct_text", true)
        set(v) = sp.edit().putBoolean("correct_text", v).apply()

    /** Palavras e frases extras da casa, uma por linha (somadas aos nomes lidos do HA). */
    var extraVocabulary: String
        get() = sp.getString("extra_vocabulary", DEFAULT_EXTRA_VOCABULARY) ?: DEFAULT_EXTRA_VOCABULARY
        set(v) = sp.edit().putString("extra_vocabulary", v.trim()).apply()

    /** Ligar/desligar luzes no próprio app, antes do Home Assistant. */
    var localLights: Boolean
        get() = sp.getBoolean("local_lights", true)
        set(v) = sp.edit().putBoolean("local_lights", v).apply()

    /** Exemplos gravados de comandos de luz (JSON: como o Whisper transcreveu cada um). */
    var trainedCommands: String
        get() = sp.getString("trained_commands", "[]") ?: "[]"
        set(v) = sp.edit().putString("trained_commands", v).apply()

    /** Repositório do GitHub com as versões (Releases). */
    var updateRepo: String
        get() = sp.getString("update_repo", DEFAULT_REPO) ?: DEFAULT_REPO
        set(v) = sp.edit().putString("update_repo", v.trim().removePrefix("https://github.com/").removeSuffix(".git").trim('/')).apply()

    /** Chave só de leitura do GitHub (só se o repositório for privado). Cifrada. */
    var updateToken: String
        get() = secure.get("update_token")
        set(v) = secure.put("update_token", v.trim())

    var autoUpdate: Boolean
        get() = sp.getBoolean("auto_update", true)
        set(v) = sp.edit().putBoolean("auto_update", v).apply()

    var lastUpdateCheck: Long
        get() = sp.getLong("last_update_check", 0L)
        set(v) = sp.edit().putLong("last_update_check", v).apply()

    /** Timers e alarmes ligados (para sobreviver a um reinício do app). */
    var timers: String
        get() = sp.getString("timers", "[]") ?: "[]"
        set(v) = sp.edit().putString("timers", v).apply()

    // Treino intervalado
    var workoutMin: Int
        get() = sp.getInt("workout_min", 30)
        set(v) = sp.edit().putInt("workout_min", v).apply()
    var workoutWork: Int
        get() = sp.getInt("workout_work", 30)
        set(v) = sp.edit().putInt("workout_work", v).apply()
    var workoutRest: Int
        get() = sp.getInt("workout_rest", 30)
        set(v) = sp.edit().putInt("workout_rest", v).apply()
    var workoutSeries: Int
        get() = sp.getInt("workout_series", 5)
        set(v) = sp.edit().putInt("workout_series", v).apply()
    var workoutCount: Int
        get() = sp.getInt("workout_count", 5)
        set(v) = sp.edit().putInt("workout_count", v).apply()
    /** Nomes dos exercícios (opcional), um por linha. */
    var workoutExercises: String
        get() = sp.getString("workout_exercises", "") ?: ""
        set(v) = sp.edit().putString("workout_exercises", v).apply()

    fun workoutPlan() = io.github.duduferaso.halocalassistant.commands.Workout.Plan(workoutMin, workoutWork, workoutRest,
        workoutExercises.lines().map { it.trim() }.filter { it.isNotEmpty() }, workoutCount, workoutSeries)

    /** Planta da casa na tela inicial (em espera). */
    var showFloorPlan: Boolean
        get() = sp.getBoolean("show_floor_plan", true)
        set(v) = sp.edit().putBoolean("show_floor_plan", v).apply()
    /** Luzes escolhidas para cada cômodo da planta (JSON {cômodo: [entity_id]}). */
    var floorMap: String
        get() = sp.getString("floor_map", "{}") ?: "{}"
        set(v) = sp.edit().putString("floor_map", v).apply()

    /** Reforço: aprender quando um comando dá certo. */
    var learnFromSuccess: Boolean
        get() = sp.getBoolean("learn_from_success", true)
        set(v) = sp.edit().putBoolean("learn_from_success", v).apply()
    /** 1.15.7: limiar acima de 0,20 posto pelo treino (até 1.15.6) volta para 0,20, uma vez. */
    var thresholdCapV1: Boolean
        get() = sp.getBoolean("threshold_cap_v1", false)
        set(v) = sp.edit().putBoolean("threshold_cap_v1", v).apply()


    /** Correções aprendidas (JSON). */
    var learnedFixes: String
        get() = sp.getString("learned_fixes", "[]") ?: "[]"
        set(v) = sp.edit().putString("learned_fixes", v).apply()

    var silenceMs: Int
        get() = sp.getInt("silence_ms", 900)
        set(v) = sp.edit().putInt("silence_ms", v.coerceIn(400, 2500)).apply()

    var beep: Boolean
        get() = sp.getBoolean("beep", true)
        set(v) = sp.edit().putBoolean("beep", v).apply()

    var volume: Int
        get() = sp.getInt("volume", 90)
        set(v) = sp.edit().putInt("volume", v.coerceIn(0, 100)).apply()

    var keepScreenOn: Boolean
        get() = sp.getBoolean("keep_screen_on", true)
        set(v) = sp.edit().putBoolean("keep_screen_on", v).apply()

    var dimScreen: Boolean
        get() = sp.getBoolean("dim_screen", false)
        set(v) = sp.edit().putBoolean("dim_screen", v).apply()

    var reduceMotion: Boolean
        get() = sp.getBoolean("reduce_motion", false)
        set(v) = sp.edit().putBoolean("reduce_motion", v).apply()

    var showClock: Boolean
        get() = sp.getBoolean("show_clock", true)
        set(v) = sp.edit().putBoolean("show_clock", v).apply()

    var startOnBoot: Boolean
        get() = sp.getBoolean("start_on_boot", true)
        set(v) = sp.edit().putBoolean("start_on_boot", v).apply()

    // ---- tela informativa
    var showLights: Boolean
        get() = sp.getBoolean("show_lights", true)
        set(v) = sp.edit().putBoolean("show_lights", v).apply()

    var showAgenda: Boolean
        get() = sp.getBoolean("show_agenda", true)
        set(v) = sp.edit().putBoolean("show_agenda", v).apply()

    var showWeather: Boolean
        get() = sp.getBoolean("show_weather", true)
        set(v) = sp.edit().putBoolean("show_weather", v).apply()

    /** Alerta quando a temperatura do servidor passar disto (°C). */
    var serverTempLimit: Int
        get() = sp.getInt("server_temp_limit", 75)
        set(v) = sp.edit().putInt("server_temp_limit", v.coerceIn(50, 100)).apply()

    /** Sensores do servidor escolhidos à mão (vazio = detectar sozinho). Separados por vírgula. */
    var serverSensors: String
        get() = sp.getString("server_sensors", "") ?: ""
        set(v) = sp.edit().putString("server_sensors", v.trim()).apply()

    fun serverSensorIds(): Set<String> =
        serverSensors.split(',', ' ', '\n').map { it.trim() }.filter { it.contains('.') }.toSet()

    // ---- modo noite
    var nightMode: Boolean
        get() = sp.getBoolean("night_mode", true)
        set(v) = sp.edit().putBoolean("night_mode", v).apply()

    var nightStart: Int
        get() = sp.getInt("night_start", 23)
        set(v) = sp.edit().putInt("night_start", v.coerceIn(0, 23)).apply()

    var nightEnd: Int
        get() = sp.getInt("night_end", 6)
        set(v) = sp.edit().putInt("night_end", v.coerceIn(0, 23)).apply()

    /** Voz mais baixa no modo noite (como o "modo sussurro" da Alexa). */
    var quietAtNight: Boolean
        get() = sp.getBoolean("quiet_at_night", true)
        set(v) = sp.edit().putBoolean("quiet_at_night", v).apply()

    /** Volume das respostas no modo noite (%). Nunca passa do volume normal. */
    var nightVolume: Int
        get() = sp.getInt("night_volume", 35)
        set(v) = sp.edit().putInt("night_volume", v.coerceIn(5, 100)).apply()

    // ---- listas (compras e tarefas) no Home Assistant (todo.*)
    var listsEnabled: Boolean
        get() = sp.getBoolean("lists_enabled", true)
        set(v) = sp.edit().putBoolean("lists_enabled", v).apply()

    /** Entidade da lista de compras ("" = escolher sozinho). */
    var shoppingList: String
        get() = sp.getString("shopping_list", "") ?: ""
        set(v) = sp.edit().putString("shopping_list", v).apply()

    /** Entidade da lista de tarefas ("" = escolher sozinho). */
    var tasksList: String
        get() = sp.getString("tasks_list", "") ?: ""
        set(v) = sp.edit().putString("tasks_list", v).apply()

    /** Falar avisos e lembretes durante o modo noite (padrão: só mostrar). */
    var speakAtNight: Boolean
        get() = sp.getBoolean("speak_at_night", false)
        set(v) = sp.edit().putBoolean("speak_at_night", v).apply()

    // ---- "Hey Tony, boa noite": hibernar (microfone desligado e tela no mínimo)
    var goodNightSleep: Boolean
        get() = sp.getBoolean("good_night_sleep", true)
        set(v) = sp.edit().putBoolean("good_night_sleep", v).apply()
    var hibernateWake: Boolean
        get() = sp.getBoolean("hibernate_wake", true)
        set(v) = sp.edit().putBoolean("hibernate_wake", v).apply()
    var hibernateWakeHour: Int
        get() = sp.getInt("hibernate_wake_hour", 6)
        set(v) = sp.edit().putInt("hibernate_wake_hour", v).apply()
    var hibernateWakeMinute: Int
        get() = sp.getInt("hibernate_wake_minute", 0)
        set(v) = sp.edit().putInt("hibernate_wake_minute", v).apply()
    fun hibernateAjuste() = io.github.duduferaso.halocalassistant.commands.Hibernate.Ajuste(
        goodNightSleep, hibernateWake, hibernateWakeHour, hibernateWakeMinute)
    /** Hibernando agora (sobrevive a reinício do celular). */
    // ---- perfil de uso (commands/Perfil): casa, ia ou casa_ia
    var perfil: String
        get() = sp.getString("perfil", io.github.duduferaso.halocalassistant.commands.Perfil.PADRAO)
            ?: io.github.duduferaso.halocalassistant.commands.Perfil.PADRAO
        set(v) = sp.edit().putString("perfil", v).apply()

    // ---- detector de fala (Silero): cada modelo tem o seu treino (wakeword/DetectorFala)
    var detectorFala: String
        get() = sp.getString("detector_fala", io.github.duduferaso.halocalassistant.wakeword.DetectorFala.V4)
            ?: io.github.duduferaso.halocalassistant.wakeword.DetectorFala.V4
        set(v) = sp.edit().putString("detector_fala", v).apply()
    /** A v6 não carregou neste aparelho: roda a v4 até a pessoa escolher a v6 de novo. */
    var detectorV6Falhou: Boolean
        get() = sp.getBoolean("detector_v6_falhou", false)
        set(v) = sp.edit().putBoolean("detector_v6_falhou", v).apply()

    // ---- modo desenvolvedor (a chave da IA fica cifrada, como o token)
    var devMode: Boolean
        get() = sp.getBoolean("dev_mode", false)
        set(v) = sp.edit().putBoolean("dev_mode", v).apply()
    var devIaProvedor: String
        get() = sp.getString("dev_ia_provedor", "openai") ?: "openai"
        set(v) = sp.edit().putString("dev_ia_provedor", v).apply()
    var devIaEndereco: String
        get() = sp.getString("dev_ia_endereco", "") ?: ""
        set(v) = sp.edit().putString("dev_ia_endereco", v.trim()).apply()
    var devIaModelo: String
        get() = sp.getString("dev_ia_modelo", "") ?: ""
        set(v) = sp.edit().putString("dev_ia_modelo", v.trim()).apply()
    var devIaChave: String
        get() = secure.get("dev_ia_chave")
        set(v) = secure.put("dev_ia_chave", v.trim())
    var devIssues: String
        get() = sp.getString("dev_issues", "[]") ?: "[]"
        set(v) = sp.edit().putString("dev_issues", v).apply()
    fun devIa() = io.github.duduferaso.halocalassistant.commands.DevMode.Ia(devIaProvedor, devIaEndereco, devIaModelo, devIaChave)
    fun devAjuste() = io.github.duduferaso.halocalassistant.commands.DevMode.Ajuste(
        io.github.duduferaso.halocalassistant.commands.Perfil.devAtivo(perfil, devMode), devIa(), updateRepo,
        perfil, io.github.duduferaso.halocalassistant.commands.Perfil.trocaPorVoz(perfil))

    var hibernating: Boolean
        get() = sp.getBoolean("hibernating", false)
        set(v) = sp.edit().putBoolean("hibernating", v).apply()
    /** Quando acordar da hibernação (epoch ms); 0 = só com toque. */
    var hibernateWakeAt: Long
        get() = sp.getLong("hibernate_wake_at", 0L)
        set(v) = sp.edit().putLong("hibernate_wake_at", v).apply()

    /** Pausa total: o Jarvis Home (app antigo) está usando o celular; este não ouve, não fala e não inicia sozinho. */
    var pausedForOther: Boolean
        get() = sp.getBoolean("paused_for_other", false)
        set(v) = sp.edit().putBoolean("paused_for_other", v).apply()

    // ---- agenda
    var calendarEnabled: Boolean
        get() = sp.getBoolean("calendar_enabled", true)
        set(v) = sp.edit().putBoolean("calendar_enabled", v).apply()

    /** Agenda que recebe os compromissos novos ("" = a primeira que aceitar). */
    var calendarWrite: String
        get() = sp.getString("calendar_write", "") ?: ""
        set(v) = sp.edit().putString("calendar_write", v.trim()).apply()

    /** Falar os compromissos na hora em que começam (lembretes). */
    var agendaReminders: Boolean
        get() = sp.getBoolean("agenda_reminders", true)
        set(v) = sp.edit().putBoolean("agenda_reminders", v).apply()

    /** Avisar quantos minutos antes (0 = na hora). */
    var reminderLeadMin: Int
        get() = sp.getInt("reminder_lead", 0)
        set(v) = sp.edit().putInt("reminder_lead", v.coerceIn(0, 60)).apply()

    /** Endereço e token do Home Assistant preenchidos. */
    val haConfigured: Boolean get() = serverUrl.isNotEmpty() && token.isNotEmpty()

    /** O assistente tem o que precisa para o perfil escolhido (HA, ou a ponte no perfil IA). */
    val isConfigured: Boolean get() = io.github.duduferaso.halocalassistant.commands.Perfil.falta(perfil, haConfigured, ponteConfigurada) == null

    /** A ponte do computador está preenchida (perfil IA: transcrição e IA vêm dela). */
    val ponteConfigurada: Boolean get() = devIa().let { it.provedor == io.github.duduferaso.halocalassistant.commands.DevMode.MAQUINA && it.configurada }


    companion object {
        /** Vazio: cada casa informa o endereço do seu Home Assistant na primeira configuração. */
        const val DEFAULT_URL = ""
        const val DEFAULT_REPO = "duduferaso/ha_local_assistant"

        /** Vocabulário dos comandos já existentes na casa (levantado pelo Claude Code via API). */
        const val DEFAULT_EXTRA_VOCABULARY = "sala de jantar\nquarto de visita\ntemperatura do servidor\n" +
            "armazenamento do servidor\nstatus do servidor\nserviço de vídeos\nerros nos vídeos de hoje\n" +
            "inscritos do canal\nvisualizações do canal\nresumo do canal\nlançar no financeiro\n" +
            "desfazer último lançamento\nconsultar gastos\nmês atual\nconsultar quanto foi amortizado\namortizado"

        /**
         * Tokens (JWT do HA ou hex do orquestrador) só têm letras, números, ponto, hífen e sublinhado.
         * Remove espaços, quebras de linha, aspas e caracteres invisíveis que vêm ao copiar de chats.
         */
        fun cleanToken(raw: String): String =
            raw.filter { (it in 'a'..'z') || (it in 'A'..'Z') || (it in '0'..'9') || it == '.' || it == '_' || it == '-' }

        fun normalizeUrl(raw: String, defaultPort: Int): String {
            var u = raw.trim().trimEnd('/')
            if (u.isEmpty()) return u
            if (!u.startsWith("http://") && !u.startsWith("https://")) u = "http://$u"
            val hostPart = u.substringAfter("://")
            if (!hostPart.contains(":")) u = "$u:$defaultPort"
            return u
        }
    }
}
