package ec.jat.traductor

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.Executors

/** Una frase: quién la dijo (true = yo), lo que dijo, su traducción y el idioma del invitado. */
data class Frase(val yo: Boolean, val dicho: String, val traducido: String, val hora: Long, val idioma: String)

data class Ajustes(val voz: Boolean = true, val lento: Boolean = false, val girar: Boolean = true, val letra: Int = 1, val invitado: String = "en")

/**
 * Conversación y ajustes. Regla JAT: hay copia en un archivo que sobrevive si se desinstala la app:
 * Descargas/Traductor JAT/respaldo_traductor.json
 */
class Datos private constructor(private val ctx: Context) {
    var frases: List<Frase> = emptyList(); private set
    var ajustes = Ajustes(); private set
    private val archivo = File(ctx.filesDir, "datos.json")
    private val p = ctx.getSharedPreferences("respaldo", Context.MODE_PRIVATE)

    init { if (archivo.exists()) try { leer(archivo.readText()) } catch (e: Exception) {
        // archivo dañado: se aparta y se empieza otro respaldo, para no pisar el que está sano
        Log.w(DIARIO, "datos: $e"); archivo.renameTo(File(archivo.path + ".danado")); p.edit().remove("uri").apply()
    } }

    fun agregar(f: Frase) { frases = (frases + f).takeLast(MAXIMO); guardar() }
    fun borrar() { frases = emptyList(); guardar() }
    fun cambiar(a: Ajustes) { ajustes = a; guardar() }

    /** Junta el respaldo con lo que ya hay. Devuelve cuántas frases quedaron, o null si ese archivo no sirve. */
    fun recuperar(u: Uri): Int? = try {
        val antes = frases
        val t = ctx.contentResolver.openInputStream(u)?.use { it.bufferedReader().readText() } ?: throw IllegalStateException("no abre")
        leer(t)
        frases = (antes + frases).distinct().sortedBy { it.hora }.takeLast(MAXIMO)
        guardar(); frases.size
    } catch (e: Exception) { Log.w(DIARIO, "recuperar: $e"); null }

    private fun leer(t: String) {
        val o = JSONObject(t)
        require(o.optString("app") == APP) { "no es un respaldo del Traductor" }
        val l = o.getJSONArray("frases")
        val nuevas = (0 until l.length()).map { l.getJSONObject(it) }
            .map { Frase(it.getBoolean("yo"), it.getString("dicho"), it.getString("traducido"), it.getLong("hora"), it.optString("idioma", "en")) }
        val d = Ajustes()
        ajustes = Ajustes(o.optBoolean("voz", d.voz), o.optBoolean("lento", d.lento), o.optBoolean("girar", d.girar), o.optInt("letra", d.letra).coerceIn(0, 2), o.optString("invitado", ajustes.invitado))
        frases = nuevas
    }

    private fun guardar() {
        val l = JSONArray(frases.map { JSONObject().put("yo", it.yo).put("dicho", it.dicho).put("traducido", it.traducido).put("hora", it.hora).put("idioma", it.idioma) })
        val o = JSONObject().put("app", APP).put("voz", ajustes.voz).put("lento", ajustes.lento).put("girar", ajustes.girar).put("letra", ajustes.letra).put("invitado", ajustes.invitado).put("frases", l)
        val datos = o.toString(1).toByteArray()
        hilo.execute {
            try {
                val nuevo = File(archivo.path + ".nuevo")
                FileOutputStream(nuevo).use { it.write(datos); it.fd.sync() }
                if (!nuevo.renameTo(archivo)) Log.w(DIARIO, "no se pudo guardar")
                respaldar(datos)
            } catch (e: Exception) { Log.w(DIARIO, "guardar: $e") }
        }
    }

    private fun respaldar(datos: ByteArray) {
        val cr = ctx.contentResolver
        p.getString("uri", null)?.let {
            try { cr.openOutputStream(Uri.parse(it), "wt")!!.use { s -> s.write(datos) }; return }
            catch (e: Exception) { Log.i(DIARIO, "borraron el respaldo: se crea otro") }
        }
        val v = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, "respaldo_traductor.json")
            put(MediaStore.Downloads.MIME_TYPE, "application/json")
            put(MediaStore.Downloads.RELATIVE_PATH, "Download/Traductor JAT")
        }
        val u = cr.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v) ?: return
        cr.openOutputStream(u, "wt")?.use { it.write(datos) }
        p.edit().putString("uri", u.toString()).apply()
    }

    companion object {
        /** Una sola para toda la app: si la pantalla se vuelve a crear, no se pierde ninguna frase. */
        private var unica: Datos? = null
        fun de(ctx: Context) = unica ?: Datos(ctx.applicationContext).also { unica = it }

        private const val APP = "Traductor JAT"
        private const val MAXIMO = 500
        private val hilo = Executors.newSingleThreadExecutor()
    }
}
