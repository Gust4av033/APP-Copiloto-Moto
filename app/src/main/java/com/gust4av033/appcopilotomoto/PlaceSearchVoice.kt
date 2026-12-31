package com.gust4av033.appcopilotomoto

internal enum class PlaceChoice { CONFIRM, NEXT, CANCEL, UNKNOWN }

/** Solo confirma el resultado que se acaba de leer. */
internal object PlaceChoiceRouter {
    fun resolve(heard: String?): PlaceChoice = when (heard?.let(MinimalIntentRouter::normalize)) {
        "si", "ese", "esa", "ese lugar", "usa ese", "usalo", "confirmar", "confirmo" -> PlaceChoice.CONFIRM
        "siguiente", "el siguiente", "siguiente resultado", "otro", "otra", "otra opcion" -> PlaceChoice.NEXT
        "no", "cancelar", "cancela", "cancel", "ninguno", "olvidalo" -> PlaceChoice.CANCEL
        else -> PlaceChoice.UNKNOWN
    }
}
