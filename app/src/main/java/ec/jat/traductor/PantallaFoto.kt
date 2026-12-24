package ec.jat.traductor

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.provider.MediaStore
import android.util.Log
import android.view.View
import android.widget.Toast
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import ec.jat.traductor.MainActivity.Companion.ROJO_LETRA
import ec.jat.traductor.MainActivity.Companion.VERDE
import ec.jat.traductor.Vistas.Companion.BLANCO
import ec.jat.traductor.Vistas.Companion.JUSTO
import ec.jat.traductor.Vistas.Companion.LLENO
import java.io.File

/** Lee carteles y menús con la cámara, dentro del celular, y los dice en español. */
class PantallaFoto(private val a: MainActivity) {
    /** Dónde deja la foto la cámara. Va en un archivo porque el celular puede cerrar la app mientras se toma la foto. */
    private val nota by lazy { a.getSharedPreferences("foto", Context.MODE_PRIVATE) }
    private var pendiente: Uri?
        get() = nota.getString("uri", null)?.let(Uri::parse)
        set(u) = nota.edit().putString("uri", u?.toString()).apply()
    private var espera: View? = null           // la pantalla "Leyendo…"; si la persona la cierra, el resultado ya no interrumpe

    fun abrir(aviso: String? = null): Unit = a.abrir("📷 Leer carteles y menús") {
        val v = a.v; val i = a.otroIdioma
        aviso?.let { addView(v.texto(it, 22f, ROJO_LETRA, true).apply { setPadding(0, v.d(8), 0, v.d(8)) }) }
        a.run {
            when {
                !i.camara -> addView(v.texto("La cámara todavía no lee letras de ${i.enEspanol}. Sirve con inglés, portugués, francés, italiano y alemán.", 22f))
                !Modelos.traduce(i) -> {
                    addView(v.texto("Primero hay que bajar ${i.enEspanol} por WiFi.", 22f)); grande("📦 Ir a bajarlo", VERDE, BLANCO) { guardado() }
                }
                else -> {
                    addView(v.texto("Toma una foto de cerca, con buena luz. Te la digo en español.", 22f))
                    grande("📷 Tomar foto", VERDE, BLANCO) { tomar() }.minHeight = v.d(110)
                    grande("🖼 Elegir una foto guardada") { elegir() }
                }
            }
            grande("🌎 El cartel está en: ${i.enEspanol}") { idiomas.abrir() }
            grande("⬅ Volver") { cerrar() }
        }
    }

