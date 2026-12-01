package io.github.duduferaso.halocalassistant.ui

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import io.github.duduferaso.halocalassistant.domain.JLog
import io.github.duduferaso.halocalassistant.home.FloorPlan
import io.github.duduferaso.halocalassistant.home.PlantaEditor
import io.github.duduferaso.halocalassistant.home.PlantaStore
import io.github.duduferaso.halocalassistant.service.JarvisForegroundService
import io.github.duduferaso.halocalassistant.settings.Prefs

/**
 * Montar a planta da casa à mão: cômodos numa grade de 0,5 m, paredes automáticas, portas e
 * pontos de luz. Grava o mesmo planta.json que o pacote de configuração leva.
 */
class PlantaEditorActivity : Activity() {

    private lateinit var ed: PlantaEditor
    private lateinit var canvas: PlantaEditorView
    private lateinit var hint: TextView
    private lateinit var acoes: LinearLayout
    private lateinit var undo: TextView
    private val modos = LinkedHashMap<PlantaEditorView.Modo, TextView>()
    private val cyan = Color.rgb(34, 229, 255)

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        PlantaStore.ensureLoaded(this)
        ed = PlantaEditor(FloorPlan.casa)

        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Color.rgb(6, 8, 10)) }
        // cabeçalho
        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(4))
        }
        head.addView(TextView(this).apply {
            text = "‹"; setTextColor(cyan); textSize = 26f
            setPadding(0, 0, dp(12), dp(4)); contentDescription = "Voltar"
            setOnClickListener { sair() }
        })
        head.addView(TextView(this).apply {
            text = "PLANTA DA CASA"; setTextColor(cyan); textSize = 15f; letterSpacing = 0.2f; typeface = Typeface.DEFAULT_BOLD
        }, LinearLayout.LayoutParams(0, -2, 1f))
        undo = TextView(this).apply {
            text = "↶ Desfazer"; setTextColor(cyan); textSize = 14f
            setPadding(dp(10), dp(8), dp(10), dp(8))
            setOnClickListener { if (ed.desfazer()) { canvas.selecionar(canvas.selecionado?.takeIf { ed.comodo(it) != null }); atualizar() } }
        }
        head.addView(undo)
        head.addView(Button(this).apply {
            text = "Salvar"; isAllCaps = false; setTextColor(Color.BLACK); typeface = Typeface.DEFAULT_BOLD
            background = GradientDrawable().apply { cornerRadius = dp(14).toFloat(); setColor(cyan) }
            setOnClickListener { salvar() }
        }, LinearLayout.LayoutParams(-2, dp(40)).apply { leftMargin = dp(6) })
        root.addView(head)

        // modos
        val barraModos = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(dp(14), dp(8), dp(14), dp(4)) }
        for ((m, nome) in listOf(PlantaEditorView.Modo.COMODOS to "Cômodos", PlantaEditorView.Modo.PORTAS to "Portas", PlantaEditorView.Modo.LUZES to "Luzes")) {
            val chip = TextView(this).apply {
                text = nome; textSize = 14f; gravity = Gravity.CENTER
                setPadding(dp(16), dp(8), dp(16), dp(8))
                setOnClickListener { escolherModo(m) }
            }
            barraModos.addView(chip, LinearLayout.LayoutParams(-2, -2).apply { marginEnd = dp(8) })
            modos[m] = chip
        }
        barraModos.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        barraModos.addView(TextView(this).apply {
            text = "⤢ Ver tudo"; setTextColor(Color.argb(200, 200, 230, 235)); textSize = 13f
            setPadding(dp(8), dp(8), dp(4), dp(8))
            setOnClickListener { canvas.enquadrar() }
        })
        root.addView(barraModos)
        hint = TextView(this).apply {
            setTextColor(Color.argb(170, 220, 235, 240)); textSize = 12f
            setPadding(dp(18), dp(2), dp(18), dp(6))
        }
        root.addView(hint)

        canvas = PlantaEditorView(this, ed).apply {
            onMudou = { atualizar() }
            onSelecao = { atualizar() }
            onAviso = { Toast.makeText(this@PlantaEditorActivity, it, Toast.LENGTH_SHORT).show() }
        }
        root.addView(canvas, LinearLayout.LayoutParams(-1, 0, 1f))

        acoes = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(dp(12), dp(8), dp(12), dp(12)) }
        root.addView(HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(acoes) })
        setContentView(root)
        escolherModo(PlantaEditorView.Modo.COMODOS)
    }

    private fun escolherModo(m: PlantaEditorView.Modo) {
        canvas.modo = m
        for ((k, chip) in modos) {
            val on = k == m
            chip.setTextColor(if (on) Color.BLACK else cyan)
            chip.typeface = if (on) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            chip.background = GradientDrawable().apply {
                cornerRadius = dp(18).toFloat()
                if (on) setColor(cyan) else setStroke(dp(1), Color.argb(120, 34, 229, 255))
            }
        }
        hint.text = when (m) {
            PlantaEditorView.Modo.COMODOS -> "Toque num cômodo para escolher. Arraste para mover; puxe as bolinhas dos cantos para mudar o tamanho. " +
                "Dois dedos: zoom e mover a vista. As paredes aparecem sozinhas."
            PlantaEditorView.Modo.PORTAS -> "Toque numa parede para abrir uma porta; toque na porta para fechar."
            PlantaEditorView.Modo.LUZES -> "Arraste os pontos amarelos para onde ficam as luzes de cada cômodo."
        }
        atualizar()
    }

    /** Refaz os botões de baixo conforme o modo e o cômodo escolhido. */
    private fun atualizar() {
        undo.alpha = if (ed.podeDesfazer) 1f else 0.35f
        acoes.removeAllViews()
        if (canvas.modo != PlantaEditorView.Modo.COMODOS) { canvas.invalidate(); return }
        acao("+ Cômodo", true) { novoComodo() }
        val sel = canvas.selecionado?.let { ed.comodo(it) }
        if (sel != null) {
            acao("Editar") { editar(sel.id) }
            acao("Estender (L)") {
                val i = ed.estender(sel.id)
                if (i == null) toast("Não há espaço livre em volta deste cômodo.")
                else { canvas.selecionar(sel.id, i); toast("Parte nova: puxe os cantos para o tamanho certo.") }
                atualizar()
            }
            acao("Sem parede com…") { integrar(sel.id) }
            acao("Apagar") { apagar(sel.id) }
        }
        canvas.invalidate()
    }

    private fun acao(nome: String, destaque: Boolean = false, onClick: () -> Unit) {
        acoes.addView(TextView(this).apply {
            text = nome; textSize = 14f
            setTextColor(if (destaque) Color.BLACK else Color.WHITE)
            typeface = if (destaque) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            setPadding(dp(16), dp(10), dp(16), dp(10))
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                if (destaque) setColor(cyan) else { setColor(Color.rgb(13, 21, 25)); setStroke(dp(1), Color.argb(70, 34, 229, 255)) }
            }
            setOnClickListener { onClick() }
        }, LinearLayout.LayoutParams(-2, -2).apply { marginEnd = dp(8) })
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()

    // ------------------------------------------------------------------ ações

    private fun novoComodo() {
        val tipos = PlantaEditor.TIPOS
        AlertDialog.Builder(this).setTitle("Que cômodo?")
            .setItems(tipos.map { it.nome }.toTypedArray()) { _, i ->
                val t = tipos[i]
                pedirNome("Nome do cômodo", ed.nomeSugerido(t.id)) { nome ->
                    val c = ed.adicionar(t.id, nome)
                    canvas.selecionar(c.id)
                    canvas.enquadrar()
                    atualizar()
                }
            }.show()
    }

    private fun pedirNome(titulo: String, atual: String, ok: (String) -> Unit) {
        val et = EditText(this).apply {
            setText(atual); setSelection(atual.length)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        }
        val box = LinearLayout(this).apply { setPadding(dp(20), dp(8), dp(20), 0); addView(et, LinearLayout.LayoutParams(-1, -2)) }
        AlertDialog.Builder(this).setTitle(titulo).setView(box)
            .setPositiveButton("OK") { _, _ -> ok(et.text.toString().trim().ifEmpty { atual }) }
            .setNegativeButton("Cancelar", null).show()
    }

    private fun editar(id: String) {
        val c = ed.comodo(id) ?: return
        var tipo = c.tipo
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(8), dp(20), 0) }
        val nome = EditText(this).apply {
            setText(c.nome); hint = "Nome"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        }
        box.addView(nome)
        val btTipo = Button(this).apply { isAllCaps = false; text = "Tipo: " + PlantaEditor.tipo(tipo).nome }
        btTipo.setOnClickListener {
            AlertDialog.Builder(this).setItems(PlantaEditor.TIPOS.map { it.nome }.toTypedArray()) { _, i ->
                tipo = PlantaEditor.TIPOS[i].id
                btTipo.text = "Tipo: " + PlantaEditor.TIPOS[i].nome
            }.show()
        }
        box.addView(btTipo)
        val mostrar = CheckBox(this).apply { text = "Mostrar o nome na planta"; isChecked = c.mostrarNome }
        box.addView(mostrar)
        box.addView(TextView(this).apply {
            text = "A voz entende o cômodo pelo nome (“luz da ${c.nome.lowercase()}”). As luzes de cada cômodo se escolhem " +
                "tocando e segurando nele, na tela inicial."
            textSize = 12f; setPadding(0, dp(8), 0, 0)
        })
        AlertDialog.Builder(this).setTitle("Editar cômodo").setView(box)
            .setPositiveButton("OK") { _, _ ->
                if (!ed.editar(id, nome.text.toString(), tipo, mostrar.isChecked)) toast("O nome não pode ficar vazio.")
                atualizar()
            }
            .setNegativeButton("Cancelar", null).show()
    }

    private fun integrar(id: String) {
        val viz = ed.vizinhos(id)
        if (viz.isEmpty()) { toast("Este cômodo não encosta em nenhum outro."); return }
        val marcados = BooleanArray(viz.size) { ed.integrado(id, viz[it].id) }
        AlertDialog.Builder(this).setTitle("Sem parede entre ${ed.comodo(id)?.nome} e…")
            .setMultiChoiceItems(viz.map { it.nome }.toTypedArray(), marcados) { _, i, _ ->
                ed.alternarIntegrado(id, viz[i].id)
                canvas.invalidate()
            }
            .setPositiveButton("OK") { _, _ -> atualizar() }
            .setOnDismissListener { atualizar() }
            .show()
    }

    private fun apagar(id: String) {
        val c = ed.comodo(id) ?: return
        if (c.partes.size > 1) {
            AlertDialog.Builder(this).setTitle("Apagar")
                .setItems(arrayOf("Só a parte marcada", "O cômodo ${c.nome} inteiro")) { _, i ->
                    if (i == 0) { ed.removerParte(id, canvas.parteSel); canvas.selecionar(id, 0) }
                    else { ed.remover(id); canvas.selecionar(null) }
                    atualizar()
                }.show()
        } else {
            AlertDialog.Builder(this).setMessage("Apagar ${c.nome}?")
                .setPositiveButton("Apagar") { _, _ -> ed.remover(id); canvas.selecionar(null); atualizar() }
                .setNegativeButton("Cancelar", null).show()
        }
    }

    // ------------------------------------------------------------------ salvar e sair

    private fun salvar() {
        val problemas = ed.problemas()
        if (problemas.isNotEmpty()) {
            AlertDialog.Builder(this).setTitle("Ainda não dá para salvar")
                .setMessage(problemas.joinToString("\n") { "• $it" }).setPositiveButton("OK", null).show()
            return
        }
        val casa = ed.casa()
        if (casa == null) {
            AlertDialog.Builder(this).setMessage("A planta está vazia. Salvar assim deixa a tela inicial só com o personagem.")
                .setPositiveButton("Salvar vazia") { _, _ -> PlantaStore.clear(this); terminar("Planta apagada") }
                .setNegativeButton("Cancelar", null).show()
            return
        }
        try {
            PlantaStore.save(this, casa)
            val prefs = Prefs(this)
            // luzes escolhidas de cômodos que não existem mais saem junto
            val ids = casa.andares.first().comodos.map { it.id }.toSet()
            prefs.floorMap = FloorPlan.encode(FloorPlan.decode(prefs.floorMap).filterKeys { it in ids })
            prefs.showFloorPlan = true
            JLog.i("Planta salva pelo editor: ${ids.size} cômodos")
            terminar("Planta salva")
        } catch (t: Throwable) {
            JLog.e("Não salvei a planta", t)
            toast("Não consegui salvar: " + (t.message ?: t.javaClass.simpleName))
        }
    }

    private fun terminar(msg: String) {
        JarvisForegroundService.send(this, JarvisForegroundService.ACTION_RELOAD)
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
        finish()
    }

    private fun sair() {
        if (!ed.mudou) { finish(); return }
        AlertDialog.Builder(this).setMessage("Sair sem salvar a planta?")
            .setPositiveButton("Sair") { _, _ -> finish() }
            .setNegativeButton("Continuar editando", null).show()
    }

    @Deprecated("Activity sem AndroidX: o voltar do sistema passa por aqui")
    override fun onBackPressed() = sair()
}
