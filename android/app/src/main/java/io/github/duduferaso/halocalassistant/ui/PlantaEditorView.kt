package io.github.duduferaso.halocalassistant.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Typeface
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.view.ViewConfiguration
import io.github.duduferaso.halocalassistant.home.Planta
import io.github.duduferaso.halocalassistant.home.PlantaEditor
import java.util.Locale
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * Desenho da planta visto de cima, para editar: grade de 0,5 m, cômodos coloridos pelo tipo,
 * paredes calculadas, portas e pontos de luz. Um dedo mexe no que está sob ele (cômodo, canto,
 * luz ou porta, conforme o modo); dois dedos dão zoom e arrastam a vista.
 * Toda a regra fica no PlantaEditor (puro); aqui só desenho e toque.
 */
class PlantaEditorView(context: Context, private val ed: PlantaEditor) : View(context) {

    enum class Modo { COMODOS, PORTAS, LUZES }

    var modo = Modo.COMODOS
        set(v) { field = v; invalidate() }
    var selecionado: String? = null
        private set
    var parteSel = 0
        private set
    /** Algo mudou no rascunho (para atualizar os botões). */
    var onMudou: (() -> Unit)? = null
    /** O cômodo escolhido mudou. */
    var onSelecao: (() -> Unit)? = null
    var onAviso: ((String) -> Unit)? = null

    private val dens = resources.displayMetrics.density
    private fun dp(v: Float) = v * dens

    private var escala = dp(40f)          // pixels por metro
    private var ox = 0f
    private var oy = 0f
    private var enquadrou = false

