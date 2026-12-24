package ec.jat.traductor

import android.app.AlertDialog
import ec.jat.traductor.MainActivity.Companion.VERDE
import ec.jat.traductor.Vistas.Companion.BLANCO
import ec.jat.traductor.Vistas.Companion.JUSTO
import ec.jat.traductor.Vistas.Companion.LLENO

/** Elegir el idioma de la otra persona. Cada idioma se baja una vez, y se puede quitar para liberar espacio. */
class PantallaIdiomas(private val a: MainActivity) {
    fun abrir(): Unit = a.abrir("🌎 ¿Qué idioma habla la otra persona?") {
        val v = a.v
        for (i in INVITADOS) {
            val listo = Modelos.completo(i); val elegido = i === a.otroIdioma
            val falta = Modelos.faltan(i).sumOf { it.mb }
            addView(v.fila().apply {
                addView(v.boton("${if (elegido) "✅ " else ""}${i.nombre}\n${i.enEspanol}${if (listo) " · guardado" else " · baja $falta MB"}", 22f, if (elegido) VERDE else v.gris, if (elegido) BLANCO else v.tinta) { elegir(i) }, v.medidas(0, v.d(82), 1f))
                if (!elegido && !Modelos.trabajando && Modelos.oye(i)) addView(v.boton("🗑", 26f, v.gris, v.tinta) { quitar(i) }.apply { contentDescription = "Quitar ${i.enEspanol}" }, v.medidas(v.d(70), v.d(82)).apply { leftMargin = v.d(8) })
            }, v.medidas(LLENO, JUSTO).apply { topMargin = v.d(10) })
        }
        a.run { grande("⬅ Volver") { cerrar() } }
    }

    private fun elegir(i: Idioma) {
        if (i === a.otroIdioma) return a.cerrar()
        a.datos.cambiar(a.datos.ajustes.copy(invitado = i.codigo))
        a.recreate()                    // la pantalla vuelve a nacer en el idioma nuevo; si falta algo, ofrece bajarlo
    }

    private fun quitar(i: Idioma) {
        if (Modelos.trabajando) return
        AlertDialog.Builder(a).setTitle("¿Quitar ${i.enEspanol}?").setMessage("Libera espacio. Tu conversación no se borra. Si lo necesitas otra vez, se baja por WiFi.")
            .setPositiveButton("Quitar") { _, _ -> Modelos.quitar(a, i) { if (!a.isDestroyed) abrir() } }.setNegativeButton("No", null).show()
    }
}
