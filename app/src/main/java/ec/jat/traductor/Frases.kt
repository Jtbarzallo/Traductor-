package ec.jat.traductor

import android.content.Context
import java.text.Normalizer

/** Frases escritas y revisadas a mano en todos los idiomas (assets/frases.tsv). No dependen de la traducción automática. */
class Frases(tabla: String) {
    class Fila(val grupo: String, private val textos: Map<String, String>) {
        fun en(i: Idioma) = textos.getValue(i.codigo)
        fun tiene(i: Idioma, llano: String) = llano(en(i)) == llano
    }

    val filas: List<Fila>
    init {
        val lineas = tabla.lines().filter { it.isNotBlank() }.map { it.split('\t') }
        val idiomas = lineas.first().drop(1)
        filas = lineas.drop(1).map { Fila(it[0], idiomas.zip(it.drop(1)).toMap()) }
    }

    fun de(grupo: String) = filas.filter { it.grupo == grupo }

    /** Si alguien dice o escribe una de estas frases, se usa la revisada en vez de la automática. */
    fun buscar(texto: String, de: Idioma, a: Idioma): String? = llano(texto).let { t -> filas.firstOrNull { it.tiene(de, t) }?.en(a) }

    companion object {
        val GRUPOS = listOf("medico" to "🏥 Médico", "restaurante" to "🍽 Restaurante", "hotel" to "🏨 Hotel", "ayuda" to "👮 Policía y ayuda")
        private var unica: Frases? = null
        fun de(ctx: Context) = unica ?: Frases(ctx.assets.open("frases.tsv").bufferedReader().use { it.readText() }).also { unica = it }

        /** Sin tildes, signos ni mayúsculas, para comparar. */
        fun llano(t: String) = Normalizer.normalize(t.lowercase(), Normalizer.Form.NFKD).replace(Regex("\\p{Mn}+"), "").replace(Regex("[^\\p{L}\\p{N}]+"), " ").trim()
    }
}