    private fun mx(sx: Float) = ((sx - ox) / escala).toDouble()
    private fun my(sy: Float) = ((sy - oy) / escala).toDouble()
    private fun sx(x: Double) = (ox + x * escala).toFloat()
    private fun sy(y: Double) = (oy + y * escala).toFloat()

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val dashed = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = dp(2f); pathEffect = DashPathEffect(floatArrayOf(dp(6f), dp(5f)), 0f)
    }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE; textAlign = Paint.Align.CENTER; typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }
    private val cyan = Color.rgb(34, 229, 255)
    private val amarelo = Color.rgb(255, 214, 92)

    private fun corDoTipo(tipo: String): Int = when (tipo) {
        "sala" -> Color.rgb(64, 132, 214)
        "cozinha" -> Color.rgb(222, 140, 60)
        "quarto" -> Color.rgb(132, 96, 210)
        "banheiro" -> Color.rgb(52, 178, 170)
        "varanda" -> Color.rgb(96, 176, 84)
        "escritorio" -> Color.rgb(190, 90, 140)
        "garagem" -> Color.rgb(120, 128, 136)
        "corredor" -> Color.rgb(90, 104, 116)
        "lavanderia" -> Color.rgb(70, 150, 200)
        else -> Color.rgb(150, 140, 110)
    }

    fun selecionar(id: String?, parte: Int = 0) {
        selecionado = id
        parteSel = parte
        onSelecao?.invoke()
        invalidate()
    }

    /** Ajusta zoom e posição para a casa inteira caber, com 1 m de folga. */
    fun enquadrar() {
        if (width == 0 || height == 0) return
        val lim = ed.limites() ?: doubleArrayOf(0.0, 0.0, 8.0, 6.0)
        val w = (lim[2] - lim[0] + 2).toFloat()
        val h = (lim[3] - lim[1] + 2).toFloat()
        escala = min(width / w, height / h).coerceIn(dp(12f), dp(160f))
        ox = width / 2f - ((lim[0] + lim[2]) / 2).toFloat() * escala
        oy = height / 2f - ((lim[1] + lim[3]) / 2).toFloat() * escala
        enquadrou = true
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        if (!enquadrou || ow == 0) enquadrar()
    }

    // ------------------------------------------------------------------ toque

    private enum class Arrasto { NADA, VISTA, MOVER, CANTO, LUZ }

    private var arrasto = Arrasto.NADA
    private var downX = 0f
    private var downY = 0f
    private var lastX = 0f
    private var lastY = 0f
    private var andou = false
    private var mudouNoGesto = false
    private var inicioMX = 0.0
    private var inicioMY = 0.0
    private var aplicadoX = 0.0
    private var aplicadoY = 0.0
    private var cantoSel = 0
    private var luzSel: Pair<String, Int>? = null
    private var doisDedos = false
    private val slop = ViewConfiguration.get(context).scaledTouchSlop

    private val zoom = ScaleGestureDetector(context, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScale(d: ScaleGestureDetector): Boolean {
            val nova = (escala * d.scaleFactor).coerceIn(dp(12f), dp(200f))
            val f = nova / escala
            ox = d.focusX - (d.focusX - ox) * f
            oy = d.focusY - (d.focusY - oy) * f
            escala = nova
            invalidate()
            return true
        }
    })

    private fun tol() = (dp(22f) / escala).toDouble()

    private fun fimDoGesto() {
        if (arrasto == Arrasto.MOVER || arrasto == Arrasto.CANTO || arrasto == Arrasto.LUZ) {
            if (!mudouNoGesto) ed.gestoSemEfeito()
            onMudou?.invoke()
        }
        arrasto = Arrasto.NADA
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        zoom.onTouchEvent(e)
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = e.x; downY = e.y; lastX = e.x; lastY = e.y
                andou = false; mudouNoGesto = false; doisDedos = false
                val x = mx(e.x); val y = my(e.y)
                arrasto = Arrasto.VISTA
                when (modo) {
                    Modo.COMODOS -> {
                        val canto = selecionado?.let { ed.cantoEm(it, x, y, tol()) }
                        val c = ed.comodoEm(x, y)
                        if (canto != null) {
                            parteSel = canto.first; cantoSel = canto.second
                            ed.inicioGesto(); arrasto = Arrasto.CANTO
                        } else if (c != null) {
                            if (c.id != selecionado || ed.parteEm(c, x, y) != parteSel) selecionar(c.id, max(0, ed.parteEm(c, x, y)))
                            inicioMX = x; inicioMY = y; aplicadoX = 0.0; aplicadoY = 0.0
                            ed.inicioGesto(); arrasto = Arrasto.MOVER
                        }
                    }
                    Modo.LUZES -> {
                        luzSel = ed.luzEm(x, y, tol())
                        if (luzSel != null) { ed.inicioGesto(); arrasto = Arrasto.LUZ }
                    }
                    Modo.PORTAS -> {}
                }
                invalidate()
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                // segundo dedo: vira zoom/vista; o que o primeiro dedo começou termina aqui
                fimDoGesto()
                doisDedos = true
                arrasto = Arrasto.VISTA
                lastX = media(e, true); lastY = media(e, false)
            }
            MotionEvent.ACTION_POINTER_UP -> {
                lastX = media(e, true, e.actionIndex); lastY = media(e, false, e.actionIndex)
            }
            MotionEvent.ACTION_MOVE -> {
                if (!andou && hypot(e.x - downX, e.y - downY) > slop) andou = true
                if (e.pointerCount >= 2 || (arrasto == Arrasto.VISTA && andou)) {
                    val cx = if (e.pointerCount >= 2) media(e, true) else e.x
                    val cy = if (e.pointerCount >= 2) media(e, false) else e.y
                    ox += cx - lastX; oy += cy - lastY
                    lastX = cx; lastY = cy
                    invalidate()
                    return true
                }
                if (!andou) return true
                val x = mx(e.x); val y = my(e.y)
                val sel = selecionado
                var mexeu = false
                when (arrasto) {
                    Arrasto.MOVER -> if (sel != null) {
                        // eixo por eixo: deixa o cômodo deslizar encostado numa parede
                        val qx = PlantaEditor.snap(x - inicioMX) - aplicadoX
                        if (qx != 0.0 && ed.mover(sel, qx, 0.0)) { aplicadoX += qx; mexeu = true }
                        val qy = PlantaEditor.snap(y - inicioMY) - aplicadoY
                        if (qy != 0.0 && ed.mover(sel, 0.0, qy)) { aplicadoY += qy; mexeu = true }
                    }
                    Arrasto.CANTO -> if (sel != null) mexeu = ed.redimensionar(sel, parteSel, cantoSel, x, y)
                    Arrasto.LUZ -> luzSel?.let { mexeu = ed.moverLuz(it.first, it.second, x, y) }
                    else -> {}
                }
                if (mexeu) { mudouNoGesto = true; invalidate() }
                lastX = e.x; lastY = e.y
            }
            MotionEvent.ACTION_UP -> {
                if (!andou && !doisDedos) toque(mx(e.x), my(e.y))
                fimDoGesto()
                invalidate()
            }
            MotionEvent.ACTION_CANCEL -> { fimDoGesto(); invalidate() }
        }
        return true
    }

    private fun media(e: MotionEvent, x: Boolean, sem: Int = -1): Float {
        var s = 0f; var n = 0
        for (i in 0 until e.pointerCount) if (i != sem) { s += if (x) e.getX(i) else e.getY(i); n++ }
        return if (n == 0) 0f else s / n
    }

    /** Toque sem arrastar. */
    private fun toque(x: Double, y: Double) {
        when (modo) {
            Modo.COMODOS -> if (ed.comodoEm(x, y) == null && selecionado != null) selecionar(null)
            Modo.PORTAS -> when (ed.alternarPorta(x, y, tol())) {
                PlantaEditor.Porta.CRIADA -> onMudou?.invoke()
                PlantaEditor.Porta.REMOVIDA -> onMudou?.invoke()
                PlantaEditor.Porta.NENHUMA -> onAviso?.invoke("Toque bem em cima de uma parede para abrir uma porta.")
            }
            Modo.LUZES -> {}
        }
    }

    // ------------------------------------------------------------------ desenho

    override fun onDraw(c: Canvas) {
        c.drawColor(Color.rgb(6, 8, 10))
        grade(c)

        // pisos
        for (cm in ed.comodos) {
            val sel = cm.id == selecionado
            fill.color = corDoTipo(cm.tipo)
            fill.alpha = if (sel) 150 else 85
            for (r in cm.partes) c.drawRect(sx(r[0]), sy(r[1]), sx(r[2]), sy(r[3]), fill)
        }
        // partes do cômodo escolhido (o contorno mostra onde fica cada bloco de um cômodo em L)
        selecionado?.let { id ->
            ed.comodo(id)?.let { cm ->
                for ((i, r) in cm.partes.withIndex()) {
                    line.color = if (i == parteSel) cyan else Color.argb(150, 34, 229, 255)
                    line.strokeWidth = dp(if (i == parteSel) 2f else 1f)
                    c.drawRect(sx(r[0]), sy(r[1]), sx(r[2]), sy(r[3]), line)
                }
            }
        }
        // ambientes integrados: tracejado onde a parede foi tirada
        dashed.color = Color.argb(140, 220, 235, 240)
        for ((a, b) in ed.integrados) {
            val ca = ed.comodo(a) ?: continue
            val cb = ed.comodo(b) ?: continue
            for (ra in ca.partes) for (rb in cb.partes) for (s in Planta.bordaComum(ra, rb)) seg(c, s.arr(), dashed)
        }
        // paredes
        line.color = Color.rgb(226, 240, 244)
        line.strokeWidth = dp(4f)
        for (w in ed.paredes()) seg(c, w, line)
        // portas: vão na parede, com o arco de abrir
        line.color = cyan
        line.strokeWidth = dp(if (modo == Modo.PORTAS) 3f else 1.5f)
        for (p in ed.portas) porta(c, p)

        // luzes
        for (cm in ed.comodos) for (l in cm.luzes) {
            val r = dp(if (modo == Modo.LUZES) 9f else 5f)
            fill.color = amarelo
            fill.alpha = if (modo == Modo.LUZES) 255 else 200
            c.drawCircle(sx(l[0]), sy(l[1]), r, fill)
            if (modo == Modo.LUZES) {
                line.color = Color.argb(120, 255, 214, 92); line.strokeWidth = dp(2f)
                c.drawCircle(sx(l[0]), sy(l[1]), r + dp(6f), line)
            }
        }

        // nomes e medidas
        text.textSize = min(dp(14f), max(dp(10f), escala * 0.32f))
        for (cm in ed.comodos) {
            val r = cm.partes.getOrNull(cm.maiorParte()) ?: continue
            val cx = cm.rotulo?.get(0) ?: (r[0] + r[2]) / 2
            val cy = cm.rotulo?.get(1) ?: (r[1] + r[3]) / 2
            text.color = Color.WHITE
            text.alpha = if (cm.mostrarNome) 235 else 130
            c.drawText(cm.nome, sx(cx), sy(cy) - dp(8f), text)
            if (cm.id == selecionado) {
                val p = cm.partes.getOrNull(parteSel) ?: r
                text.color = cyan
                c.drawText(medida(p[2] - p[0]) + " × " + medida(p[3] - p[1]) + " m", sx(cx), sy(cy) + text.textSize + dp(2f) - dp(8f), text)
            }
        }

        // alças nos cantos do cômodo escolhido
        if (modo == Modo.COMODOS) selecionado?.let { id ->
            ed.comodo(id)?.let { cm ->
                for ((i, r) in cm.partes.withIndex()) {
                    val rad = dp(if (i == parteSel) 8f else 5.5f)
                    for ((x, y) in listOf(r[0] to r[1], r[2] to r[1], r[2] to r[3], r[0] to r[3])) {
                        fill.color = cyan; fill.alpha = if (i == parteSel) 255 else 170
                        c.drawCircle(sx(x), sy(y), rad, fill)
                        line.color = Color.rgb(6, 8, 10); line.strokeWidth = dp(1.5f)
                        c.drawCircle(sx(x), sy(y), rad, line)
                    }
                }
            }
        }

        if (ed.comodos.isEmpty()) {
            text.color = Color.argb(190, 220, 235, 240); text.textSize = dp(15f)
            c.drawText("Toque em “+ Cômodo” para começar", width / 2f, height / 2f, text)
        }
        regua(c)
    }

    private fun medida(v: Double) = String.format(Locale("pt", "BR"), "%.1f", v)

    private fun seg(c: Canvas, w: DoubleArray, p: Paint) = c.drawLine(sx(w[0]), sy(w[1]), sx(w[2]), sy(w[3]), p)

    private fun porta(c: Canvas, p: DoubleArray) {
        val x1 = sx(p[0]); val y1 = sy(p[1]); val x2 = sx(p[2]); val y2 = sy(p[3])
        val len = hypot(x2 - x1, y2 - y1)
        c.drawLine(x1, y1, x2, y2, line)
        // folha da porta aberta a 90°, num quarto de círculo
        val horizontal = Math.abs(y2 - y1) < 1f
        val rect = android.graphics.RectF(x1 - len, y1 - len, x1 + len, y1 + len)
        val folha = Paint(line).apply { alpha = 110; strokeWidth = dp(1.2f) }
        if (horizontal) { c.drawLine(x1, y1, x1, y1 + len, folha); c.drawArc(rect, 0f, 90f, false, folha) }
        else { c.drawLine(x1, y1, x1 + len, y1, folha); c.drawArc(rect, 0f, 90f, false, folha) }
    }

    private fun grade(c: Canvas) {
        val x0 = floor(mx(0f) / PlantaEditor.GRADE) * PlantaEditor.GRADE
        val y0 = floor(my(0f) / PlantaEditor.GRADE) * PlantaEditor.GRADE
        val passoPx = PlantaEditor.GRADE * escala
        val fina = passoPx >= dp(7f)
        var x = x0
        while (sx(x) <= width) {
            val inteira = Math.abs(x - Math.round(x)) < 0.01
            if (inteira || fina) {
                line.color = Color.argb(if (inteira) 38 else 16, 160, 220, 235); line.strokeWidth = dp(1f)
                c.drawLine(sx(x), 0f, sx(x), height.toFloat(), line)
            }
            x += PlantaEditor.GRADE
        }
        var y = y0
        while (sy(y) <= height) {
            val inteira = Math.abs(y - Math.round(y)) < 0.01
            if (inteira || fina) {
                line.color = Color.argb(if (inteira) 38 else 16, 160, 220, 235); line.strokeWidth = dp(1f)
                c.drawLine(0f, sy(y), width.toFloat(), sy(y), line)
            }
            y += PlantaEditor.GRADE
        }
    }

    /** Régua de 1 m no canto, para ter noção do tamanho. */
    private fun regua(c: Canvas) {
        val x = dp(16f); val y = height - dp(16f)
        line.color = Color.argb(200, 220, 235, 240); line.strokeWidth = dp(2f)
        c.drawLine(x, y, x + escala, y, line)
        c.drawLine(x, y - dp(4f), x, y + dp(4f), line)
        c.drawLine(x + escala, y - dp(4f), x + escala, y + dp(4f), line)
        text.color = Color.argb(200, 220, 235, 240); text.textSize = dp(11f)
        c.drawText("1 m", x + escala / 2, y - dp(7f), text)
    }
}
