package seg3x02.carhms.infrastructure.notifications

object NotificationSubjects {
    fun forKind(kind: String): String = when (kind) {
        "confirmation" -> "Inscription confirmee"
        "liste-attente" -> "Inscription en liste d'attente"
        "promotion" -> "Une place s'est liberee: inscription confirmee"
        "annulation" -> "Randonnee annulee"
        "rappel" -> "Rappel de randonnee"
        else -> kind
    }
}
