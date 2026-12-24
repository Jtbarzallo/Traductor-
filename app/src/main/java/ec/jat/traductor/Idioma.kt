package ec.jat.traductor

/** Todo lo que cambia de un idioma a otro. Para sumar un idioma se agrega aquí y en assets/frases.tsv. */
class Idioma(
    val codigo: String,
    val nombre: String,                 // como lo escribe quien lo habla
    val enEspanol: String,
    val paises: List<String>,           // acento preferido para leer en voz alta
    val archivo: String,                // modelo de voz, en Releases "modelos-voz"
    val bytes: Long,
    val sha256: String,
    val t: Textos,
    val camara: Boolean = true,         // la cámara solo lee letras latinas
)

/** Lo que lee cada persona en su lado, en su idioma. */
class Textos(
    val quien: String, val hablar: String, val espera: String, val oyendo: String, val escribir: String, val vacio: String,
    val traducir: String, val cancelar: String, val nada: String, val sinModelo: String, val sinMicro: String, val sinVoz: String,
    val falla: String, val repetir: String, val cerrar: String,
)

val ES = Idioma(
    "es", "Español", "español", listOf("US", "MX", "EC", "CO", "ES"), "vosk-model-small-es-0.42", 39817833,
    "09b239888f633ef2f0b4e09736e3d9936acfd810bc65d53fad45261762c6511f",
    Textos("YO", "Hablar", "Un momento…", "Te escucho", "Escribir", "Toca Hablar y di algo.",
        "Traducir", "Cancelar", "No te oí. Toca Hablar y prueba otra vez.", "Falta bajar la voz. Mientras tanto, puedes escribir.",
        "No pude usar el micrófono. Puedes escribir.", "Tu celular no tiene guardada la voz para leer esto. Muéstrale la pantalla.", "No se pudo traducir. Toca Más y luego Lo guardado.", "Repetir", "Cerrar"),
)
val EN = Idioma(
    "en", "English", "inglés", listOf("US", "GB"), "vosk-model-small-en-us-0.15", 41205931,
    "30f26242c4eb449f948e42cb302dd7a686cb29a3423a8367f99ff41780942498",
    Textos("GUEST", "Speak", "One moment…", "Listening", "Write", "Tap Speak and say something.",
        "Translate", "Cancel", "I didn't hear you. Tap Speak and try again.", "The voice is not downloaded yet. You can write.",
        "I couldn't use the microphone. You can write.", "This phone has no voice to read this aloud. Please show the screen.", "Could not translate.", "Repeat", "Close"),
)
val PT = Idioma(
    "pt", "Português", "portugués", listOf("BR", "PT"), "vosk-model-small-pt-0.3", 32453112,
    "6e1ce909032e1afa7a88e68a3d628ecafff302bdf195befab308826c395e93b7",
    Textos("CONVIDADO", "Falar", "Um momento…", "Ouvindo", "Escrever", "Toque em Falar e diga algo.",
        "Traduzir", "Cancelar", "Não ouvi. Toque em Falar e tente de novo.", "A voz ainda não foi baixada. Você pode escrever.",
        "Não consegui usar o microfone. Você pode escrever.", "Este celular não tem voz para ler isto. Mostre a tela.", "Não foi possível traduzir.", "Repetir", "Fechar"),
)
val FR = Idioma(
    "fr", "Français", "francés", listOf("FR", "CA"), "vosk-model-small-fr-0.22", 42233323,
    "cabf6180e177eb9b3a9a9d43a437bd5e549f3a7d09525e5d69a3fed787be12ad",
    Textos("INVITÉ", "Parler", "Un instant…", "J'écoute", "Écrire", "Touchez Parler et dites quelque chose.",
        "Traduire", "Annuler", "Je n'ai rien entendu. Touchez Parler et réessayez.", "La voix n'est pas encore téléchargée. Vous pouvez écrire.",
        "Impossible d'utiliser le micro. Vous pouvez écrire.", "Ce téléphone n'a pas de voix pour lire ceci. Montrez l'écran.", "Traduction impossible.", "Répéter", "Fermer"),
)
val IT = Idioma(
    "it", "Italiano", "italiano", listOf("IT"), "vosk-model-small-it-0.22", 49665141,
    "9ec65e75861d1c6c2e457cccd932705340dcdf233f5b239f00733b4de0bf3267",
    Textos("OSPITE", "Parla", "Un momento…", "Ti ascolto", "Scrivi", "Tocca Parla e di' qualcosa.",
        "Traduci", "Annulla", "Non ho sentito. Tocca Parla e riprova.", "La voce non è ancora scaricata. Puoi scrivere.",
        "Non riesco a usare il microfono. Puoi scrivere.", "Questo telefono non ha una voce per leggere. Mostra lo schermo.", "Traduzione non riuscita.", "Ripeti", "Chiudi"),
)
val DE = Idioma(
    "de", "Deutsch", "alemán", listOf("DE", "AT", "CH"), "vosk-model-small-de-0.15", 46499967,
    "b7e53c90b1f0a38456f4cd62b366ecd58803cd97cd42b06438e2c131713d5e43",
    Textos("GAST", "Sprechen", "Einen Moment…", "Ich höre zu", "Schreiben", "Tippen Sie auf Sprechen und sagen Sie etwas.",
        "Übersetzen", "Abbrechen", "Ich habe nichts gehört. Tippen Sie erneut auf Sprechen.", "Die Stimme ist noch nicht geladen. Sie können schreiben.",
        "Das Mikrofon geht nicht. Sie können schreiben.", "Dieses Handy hat keine Stimme zum Vorlesen. Zeigen Sie bitte den Bildschirm.", "Übersetzung nicht möglich.", "Wiederholen", "Schließen"),
)
val ZH = Idioma(
    "zh", "中文", "chino", listOf("CN", "TW"), "vosk-model-small-cn-0.22", 43898754,
    "3af8b0e7e0f835ae9d414ce5df580237a3cfb08d586c9fbbb0f7ff29ad5b14ba",
    Textos("客人", "说话", "请稍等…", "正在听", "写字", "点击“说话”，然后说。",
        "翻译", "取消", "没有听到。请再点“说话”试一次。", "语音还没有下载。您可以写字。",
        "无法使用麦克风。您可以写字。", "这部手机没有朗读语音，请给对方看屏幕。", "无法翻译。", "重复", "关闭"), camara = false,
)
val JA = Idioma(
    "ja", "日本語", "japonés", listOf("JP"), "vosk-model-small-ja-0.22", 49704573,
    "efa092d280153a77615e9e0c7d7283e93e600de3d19d3bec686c57ef19d52eac",
    Textos("ゲスト", "話す", "お待ちください…", "聞いています", "書く", "「話す」を押して話してください。",
        "翻訳", "キャンセル", "聞こえませんでした。もう一度「話す」を押してください。", "音声はまだダウンロードされていません。文字で書けます。",
        "マイクを使えません。文字で書けます。", "この電話には読み上げ音声がありません。画面を見せてください。", "翻訳できませんでした。", "もう一度", "閉じる"), camara = false,
)
val KO = Idioma(
    "ko", "한국어", "coreano", listOf("KR"), "vosk-model-small-ko-0.22", 86914329,
    "eea36124087fed26c59996a4761519458e3bd185e8ea9d9865ad8760c4a1d989",
    Textos("손님", "말하기", "잠시만요…", "듣고 있어요", "쓰기", "말하기를 누르고 말씀하세요.",
        "번역", "취소", "못 들었어요. 말하기를 눌러 다시 해 보세요.", "음성이 아직 다운로드되지 않았어요. 글로 쓸 수 있어요.",
        "마이크를 사용할 수 없어요. 글로 쓸 수 있어요.", "이 전화에는 읽어 줄 음성이 없어요. 화면을 보여 주세요.", "번역할 수 없어요.", "다시", "닫기"), camara = false,
)
val RU = Idioma(
    "ru", "Русский", "ruso", listOf("RU"), "vosk-model-small-ru-0.22", 46236750,
    "961d5ff98a17f4aa6de69864d0aa71fa5bac682301d2b5d17a3f24c5c99a46d4",
    Textos("ГОСТЬ", "Говорить", "Минутку…", "Слушаю", "Писать", "Нажмите «Говорить» и скажите что-нибудь.",
        "Перевести", "Отмена", "Я ничего не услышал. Нажмите «Говорить» ещё раз.", "Голос ещё не загружен. Можно писать.",
        "Микрофон не работает. Можно писать.", "В этом телефоне нет голоса для чтения. Покажите экран.", "Не удалось перевести.", "Повторить", "Закрыть"), camara = false,
)

val IDIOMAS = listOf(ES, EN, PT, FR, IT, DE, ZH, JA, KO, RU)
/** Con quién se puede conversar: todos menos el español. */
val INVITADOS = IDIOMAS - ES
fun invitado(codigo: String) = INVITADOS.firstOrNull { it.codigo == codigo } ?: EN
