package ec.jat.traductor

import com.google.android.gms.tasks.Task
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions

/**
 * Traduce dentro del celular (ML Kit). Todo va en fila, de uno en uno: si dos traductores arrancan al mismo
 * tiempo, la biblioteca de Google se cae ("init_google"). Por eso hay una sola fila para toda la app.
 */
object Traduccion {
    private val traductores = HashMap<Pair<String, String>, Translator>()
    private var fila: Task<*> = Tasks.forResult(Unit)

    @Synchronized fun <T> enFila(trabajo: () -> Task<T>): Task<T> {
        val tarea = fila.continueWithTask { trabajo() }
        fila = tarea
        return tarea
    }

    fun traducir(texto: String, de: Idioma, a: Idioma): Task<String> = enFila { traductor(de, a).translate(texto) }

    /** Al cambiar de idioma suelta la memoria de los traductores que ya no se usan. */
    fun dejarSolo(a: Idioma, b: Idioma) = enFila {
        val sobran = traductores.keys.filter { (x, y) -> setOf(x, y) != setOf(a.codigo, b.codigo) }
        sobran.forEach { traductores.remove(it)?.close() }
        Tasks.forResult(Unit)
    }

    private fun traductor(de: Idioma, a: Idioma) = traductores.getOrPut(de.codigo to a.codigo) {
        Translation.getClient(TranslatorOptions.Builder().setSourceLanguage(de.codigo).setTargetLanguage(a.codigo).build())
    }
}
