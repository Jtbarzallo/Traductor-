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
class Voz(ctx: Context, private val idiomas: List<Idioma>, private val alCambiar: () -> Unit) {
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
            elegidas = elegir()
            alCambiar()
            if (elegidas.size < idiomas.size && intentos > 0 && !hilo.isShutdown) main.postDelayed({ revisar(intentos - 1) }, 2000)
        }
    }

    private fun elegir(): Map<String, Voice> = try {
        val guardadas = tts.voices.orEmpty().filter { !it.isNetworkConnectionRequired && TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in it.features.orEmpty() }
        idiomas.mapNotNull { i ->
            guardadas.filter { it.locale.idioma() == Locale(i.codigo).idioma() }.maxByOrNull { v -> preferencia(i, v) }?.let { i.codigo to it }
        }.toMap()
    } catch (e: Exception) { Log.w(DIARIO, "voces: $e"); emptyMap() }

    private fun preferencia(i: Idioma, v: Voice): Int {
        val lugar = i.paises.indexOf(v.locale.pais())
        return (if (lugar >= 0) 1000 * (i.paises.size - lugar) else 0) + v.quality
    }

    fun hay(i: Idioma) = i.codigo in elegidas

    /** Lee uno o varios textos seguidos. false si no hay voz guardada para ese idioma. */
    fun decir(textos: List<String>, i: Idioma, lento: Boolean): Boolean {
        val v = elegidas[i.codigo] ?: return false
        tts.voice = v
        tts.setSpeechRate(if (lento) 0.7f else 0.95f)
        val r = textos.mapIndexed { n, t -> tts.speak(t, if (n == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, null, "t$n") }
        val bien = r.all { it == TextToSpeech.SUCCESS }
        Log.i(DIARIO, "voz ${v.name}: ${if (bien) "lee" else "falla"}")
        return bien
    }

    fun callar() { tts.stop() }
    fun cerrar() { hilo.shutdownNow(); main.removeCallbacksAndMessages(null); tts.shutdown() }

    // cada motor escribe el idioma a su manera (es, spa, cmn…): se compara siempre con tres letras
    private fun Locale.idioma() = try { isO3Language.let { if (it == "cmn") "zho" else it } } catch (e: Exception) { language }
    private fun Locale.pais() = when (country) { "USA" -> "US"; "MEX" -> "MX"; "ESP" -> "ES"; "GBR" -> "GB"; "BRA" -> "BR"; "CHN" -> "CN"; else -> country }
}
