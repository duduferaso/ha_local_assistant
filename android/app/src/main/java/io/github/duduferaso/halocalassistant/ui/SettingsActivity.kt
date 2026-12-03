package io.github.duduferaso.halocalassistant.ui

import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import io.github.duduferaso.halocalassistant.audio.AudioPlayer
import io.github.duduferaso.halocalassistant.commands.DevMode as DM
import io.github.duduferaso.halocalassistant.domain.ConnectionState
import io.github.duduferaso.halocalassistant.domain.JLog
import io.github.duduferaso.halocalassistant.domain.StateBus
import io.github.duduferaso.halocalassistant.network.Backends
import io.github.duduferaso.halocalassistant.network.HaDirectBackend
import io.github.duduferaso.halocalassistant.service.JarvisForegroundService
import io.github.duduferaso.halocalassistant.settings.MenuConfig
import io.github.duduferaso.halocalassistant.settings.Prefs
import io.github.duduferaso.halocalassistant.wakeword.PersonalStore
import io.github.duduferaso.halocalassistant.home.HomeApi
import io.github.duduferaso.halocalassistant.home.HomeModel
import io.github.duduferaso.halocalassistant.home.HomeParser
import java.util.Locale

class SettingsActivity : Activity() {

    private lateinit var prefs: Prefs
    /** Cartão onde os próximos campos entram (o da seção atual). */
    private lateinit var form: LinearLayout
    private lateinit var content: LinearLayout
    private lateinit var scroll: ScrollView
    private lateinit var bottomBar: LinearLayout
    private lateinit var menu: LinearLayout
    private lateinit var titleView: TextView
    private lateinit var backView: TextView
    private lateinit var searchField: EditText
    private lateinit var clearSearch: TextView
    private lateinit var emptyView: TextView
    /** Página de cada categoria do menu (id → caixa com as seções). */
    private val pages = LinkedHashMap<String, LinearLayout>()
    /** Título da categoria dentro da página: só aparece nos resultados da busca. */
    private val pageHeads = HashMap<String, TextView>()
    private val secs = ArrayList<Sec>()
    private var curSec: Sec? = null
    /** Página aberta: "" = menu. */
    private var page = ""
    private val handler = Handler(Looper.getMainLooper())
    private var player: AudioPlayer? = null

    /** Um campo (e as notas que o explicam): é o que a busca mostra ou esconde. */
    private class Linha(val views: MutableList<View>, val texto: StringBuilder)
    private class Sec(val info: MenuConfig.Secao, val header: TextView, val card: LinearLayout) {
        val linhas = ArrayList<Linha>()
    }

    private lateinit var urlField: EditText
    private lateinit var terminalField: EditText
    private lateinit var pipelineField: EditText
    private lateinit var tokenField: EditText
    private lateinit var repoField: EditText
    private lateinit var ghTokenField: EditText
    private lateinit var swAutoUpdate: Switch
    private lateinit var connResult: TextView
    private lateinit var diag: TextView
    private lateinit var micBar: ProgressBar

    private lateinit var swDirect: Switch
    private lateinit var swEnabled: Switch
    private var personalThreshold = 0.22f
    private lateinit var swCorrect: Switch
    private lateinit var swLocalLights: Switch
    private lateinit var swFloorPlan: Switch
    private lateinit var swLearn: Switch
    private lateinit var vocabField: EditText
    private lateinit var swWake: Switch
    private lateinit var swBeep: Switch
    private lateinit var swScreenOn: Switch
    private lateinit var swDim: Switch
    private lateinit var swMotion: Switch
    private lateinit var swClock: Switch
    private lateinit var swBoot: Switch
    private lateinit var swHome: Switch
    private lateinit var swCalendar: Switch
    private lateinit var swReminders: Switch
    private lateinit var swShowAgenda: Switch
    private lateinit var swShowLights: Switch
    private lateinit var swShowWeather: Switch
    private lateinit var swNight: Switch
    private lateinit var swSpeakNight: Switch
    private lateinit var swLists: Switch
    private lateinit var swQuietNight: Switch
    private var nightVolume = 35
    private lateinit var swDev: Switch
    private var devProvedor = "maquina"
    private lateinit var devEndereco: EditText
    private lateinit var devModelo: EditText
    private lateinit var devChave: EditText
    private lateinit var swGoodNight: Switch
    private lateinit var swHibWake: Switch
    private var hibHour = 6
    private var hibMinute = 0
    private lateinit var sensorsField: EditText
    private var reminderLead = 0
    private var nightStart = 23
    private var nightEnd = 6
    private var tempLimit = 75
    private var silenceMs = 900
    private var volume = 90

