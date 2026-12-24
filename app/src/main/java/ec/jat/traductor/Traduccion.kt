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
    private val traductores = HashMap<String, Translator>()
    private var fila: Task<*> = Tasks.forResult(Unit)

    @Synchronized fun traducir(texto: String, de: Idioma): Task<String> {
        val tarea = fila.continueWithTask { traductor(de).translate(texto) }
        fila = tarea
        return tarea
    }

    private fun traductor(de: Idioma) = traductores.getOrPut(de.codigo) {
        val a = if (de === ES) EN else ES
        Translation.getClient(TranslatorOptions.Builder().setSourceLanguage(de.codigo).setTargetLanguage(a.codigo).build())
    }
}
