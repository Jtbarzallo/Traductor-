package ec.jat.traductor

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.ComponentCallbacks2
import android.content.Intent
import android.content.pm.PackageManager
import android.net.TrafficStats
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.DocumentsContract
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.text.InputType
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.google.android.gms.tasks.Task
import com.google.android.gms.tasks.Tasks
import ec.jat.traductor.Modelos.Paso
import ec.jat.traductor.Vistas.Companion.BLANCO
import ec.jat.traductor.Vistas.Companion.JUSTO
import ec.jat.traductor.Vistas.Companion.LLENO

/** Dos personas frente a frente: abajo yo (español), arriba el invitado (el idioma que se elija, con su lado girado). */
class MainActivity : Activity() {
    /** Un lado de la mesa. */
    private inner class Lado(val yo: Boolean, val idioma: Idioma, val color: Int) {
        val lista = v.columna()
        val rollo = ScrollView(this@MainActivity).apply { addView(lista); isFillViewport = true }
        val aviso = v.texto("", 19f, v.suave)
        val hablar: Button = v.boton("🎤 ${idioma.t.hablar}", 26f, color) { tocarHablar(this) }
        val vista = v.columna().apply {
            background = v.caja(v.panel); setPadding(v.d(12), v.d(8), v.d(12), v.d(10))
            addView(v.texto("${idioma.t.quien} · ${idioma.nombre}${if (yo) "" else "  ▾"}", 18f, if (yo) VERDE_LETRA else ROJO_LETRA, true).apply {
                if (!yo) { contentDescription = "Cambiar idioma"; setPadding(0, v.d(4), v.d(40), v.d(8)); setOnClickListener { idiomas.abrir() } }
            })
            addView(rollo, v.medidas(LLENO, 0, 1f))
            addView(aviso)
            addView(v.fila().apply {
                addView(hablar, v.medidas(0, v.d(84), 1f).apply { rightMargin = v.d(8) })
                addView(v.boton("✏️", 32f, v.gris, v.tinta) { escribir(this@Lado) }.apply { contentDescription = idioma.t.escribir }, v.medidas(v.d(84), v.d(84)))
            })
        }
        val otro get() = if (yo) invitado else mio
    }

