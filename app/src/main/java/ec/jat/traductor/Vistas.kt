package ec.jat.traductor

import android.content.Context
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.content.res.ColorStateList
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

/** Piezas de la pantalla. Los controles se miden en dp para que no se desarmen si el celular ya tiene la letra agrandada. */
class Vistas(private val ctx: Context) {
    val noche = ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
    private val dp = ctx.resources.displayMetrics.density
    val fondo = if (noche) 0xFF0F1418.toInt() else 0xFFEEF1F4.toInt()
    val panel = if (noche) 0xFF182028.toInt() else BLANCO
    val tinta = if (noche) 0xFFF2F5F7.toInt() else 0xFF15202B.toInt()
    val suave = if (noche) 0xFFB4C0CA.toInt() else 0xFF465461.toInt()
    val gris = if (noche) 0xFF2F3C48.toInt() else 0xFFD5DBE1.toInt()

    fun d(n: Int) = (n * dp).toInt()
    fun caja(color: Int, r: Int = 18) = GradientDrawable().apply { setColor(color); cornerRadius = r * dp }
    fun columna() = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
    fun fila() = LinearLayout(ctx).apply { gravity = Gravity.CENTER_VERTICAL }
    fun texto(t: String, tam: Float, color: Int = tinta, negrita: Boolean = false) = TextView(ctx).apply {
        text = t; setTextColor(color); setTextSize(TypedValue.COMPLEX_UNIT_DIP, tam)
        if (negrita) typeface = Typeface.DEFAULT_BOLD
    }
    fun boton(t: String, tam: Float, color: Int, letra: Int = BLANCO, al: () -> Unit) = Button(ctx).apply {
        text = t; isAllCaps = false; setTextColor(letra); typeface = Typeface.DEFAULT_BOLD
        setTextSize(TypedValue.COMPLEX_UNIT_DIP, tam); stateListAnimator = null; minWidth = 0; minimumWidth = 0
        setPadding(d(8), d(6), d(8), d(6)); pintar(this, color)
        setOnClickListener { al() }
    }
    fun pintar(b: View, color: Int) { b.background = RippleDrawable(ColorStateList.valueOf(0x40808080), caja(color, 16), null) }
    fun medidas(ancho: Int, alto: Int, peso: Float = 0f, margen: Int = 0) =
        LinearLayout.LayoutParams(ancho, alto, peso).apply { setMargins(d(margen), d(margen), d(margen), d(margen)) }

    fun firma(): View {
        val olas = object : View(ctx) {
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 3 * dp; strokeCap = Paint.Cap.ROUND; color = JAN }
            val r = Path()
            override fun onDraw(c: Canvas) = listOf(10f to 255, 20f to 128).forEach { (y, a) ->
                r.rewind(); r.moveTo(3 * dp, y * dp); repeat(4) { r.rQuadTo(5 * dp, (if (it % 2 == 0) -7 else 7) * dp, 10 * dp, 0f) }; p.alpha = a; c.drawPath(r, p)
            }
        }
        val nombre = fila().apply { addView(texto("Jan", 22f, JAN, true)); addView(texto("Oceans", 22f, 0xFF1A1A2E.toInt(), true)) }
        return fila().apply {
            background = caja(BLANCO, 14); elevation = dp; setPadding(d(16), d(12), d(16), d(12))
            addView(olas, medidas(d(46), d(28)).apply { rightMargin = d(12) })
            addView(columna().apply { addView(nombre); addView(texto("JAT – Jorge Andrés Toledo\nCuenca, Ecuador · Diciembre 2026", 15f, 0xFF4A5160.toInt())) })
        }
    }

    companion object {
        const val BLANCO = -1
        const val JAN = 0xFF2EAF6B.toInt()
        const val LLENO = LinearLayout.LayoutParams.MATCH_PARENT
        const val JUSTO = LinearLayout.LayoutParams.WRAP_CONTENT
    }
}
