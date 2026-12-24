package ec.jat.traductor

import ec.jat.traductor.MainActivity.Companion.VERDE
import ec.jat.traductor.Vistas.Companion.BLANCO

/** Frases seguras: un toque, y la otra persona la ve gigante y la oye. No necesita internet ni modelos. */
class PantallaFrases(private val a: MainActivity) {
    fun abrir(): Unit = a.abrir("🆘 Frases seguras") {
        val v = a.v
        addView(v.texto("Ya están revisadas. Salen en ${a.otroIdioma.enEspanol}.", 20f, v.suave))
        a.run {
            Frases.GRUPOS.forEach { (id, nombre) -> grande(nombre, VERDE, BLANCO) { grupo(id, nombre) }.minHeight = v.d(92) }
            grande("⬅ Volver") { cerrar() }
        }
    }

    private fun grupo(id: String, nombre: String): Unit = a.abrir(nombre) {
        a.run {
            Frases.de(a).de(id).forEach { f -> grande(f.en(ES)) { decir(f) { grupo(id, nombre) } } }
            grande("⬅ Volver", VERDE, BLANCO) { this@PantallaFrases.abrir() }
        }
    }

    private fun decir(f: Frases.Fila, volver: () -> Unit) {
        val frase = Frase(true, f.en(ES), f.en(a.otroIdioma), System.currentTimeMillis(), a.otroIdioma.codigo)
        a.datos.agregar(frase); a.pintar()
        a.enGrande(frase, paraMi = false, botones = ES, volver = volver)
        if (a.datos.ajustes.voz) a.leer(listOf(frase.traducido), a.otroIdioma)
    }
}