    lateinit var v: Vistas; private set
    lateinit var datos: Datos; private set
    lateinit var otroIdioma: Idioma; private set        // el que habla el invitado
    val idiomas = PantallaIdiomas(this)
    private val frases = PantallaFrases(this)
    private val foto = PantallaFoto(this)
    private lateinit var oido: Oido
    lateinit var voz: Voz; private set
    private lateinit var mio: Lado
    private lateinit var invitado: Lado
    private lateinit var raiz: FrameLayout
    private lateinit var mesa: View
    var encima: View? = null; private set                 // pantalla abierta sobre la conversación
    private var oyendo: Lado? = null
    private var quiereHablar: Lado? = null           // a quién escuchar cuando den el permiso
    private var aLaVista = false
    private val main = Handler(Looper.getMainLooper())

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        v = Vistas(this); datos = Datos.de(this); oido = Oido(applicationContext)
        otroIdioma = invitado(datos.ajustes.invitado)
        if (b == null) foto.borrarPendiente()
        voz = Voz(this, listOf(ES, otroIdioma)) { runOnUiThread { pintarModelos?.invoke() } }
        mio = Lado(true, ES, VERDE); invitado = Lado(false, otroIdioma, ROJO)
        val barra = v.fila().apply {
            addView(v.boton("🆘 Frases", 18f, v.gris, v.tinta) { frases.abrir() }, v.medidas(0, v.d(62), 1.1f))
            addView(v.boton("📷 Leer", 18f, v.gris, v.tinta) { foto.abrir() }, v.medidas(0, v.d(62), 1f).apply { leftMargin = v.d(8); rightMargin = v.d(8) })
            addView(v.boton("☰ Más", 18f, v.gris, v.tinta) { menu() }, v.medidas(0, v.d(62), 0.9f))
        }
        mesa = v.columna().apply {
            setPadding(v.d(8), v.d(8), v.d(8), v.d(8))
            addView(invitado.vista, v.medidas(LLENO, 0, 1f))
            addView(barra, v.medidas(LLENO, JUSTO).apply { topMargin = v.d(8); bottomMargin = v.d(4) })
            addView(v.texto("Traducido por Google · sin internet", 13f, v.suave).apply { gravity = Gravity.CENTER }, v.medidas(LLENO, JUSTO).apply { bottomMargin = v.d(4) })
            addView(mio.vista, v.medidas(LLENO, 0, 1f))
        }
        raiz = FrameLayout(this).apply { setBackgroundColor(v.fondo); fitsSystemWindows = true; addView(mesa) }
        @Suppress("DEPRECATION")
        if (!v.noche) { window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR }
        window.statusBarColor = v.fondo; window.navigationBarColor = v.fondo
        setContentView(raiz)
        pintar()
        Modelos.revisar(this) {
            if (isDestroyed) return@revisar
            calentar()
            if (!Modelos.completo(otroIdioma) && encima == null) guardado()
        }
        Actualizador.buscar(this, true)
    }

    /** Abre los modelos antes de que hagan falta, para que la primera frase no demore. */
    private fun calentar() {
        val dos = listOf(ES, otroIdioma)
        oido.preparar(dos.filter(Modelos::oye))
        Traduccion.dejarSolo(ES, otroIdioma)
        if (Modelos.traduce(otroIdioma)) { Traduccion.traducir("ok", ES, otroIdioma); Traduccion.traducir("ok", otroIdioma, ES) }
    }

    // ---------- conversación
    fun pintar() {
        val a = datos.ajustes
        invitado.vista.rotation = if (a.girar) 180f else 0f
        for (l in listOf(mio, invitado)) {
            l.lista.removeAllViews()
            val ver = datos.frases.takeLast(VISIBLES)
            if (ver.isEmpty()) l.lista.addView(v.texto(l.idioma.t.vacio, 22f, v.suave))
            ver.forEach { l.lista.addView(burbuja(l, it)) }
            l.rollo.post { l.rollo.fullScroll(View.FOCUS_DOWN) }
        }
    }

    private fun burbuja(l: Lado, f: Frase): View {
        val propia = f.yo == l.yo
        if (propia) return v.texto(f.dicho, 19f, v.suave).apply { gravity = Gravity.END; setPadding(v.d(40), v.d(6), 0, v.d(6)) }
        return v.columna().apply {
            setPadding(0, v.d(6), 0, v.d(8)); contentDescription = f.traducido
            addView(v.texto(f.traducido, letra(), v.tinta, true))
            addView(v.texto(f.dicho, 15f, v.suave))
            setOnClickListener { enGrande(f, paraMi = l.yo) }
        }
    }

    fun letra() = LETRAS[datos.ajustes.letra]

    /** Si es una frase ya revisada, usa esa; si no, traduce. */
    fun traduccion(texto: String, de: Idioma, a: Idioma): Task<String> =
        Frases.de(this).buscar(texto, de, a)?.let { Tasks.forResult(it) } ?: Traduccion.traducir(texto, de, a)

    private fun traducir(l: Lado, texto: String) {
        val t = texto.trim(); if (t.isEmpty()) return
        l.aviso.text = "…"
        val inicio = System.currentTimeMillis()
        traduccion(t, l.idioma, l.otro.idioma).addOnSuccessListener { r ->
            Log.i(DIARIO, "traducido en ${System.currentTimeMillis() - inicio} ms: $t => $r")
            datos.agregar(Frase(l.yo, t, r, System.currentTimeMillis(), otroIdioma.codigo))
            if (isDestroyed) return@addOnSuccessListener
            l.aviso.text = ""; l.otro.aviso.text = ""; pintar()
            if (datos.ajustes.voz && aLaVista) leer(listOf(r), l.otro.idioma)
        }.addOnFailureListener { Log.w(DIARIO, "traducir", it); if (!isDestroyed) l.aviso.text = l.idioma.t.falla }
    }

    fun leer(textos: List<String>, en: Idioma) {
        if (voz.decir(textos, en, datos.ajustes.lento)) return
        val quien = if (en === ES) invitado else mio                 // avisa a quien acaba de hablar
        quien.aviso.text = quien.idioma.t.sinVoz
        if (encima != null) Toast.makeText(this, ES.t.sinVoz, Toast.LENGTH_LONG).show()
    }

    // ---------- hablar
    private fun tocarHablar(l: Lado) {
        if (oyendo === l) { oido.terminar(); return }
        dejarDeOir()
        when {
            !Modelos.oye(l.idioma) -> l.aviso.text = l.idioma.t.sinModelo
            checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED -> {
                quiereHablar = l; requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), PERMISO)
            }
            else -> oir(l)
        }
    }

    private fun oir(l: Lado) {
        voz.callar()                                  // para que no se oiga a sí misma
        oyendo = l; l.aviso.text = ""; l.hablar.text = l.idioma.t.espera; v.pintar(l.hablar, OYENDO)
        oido.escuchar(l.idioma, object : Oido.Oyente {
            override fun listo() { l.hablar.text = "⏹ ${l.idioma.t.oyendo}" }
            override fun parcial(t: String) { l.aviso.text = t }
            override fun fin(t: String) { soltar(l); if (t.isEmpty()) l.aviso.text = l.idioma.t.nada else traducir(l, t) }
            override fun falla(e: Exception) { soltar(l); l.aviso.text = l.idioma.t.sinMicro }
        })
    }

    private fun soltar(l: Lado) { oyendo = null; l.hablar.text = "🎤 ${l.idioma.t.hablar}"; v.pintar(l.hablar, l.color) }
    private fun dejarDeOir() { oyendo?.let { oido.cancelar(); it.aviso.text = ""; soltar(it) } }

    override fun onRequestPermissionsResult(q: Int, p: Array<out String>, r: IntArray) {
        val l = quiereHablar ?: return
        quiereHablar = null
        if (r.firstOrNull() == PackageManager.PERMISSION_GRANTED) return oir(l)
        l.aviso.text = l.idioma.t.sinMicro
        if (!shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO)) AlertDialog.Builder(this)
            .setTitle("Falta el permiso del micrófono")
            .setMessage("Toca Abrir ajustes, luego Permisos, luego Micrófono, y elige Permitir.\n\nSin ese permiso puedes escribir.")
            .setPositiveButton("Abrir ajustes") { _, _ -> startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))) }
            .setNegativeButton("Escribir") { _, _ -> escribir(l) }.show()
    }

    // ---------- escribir
    private fun escribir(l: Lado) {
        dejarDeOir()
        val caja = EditText(this).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_DIP, 28f); minLines = 2; maxLines = 5; gravity = Gravity.TOP
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            contentDescription = l.idioma.t.escribir
        }
        val marco = FrameLayout(this).apply { setPadding(v.d(18), v.d(10), v.d(18), 0); addView(caja) }
        val dialogo = AlertDialog.Builder(this).setTitle("${l.idioma.t.escribir} · ${l.idioma.nombre}").setView(marco)
            .setPositiveButton(l.idioma.t.traducir) { _, _ -> traducir(l, caja.text.toString()) }
            .setNegativeButton(l.idioma.t.cancelar, null).create()
        dialogo.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE)
        dialogo.show(); caja.requestFocus()
        for (q in listOf(AlertDialog.BUTTON_POSITIVE, AlertDialog.BUTTON_NEGATIVE)) dialogo.getButton(q).setTextSize(TypedValue.COMPLEX_UNIT_DIP, 22f)
    }

    // ---------- la traducción en toda la pantalla, para mostrarla o leerla de lejos
    /** paraMi: está en español y al derecho; si no, está en el idioma del invitado y mirando hacia él. */
    fun enGrande(f: Frase, paraMi: Boolean, botones: Idioma = if (paraMi) ES else invitado(f.idioma), volver: () -> Unit = {}) {
        cerrar(); dejarDeOir()
        val i = if (paraMi) ES else invitado(f.idioma); val t = botones.t
        val grande = v.texto(f.traducido, 60f, v.tinta, true).apply {
            gravity = Gravity.CENTER; setAutoSizeTextTypeUniformWithConfiguration(24, 72, 2, TypedValue.COMPLEX_UNIT_DIP)
            rotation = if (!paraMi && datos.ajustes.girar) 180f else 0f
        }
        encima = v.columna().apply {
            setBackgroundColor(v.panel); isClickable = true; setPadding(v.d(16), v.d(16), v.d(16), v.d(16))
            addView(grande, v.medidas(LLENO, 0, 1f))
            addView(v.texto(f.dicho, 20f, v.suave).apply { gravity = Gravity.CENTER; maxLines = 3; setPadding(0, v.d(8), 0, v.d(10)) })
            addView(v.fila().apply {
                addView(v.boton("🔊 ${t.repetir}", 22f, if (paraMi) VERDE else ROJO) { leer(listOf(f.traducido), i) }, v.medidas(0, v.d(76), 1f))
                addView(v.boton("🔃", 28f, v.gris, v.tinta) { grande.rotation = if (grande.rotation == 0f) 180f else 0f }.apply { contentDescription = "Girar la letra" }, v.medidas(v.d(76), v.d(76)).apply { leftMargin = v.d(8); rightMargin = v.d(8) })
                addView(v.boton("✖ ${t.cerrar}", 22f, v.gris, v.tinta) { cerrar(); volver() }, v.medidas(0, v.d(76), 1f))
            })
        }.also(::tapar)
    }

    // ---------- pantallas encima de la conversación
    fun abrir(titulo: String, llenar: LinearLayout.() -> Unit) {
        cerrar(); dejarDeOir()
        val c = v.columna().apply { setPadding(v.d(16), v.d(16), v.d(16), v.d(16)); addView(v.texto(titulo, 28f, negrita = true)); llenar() }
        encima = ScrollView(this).apply { setBackgroundColor(v.fondo); isClickable = true; addView(c) }.also(::tapar)
    }
    /** Lo de abajo se esconde, para que un lector de pantalla no lo lea ni se pueda tocar. */
    private fun tapar(w: View) { raiz.addView(w); mesa.visibility = View.INVISIBLE }
    fun cerrar() { encima?.let(raiz::removeView); encima = null; mesa.visibility = View.VISIBLE; pintarModelos = null; main.removeCallbacks(reloj) }
    fun LinearLayout.grande(t: String, color: Int = v.gris, letra: Int = v.tinta, al: () -> Unit) =
        v.boton(t, 22f, color, letra, al).also { addView(it, v.medidas(LLENO, JUSTO).apply { topMargin = v.d(12) }); it.minHeight = v.d(70) }

    private fun menu(): Unit = abrir("Más opciones") {
        if (BuildConfig.PRUEBA) android.os.Process.myUid().let { Log.i(DIARIO, "bytes de internet: ${TrafficStats.getUidRxBytes(it) + TrafficStats.getUidTxBytes(it)}") }
        val a = datos.ajustes
        grande("🔤 Letra: ${listOf("grande", "más grande", "gigante")[a.letra]}") { datos.cambiar(a.copy(letra = (a.letra + 1) % 3)); pintar(); menu() }
        grande(if (a.lento) "🐢 Lee despacio: SÍ" else "🐢 Lee despacio: NO") { datos.cambiar(a.copy(lento = !a.lento)); menu() }
        grande("🌎 Idioma del invitado: ${otroIdioma.enEspanol}") { idiomas.abrir() }
        grande(if (a.voz) "🔊 Leer en alto: SÍ" else "🔇 Leer en alto: NO") { datos.cambiar(a.copy(voz = !a.voz)); voz.callar(); menu() }
        grande(if (a.girar) "🔃 Lado de arriba girado: SÍ" else "🔃 Lado de arriba girado: NO") { datos.cambiar(a.copy(girar = !a.girar)); pintar(); menu() }
        grande("📦 Lo guardado en el celular") { guardado() }
        grande("🔄 Buscar actualización") { Actualizador.buscar(this@MainActivity, false) }
        grande("📂 Recuperar mi respaldo") { pedirRespaldo() }
        grande("🗑 Borrar la conversación") { confirmarBorrar() }
        grande("⬅ Volver a conversar", VERDE, BLANCO) { cerrar() }
        addView(v.texto("Todo se guarda en Descargas, carpeta Traductor JAT.\n\nTraducido por Google (ML Kit), dentro del celular. Oído: Vosk, libre.\nVersión 1.0.${Actualizador.versionActual(this@MainActivity)}", 16f, v.suave).apply { setPadding(0, v.d(16), 0, v.d(16)) })
        addView(v.firma())
    }

    private fun confirmarBorrar() {
        AlertDialog.Builder(this).setTitle("¿Borrar la conversación?").setMessage("También se borra del respaldo de esta app.")
            .setPositiveButton("Borrar") { _, _ -> datos.borrar(); pintar(); cerrar() }.setNegativeButton("No", null).show()
    }

    private fun pedirRespaldo() {
        try { @Suppress("DEPRECATION") startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*")
            .putExtra(DocumentsContract.EXTRA_INITIAL_URI, DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", "primary:Download/Traductor JAT")), RESPALDO) }
        catch (e: Exception) { Toast.makeText(this, "No pude abrir tus archivos", Toast.LENGTH_LONG).show() }
    }
    @Deprecated("Respaldo")
    override fun onActivityResult(q: Int, r: Int, i: Intent?) {
        if (q == PantallaFoto.TOMAR || q == PantallaFoto.ELEGIR) return foto.volvio(q, r == RESULT_OK, i?.data)
        val u = i?.data; if (q != RESPALDO || r != RESULT_OK || u == null) return
        val n = datos.recuperar(u)
        AlertDialog.Builder(this).setTitle(if (n == null) "Ese archivo no es un respaldo del Traductor" else "✅ Respaldo recuperado: $n frases").setPositiveButton("OK", null)
            .setOnDismissListener { if (n != null && !isDestroyed && datos.ajustes.invitado != otroIdioma.codigo) recreate() }.show()
        if (n != null) { pintar(); cerrar() }
    }

    // ---------- lo guardado en el celular (la primera vez se baja aquí)
    private var pintarModelos: (() -> Unit)? = null
    private val reloj = object : Runnable { override fun run() { pintarModelos?.invoke(); main.postDelayed(this, 500) } }

    fun guardado(): Unit = abrir("Lo guardado en tu celular") {
        addView(v.texto("Se baja una sola vez, por WiFi. Después el Traductor funciona sin internet.", 20f, v.suave).apply { setPadding(0, v.d(8), 0, v.d(8)) })
        fun renglon() = v.texto("", 21f).also { it.background = v.caja(v.panel, 14); it.setPadding(v.d(14), v.d(12), v.d(14), v.d(12)); addView(it, v.medidas(LLENO, JUSTO).apply { topMargin = v.d(8) }) }
        val filas = Modelos.piezas(otroIdioma).map { it to if (it.oir) "Entender voz en ${it.idioma.enEspanol}" else "Traducir ${it.idioma.enEspanol}${if (it.idioma === ES) " e inglés" else ""}" }
        val vistas = filas.map { it to renglon() }
        val leer = listOf(ES, otroIdioma).map { it to renglon() }
        val aviso = v.texto("", 20f, ROJO_LETRA, true).apply { setPadding(0, v.d(10), 0, 0) }; addView(aviso)
        val bajar = grande("", VERDE, BLANCO) { bajarModelos() }
        val instalar = grande("🗣 Bajar voces para leer en alto") { instalarVoces() }
        val seguir = grande("", v.gris, v.tinta) { calentar(); cerrar() }
        addView(v.firma(), v.medidas(LLENO, JUSTO).apply { topMargin = v.d(18) })
        var eraCompleto = Modelos.completo(otroIdioma)
        pintarModelos = fun() {
            for ((f, w) in vistas) w.text = when (Modelos.paso(f.first)) {
                Paso.LISTO -> "✅ ${f.second}"
                Paso.BAJANDO -> "⏳ ${f.second}\nBajando${if (f.first.oir) " ${Modelos.porcentaje} %" else "…"} (${f.first.mb} MB)"
                Paso.GUARDANDO -> "⏳ ${f.second}\nGuardando…"
                Paso.FALTA -> "⬜ ${f.second}\nFalta (${f.first.mb} MB)"
            }
            for ((i, w) in leer) w.text = (if (voz.hay(i)) "✅ " else "⚠️ ") + "Leer en alto en ${i.enEspanol}" + if (voz.hay(i)) "" else "\nFalta en tu celular. La traducción sale escrita."
            aviso.text = Modelos.problema ?: ""; aviso.visibility = if (Modelos.problema == null) View.GONE else View.VISIBLE
            val c = Modelos.completo(otroIdioma)
            bajar.visibility = if (c) View.GONE else View.VISIBLE
            bajar.isEnabled = !Modelos.trabajando
            bajar.text = if (Modelos.trabajando) "Bajando… no cierres la app" else "⬇ Bajar por WiFi (${Modelos.faltan(otroIdioma).sumOf { it.mb }} MB)"
            instalar.visibility = if (leer.all { voz.hay(it.first) }) View.GONE else View.VISIBLE
            seguir.visibility = if (Modelos.traduce(otroIdioma)) View.VISIBLE else View.GONE
            seguir.text = if (c) "✅ Empezar a conversar" else "✏️ Usar ya, escribiendo"
            if (c && !eraCompleto) v.pintar(seguir, VERDE).also { seguir.setTextColor(BLANCO); eraCompleto = true; calentar() }
        }
        main.post(reloj); voz.revisar()
    }

    private fun bajarModelos() {
        if (Modelos.hayWifi(this)) Modelos.bajar(this, otroIdioma) else pedirWifi()
    }
    private fun pedirWifi() {
        AlertDialog.Builder(this).setTitle("Conéctate a WiFi").setMessage("Esto se baja solo por WiFi. No uso tus datos móviles.")
            .setPositiveButton("Abrir WiFi") { _, _ -> startActivity(Intent(Settings.ACTION_WIFI_SETTINGS)) }.setNegativeButton("Después", null).show()
    }

    private fun instalarVoces() {
        if (!Modelos.hayWifi(this)) return pedirWifi()
        try { startActivity(Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA)) }
        catch (e: Exception) { Toast.makeText(this, "Busca en Ajustes: Salida de texto a voz", Toast.LENGTH_LONG).show() }
    }

    // ---------- vida de la app
    @Deprecated("Volver")
    override fun onBackPressed() { if (encima != null) cerrar() else @Suppress("DEPRECATION") super.onBackPressed() }
    override fun onStart() { super.onStart(); aLaVista = true; voz.revisar() }
    override fun onStop() { aLaVista = false; dejarDeOir(); voz.callar(); super.onStop() }
    override fun onTrimMemory(n: Int) { super.onTrimMemory(n); if (n >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND) oido.soltarMemoria() }
    override fun onDestroy() { main.removeCallbacksAndMessages(null); oido.cerrar(); voz.cerrar(); super.onDestroy() }

    companion object {
        const val VERDE = 0xFF0B6E69.toInt()
        const val ROJO = 0xFFB4472C.toInt()
        const val OYENDO = 0xFFC01818.toInt()
        const val VERDE_LETRA = 0xFF17958E.toInt()
        const val ROJO_LETRA = 0xFFD0593B.toInt()
        private const val PERMISO = 1
        private const val RESPALDO = 2
        private const val VISIBLES = 40
        private val LETRAS = floatArrayOf(28f, 36f, 46f)
    }
}
