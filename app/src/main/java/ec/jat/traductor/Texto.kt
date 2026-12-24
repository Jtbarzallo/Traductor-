package ec.jat.traductor

/** Arreglos al texto antes de traducir: con mayúscula y signos se traduce mejor. */
object Texto {
    // (?!\p{L}) = ahí termina la palabra; \b falla con letras con tilde, como "où"
    private val PREGUNTAS = mapOf(
        "es" to Regex("^(qué|quién|quiénes|cómo|dónde|cuándo|cuánto|cuánta|cuántos|cuántas|cuál|cuáles|por qué|a qué|a dónde|de dónde|en qué|con quién)(?!\\p{L}).*"),
        "en" to Regex("^((what|who|where|when|why|how|which|whose)(?!\\p{L}).*|(do|does|did|is|are|was|were|can|could|would|will|may|should|have|has) (i|you|he|she|it|we|they|there|this|that|the|my|your)(?!\\p{L}).*)"),
        "pt" to Regex("^(quem|onde|quando|quanto|quanta|quantos|quantas|qual|quais|por que|a que horas)(?!\\p{L}).*"),
        "fr" to Regex("^(qui|où|quand|combien|comment|pourquoi|quel|quelle|quels|quelles|à quelle|est-ce)(?!\\p{L}).*"),
        "it" to Regex("^(chi|dove|dov'è|quando|quanto|quanta|quanti|quante|perché|quale|quali|qual|com'è|a che ora)(?!\\p{L}).*"),
        "de" to Regex("^(wer|was|wo|wann|warum|wie|welche|welcher|welches|wohin|woher)(?!\\p{L}).*"),
        "ru" to Regex("^(кто|что|где|когда|почему|как|сколько|какой|какая|какие|куда)( .*|$)"),
        "zh" to Regex(".*(吗|呢|什么|哪里|哪儿|多少|几点|怎么).*"),
        "ja" to Regex(".*(ですか|ますか|でしょうか)$"),
    )
    /** Con ruido o silencio el modelo de inglés inventa estas palabras sueltas. */
    private val RUIDO = setOf("the", "huh", "a", "uh", "hmm")
    private val SIN_ESPACIOS = setOf("zh", "ja")

    /** El oído (Vosk) entrega todo en minúsculas y sin signos. */
    fun arreglar(oido: String, idioma: String): String {
        val t = oido.replace("<unk>", " ").trim().replace(Regex("\\s+"), if (idioma in SIN_ESPACIOS) "" else " ")
        if (t.isEmpty() || (idioma == "en" && t in RUIDO)) return ""
        val frase = t.replaceFirstChar { it.uppercase() }
        val pregunta = PREGUNTAS[idioma]?.matches(t) == true
        return when {
            idioma in SIN_ESPACIOS -> frase + if (pregunta) "？" else "。"
            idioma == "es" && pregunta -> "¿$frase?"
            pregunta -> "$frase?"
            else -> "$frase."
        }.let { if (idioma == "en") it.replace(Regex("\\bi\\b"), "I") else it }
    }

    /**
     * Lo que vio la cámara en un bloque → pedazos para traducir. Un párrafo se junta, para que la frase no se corte;
     * una lista de platos o un cartel va renglón por renglón. TODO EN MAYÚSCULAS se traduce mal: pasa a minúsculas.
     */
    fun pedazos(renglones: List<String>): List<String> {
        val r = renglones.map { it.trim() }.filter { x -> x.count { it.isLetter() } >= 2 || PRECIO.matches(x) }
        if (r.isEmpty()) return emptyList()
        val palabras = r.sumOf { it.split(' ').size }.toDouble() / r.size
        val parrafo = r.size > 1 && palabras >= PARRAFO
        return (if (parrafo) listOf(r.joinToString(" ").replace(Regex("(\\p{L})- (\\p{Ll})"), "$1$2")) else r).map(::sinGritar)
    }

    private fun sinGritar(t: String) =
        if (t.count { it.isLetter() } > 3 && t == t.uppercase()) t.lowercase().replaceFirstChar { it.uppercase() } else t

    /** Un número suelto no hace falta traducirlo. */
    fun hayQueTraducir(t: String) = t.any { it.isLetter() }

    private const val PARRAFO = 4.5
    private val PRECIO = Regex("[$€£¥]\\s?\\d[\\d.,]*|\\d[\\d.,]*\\s?[$€£¥]|\\d+[.,]\\d{2}")
}
