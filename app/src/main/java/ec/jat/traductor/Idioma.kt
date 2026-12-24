package ec.jat.traductor

/** Todo lo que cambia de un idioma a otro. Para sumar un idioma se agrega aquí. */
class Idioma(
    val codigo: String,
    val nombre: String,
    val paises: List<String>,           // acento preferido para leer en voz alta
    val archivo: String,                // modelo de voz, en Releases "modelos-voz"
    val bytes: Long,
    val sha256: String,
    val t: Textos,
)

/** Lo que lee cada persona en su lado, en su idioma. */
class Textos(
    val quien: String, val hablar: String, val espera: String, val oyendo: String, val escribir: String, val vacio: String,
    val traducir: String, val cancelar: String, val nada: String, val sinModelo: String, val sinMicro: String, val sinVoz: String, val falla: String,
)

val ES = Idioma(
    "es", "Español", listOf("US", "MX", "EC", "CO", "ES"), "vosk-model-small-es-0.42", 39817833,
    "09b239888f633ef2f0b4e09736e3d9936acfd810bc65d53fad45261762c6511f",
    Textos("YO", "Hablar", "Un momento…", "Te escucho", "Escribir", "Toca Hablar y di algo.", "Traducir", "Cancelar",
        "No te oí. Toca Hablar y prueba otra vez.", "Falta bajar la voz. Mientras tanto, puedes escribir.",
        "No pude usar el micrófono. Puedes escribir.", "Tu celular no tiene guardada la voz para leer esto. Muéstrale la pantalla.", "No se pudo traducir. Toca Más y luego Lo guardado."),
)
val EN = Idioma(
    "en", "English", listOf("US", "GB"), "vosk-model-small-en-us-0.15", 41205931,
    "30f26242c4eb449f948e42cb302dd7a686cb29a3423a8367f99ff41780942498",
    Textos("GUEST", "Speak", "One moment…", "Listening", "Write", "Tap Speak and say something.", "Translate", "Cancel",
        "I didn't hear you. Tap Speak and try again.", "The voice is not downloaded yet. You can write.",
        "I couldn't use the microphone. You can write.", "This phone has no voice to read this aloud. Please show the screen.", "Could not translate."),
)
val IDIOMAS = listOf(ES, EN)
