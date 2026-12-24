package ec.jat.traductor

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import android.util.Log
import java.util.Locale
import java.util.concurrent.Executors

/** Lee en voz alta con la voz del celular. Solo usa voces guardadas, nunca las que necesitan internet. */
class Voz(ctx: Context, private val alCambiar: () -> Unit) {
    @Volatile private var elegidas: Map<String, Voice> = emptyMap()
    private val main = Handler(Looper.getMainLooper())
    private val hilo = Executors.newSingleThreadExecutor()
    private val tts: TextToSpeech = TextToSpeech(ctx.applicationContext) { s -> if (s == TextToSpeech.SUCCESS) revisar() }

    /**
     * Mira qué voces hay guardadas. Preguntarle al motor puede demorar, por eso va en un hilo aparte.
     * Recién prendido, el motor a veces contesta que no tiene ninguna: si falta alguna se vuelve a preguntar.
     */
    fun revisar(intentos: Int = 10) {
        main.removeCallbacksAndMessages(null)
        if (hilo.isShutdown) return
        hilo.execute {
            elegidas = IDIOMAS.mapNotNull { i -> guardada(i)?.let { i.codigo to it } }.toMap()
            alCambiar()
            if (elegidas.size < IDIOMAS.size && intentos > 0 && !hilo.isShutdown) main.postDelayed({ revisar(intentos - 1) }, 2000)
        }
    }

    private fun guardada(i: Idioma): Voice? = try {
        tts.voices.orEmpty()
            .filter { it.locale.idioma() == i.codigo && !it.isNetworkConnectionRequired && TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in it.features.orEmpty() }
            .maxByOrNull { v -> (if (v.locale.pais() in i.paises) 1000 * (i.paises.size - i.paises.indexOf(v.locale.pais())) else 0) + v.quality }
    } catch (e: Exception) { Log.w(DIARIO, "voces: $e"); null }

    fun hay(i: Idioma) = i.codigo in elegidas

    /** false si no hay voz guardada para ese idioma. */
    fun decir(texto: String, i: Idioma, lento: Boolean): Boolean {
        val v = elegidas[i.codigo] ?: return false
        tts.voice = v
        tts.setSpeechRate(if (lento) 0.7f else 0.95f)
        val r = tts.speak(texto, TextToSpeech.QUEUE_FLUSH, null, "t")
        Log.i(DIARIO, "voz ${v.name}: ${if (r == TextToSpeech.SUCCESS) "lee" else "falla"}")
        return r == TextToSpeech.SUCCESS
    }

    fun callar() { tts.stop() }
    fun cerrar() { hilo.shutdownNow(); main.removeCallbacksAndMessages(null); tts.shutdown() }

    // algunos motores usan códigos de tres letras (spa, USA)
    private fun Locale.idioma() = if (language == "spa") "es" else if (language == "eng") "en" else language
    private fun Locale.pais() = when (country) { "USA" -> "US"; "MEX" -> "MX"; "ESP" -> "ES"; "GBR" -> "GB"; else -> country }
}