    private fun tomar() {
        if (BuildConfig.PRUEBA && File(a.filesDir, "foto.jpg").exists()) return volvio(ELEGIR, true, Uri.EMPTY)
        try {
            val datos = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, "cartel_${System.currentTimeMillis()}.jpg"); put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            }
            val u = a.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, datos) ?: throw IllegalStateException("sin lugar para la foto")
            pendiente = u
            val permiso = Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_READ_URI_PERMISSION
            @Suppress("DEPRECATION")
            a.startActivityForResult(Intent(MediaStore.ACTION_IMAGE_CAPTURE).putExtra(MediaStore.EXTRA_OUTPUT, u).addFlags(permiso).apply { clipData = ClipData.newRawUri("", u) }, TOMAR)
        } catch (e: Exception) {
            Log.w(DIARIO, "cámara", e); borrarPendiente(); abrir("No pude abrir la cámara. Prueba con una foto guardada.")
        }
    }

    private fun elegir() {
        try { @Suppress("DEPRECATION") a.startActivityForResult(Intent(Intent.ACTION_GET_CONTENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*").putExtra(Intent.EXTRA_LOCAL_ONLY, true), ELEGIR) }
        catch (e: ActivityNotFoundException) { Toast.makeText(a, "No pude abrir tus fotos", Toast.LENGTH_LONG).show() }
    }

    fun volvio(pedido: Int, bien: Boolean, elegida: Uri?) {
        val u = if (pedido == TOMAR) pendiente else elegida
        if (!bien || u == null) { if (pedido == TOMAR) borrarPendiente(); return }
        esperar()
        Thread {
            val foto = try { cargar(u) } catch (e: Exception) { Log.w(DIARIO, "foto", e); null }
            a.runOnUiThread {
                if (pedido == TOMAR) borrarPendiente()              // la foto era solo para leerla: no llena la galería
                if (sigue()) if (foto == null) abrir("No pude abrir esa foto. Prueba con otra.") else leer(foto)
            }
        }.start()
    }

    /** También se llama al abrir la app, por si quedó una foto a medias. */
    fun borrarPendiente() {
        pendiente?.let { try { a.contentResolver.delete(it, null, null) } catch (e: Exception) { Log.w(DIARIO, "borrar foto: $e") } }
        pendiente = null
    }

    /** Abre la foto derecha y de un tamaño que no llene la memoria. */
    private fun cargar(u: Uri): Bitmap {
        val prueba = File(a.filesDir, "foto.jpg")                 // el simulador no tiene cámara de verdad
        val fuente = if (BuildConfig.PRUEBA && prueba.exists()) ImageDecoder.createSource(prueba) else ImageDecoder.createSource(a.contentResolver, u)
        return ImageDecoder.decodeBitmap(fuente) { d, info, _ ->
            d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            d.setTargetSampleSize(maxOf(1, (maxOf(info.size.width, info.size.height) + LADO - 1) / LADO))
        }
    }

    private fun esperar() { a.abrir("📷 Leyendo…") { addView(a.v.texto("Un momento.", 24f, a.v.suave)) }; espera = a.encima }
    private fun sigue() = !a.isDestroyed && a.encima === espera

    private fun leer(foto: Bitmap) {
        val lector = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS); val inicio = System.currentTimeMillis(); val de = a.otroIdioma
        Traduccion.enFila { lector.process(InputImage.fromBitmap(foto, 0)) }.addOnCompleteListener { t ->
            lector.close()
            if (!sigue()) return@addOnCompleteListener
            if (!t.isSuccessful) { Log.w(DIARIO, "leer foto", t.exception); return@addOnCompleteListener abrir("No pude leer la foto. Prueba otra vez.") }
            val pedazos = ordenar(t.result).flatMap { Texto.pedazos(it.lines.map { l -> l.text }) }.take(MAXIMO)
            Log.i(DIARIO, "cámara: ${pedazos.size} pedazos en ${System.currentTimeMillis() - inicio} ms")
            if (pedazos.isEmpty()) return@addOnCompleteListener abrir("No encontré letras. Acércate más y busca buena luz.")
            Tasks.whenAllSuccess<String>(pedazos.map { if (Texto.hayQueTraducir(it)) a.traduccion(it, de, ES) else Tasks.forResult(it) }).addOnCompleteListener { r ->
                if (!sigue()) return@addOnCompleteListener
                if (r.isSuccessful) mostrar(pedazos.zip(r.result)) else { Log.w(DIARIO, "traducir foto", r.exception); abrir("Leí la foto, pero no pude traducirla.") }
            }
        }
    }

    /** De arriba hacia abajo y, a la misma altura, de izquierda a derecha. */
    private fun ordenar(t: Text) = t.textBlocks.sortedWith(compareBy<Text.TextBlock>({ (it.boundingBox?.top ?: 0) / RENGLON }, { it.boundingBox?.left ?: 0 }))

    private fun mostrar(textos: List<Pair<String, String>>): Unit = a.abrir("📷 Dice:") {
        val v = a.v
        textos.forEach { (o, r) -> Log.i(DIARIO, "cartel: $o => $r") }
        a.run {
            grande("🔊 Leer todo en voz alta", VERDE, BLANCO) { leer(textos.map { it.second }, ES) }
            for ((original, traducido) in textos) addView(v.columna().apply {
                background = v.caja(v.panel, 14); setPadding(v.d(14), v.d(10), v.d(14), v.d(10)); contentDescription = traducido
                addView(v.texto(traducido, letra(), v.tinta, true)); if (original != traducido) addView(v.texto(original, 16f, v.suave))
                setOnClickListener { leer(listOf(traducido), ES) }
            }, v.medidas(LLENO, JUSTO).apply { topMargin = v.d(10) })
            addView(v.texto("Traducido por Google. Confirma lo importante, como alergias y precios.", 16f, v.suave).apply { setPadding(0, v.d(12), 0, 0); textAlignment = View.TEXT_ALIGNMENT_CENTER })
            grande("📷 Otra foto") { this@PantallaFoto.abrir() }
            grande("⬅ Volver") { voz.callar(); cerrar() }
        }
    }

    companion object {
        const val TOMAR = 3
        const val ELEGIR = 4
        private const val LADO = 3000          // píxeles del lado más largo: alcanza para letra chica
        private const val RENGLON = 40
        private const val MAXIMO = 80
    }
}