    private val cyan = Color.rgb(34, 229, 255)
    private val homeAlias by lazy { ComponentName(this, "io.github.duduferaso.halocalassistant.ui.HomeAlias") }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        silenceMs = prefs.silenceMs
        volume = prefs.volume
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(6, 8, 10))
        }
        // cabeçalho
        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(20), dp(18), dp(20), dp(4))
        }
        backView = TextView(this).apply {
            text = "‹"
            setTextColor(cyan)
            textSize = 26f
            setPadding(0, 0, dp(14), dp(4))
            contentDescription = "Voltar"
            setOnClickListener { voltar() }
        }
        head.addView(backView)
        titleView = TextView(this).apply {
            text = "CONFIGURAÇÕES"
            setTextColor(cyan)
            textSize = 15f
            letterSpacing = 0.25f
            typeface = Typeface.DEFAULT_BOLD
        }
        head.addView(titleView, LinearLayout.LayoutParams(0, -2, 1f))
        head.addView(TextView(this).apply {
            text = "v" + (try { packageManager.getPackageInfo(packageName, 0).versionName } catch (e: Exception) { "?" })
            setTextColor(Color.argb(140, 200, 230, 235))
            textSize = 12f
        })
        head.addView(TextView(this).apply {
            text = "✕"
            setTextColor(Color.argb(170, 200, 230, 235))
            textSize = 18f
            setPadding(dp(18), dp(6), 0, dp(6))
            contentDescription = "Fechar"
            setOnClickListener { finish() }
        })
        root.addView(head)
        root.addView(searchBar(), LinearLayout.LayoutParams(-1, -2).apply {
            leftMargin = dp(20); rightMargin = dp(20); topMargin = dp(10); bottomMargin = dp(4)
        })
        scroll = ScrollView(this)
        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), 0, dp(20), dp(24))
        }
        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        bottomBar = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(6), dp(20), dp(14)) }
        root.addView(bottomBar, LinearLayout.LayoutParams(-1, -2))
        // o teclado só abre quando a pessoa toca na busca ou num campo
        root.isFocusableInTouchMode = true
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN or WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        setContentView(root)
        root.requestFocus()
        io.github.duduferaso.halocalassistant.home.PlantaStore.ensureLoaded(this)
        buildMenu()
        build()
        ordenarSecoes()
        val update = intent?.getBooleanExtra(io.github.duduferaso.halocalassistant.update.UpdateFlow.EXTRA_UPDATE, false) == true
        showPage(if (update) "sistema" else lastPage)
        if (update) io.github.duduferaso.halocalassistant.update.UpdateFlow.run(this)
    }

    // ------------------------------------------------------------------ menu, páginas e busca

    companion object {
        private const val REQ_IMPORT = 702
        private const val REQ_EXPORT_PACOTE = 703
        /** Volta na mesma página ao reabrir (ex.: depois de treinar a voz). "" = menu. */
        private var lastPage = ""
    }

    private fun rounded(fill: Int, stroke: Int = 0, radius: Int = 16) = android.graphics.drawable.GradientDrawable().apply {
        cornerRadius = dp(radius).toFloat()
        setColor(fill)
        if (stroke != 0) setStroke(dp(1), stroke)
    }

    private fun searchBar(): View {
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), 0, dp(6), 0)
            background = rounded(Color.rgb(13, 21, 25), Color.argb(70, 34, 229, 255), 22)
        }
        bar.addView(TextView(this).apply {
            text = "⌕"
            setTextColor(cyan)
            textSize = 20f
            setPadding(0, 0, dp(8), dp(2))
        })
        searchField = EditText(this).apply {
            hint = "Buscar nas configurações"
            setHintTextColor(Color.rgb(94, 122, 128))
            setTextColor(Color.WHITE)
            textSize = 15f
            background = null
            isSingleLine = true
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            imeOptions = EditorInfo.IME_ACTION_SEARCH
            setPadding(0, dp(10), 0, dp(10))
            setOnEditorActionListener { _, _, _ -> hideKeyboard(); true }
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun afterTextChanged(s: Editable?) { applySearch() }
            })
        }
        bar.addView(searchField, LinearLayout.LayoutParams(0, -2, 1f))
        clearSearch = TextView(this).apply {
            text = "✕"
            setTextColor(Color.argb(170, 200, 230, 235))
            textSize = 16f
            setPadding(dp(12), dp(8), dp(10), dp(8))
            contentDescription = "Limpar a busca"
            visibility = View.GONE
            setOnClickListener { searchField.setText(""); hideKeyboard() }
        }
        bar.addView(clearSearch)
        return bar
    }

    /** Menu: uma linha por categoria; cada uma abre a sua página. */
    private fun buildMenu() {
        menu = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, dp(12), 0, 0) }
        content.addView(menu)
        emptyView = TextView(this).apply {
            setTextColor(Color.argb(170, 220, 235, 240))
            textSize = 14f
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(40), dp(8), dp(8))
            visibility = View.GONE
        }
        content.addView(emptyView)
        for (c in MenuConfig.CATEGORIAS) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(18), dp(16), dp(14), dp(16))
                background = rounded(Color.rgb(13, 21, 25), Color.argb(40, 34, 229, 255))
                setOnClickListener { hideKeyboard(); showPage(c.id) }
            }
            row.addView(TextView(this).apply {
                text = c.icone
                setTextColor(cyan)
                textSize = 22f
                gravity = Gravity.CENTER
            }, LinearLayout.LayoutParams(dp(36), -2))
            val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(14), 0, dp(8), 0) }
            col.addView(TextView(this).apply {
                text = c.titulo
                setTextColor(Color.WHITE)
                textSize = 16f
                typeface = Typeface.DEFAULT_BOLD
            })
            col.addView(TextView(this).apply {
                text = c.resumo
                setTextColor(Color.argb(170, 220, 235, 240))
                textSize = 12f
                setPadding(0, dp(2), 0, 0)
            })
            row.addView(col, LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(TextView(this).apply {
                text = "›"
                setTextColor(Color.argb(150, 34, 229, 255))
                textSize = 24f
            })
            menu.addView(row, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })

            val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; visibility = View.GONE }
            val headTv = TextView(this).apply {
                text = c.titulo
                setTextColor(Color.WHITE)
                textSize = 17f
                typeface = Typeface.DEFAULT_BOLD
                setPadding(dp(4), dp(22), 0, 0)
                visibility = View.GONE
            }
            box.addView(headTv)
            content.addView(box)
            pages[c.id] = box
            pageHeads[c.id] = headTv
        }
    }

    /** Põe as seções de cada página na ordem do MenuConfig, qualquer que seja a ordem em que foram montadas. */
    private fun ordenarSecoes() {
        val ordem = MenuConfig.SECOES.map { it.titulo }
        for ((id, box) in pages) {
            val doMenu = secs.filter { it.info.categoria == id }
                .sortedBy { ordem.indexOf(it.info.titulo).let { i -> if (i < 0) Int.MAX_VALUE else i } }
            for (s in doMenu) { box.removeView(s.header); box.removeView(s.card) }
            for (s in doMenu) { box.addView(s.header); box.addView(s.card) }
        }
    }

    private fun showPage(id: String) {
        val p = if (id.isEmpty() || pages.containsKey(id)) id else ""
        page = p
        lastPage = p
        if (searching()) { applySearch(); return }
        menu.visibility = if (p.isEmpty()) View.VISIBLE else View.GONE
        for ((k, v) in pages) v.visibility = if (k == p) View.VISIBLE else View.GONE
        titleView.text = (MenuConfig.categoria(p)?.titulo ?: "Configurações").uppercase(Locale("pt", "BR"))
        backView.visibility = if (p.isEmpty()) View.GONE else View.VISIBLE
        scroll.scrollTo(0, 0)
    }

    private fun searching() = MenuConfig.termos(searchField.text.toString()).isNotEmpty()

    /** Mostra só as linhas que combinam com a busca, de todas as páginas, cada uma sob o nome da categoria. */
    private fun applySearch() {
        val q = searchField.text.toString()
        clearSearch.visibility = if (q.isEmpty()) View.GONE else View.VISIBLE
        if (!searching()) {
            for (s in secs) {
                s.header.visibility = View.VISIBLE
                s.card.visibility = View.VISIBLE
                for (l in s.linhas) for (v in l.views) v.visibility = View.VISIBLE
            }
            for (h in pageHeads.values) h.visibility = View.GONE
            emptyView.visibility = View.GONE
            showPage(page)
            return
        }
        menu.visibility = View.GONE
        val porPagina = HashMap<String, Int>()
        for (s in secs) {
            var n = 0
            for (l in s.linhas) {
                val ok = MenuConfig.combina(q, s.info, l.texto.toString())
                for (v in l.views) v.visibility = if (ok) View.VISIBLE else View.GONE
                if (ok) n++
            }
            s.header.visibility = if (n > 0) View.VISIBLE else View.GONE
            s.card.visibility = if (n > 0) View.VISIBLE else View.GONE
            porPagina[s.info.categoria] = (porPagina[s.info.categoria] ?: 0) + n
        }
        var total = 0
        for ((id, box) in pages) {
            val n = porPagina[id] ?: 0
            box.visibility = if (n > 0) View.VISIBLE else View.GONE
            pageHeads[id]?.visibility = View.VISIBLE
            total += n
        }
        emptyView.text = "Nada encontrado para “${q.trim()}”."
        emptyView.visibility = if (total == 0) View.VISIBLE else View.GONE
        titleView.text = "BUSCA"
        backView.visibility = View.VISIBLE
        scroll.scrollTo(0, 0)
    }

    private fun voltar() {
        when {
            searchField.text.isNotEmpty() -> { searchField.setText(""); hideKeyboard() }
            page.isNotEmpty() -> showPage("")
            else -> finish()
        }
    }

    @Deprecated("Activity sem AndroidX: o voltar do sistema passa por aqui")
    override fun onBackPressed() {
        if (searchField.text.isEmpty() && page.isEmpty()) super.onBackPressed() else voltar()
    }

    private fun hideKeyboard() {
        try {
            (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).hideSoftInputFromWindow(searchField.windowToken, 0)
            searchField.clearFocus()
        } catch (t: Throwable) { JLog.w("Teclado", t) }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    /** Título da seção + um cartão onde entram os campos seguintes, na página da categoria da seção. */
    private fun section(title: String) {
        val info = MenuConfig.secao(title) ?: run {
            JLog.w("Seção sem categoria no MenuConfig: $title")
            MenuConfig.Secao(title, "sistema")
        }
        val box = pages.getValue(info.categoria)
        val header = TextView(this).apply {
            text = title.uppercase(Locale("pt", "BR"))
            setTextColor(cyan)
            textSize = 12f
            letterSpacing = 0.2f
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(4), dp(22), 0, dp(8))
        }
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(10), dp(16), dp(14))
            background = rounded(Color.rgb(13, 21, 25), Color.argb(40, 34, 229, 255))
        }
        box.addView(header)
        box.addView(card)
        val s = Sec(info, header, card)
        secs.add(s)
        curSec = s
        form = card
    }

    /** Registra um campo novo para a busca. */
    private fun linha(texto: String, vararg views: View) {
        curSec?.linhas?.add(Linha(views.toMutableList(), StringBuilder(texto)))
    }

    /** Junta a view à linha anterior da seção (a nota que explica o campo de cima); sem linha, abre uma. */
    private fun anexa(texto: String, v: View) {
        val l = curSec?.linhas?.lastOrNull()
        if (l == null) linha(texto, v) else { l.views.add(v); l.texto.append(' ').append(texto) }
    }

    private fun listsText(): String =
        "Compras: " + (prefs.shoppingList.ifBlank { "escolher sozinho" }) + "\nTarefas: " + (prefs.tasksList.ifBlank { "escolher sozinho" })

    /** Lê as listas todo.* do Home Assistant e deixa escolher. */
    private fun chooseList(shopping: Boolean, info: TextView) {
        val url = prefs.serverUrl; val token = prefs.token
        Thread {
            val lists = try {
                io.github.duduferaso.halocalassistant.commands.Lists.listsFrom(io.github.duduferaso.halocalassistant.home.HomeApi(url, token).states())
            } catch (t: Throwable) { JLog.w("Não li as listas", t); null }
            runOnUiThread {
                if (isFinishing) return@runOnUiThread
                when {
                    lists == null -> Toast.makeText(this, "Não consegui falar com o Home Assistant.", Toast.LENGTH_LONG).show()
                    lists.isEmpty() -> AlertDialog.Builder(this).setTitle("Nenhuma lista")
                        .setMessage("O Home Assistant não tem listas. Em Configurações → Dispositivos e serviços, adicione " +
                            "“Lista de compras” (Shopping list) ou “Tarefas locais” (Local To-do). Se já existem, " +
                            "confira se o usuário do app no Home Assistant consegue vê-las.")
                        .setPositiveButton("OK", null).show()
                    else -> {
                        val names = listOf("Escolher sozinho (pelo nome)") + lists.map { it.name + "  (" + it.entityId + ")" }
                        AlertDialog.Builder(this).setTitle(if (shopping) "Lista de compras" else "Lista de tarefas")
                            .setItems(names.toTypedArray()) { _, i ->
                                val v = if (i == 0) "" else lists[i - 1].entityId
                                if (shopping) prefs.shoppingList = v else prefs.tasksList = v
                                info.text = listsText()
                            }.show()
                    }
                }
            }
        }.start()
    }

    /** Nota explicativa; a busca também procura nela ([busca] serve para notas que mudam sozinhas). */
    private fun note(text: String, busca: String = text): TextView {
        val tv = TextView(this).apply {
            this.text = text
            setTextColor(Color.argb(170, 220, 235, 240))
            textSize = 12f
            setPadding(0, dp(2), 0, dp(6))
        }
        form.addView(tv)
        anexa(busca, tv)
        return tv
    }

    private fun field(label: String, value: String, hintText: String, type: Int, lines: Int = 1): EditText {
        val tv = TextView(this).apply {
            text = label
            setTextColor(Color.rgb(232, 246, 248))
            textSize = 14f
            setPadding(0, dp(8), 0, 0)
        }
        form.addView(tv)
        val et = EditText(this).apply {
            setText(value)
            hint = hintText
            inputType = type
            setTextColor(Color.WHITE)
            setHintTextColor(Color.rgb(94, 122, 128))
            if (lines > 1) { minLines = lines; gravity = Gravity.TOP; textSize = 14f }
        }
        form.addView(et)
        linha("$label $hintText", tv, et)
        return et
    }

    private fun switch(label: String, value: Boolean): Switch {
        val sw = Switch(this).apply {
            text = label
            isChecked = value
            setTextColor(Color.WHITE)
            textSize = 14f
            setPadding(0, dp(10), 0, dp(10))
        }
        form.addView(sw)
        linha(label, sw)
        return sw
    }

    private fun slider(label: String, min: Int, max: Int, step: Int, value: Int, fmt: (Int) -> String, onChange: (Int) -> Unit) {
        val tv = TextView(this).apply {
            setTextColor(Color.WHITE)
            textSize = 14f
            setPadding(0, dp(10), 0, 0)
            text = label + ": " + fmt(value)
        }
        form.addView(tv)
        val sb = SeekBar(this).apply {
            this.max = (max - min) / step
            progress = (value - min) / step
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, p: Int, fromUser: Boolean) {
                    val v = min + p * step
                    tv.text = label + ": " + fmt(v)
                    onChange(v)
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                override fun onStopTrackingTouch(seekBar: SeekBar?) {}
            })
        }
        form.addView(sb)
        linha(label, tv, sb)
    }

    private fun button(label: String, onClick: () -> Unit): Button {
        val b = Button(this).apply {
            text = label
            isAllCaps = false
            setOnClickListener { onClick() }
        }
        form.addView(b, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) })
        linha(label, b)
        return b
    }

    private fun build() {
        section("Ajuda")
        note("O manual explica cada configuração e tudo o que dá para pedir por voz: primeiros passos, a tela, " +
            "comandos, perfis, modo desenvolvedor e problemas comuns.")
        button("Abrir o manual (no navegador)") {
            val repo = prefs.updateRepo.ifBlank { Prefs.DEFAULT_REPO }
            try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/$repo/blob/main/docs/MANUAL.md"))) }
            catch (e: Exception) { Toast.makeText(this, "Não achei um navegador neste celular. O manual fica em docs/MANUAL.md no GitHub do projeto.", Toast.LENGTH_LONG).show() }
        }
        note("Dica: a busca no topo das configurações acha qualquer opção, até por sinônimo (“senha”, “backup”, “sensibilidade”).")

        section("Atualizações")
        val ver = try { packageManager.getPackageInfo(packageName, 0).versionName } catch (e: Exception) { "?" }
        note("Versão instalada: $ver")
        button("Procurar atualização") {
            save()
            io.github.duduferaso.halocalassistant.update.UpdateFlow.run(this)
        }
        swAutoUpdate = switch("Avisar quando sair versão nova", prefs.autoUpdate)
        repoField = field("Repositório no GitHub", prefs.updateRepo, "dono/repositorio",
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS)
        ghTokenField = field("Chave do GitHub (só se for privado)", "",
            if (prefs.updateToken.isNotEmpty()) "•••••• salva (deixe vazio para manter)" else "vazio = repositório público",
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        note("O app baixa a versão nova e o Android pergunta “Instalar?”. Configurações, token e treino de voz continuam. " +
            "Na primeira vez o Android pede para permitir instalar a partir do Home Control.")

        section("Perfil de uso")
        val P = io.github.duduferaso.halocalassistant.commands.Perfil
        val perfilAtual = P.info(prefs.perfil)
        val btPerfil = button("Este celular é: " + perfilAtual.nome) {}
        btPerfil.setOnClickListener {
            AlertDialog.Builder(this).setTitle("Perfil deste celular")
                .setItems(P.PERFIS.map { (if (it.id == perfilAtual.id) "✓ " else "") + it.nome + "\n" + it.descricao }.toTypedArray()) { _, i ->
                    val novo = P.PERFIS[i]
                    if (novo.id == perfilAtual.id) return@setItems
                    save()
                    prefs.perfil = novo.id
                    JLog.i("Perfil de uso: ${novo.nome}")
                    io.github.duduferaso.halocalassistant.home.HomeMonitor.start(this)
                    JarvisForegroundService.send(this, JarvisForegroundService.ACTION_RELOAD)
                    recreate()
                }.show()
        }
        note(perfilAtual.descricao.replaceFirstChar { it.uppercase() } + ". " + when (perfilAtual.id) {
            P.IA -> "Não usa o Home Assistant: a ponte do seu computador transcreve a fala (Whisper) e o Claude Code responde, " +
                "com a voz do Android. Configure a ponte em Sistema → Modo desenvolvedor e instale no computador: pip install faster-whisper. " +
                "Timers e “boa noite” continuam funcionando."
            P.CASA -> "O modo desenvolvedor fica desligado neste celular."
            else -> "Para ter dois assistentes (um da casa, outro para programar), use Casa num celular e IA no outro."
        }, busca = "perfil casa ia programar sem home assistant dois assistentes")
        if (perfilAtual.id == P.IA && !prefs.ponteConfigurada)
            note("Falta: endereço e chave de pareamento da ponte (Sistema → Modo desenvolvedor → Conectar a: Claude Code na sua máquina).")

        section("Home Assistant")
        if (perfilAtual.id == P.IA) note("Não é usado no perfil IA.")
        urlField = field("Endereço", prefs.serverUrl, "homeassistant.local:8123",
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI)
        val hasToken = prefs.token.isNotEmpty()
        tokenField = field("Token", "",
            if (hasToken) "•••••• salvo (deixe vazio para manter)" else "cole o token de longa duração",
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        note("Token de longa duração de um usuário do Home Assistant só para este app (Perfil > Segurança). " +
            "Use um usuário SEM administrador. O token fica cifrado no Keystore do Android.")
        pipelineField = field("Pipeline (opcional)", prefs.pipelineId, "vazio = assistente preferido do HA",
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS)
        button("Testar conexão") { testConnection() }
        connResult = note("", busca = "")

        section("Avançado")
        swDirect = switch("Conectar direto ao Home Assistant", prefs.directMode)
        terminalField = field("Terminal (só com orquestrador)", prefs.terminalId, "parede", InputType.TYPE_CLASS_TEXT)
        note("Desligue “Conectar direto” apenas se usar o orquestrador opcional (porta 8765). O normal é deixar ligado.")

        section("Chamada: “Hey Tony”")
        swEnabled = switch("Assistente ativo (desligado = microfone fechado; para ligar, toque e segure no rosto)", prefs.assistantEnabled)
        swWake = switch("Ativar por voz (desligado: o microfone só abre ao tocar no rosto)", prefs.wakeWordEnabled)
        val DF = io.github.duduferaso.halocalassistant.wakeword.DetectorFala
        val modeloAtivo = PersonalStore.ativo(this)
        val btDetector = button("Detector de fala: " + DF.resumo(modeloAtivo, PersonalStore.load(this, modeloAtivo).templates.size)) {}
        btDetector.setOnClickListener {
            val nomes = DF.MODELOS.map { m ->
                (if (m.id == modeloAtivo.id) "✓ " else "") + DF.resumo(m, PersonalStore.load(this, m).templates.size) + "\n" + m.descricao
            }.toTypedArray()
            AlertDialog.Builder(this).setTitle("Detector de fala (cada um com o seu treino)")
                .setItems(nomes) { _, i ->
                    val m = DF.MODELOS[i]
                    if (m.id == modeloAtivo.id && !(m.id == DF.V6 && prefs.detectorV6Falhou)) return@setItems
                    save()   // antes de trocar: o limiar da tela é do modelo atual
                    prefs.detectorFala = m.id
                    if (m.id == DF.V6) prefs.detectorV6Falhou = false   // escolher de novo = tentar de novo
                    JLog.i("Detector de fala: ${m.nome}")
                    JarvisForegroundService.send(this, JarvisForegroundService.ACTION_RELOAD)
                    val n = PersonalStore.load(this, m).templates.size
                    Toast.makeText(this, if (n == 0) "${m.nome} ainda sem treino: toque em “Treinar a minha voz”." else "Usando o ${m.nome}.", Toast.LENGTH_LONG).show()
                    recreate()
                }.show()
        }
        if (prefs.detectorFala == DF.V6 && prefs.detectorV6Falhou)
            note("O Silero v6 não funcionou neste aparelho; o app está usando o v4. Escolha o v6 de novo para tentar outra vez.")
        val personalSet = PersonalStore.load(this)
        personalThreshold = personalSet.threshold
        note("Compara o som de cada fala com exemplos de quem mora aqui. Não depende de sotaque. " +
            "Cada detector tem o seu treino, o seu limiar e o seu aprendizado: trocar não apaga nada. " +
            "Exemplos do ${modeloAtivo.nome}: " + personalSet.templates.size + "." +
            "\nPode chamar com pausa (“Hey Tony”… comando) ou tudo de uma vez (“Hey Tony, liga a luz”).", busca = "detector de fala silero v4 v6 modelo treino exemplos")
        button("Treinar a minha voz para o ${modeloAtivo.nome} (cada pessoa da casa)") {
            save()
            startActivity(Intent(this, VoiceTrainingActivity::class.java))
            finish()
        }
        slider("Exigência do detector pessoal", 14, 25, 1, (personalThreshold * 100).toInt().coerceIn(14, 25),
            { v -> String.format(Locale.US, "%.2f", v / 100f) + (if (v >= 21) "  (risco de ativar sozinho com TV)" else if (v <= 17) "  (mais rígido)" else "") }) {
            personalThreshold = it / 100f
        }
        note("Valor maior = aciona com mais facilidade. Se não atender a primeira chamada, suba 0,01 por vez; " +
            "se ativar sozinho com TV ou conversa, desça. “Última fala” no diagnóstico mostra a distância de cada fala " +
            "(a chamada aciona quando fica abaixo deste valor).")
        button("Apagar os exemplos de voz do ${modeloAtivo.nome}") {
            AlertDialog.Builder(this)
                .setMessage("Apagar os exemplos de voz do ${modeloAtivo.nome}? Com ele, a chamada só volta a funcionar depois de um novo treino. " +
                    "O treino do outro detector continua.")
                .setPositiveButton("Apagar") { _, _ ->
                    PersonalStore.clear(this)
                    JarvisForegroundService.send(this, JarvisForegroundService.ACTION_RELOAD)
                    Toast.makeText(this, "Exemplos de voz apagados", Toast.LENGTH_SHORT).show()
                    finish()
                }
                .setNegativeButton("Cancelar", null)
                .show()
        }

        section("Aprendizado")
        swLearn = switch("Aprender quando um comando dá certo", prefs.learnFromSuccess)
        run {
            val L = io.github.duduferaso.halocalassistant.commands.Learning
            val nWake = io.github.duduferaso.halocalassistant.wakeword.PersonalStore.loadLearned(this).size
            val nFix = L.decode(prefs.learnedFixes).size
            note("Quando a casa entende e executa um comando, o Home Control guarda o que funcionou: a gravação daquele " +
                "“Hey Tony” (com o barulho real da casa) vira mais um exemplo, e frases que só deram certo corrigidas " +
                "passam a ir direto. Se ele aprender algo errado, diga “Hey Tony, não era isso”.\n" +
                "Aprendido até agora: $nWake chamadas (máx. ${io.github.duduferaso.halocalassistant.wakeword.PersonalStore.MAX_LEARNED}, as mais antigas saem) e $nFix correções.")
            button("Ver o que aprendeu") {
                val fixes = L.decode(prefs.learnedFixes).sortedByDescending { it.hits }
                val txt = "Chamadas do “Hey Tony” aprendidas: $nWake\n\n" +
                    (if (fixes.isEmpty()) "Nenhuma correção aprendida ainda."
                     else "Correções:\n" + fixes.joinToString("\n") { "• “${it.heard}” → “${it.sent}” (${it.hits}×)" })
                AlertDialog.Builder(this).setTitle("Aprendizado").setMessage(txt).setPositiveButton("Fechar", null).show()
            }
            button("Esquecer o aprendizado") {
                AlertDialog.Builder(this).setMessage("Apagar as chamadas e correções aprendidas no uso? " +
                        "O treino feito por vocês (vozes e comandos de luz) continua.")
                    .setPositiveButton("Apagar") { _, _ ->
                        io.github.duduferaso.halocalassistant.wakeword.PersonalStore.clearLearned(this)
                        prefs.learnedFixes = "[]"
                        JLog.i("Aprendizado apagado")
                        JarvisForegroundService.send(this, JarvisForegroundService.ACTION_RELOAD)
                        recreate()
                    }
                    .setNegativeButton("Cancelar", null).show()
            }
        }

        section("Escuta e resposta")
        slider("Silêncio para encerrar o comando", 400, 2500, 100, silenceMs, { v -> "$v ms" }) { silenceMs = it }
        slider("Volume da resposta", 0, 100, 5, volume, { v -> "$v%" }) { volume = it }
        swBeep = switch("Bipe ao começar a ouvir", prefs.beep)

        section("Treino físico")
        note("Por voz: “Hey Tony, treino de 5 exercícios e 5 séries”, “pausa”, “continua”, “quanto falta?”, “para o treino”. " +
            "Ele avisa a série e o exercício em voz alta; a tela inicial mostra a fase e a contagem.")
        button("Ajustar o padrão do treino (tempos e quantidades)") {
            save()
            startActivity(Intent(this, WorkoutActivity::class.java))
        }

        section("Luzes")
        swLocalLights = switch("Ligar e desligar luzes pelo próprio app", prefs.localLights)
        note("O app entende “liga/desliga/acende/apaga a luz do …” sozinho, tolerando erros do Whisper " +
            "(“deliga”, “luz do quatro”), e aciona a luz direto, sem depender das frases do Home Assistant. " +
            "Perguntas, porcentagem e cores continuam com o Home Assistant.")
        val nTrained = io.github.duduferaso.halocalassistant.commands.LightCommands.decode(prefs.trainedCommands).size
        button("Treinar comandos de luz ($nTrained exemplos)") {
            save()
            startActivity(Intent(this, CommandTrainingActivity::class.java))
        }
        note("Cada pessoa grava os comandos do seu jeito; o app aprende como o Whisper escreve a voz de cada um.")

        section("Entender melhor os comandos")
        swCorrect = switch("Corrigir nomes da casa", prefs.correctText)
        note("Compara o que o Whisper ouviu com os nomes dos cômodos e dispositivos do Home Assistant " +
            "(lidos automaticamente) e corrige erros como “luz do zoquart” → “luz do quarto”. " +
            "Nomes lidos agora: " + HaDirectBackend.vocabulary.size + ".")
        vocabField = field("Palavras e frases extras (uma por linha)", prefs.extraVocabulary, "",
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE, lines = 4)
        note("Ex.: nomes de scripts e comandos personalizados. Escreva do jeito que você fala.")

        section("Listas de compras e de tarefas")
        swLists = switch("Listas por voz", prefs.listsEnabled)
        val listsInfo = note(listsText())
        button("Escolher a lista de compras") { chooseList(true, listsInfo) }
        button("Escolher a lista de tarefas") { chooseList(false, listsInfo) }
        note("Usa as listas do Home Assistant (integração Lista de compras ou Tarefas locais). " +
            "“Hey Tony, coloca leite e pão na lista de compras”, “o que tem na lista?”, “comprei leite”, " +
            "“coloca pagar a conta de luz na lista de tarefas”. Elas aparecem também no app do Home Assistant no seu celular.")

        section("Agenda")
        swCalendar = switch("Marcar e consultar a agenda por voz", prefs.calendarEnabled)
        val cals = HomeModel.calendars
        val writable = cals.filter { it.canCreate }
        val chosen = writable.firstOrNull { it.entityId == prefs.calendarWrite } ?: writable.firstOrNull()
        val agendaInfo = note(
            if (cals.isEmpty()) "Nenhuma agenda encontrada no Home Assistant. Adicione a integração “Calendário local” " +
                "(funciona sem internet) ou “Google Calendar” (precisa de internet)."
            else "Agendas: " + cals.joinToString { it.name + if (it.canCreate) "" else " (só leitura)" } +
                "\nCompromissos novos vão para: " + (chosen?.name ?: "nenhuma aceita compromissos novos")
        )
        if (writable.size > 1) button("Escolher a agenda dos compromissos novos") {
            AlertDialog.Builder(this).setItems(writable.map { it.name }.toTypedArray()) { _, i ->
                prefs.calendarWrite = writable[i].entityId
                agendaInfo.text = "Compromissos novos vão para: " + writable[i].name
            }.show()
        }
        button("Abrir a agenda") { startActivity(Intent(this, AgendaActivity::class.java)) }
        button("Testar agenda (diagnóstico)") {
            save()
            val p = prefs
            val dlg = AlertDialog.Builder(this).setTitle("Diagnóstico da agenda").setMessage("Testando…")
                .setPositiveButton("Fechar", null).show()
            Thread {
                val r = try { io.github.duduferaso.halocalassistant.home.HomeMonitor.diagnose(p) }
                    catch (t: Throwable) { "O diagnóstico falhou: " + io.github.duduferaso.halocalassistant.home.HomeMonitor.describe(t) }
                JLog.i("Diagnóstico da agenda:\n$r")
                handler.post { dlg.setMessage(r) }
                io.github.duduferaso.halocalassistant.home.HomeMonitor.refreshAgendaSoon()
            }.start()
        }
        swReminders = switch("Falar os lembretes na hora", prefs.agendaReminders)
        reminderLead = prefs.reminderLeadMin
        slider("Avisar antes do compromisso", 0, 60, 5, reminderLead,
            { v -> if (v == 0) "na hora" else "$v min antes" }) { reminderLead = it }
        note("Exemplos: “Hey Tony, marca dentista amanhã às 15h”, “me lembra de tirar o lixo amanhã de manhã”, " +
            "“o que eu tenho amanhã?”, “desmarca o último compromisso”.")

        section("Avisos do Home Assistant")
        note(if (HomeModel.hasAnnounceEntity) "✓ Auxiliar input_text.jarvis_aviso encontrado. Qualquer automação que escrever nele " +
                "faz o Home Control mostrar e falar o aviso."
            else "Crie o auxiliar: Configurações > Dispositivos e serviços > Auxiliares > Criar auxiliar > Texto, " +
                "nome “Jarvis aviso”, comprimento máximo 255. Depois, nas automações, use a ação " +
                "“Texto: definir valor” nele com a frase a falar.")
        button("Testar aviso") {
            val p = prefs
            Thread {
                val msg = try {
                    val api = HomeApi(p.serverUrl, p.token)
                    if (api.state(HomeParser.ANNOUNCE_ENTITY) == null) "O auxiliar input_text.jarvis_aviso ainda não existe no Home Assistant."
                    else { api.setText(HomeParser.ANNOUNCE_ENTITY, "Teste de aviso do Home Control."); "Enviado. Em até 5 segundos o Home Control fala." }
                } catch (e: Throwable) { "Falhou: " + (e.message ?: e.javaClass.simpleName) }
                handler.post { Toast.makeText(this, msg, Toast.LENGTH_LONG).show() }
            }.start()
        }

        section("Tela inicial")
        swClock = switch("Mostrar relógio", prefs.showClock)
        swShowLights = switch("Mostrar luzes (tocar liga e desliga)", prefs.showLights)
        swShowWeather = switch("Mostrar clima (some sozinho sem internet)", prefs.showWeather)
        swShowAgenda = switch("Mostrar próximos compromissos", prefs.showAgenda)

        section("Planta da casa")
        val nComodos = io.github.duduferaso.halocalassistant.home.FloorPlan.zones.size
        note(if (nComodos == 0) "Nenhuma planta ainda: a tela inicial mostra só o personagem."
            else "Planta com $nComodos cômodos.")
        button(if (nComodos == 0) "Montar a planta da casa" else "Editar a planta da casa") {
            save()
            startActivity(Intent(this, PlantaEditorActivity::class.java))
            finish()
        }
        note("Monte os cômodos numa grade de 0,5 m; as paredes aparecem sozinhas. Toque numa parede para pôr uma porta. " +
            "Também dá para trazer a planta pronta num pacote de configuração (Sistema).")
        swFloorPlan = switch("Mostrar a planta 3D na tela inicial (em espera)", prefs.showFloorPlan)
        note("Cada cômodo acende quando a luz dele está ligada; toque para ligar/desligar. " +
            "Toque e segure num cômodo para escolher quais luzes/relés do Home Assistant ele controla " +
            "(sem escolha, o app procura pelo nome do cômodo).")
        if (nComodos > 0) button("Apagar a planta") {
            AlertDialog.Builder(this)
                .setMessage("Apagar a planta da casa? A tela inicial fica só com o personagem. As luzes e a voz continuam funcionando.")
                .setPositiveButton("Apagar") { _, _ ->
                    io.github.duduferaso.halocalassistant.home.PlantaStore.clear(this)
                    JarvisForegroundService.send(this, JarvisForegroundService.ACTION_RELOAD)
                    Toast.makeText(this, "Planta apagada", Toast.LENGTH_SHORT).show()
                    recreate()
                }
                .setNegativeButton("Cancelar", null).show()
        }

        section("Alerta do servidor")
        tempLimit = prefs.serverTempLimit
        slider("Alerta de temperatura do servidor", 50, 95, 5, tempLimit, { v -> "$v °C" }) { tempLimit = it }
        note("Sensores do servidor encontrados: " + HomeModel.serverInfo.joinToString("; ").ifEmpty { "nenhum" } +
            ". O alerta também aparece se o disco passar de 90%.")
        sensorsField = field("Sensores do servidor (opcional)", prefs.serverSensors,
            "vazio = detectar sozinho (ex.: sensor.processor_temperature)", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS)

        section("Noite")
        swNight = switch("Tela no mínimo à noite (o primeiro toque só acende)", prefs.nightMode)
        nightStart = prefs.nightStart
        nightEnd = prefs.nightEnd
        slider("Começa às", 18, 23, 1, nightStart.coerceIn(18, 23), { v -> "${v}h" }) { nightStart = it }
        slider("Termina às", 4, 9, 1, nightEnd.coerceIn(4, 9), { v -> "${v}h" }) { nightEnd = it }
        swSpeakNight = switch("Falar avisos e lembretes durante a noite", prefs.speakAtNight)
        note("Desligado: à noite os avisos só aparecem na tela. Timers e alarmes que você pediu falam sempre.")
        swQuietNight = switch("Responder com voz baixa à noite", prefs.quietAtNight)
        nightVolume = prefs.nightVolume
        slider("Volume à noite", 10, 80, 5, nightVolume.coerceIn(10, 80), { v -> "$v%" }) { nightVolume = it }
        note("Vale para as respostas e o bipe nos horários acima (nunca mais alto que o volume normal). " +
            "O toque de timer e de alarme continua no volume normal.")

        section("Boa noite: hibernar")
        swGoodNight = switch("“Hey Tony, boa noite” faz o app hibernar", prefs.goodNightSleep)
        note("Hibernando, o microfone fica desligado (gasta menos e não ativa sozinho) e a tela vai ao mínimo. " +
            "Para acordar antes, toque e segure no rosto. Timers e alarmes que você pediu continuam tocando.")
        swHibWake = switch("Acordar sozinho", prefs.hibernateWake)
        hibHour = prefs.hibernateWakeHour
        hibMinute = prefs.hibernateWakeMinute
        slider("Acordar às (hora)", 0, 23, 1, hibHour.coerceIn(0, 23), { v -> "${v}h" }) { hibHour = it }
        slider("Minutos", 0, 45, 15, (hibMinute / 15 * 15).coerceIn(0, 45), { v -> "%02d".format(v) }) { hibMinute = it }

        section("Aparelho")
        swScreenOn = switch("Manter tela ligada", prefs.keepScreenOn)
        swDim = switch("Brilho sempre no mínimo (a qualquer hora)", prefs.dimScreen)
        note("Para escurecer só à noite, use “Noite”.")
        swMotion = switch("Reduzir animações", prefs.reduceMotion)
        swBoot = switch("Iniciar com o aparelho", prefs.startOnBoot)
        swHome = switch("Modo terminal (Home Control como tela inicial)",
            packageManager.getComponentEnabledSetting(homeAlias) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED)
        note("Recomendado para um celular fixo na parede: após ativar, aperte o botão Home e escolha " +
            "“Home Control” como padrão. Assim o Home Control volta sozinho depois de reiniciar, já com o microfone liberado.")

        section("Pacote de configuração")
        note("O pacote leva a casa inteira num arquivo: voz de cada pessoa, funções ligadas, planta, comandos " +
            "treinados e ajustes. Serve de backup, para levar a casa a outro celular e para trazer tudo do Jarvis Home.")
        val nVoz = io.github.duduferaso.halocalassistant.wakeword.PersonalStore.load(this).templates.size
        val nCmd = io.github.duduferaso.halocalassistant.commands.LightCommands.decode(prefs.trainedCommands).size
        val nCom = io.github.duduferaso.halocalassistant.home.FloorPlan.zones.size
        note("Hoje: $nVoz exemplos de voz, $nCmd comandos de luz treinados, " +
            (if (nCom == 0) "sem planta." else "planta com $nCom cômodos."))
        button("Importar pacote (Jarvis Home ou backup)") {
            val i = Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*")
            try { startActivityForResult(i, REQ_IMPORT) } catch (e: Exception) {
                Toast.makeText(this, "Não achei um app de arquivos", Toast.LENGTH_LONG).show()
            }
        }
        button("Exportar pacote") {
            save()
            AlertDialog.Builder(this).setTitle("Exportar pacote")
                .setMessage("Incluir o token do Home Assistant?\n\nCom o token, o outro celular já conecta sozinho, " +
                    "mas quem tiver o arquivo consegue controlar a casa. Sem o token, você cola o token depois.")
                .setPositiveButton("Sem token") { _, _ -> startExportPacote(false) }
                .setNeutralButton("Com token") { _, _ -> startExportPacote(true) }
                .setNegativeButton("Cancelar", null).show()
        }

        if (packageManager.getLaunchIntentForPackage(JarvisForegroundService.OTHER_PACKAGE) != null || prefs.pausedForOther) {
        section("Jarvis Home (app antigo)")
        note("Durante a transição, o Jarvis Home e o Home Control podem ficar instalados no mesmo celular, um ativo por vez: " +
            "o que fica em pausa total solta o microfone, não lê os avisos do Home Assistant, não toca timers e não inicia sozinho.")
        button("Trocar para o Jarvis Home") {
            val launch = packageManager.getLaunchIntentForPackage(JarvisForegroundService.OTHER_PACKAGE)
            if (launch == null) {
                Toast.makeText(this, "O Jarvis Home não está instalado neste celular.", Toast.LENGTH_LONG).show()
            } else {
                save()
                JarvisForegroundService.send(this, JarvisForegroundService.ACTION_PAUSE_TOTAL)
                startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("vindo_do_home_control", true))
                finish()
            }
        }
        note(if (prefs.pausedForOther) "Agora: em pausa total. Para voltar, toque e segure no rosto na tela principal."
            else "Agora: este app está ativo.")
        }

        section("Modo desenvolvedor")
        swDev = switch("Modo desenvolvedor (rosto de terminal e IA para programar)", prefs.devMode)
        when (prefs.perfil) {
            io.github.duduferaso.halocalassistant.commands.Perfil.IA ->
                note("Perfil IA: o modo desenvolvedor fica sempre ligado neste celular; a chave acima não muda nada.")
            io.github.duduferaso.halocalassistant.commands.Perfil.CASA ->
                note("Perfil Casa: o modo desenvolvedor fica desligado. Para usar, escolha Casa + IA (ou IA) em Conexão → Perfil de uso.")
            else -> {}
        }
        note("Também por voz: “Hey Tony, modo desenvolvedor” e “sai do modo desenvolvedor”. No modo, os comandos da casa " +
            "continuam valendo; perguntas e pedidos de código vão para a IA, e “anota uma issue: …” guarda a issue para o GitHub.")
        devProvedor = prefs.devIaProvedor
        val btProv = button("Conectar a: " + DM.Ia(devProvedor).nome) {}
        devEndereco = field("Endereço", prefs.devIaEndereco, "", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI)
        devModelo = field("Modelo", prefs.devIaModelo, "", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS)
        devChave = field("Chave", "", "", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        val provInfo = note("")
        fun mostrarProvedor() {
            val temChave = prefs.devIaChave.isNotEmpty() && devProvedor == prefs.devIaProvedor
            btProv.text = "Conectar a: " + DM.Ia(devProvedor).nome
            when (devProvedor) {
                DM.MAQUINA -> {
                    devEndereco.hint = "ip-do-computador:8787"
                    devModelo.hint = "não precisa"
                    devChave.hint = if (temChave) "•••••• salva (deixe vazio para manter)" else "chave de pareamento que a ponte mostra"
                    provInfo.text = "No seu computador, na pasta do projeto: python3 tools/ponte-dev/ponte.py --pasta . " +
                        "(acrescente --nivel edicao para deixar editar arquivos). A ponte mostra o endereço e a chave de pareamento. " +
                        "Ela usa o Claude Code já logado ali, com a sua assinatura, sem chave de API e sem custo extra."
                }
                DM.ANTHROPIC -> {
                    devEndereco.hint = "vazio = https://api.anthropic.com/v1"
                    devModelo.hint = "ex.: claude-haiku-5-5"
                    devChave.hint = if (temChave) "•••••• salva (deixe vazio para manter)" else "chave de API (sk-ant-…)"
                    provInfo.text = "Atenção: chave de API é cobrada à parte da assinatura do Claude, por uso. " +
                        "Não enxerga o seu projeto: só conversa."
                }
                else -> {
                    devEndereco.hint = "vazio = OpenAI; Ollama: http://ip:11434/v1"
                    devModelo.hint = "ex.: llama3.2 (Ollama)"
                    devChave.hint = if (temChave) "•••••• salva (deixe vazio para manter)" else "vazio para Ollama na rede de casa"
                    provInfo.text = "Ollama na rede de casa é de graça. Serviços na nuvem cobram pela chave. Só conversa: não enxerga o projeto."
                }
            }
        }
        btProv.setOnClickListener {
            val ids = listOf(DM.MAQUINA, DM.OPENAI, DM.ANTHROPIC)
            AlertDialog.Builder(this).setTitle("Conectar a")
                .setItems(ids.map { DM.Ia(it).nome }.toTypedArray()) { _, i -> devProvedor = ids[i]; mostrarProvedor() }
                .show()
        }
        mostrarProvedor()
        note("A chave fica cifrada neste celular. O que você fala no modo desenvolvedor vai para o destino escolhido.")
        val devTeste = note("", busca = "")
        button("Testar a conexão") {
            save()
            val ia = prefs.devIa()
            devTeste.text = "Testando…"
            Thread {
                val r = try {
                    val c = io.github.duduferaso.halocalassistant.network.AiClient(ia)
                    if (!ia.configurada) "Falta preencher " + (if (ia.provedor == DM.MAQUINA) "o endereço e a chave de pareamento." else "o modelo e a chave.")
                    else if (ia.provedor == DM.MAQUINA) c.saude()
                    else "Respondeu: " + (c.conversar(DM.sistema(), emptyList(), "Responda só com a palavra ok.").texto ?: "")
                } catch (t: Throwable) { "Falhou: " + (t.message ?: t.javaClass.simpleName) }
                handler.post { if (!isFinishing) devTeste.text = r }
            }.start()
        }
        val nIssues = DM.decodeIssues(prefs.devIssues).size
        button("Issues ditadas ($nIssues)") { mostrarIssues() }

        section("Diagnóstico")
        diag = note("", busca = "estado nível do microfone última ativação")
        micBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply { max = 100 }
        form.addView(micBar, LinearLayout.LayoutParams(-1, dp(14)))
        anexa("", micBar)
        note("Barra = nível do microfone em tempo real. Fale “Hey Tony” e veja se “Última ativação” muda.")
        button("Simular ativação (sem wake word)") {
            JarvisForegroundService.send(this, JarvisForegroundService.ACTION_LISTEN)
            finish()
        }
        button("Testar alto-falante (voz das respostas)") {
            // a mesma voz e o mesmo volume das respostas de verdade (voz do Home Assistant)
            JarvisForegroundService.send(this, JarvisForegroundService.ACTION_TEST_VOICE)
        }
        button("Desativar otimização de bateria") { openBatterySettings() }
        note("Em celulares Xiaomi (MIUI) também ative: Configurações > Apps > Home Control > Início automático, " +
            "e em Economia de bateria escolha “Sem restrições”. Trave o app na tela de recentes (cadeado).")
        button("Ver logs técnicos") { showLogs() }
        button("Últimos comandos (o que ele ouviu)") { showCommands() }
        val crash = io.github.duduferaso.halocalassistant.domain.CrashLog.last(this)
        if (crash != null) button("Ver a última vez que o app fechou sozinho") {
            AlertDialog.Builder(this).setTitle("Última falha")
                .setView(ScrollView(this).apply {
                    addView(TextView(this@SettingsActivity).apply {
                        text = crash; setTextColor(Color.WHITE); textSize = 11f; setTextIsSelectable(true)
                        setPadding(dp(16), dp(12), dp(16), dp(12))
                    })
                })
                .setPositiveButton("Fechar", null)
                .setNeutralButton("Copiar") { _, _ ->
                    getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("jarvis-falha", crash))
                    Toast.makeText(this, "Copiado", Toast.LENGTH_SHORT).show()
                }
                .setNegativeButton("Apagar") { _, _ -> io.github.duduferaso.halocalassistant.domain.CrashLog.clear(this) }
                .show()
        }

        val save = Button(this).apply {
            text = "Salvar"
            isAllCaps = false
            setTextColor(Color.BLACK)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(cyan)
            }
            setOnClickListener {
                save()
                finish()
            }
        }
        bottomBar.addView(save, LinearLayout.LayoutParams(-1, -2))
    }

    private fun save() {
        prefs.autoUpdate = swAutoUpdate.isChecked
        prefs.updateRepo = repoField.text.toString().ifBlank { Prefs.DEFAULT_REPO }
        ghTokenField.text.toString().trim().let { if (it == "-") prefs.updateToken = "" else if (it.isNotEmpty()) prefs.updateToken = it }
        prefs.directMode = swDirect.isChecked   // antes da URL: define a porta padrão
        prefs.serverUrl = urlField.text.toString()
        prefs.pipelineId = pipelineField.text.toString()
        prefs.terminalId = terminalField.text.toString()
        val tok = tokenField.text.toString().trim()
        if (tok.isNotEmpty()) prefs.token = tok
        prefs.silenceMs = silenceMs
        prefs.volume = volume
        prefs.wakeWordEnabled = swWake.isChecked
        prefs.beep = swBeep.isChecked
        prefs.keepScreenOn = swScreenOn.isChecked
        prefs.dimScreen = swDim.isChecked
        prefs.reduceMotion = swMotion.isChecked
        prefs.showClock = swClock.isChecked
        prefs.startOnBoot = swBoot.isChecked
        val ps = PersonalStore.load(this)
        if (Math.abs(ps.threshold - personalThreshold) > 0.0005f) {
            ps.threshold = personalThreshold
            PersonalStore.save(this, ps)
            JLog.i("Exigência do detector pessoal: " + String.format(Locale.US, "%.2f", personalThreshold))
        }
        prefs.correctText = swCorrect.isChecked
        prefs.listsEnabled = swLists.isChecked
        prefs.localLights = swLocalLights.isChecked
        prefs.showFloorPlan = swFloorPlan.isChecked
        prefs.learnFromSuccess = swLearn.isChecked
        prefs.extraVocabulary = vocabField.text.toString()
        prefs.calendarEnabled = swCalendar.isChecked
        prefs.agendaReminders = swReminders.isChecked
        prefs.reminderLeadMin = reminderLead
        prefs.showAgenda = swShowAgenda.isChecked
        prefs.showLights = swShowLights.isChecked
        prefs.showWeather = swShowWeather.isChecked
        prefs.serverTempLimit = tempLimit
        prefs.serverSensors = sensorsField.text.toString()
        prefs.nightMode = swNight.isChecked
        prefs.nightStart = nightStart
        prefs.nightEnd = nightEnd
        prefs.speakAtNight = swSpeakNight.isChecked
        prefs.quietAtNight = swQuietNight.isChecked
        prefs.nightVolume = nightVolume
        prefs.devMode = swDev.isChecked
        prefs.devIaProvedor = devProvedor
        prefs.devIaEndereco = devEndereco.text.toString()
        prefs.devIaModelo = devModelo.text.toString()
        devChave.text.toString().trim().let { if (it == "-") prefs.devIaChave = "" else if (it.isNotEmpty()) prefs.devIaChave = it }
        prefs.goodNightSleep = swGoodNight.isChecked
        prefs.hibernateWake = swHibWake.isChecked
        prefs.hibernateWakeHour = hibHour
        prefs.hibernateWakeMinute = hibMinute
        packageManager.setComponentEnabledSetting(homeAlias,
            if (swHome.isChecked) PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.DONT_KILL_APP)
        val wasEnabled = prefs.assistantEnabled
        JarvisForegroundService.send(this, JarvisForegroundService.ACTION_RELOAD)
        if (wasEnabled != swEnabled.isChecked) {
            JarvisForegroundService.send(this,
                if (swEnabled.isChecked) JarvisForegroundService.ACTION_WAKE else JarvisForegroundService.ACTION_SLEEP)
        }
        JLog.i("Configurações salvas")
        Toast.makeText(this, "Configurações salvas", Toast.LENGTH_SHORT).show()
    }

    /** Issues ditadas no modo desenvolvedor: abrir no GitHub (formulário preenchido), compartilhar ou apagar. */
    private fun mostrarIssues() {
        val lista = DM.decodeIssues(prefs.devIssues)
        if (lista.isEmpty()) {
            AlertDialog.Builder(this).setMessage("Nenhuma issue ainda. No modo desenvolvedor, diga “Hey Tony, anota uma issue: …”.")
                .setPositiveButton("OK", null).show()
            return
        }
        AlertDialog.Builder(this).setTitle("Issues ditadas")
            .setItems(lista.map { it.titulo }.toTypedArray()) { _, i ->
                val issue = lista[i]
                AlertDialog.Builder(this).setTitle(issue.titulo).setMessage(issue.corpo)
                    .setPositiveButton("Abrir no GitHub") { _, _ ->
                        val repo = prefs.updateRepo.ifBlank { Prefs.DEFAULT_REPO }
                        try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(DM.urlIssue(repo, issue)))) }
                        catch (e: Exception) { Toast.makeText(this, "Não achei um navegador neste celular. Use Compartilhar.", Toast.LENGTH_LONG).show() }
                    }
                    .setNeutralButton("Compartilhar") { _, _ ->
                        val send = Intent(Intent.ACTION_SEND).setType("text/plain")
                            .putExtra(Intent.EXTRA_SUBJECT, issue.titulo).putExtra(Intent.EXTRA_TEXT, issue.titulo + "\n\n" + issue.corpo)
                        try { startActivity(Intent.createChooser(send, "Compartilhar a issue")) } catch (e: Exception) { JLog.w("Compartilhar", e) }
                    }
                    .setNegativeButton("Apagar") { _, _ ->
                        prefs.devIssues = DM.encodeIssues(DM.decodeIssues(prefs.devIssues).filterIndexed { k, _ -> k != i })
                        Toast.makeText(this, "Issue apagada", Toast.LENGTH_SHORT).show()
                    }
                    .show()
            }.show()
    }

    private fun testConnection() {
        save()
        if (prefs.perfil == io.github.duduferaso.halocalassistant.commands.Perfil.IA) {
            // no perfil IA a sessão é a da ponte: este teste diria "Home Assistant respondendo" sem ter testado o HA
            connResult.text = "O perfil IA não usa o Home Assistant. Para testar a ponte: Sistema → Modo desenvolvedor → Testar a conexão."
            return
        }
        connResult.text = "Testando…"
        Thread {
            val r = try { Backends.create(prefs).health() } catch (t: Throwable) {
                JLog.w("Teste de conexão falhou", t); ConnectionState.DISCONNECTED
            }
            StateBus.setConnection(r)
            val msg = when (r) {
                ConnectionState.CONNECTED -> "✓ Home Assistant respondendo e token aceito"
                ConnectionState.HA_DOWN -> if (prefs.directMode) "O endereço respondeu, mas não parece ser o Home Assistant"
                    else "Orquestrador OK, mas ele não alcança o Home Assistant (confira HA_URL e HA_TOKEN)"
                ConnectionState.UNAUTHORIZED -> "Recusado pelo Home Assistant"
                ConnectionState.NOT_CONFIGURED -> "Preencha o endereço e o token"
                else -> "Sem resposta de " + prefs.serverUrl + ". Confira o IP e se o celular está no mesmo Wi-Fi"
            }
            val detail = if (prefs.directMode) HaDirectBackend.lastDetail else ""
            handler.post { connResult.text = if (detail.isNotEmpty()) msg + "\n" + detail else msg }
        }.start()
    }

    private fun openBatterySettings() {
        val pm = getSystemService(PowerManager::class.java)
        try {
            if (!pm.isIgnoringBatteryOptimizations(packageName)) {
                startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName")))
                return
            }
        } catch (e: Exception) {
            JLog.w("Diálogo de bateria indisponível", e)
        }
        startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
    }

    private var exportWithToken = false

    private fun startExportPacote(withToken: Boolean) {
        exportWithToken = withToken
        val i = Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
            .setType("application/json").putExtra(Intent.EXTRA_TITLE, io.github.duduferaso.halocalassistant.settings.Backup.pacoteFileName())
        try { startActivityForResult(i, REQ_EXPORT_PACOTE) } catch (e: Exception) {
            Toast.makeText(this, "Não achei um app de arquivos", Toast.LENGTH_LONG).show()
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        val uri = data?.data
        if (resultCode != RESULT_OK || uri == null) return
        when (requestCode) {
            REQ_EXPORT_PACOTE -> Thread {
                val msg = try {
                    val text = io.github.duduferaso.halocalassistant.settings.Backup.exportPacote(this, exportWithToken)
                    contentResolver.openOutputStream(uri, "wt")!!.use { it.write(text.toByteArray(Charsets.UTF_8)) }
                    "Pacote salvo. Guarde o arquivo" + if (exportWithToken) " em lugar seguro (tem o token)." else "."
                } catch (e: Throwable) {
                    JLog.w("Falha ao exportar o pacote", e); "Não consegui salvar: " + (e.message ?: e.javaClass.simpleName)
                }
                handler.post { Toast.makeText(this, msg, Toast.LENGTH_LONG).show() }
            }.start()
            REQ_IMPORT -> AlertDialog.Builder(this).setTitle("Importar pacote")
                .setMessage("Isso substitui a voz, a planta, as funções e os ajustes deste celular pelos do arquivo. Continuar?")
                .setPositiveButton("Importar") { _, _ ->
                    Thread {
                        val result = try {
                            val text = contentResolver.openInputStream(uri)!!.use { it.readBytes().toString(Charsets.UTF_8) }
                            val s = io.github.duduferaso.halocalassistant.settings.Backup.importPacote(this, text)
                            "Pacote de ${s.origem.trim()} importado: ${s.ajustes} ajustes" +
                                (if (s.voz) ", voz" else ", sem voz (treine em Voz)") +
                                (if (s.planta) ", planta" else ", sem planta") +
                                (if (s.token) ", com o token." else ". Confira o token em Conexão.")
                        } catch (e: Throwable) {
                            JLog.w("Falha ao importar", e)
                            handler.post {
                                Toast.makeText(this, "Não consegui importar: " + (e.message ?: e.javaClass.simpleName), Toast.LENGTH_LONG).show()
                            }
                            null
                        }
                        if (result != null) handler.post {
                            JarvisForegroundService.send(this, JarvisForegroundService.ACTION_RELOAD)
                            AlertDialog.Builder(this).setTitle("Pronto").setMessage(result)
                                .setPositiveButton("OK") { _, _ -> recreate() }.setCancelable(false).show()
                        }
                    }.start()
                }
                .setNegativeButton("Cancelar", null).show()
        }
    }

    private fun showCommands() {
        val text = io.github.duduferaso.halocalassistant.domain.CommandHistory.dump().ifEmpty { "(nenhum comando desde que o app abriu)" }
        val tv = TextView(this).apply {
            this.text = text
            setTextColor(Color.WHITE)
            textSize = 13f
            setPadding(dp(16), dp(12), dp(16), dp(12))
            setTextIsSelectable(true)
        }
        val sv = ScrollView(this)
        sv.addView(tv)
        AlertDialog.Builder(this)
            .setTitle("Últimos comandos")
            .setView(sv)
            .setPositiveButton("Fechar", null)
            .setNeutralButton("Copiar") { _, _ ->
                getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("jarvis-comandos", text))
                Toast.makeText(this, "Comandos copiados", Toast.LENGTH_SHORT).show()
            }
            .show()
    }

    private fun showLogs() {
        val text = JLog.dump().ifEmpty { "(sem eventos ainda)" }
        val tv = TextView(this).apply {
            this.text = text
            setTextColor(Color.WHITE)
            textSize = 11f
            typeface = Typeface.MONOSPACE
            setPadding(dp(16), dp(12), dp(16), dp(12))
            setTextIsSelectable(true)
        }
        val sv = ScrollView(this)
        sv.addView(tv)
        AlertDialog.Builder(this)
            .setTitle("Logs técnicos")
            .setView(sv)
            .setPositiveButton("Fechar", null)
            .setNeutralButton("Copiar") { _, _ ->
                getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("jarvis-logs", text))
                Toast.makeText(this, "Logs copiados", Toast.LENGTH_SHORT).show()
            }
            .show()
        sv.post { sv.fullScroll(View.FOCUS_DOWN) }
    }

    private val diagLoop = object : Runnable {
        override fun run() {
            diag.text = "Serviço: " + (if (StateBus.serviceRunning) "rodando" else "parado") +
                "\nEstado: " + StateBus.state.label +
                "\nConexão: " + StateBus.connection.label +
                "\nWake word: " + StateBus.wakeWordStatus +
                "\nÚltima ativação: " + StateBus.lastWakeWord +
                (if (StateBus.lastScore.isNaN()) "" else "\nÚltima fala: distância " +
                    String.format(Locale.US, "%.3f", StateBus.lastScore) +
                    (if (StateBus.lastScore <= personalThreshold) " (acionaria)" else " (não acionaria)"))
            micBar.progress = (StateBus.micLevel * 100).toInt()
            handler.postDelayed(this, 150)
        }
    }

    override fun onResume() {
        super.onResume()
        handler.post(diagLoop)
    }

    override fun onPause() {
        handler.removeCallbacks(diagLoop)
        super.onPause()
    }

    override fun onDestroy() {
        player?.release()
        super.onDestroy()
    }
}
