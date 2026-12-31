package com.gust4av033.appcopilotomoto

import java.text.Normalizer
import java.util.Locale

enum class TestIntent { MEDIA_NEXT, MEDIA_PREVIOUS, MEDIA_PLAY, MEDIA_PAUSE, MEDIA_SEARCH, RESET_MUSIC_PLAYER, MUSIC_CONTEXT, BATTERY_CONTEXT, VOLUME_UP, VOLUME_DOWN, VOLUME_SET, OPEN_APP, OPEN_CONTACT_CHAT, DRAFT_CONTACT_MESSAGE, CALL_SELECTED, CALL_NAMED, CONFIRM_CALL, STOP_TTS, CANCEL, STOP_SESSION, SWITCH_MODE, OPEN_ASSISTANT, NAVIGATE, SEARCH_PLACE, NEXT_TURN, HOW_LONG, TRIP_STATUS, NAVIGATION_REQUEST_STATUS, UNKNOWN }

data class VolumeRequest(val amount: Int, val percent: Boolean)
data class RoutedCommand(
    val intent: TestIntent,
    val volume: VolumeRequest? = null,
    val contactName: String? = null,
    val appName: String? = null,
    val musicQuery: String? = null,
    val chatApp: ChatApp? = null,
    val audioMode: WakeAudioMode? = null,
    val messageText: String? = null,
    val navigationRequest: NavigationRequest? = null,
    val placeQuery: String? = null,
    val musicTitleInEnglish: Boolean = false,
    val navigationProvider: NavigationApp? = null,
    val musicPlayerName: String? = null
)

