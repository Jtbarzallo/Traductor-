package ec.jat.traductor

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import org.json.JSONObject
import org.vosk.Model
import org.vosk.Recognizer
import java.io.File
import java.io.InputStream
import java.util.concurrent.Executors

const val DIARIO = "TRADUCTOR"

/** Convierte la voz en texto dentro del celular (Vosk). Todo el trabajo va en un solo hilo aparte. */
class Oido(private val ctx: Context) {
    interface Oyente {
        fun listo()                     // ya puede hablar
        fun parcial(t: String)          // lo que va entendiendo
        fun fin(t: String)              // la frase completa ("" si no oyó nada)
        fun falla(e: Exception)
    }

    private val hilo = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private val abiertos = HashMap<String, Model>()      // solo se toca desde "hilo"
    @Volatile private var turno = 0                      // cada escucha tiene su número: así una vieja nunca pisa a la nueva
    @Volatile private var terminar = false

    private fun modelo(i: Idioma) = abiertos.getOrPut(i.codigo) {
        val t = SystemClock.elapsedRealtime()
        Model(Modelos.carpeta(ctx, i).path).also { Log.i(DIARIO, "modelo ${i.codigo} abierto en ${SystemClock.elapsedRealtime() - t} ms") }
    }

    fun escuchar(i: Idioma, o: Oyente) {
        val mio = ++turno
        terminar = false
        fun avisar(f: () -> Unit) = main.post { if (mio == turno) f() }
        hilo.execute {
            if (mio != turno) return@execute
            try {
                val texto = Recognizer(modelo(i), HZ.toFloat()).use { r ->
                    abrirSonido().use { s -> avisar(o::listo); oir(r, s, mio) { t -> avisar { o.parcial(t) } } }
                }
                Log.i(DIARIO, "oído ${i.codigo}: $texto")
                avisar { o.fin(Texto.arreglar(texto, i.codigo)) }
            } catch (e: Exception) {
                Log.w(DIARIO, "oído", e); avisar { o.falla(e) }
            }
        }
    }

    /** Termina y entrega lo que ya oyó. */
    fun terminar() { terminar = true }
    /** Se calla sin entregar nada. */
    fun cancelar() { turno++; terminar = true }
    /** Deja abiertos solo estos idiomas: cada uno ocupa bastante memoria. */
    fun preparar(idiomas: List<Idioma>) = hilo.execute {
        (abiertos.keys - idiomas.map { it.codigo }.toSet()).forEach { abiertos.remove(it)?.close() }
        idiomas.forEach { try { modelo(it) } catch (e: Exception) { Log.w(DIARIO, "preparar ${it.codigo}: $e") } }
    }
    fun soltarMemoria() = hilo.execute { abiertos.values.forEach { it.close() }; abiertos.clear() }
    fun cerrar() { cancelar(); soltarMemoria(); hilo.shutdown() }

    /** Oye hasta que la persona hace una pausa. El tiempo se cuenta en sonido leído. */
    private fun oir(r: Recognizer, s: Sonido, mio: Int, parcial: (String) -> Unit): String {
        val b = ByteArray(HZ / 10 * 2)                   // una décima de segundo
        val frases = ArrayList<String>()
        val volumen = Volumen()
        var ms = 0L; var cambio = 0L; var sonido = 0L; var antes = ""
        while (!terminar && mio == turno && ms < MAXIMO) {
            val n = s.leer(b)
            if (n <= 0) break
            ms += n * 1000L / (HZ * 2)
            if (volumen.hayVoz(b, n)) sonido = ms
            val ahora = if (r.acceptWaveForm(b, n)) {
                JSONObject(r.result).optString("text").let { if (it.isNotBlank()) frases += it }; ""
            } else JSONObject(r.partialResult).optString("partial")
            val todo = (frases + ahora).filter { it.isNotBlank() }.joinToString(" ")
            if (todo != antes) { antes = todo; cambio = ms; parcial(todo) }
            // a veces el texto tarda en cambiar aunque la persona siga hablando: solo se corta si además hay silencio.
            // Con mucho ruido nunca hay silencio, y entonces manda el texto.
            if (antes.isEmpty()) { if (ms - cambio > ESPERA) break }
            else if (ms - maxOf(cambio, sonido) > PAUSA || ms - cambio > PAUSA_CON_RUIDO) break
        }
        Log.i(DIARIO, "paró a los $ms ms; última palabra $cambio, último sonido $sonido")
        frases += JSONObject(r.finalResult).optString("text")
        return frases.filter { it.isNotBlank() }.joinToString(" ")
    }

    private interface Sonido : AutoCloseable { fun leer(b: ByteArray): Int }

    @SuppressLint("MissingPermission")                   // la pantalla pide el permiso antes de escuchar
    private fun abrirSonido(): Sonido {
        val archivo = File(ctx.filesDir, "voz.wav")
        if (BuildConfig.PRUEBA && archivo.exists()) return object : Sonido {
            val e: InputStream = archivo.inputStream().buffered().apply { skip(44) }
            override fun leer(b: ByteArray) = e.read(b)
            override fun close() = e.close()
        }
        val minimo = AudioRecord.getMinBufferSize(HZ, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val m = AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, HZ, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(minimo, HZ * 2))
        if (m.state != AudioRecord.STATE_INITIALIZED) { m.release(); throw IllegalStateException("micrófono ocupado") }
        try {
            m.startRecording()
            check(m.recordingState == AudioRecord.RECORDSTATE_RECORDING) { "micrófono ocupado" }
        } catch (e: Exception) { m.release(); throw e }
        return object : Sonido {
            override fun leer(b: ByteArray) = m.read(b, 0, b.size)
            override fun close() { try { m.stop() } finally { m.release() } }
        }
    }

    private companion object {
        const val HZ = 16000
        const val PAUSA = 1500L        // silencio que da por terminada la frase
        const val PAUSA_CON_RUIDO = 3500L
        const val ESPERA = 8000L       // cuánto espera a que empiece a hablar
        const val MAXIMO = 60000L
    }
}
