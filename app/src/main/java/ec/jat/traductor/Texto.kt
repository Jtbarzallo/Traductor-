package ec.jat.traductor

/** El oído (Vosk) entrega todo en minúsculas y sin signos; con mayúscula y signo de pregunta se traduce mejor. */
object Texto {
    private val PREGUNTA_ES = Regex("^(qué|quién|quiénes|cómo|dónde|cuándo|cuánto|cuánta|cuántos|cuántas|cuál|cuáles|por qué|a qué|a dónde|de dónde|en qué|con quién)\\b.*")
    private val PREGUNTA_EN = Regex("^((what|who|where|when|why|how|which|whose)\\b.*|(do|does|did|is|are|was|were|can|could|would|will|may|should|have|has) (i|you|he|she|it|we|they|there|this|that|the|my|your)\\b.*)")
    /** Con ruido o silencio el modelo de inglés inventa estas palabras sueltas. */
    private val RUIDO = setOf("the", "huh", "a", "uh", "hmm")

    fun arreglar(oido: String, idioma: String): String {
        val t = oido.trim().replace(Regex("\\s+"), " ")
        if (t.isEmpty() || (idioma == "en" && t in RUIDO)) return ""
        val frase = t.replaceFirstChar { it.uppercase() }
        return when {
            idioma == "es" && PREGUNTA_ES.matches(t) -> "¿$frase?"
            idioma == "en" && PREGUNTA_EN.matches(t) -> "$frase?"
            else -> "$frase."
        }.let { if (idioma == "en") it.replace(Regex("\\bi\\b"), "I") else it }
    }
}