/** Las órdenes claras pasan por reglas locales; una frase desconocida no ejecuta nada. */
object MinimalIntentRouter {
    fun normalize(transcript: String): String =
        Normalizer.normalize(transcript.lowercase(Locale.ROOT), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .replace(Regex("[^a-z0-9 ]"), " ")
            .replace(Regex("\\s+"), " ").trim()

    private fun commandText(transcript: String): String = normalize(transcript)
        .replace(Regex("^(?:por favor |puedes |podrias |quiero que |please |can you |could you )+"), "")
        .replace(Regex("(?: por favor| gracias| please| thanks)+$"), "")
        .trim()

    /** Porcentaje explícito (0-100) o índice del control de Android (0-15). */
    fun requestedVolume(transcript: String): VolumeRequest? {
        val text = commandText(transcript)
        val percent = transcript.contains('%') || text.endsWith(" por ciento") || text.endsWith(" porciento") || text.endsWith(" percent")
        val withoutPercent = text.removeSuffix(" por ciento").removeSuffix(" porciento").removeSuffix(" percent")
        val number = Regex("^(?:(?:pon|pone|poner|ajusta|ajustar|fija|establece|set|adjust) )?(?:(?:el|the) )?(?:volumen|volume)(?: (?:a|al|en|to))? ([a-z0-9 ]+)$")
            .matchEntire(withoutPercent)?.groupValues?.get(1)?.trim() ?: return null
        val words = mapOf(
            "cero" to 0, "uno" to 1, "un" to 1, "dos" to 2, "tres" to 3,
            "cuatro" to 4, "cinco" to 5, "seis" to 6, "siete" to 7,
            "ocho" to 8, "nueve" to 9, "diez" to 10, "once" to 11,
            "doce" to 12, "trece" to 13, "catorce" to 14, "quince" to 15,
            "veinte" to 20, "treinta" to 30, "cuarenta" to 40,
            "cincuenta" to 50, "sesenta" to 60, "setenta" to 70,
            "ochenta" to 80, "noventa" to 90, "cien" to 100, "ciento" to 100,
            "zero" to 0, "one" to 1, "two" to 2, "three" to 3, "four" to 4, "five" to 5,
            "six" to 6, "seven" to 7, "eight" to 8, "nine" to 9, "ten" to 10,
            "eleven" to 11, "twelve" to 12, "thirteen" to 13, "fourteen" to 14, "fifteen" to 15,
            "twenty" to 20, "thirty" to 30, "forty" to 40, "fifty" to 50, "sixty" to 60,
            "seventy" to 70, "eighty" to 80, "ninety" to 90, "one hundred" to 100
        )
        val value = number.toIntOrNull() ?: words[number] ?: run {
            val parts = number.split(" y ")
            val tens = words[parts.first()]
            val ones = words[parts.last()]
            if (parts.size == 2 && tens != null && tens in 20..90 && tens % 10 == 0 &&
                ones != null && ones in 1..9) {
                tens + ones
            } else if (number.startsWith("veinti")) {
                words[number.removePrefix("veinti")]?.plus(20)
            } else null
        } ?: return null
        if (value !in 0..(if (percent) 100 else 15)) return null
        return VolumeRequest(value, percent)
    }

    fun requestedContact(transcript: String): String? {
        val spoken = commandText(transcript)
        val prefix = listOf("llama a ", "llamar a ", "llamale a ", "marcale a ", "haz una llamada a ", "hacer una llamada a ", "call ")
            .firstOrNull { spoken.startsWith(it) } ?: return null
        return spoken.removePrefix(prefix).takeIf { it.length >= 2 && it.any(Char::isLetter) }
    }

    fun requestedApp(transcript: String): String? {
        val spoken = commandText(transcript)
        if (Regex("^(?:abre|abrir|abrime|inicia|iniciar) (?:(?:el|un) )?chat(?: |$)").containsMatchIn(spoken) ||
            Regex("^(?:abre|abrir|abrime) (?:whatsapp|whats app|wasap|watsap)(?: business)? (?:con|de|para)(?: |$)").containsMatchIn(spoken)) return null
        val prefix = listOf("abre la aplicacion de ", "abre la aplicacion ",
            "abre la app de ", "abre la app ", "abrir la aplicacion ",
            "abre ", "abrir ", "abrime ", "inicia ", "iniciar ", "lanza ", "lanzar ", "usa ", "usar ", "open ", "launch ")
            .firstOrNull { spoken.startsWith(it) } ?: return null
        return spoken.removePrefix(prefix).takeIf { it.length >= 2 && it.any(Char::isLetter) }
    }

    /** Conserva el título original; las reglas de control tienen prioridad sobre la búsqueda. */
    private fun requestedSongRequest(transcript: String): Pair<String, String?>? {
        val spoken = transcript.trim()
            .replace(Regex("^(?:por favor[,\\s]+|puedes |podrias |podrías |quiero que |please |can you |could you )+", RegexOption.IGNORE_CASE), "")
            .replace(Regex("[,\\s]+(?:por favor|gracias|please|thanks)[.!?]*$", RegexOption.IGNORE_CASE), "")
        val match = Regex("^(?:pon|pone|poné|poneme|ponme|reproduce|reproducir|reproduci|reproducí|play|busca (?:la )?canci[oó]n|buscar (?:la )?canci[oó]n|search (?:for )?(?:the )?song)\\s+(.+)$",
            RegexOption.IGNORE_CASE).matchEntire(spoken) ?: return null
        val rawTitle = match.groupValues[1]
            .replace(Regex("^(?:(?:la|the) )?(?:cancion|canción|pista|song|track)\\s+", RegexOption.IGNORE_CASE), "")
            .trim().trim('"', '“', '”')
        val playerSuffix = Regex("^(.+?)\\s+(?:en|on)\\s+(Spotify|Poweramp|YouTube Music|Apple Music|VLC)$",
            RegexOption.IGNORE_CASE).matchEntire(rawTitle)
        val title = playerSuffix?.groupValues?.get(1)?.trim() ?: rawTitle
        val player = playerSuffix?.groupValues?.get(2)
        val normalized = normalize(title)
        val reserved = setOf("musica", "la musica", "pausa", "la pausa", "cancion", "la cancion", "pista", "la pista",
            "siguiente", "la siguiente", "siguiente cancion", "anterior", "la anterior", "anterior cancion",
            "cancelar", "silencio", "detener sesion")
        if (normalize(match.groupValues[1]).startsWith("modo ") || normalized in reserved ||
            normalized.startsWith("volumen") || normalized.startsWith("el volumen") ||
            normalized.startsWith("volume") || normalized.startsWith("the volume") || normalized.startsWith("la musica ") ||
            Regex("\\b(?:y|and) (?:llama|abre|sube|baja|cancela|deten|call|open|play|pause|stop)\\b").containsMatchIn(normalized)) return null
        return title.takeIf { it.length in 2..200 && it.any(Char::isLetterOrDigit) }?.let { it to player }
    }

    fun requestedSong(transcript: String): String? =
        if (pauseControl(commandText(transcript)) == null) requestedSongRequest(transcript)?.first else null

    private const val PLAYERS = "(spotify|poweramp|youtube music|apple music|vlc)"
    private const val PAUSE_VERBS = "(?:pausa|pausar|pausame|para|parar|detener|deten|detene|pause|stop)"
    private const val MEDIA_NOUN = "(?:(?:la |the )?(?:musica|cancion|pista|reproduccion|music|song|track))"
    private const val SET_PAUSE = "(?:pon|pone|poneme|ponme|poner|deja|dejar|deje)"
    private val pausePhrases = setOf("pausala", "pausalo", "pausarla", "pausarlo",
        "ponela en pausa", "ponlo en pausa", "ponla en pausa",
        "pon pausa", "en pausa", "para de reproducir", "para de sonar", "deja de sonar",
        "deja de reproducir", "music pause", "put on pause", "put music on pause", "put the music on pause")
    private val pauseWithoutPlayer = Regex("$PAUSE_VERBS(?: $MEDIA_NOUN)?|$SET_PAUSE(?: $MEDIA_NOUN)? en pausa")
    private val pauseWithPlayer = listOf(
        Regex("$PAUSE_VERBS(?: $MEDIA_NOUN)? (?:en |de |on |in )?$PLAYERS"),
        Regex("$SET_PAUSE (?:$MEDIA_NOUN (?:de |del |en )?)?$PLAYERS en pausa"),
        Regex("$SET_PAUSE(?: $MEDIA_NOUN)? en pausa (?:en |de )?$PLAYERS"),
        Regex("$PLAYERS (?:en pausa|pausa|pause)")
    )

    private fun pauseControl(normalized: String): PauseControl? {
        if (normalized in pausePhrases || pauseWithoutPlayer.matches(normalized)) return PauseControl(null)
        return pauseWithPlayer.firstNotNullOfOrNull { it.matchEntire(normalized)?.groupValues?.get(1) }
            ?.let(::PauseControl)
    }

    private data class PauseControl(val player: String?)

    private fun explicitMediaControl(normalized: String): Pair<TestIntent, String>? {
        val player = PLAYERS
        val match = Regex("^(siguiente(?: cancion| pista)?|anterior(?: cancion| pista)?|reanuda(?: (?:la )?musica)?|reproduce(?: (?:la )?musica)?) (?:en |de )?$player$")
            .matchEntire(normalized) ?: return null
        val intent = when {
            match.groupValues[1].startsWith("siguiente") -> TestIntent.MEDIA_NEXT
            match.groupValues[1].startsWith("anterior") -> TestIntent.MEDIA_PREVIOUS
            else -> TestIntent.MEDIA_PLAY
        }
        return intent to match.groupValues[2]
    }

    fun route(transcript: String): RoutedCommand {
        val normalized = commandText(transcript)
        val englishTitle = EnglishSongRequest.matches(normalized)
        val placeSearch = PlaceSearchParser.parseRequest(transcript)
        val placeQuery = placeSearch?.query
        val navigation = NavigationCommandParser.parse(normalized)
        val mode = TripModeCommands.parse(normalized)
        val volume = requestedVolume(transcript)
        val contact = requestedContact(transcript)
        val app = requestedApp(transcript)
        val pauseControl = pauseControl(normalized)
        val songRequest = if (pauseControl == null) requestedSongRequest(transcript) else null
        val song = songRequest?.first
        val mediaControl = explicitMediaControl(normalized)
        val chat = ContactChatParser.parse(normalized)
        val draft = ChatDraftParser.parse(transcript)
        val intent = when {
            normalized in setOf("que suena", "que cancion suena", "que musica suena", "que estoy escuchando") -> TestIntent.MUSIC_CONTEXT
            normalized in setOf("cuanta bateria me queda", "cuanta bateria tengo", "como esta mi bateria", "bateria restante") -> TestIntent.BATTERY_CONTEXT
            normalized in setOf("cual es el proximo giro", "proximo giro", "que indica waze", "que dice waze", "next turn", "what is the next turn") -> TestIntent.NEXT_TURN
            normalized in setOf("cuanto falta", "cuanto falta para llegar", "cuanto tiempo falta", "how long until arrival") -> TestIntent.HOW_LONG
            normalized in setOf("estado del viaje", "como va el viaje", "resumen del viaje", "trip status") -> TestIntent.TRIP_STATUS
            normalized in setOf("que destino pedi", "que destino solicite", "que ruta solicite",
                "que busqueda hice", "cual fue mi ultima solicitud de ruta", "a donde voy") -> TestIntent.NAVIGATION_REQUEST_STATUS
            mode != null -> TestIntent.SWITCH_MODE
            navigation != null -> TestIntent.NAVIGATE
            placeQuery != null -> TestIntent.SEARCH_PLACE
            normalized in setOf("abre asistente", "abrir asistente", "abre el asistente", "abrir el asistente",
                "abre copiloto", "abrir copiloto", "abre app copiloto") -> TestIntent.OPEN_ASSISTANT
            normalized in setOf("detener sesion", "terminar sesion", "finalizar sesion", "terminar viaje", "detener viaje", "stop trip", "end trip") -> TestIntent.STOP_SESSION
            normalized in setOf("callate", "silencio", "deja de hablar", "para de hablar", "quiet", "stop talking") -> TestIntent.STOP_TTS
            normalized in setOf("cancelar", "cancela", "olvidalo",
                "cancelar cancelar", "cancela cancela", "cancelar cancela", "cancela cancelar", "cancel", "never mind") -> TestIntent.CANCEL
            normalized in setOf("confirmar llamada", "confirma llamada", "confirmo la llamada", "confirmar la llamada", "llamar ahora", "confirm call") -> TestIntent.CONFIRM_CALL
            normalized in setOf("vuelve a mi reproductor", "volver a mi reproductor", "usa mi reproductor", "reproductor predeterminado") -> TestIntent.RESET_MUSIC_PLAYER
            pauseControl != null -> TestIntent.MEDIA_PAUSE
            mediaControl != null -> mediaControl.first
            normalized in setOf("llamar", "hacer llamada", "llamar al contacto", "llama al contacto") -> TestIntent.CALL_SELECTED
            contact != null -> TestIntent.CALL_NAMED
            volume != null -> TestIntent.VOLUME_SET
            draft != null -> TestIntent.DRAFT_CONTACT_MESSAGE
            chat != null -> TestIntent.OPEN_CONTACT_CHAT
            app != null -> TestIntent.OPEN_APP
            normalized in setOf("subir volumen", "sube volumen", "sube el volumen", "subir el volumen", "mas volumen", "volumen mas alto", "aumenta el volumen", "aumentar volumen", "volume up", "turn up the volume", "increase volume") -> TestIntent.VOLUME_UP
            normalized in setOf("bajar volumen", "baja volumen", "baja el volumen", "bajar el volumen", "menos volumen", "volumen mas bajo", "reduce el volumen", "disminuye el volumen", "volume down", "turn down the volume", "decrease volume") -> TestIntent.VOLUME_DOWN
            normalized in setOf("siguiente cancion", "siguiente pista", "pon la siguiente", "pasa a la siguiente", "salta la cancion", "siguiente", "next", "next song", "next track", "play next song", "cambia a la siguiente cancion", "pasa de cancion", "pon siguiente cancion", "pon la siguiente cancion") -> TestIntent.MEDIA_NEXT
            normalized in setOf("anterior cancion", "cancion anterior", "pista anterior", "anterior pista", "pon la anterior", "pasa a la anterior", "anterior", "previous", "previous song", "previous track", "play previous song", "regresa a la cancion anterior", "pon anterior cancion", "pon la cancion anterior") -> TestIntent.MEDIA_PREVIOUS
            normalized in setOf("reanudar", "reanuda", "reproducir", "reproduce", "play", "play music", "continue music", "resume music", "continuar musica", "pon la musica", "sigue la musica", "continua la musica") -> TestIntent.MEDIA_PLAY
            englishTitle || song != null -> TestIntent.MEDIA_SEARCH
            else -> TestIntent.UNKNOWN
        }
        return RoutedCommand(intent, if (intent == TestIntent.VOLUME_SET) volume else null,
            if (intent == TestIntent.CALL_NAMED) contact else if (intent == TestIntent.OPEN_CONTACT_CHAT) chat?.contactName
                else if (intent == TestIntent.DRAFT_CONTACT_MESSAGE) draft?.recipient?.contactName else null,
            if (intent == TestIntent.OPEN_APP) app else null,
            if (intent == TestIntent.MEDIA_SEARCH && !englishTitle) song else null,
            if (intent == TestIntent.OPEN_CONTACT_CHAT) chat?.app else if (intent == TestIntent.DRAFT_CONTACT_MESSAGE) draft?.recipient?.app else null,
            if (intent == TestIntent.SWITCH_MODE) mode else null,
            if (intent == TestIntent.DRAFT_CONTACT_MESSAGE) draft?.text else null,
            if (intent == TestIntent.NAVIGATE) navigation else null,
            if (intent == TestIntent.SEARCH_PLACE) placeQuery else null,
            intent == TestIntent.MEDIA_SEARCH && englishTitle,
            if (intent == TestIntent.SEARCH_PLACE) placeSearch?.provider
                else if (intent == TestIntent.NAVIGATE) NavigationCommandParser.explicitProvider(normalized)
                else null,
            if (intent == TestIntent.MEDIA_SEARCH) songRequest?.second
            else if (intent == TestIntent.MEDIA_PAUSE) pauseControl?.player
            else mediaControl?.second)
    }

    fun resolve(transcript: String): TestIntent = route(transcript).intent
}


