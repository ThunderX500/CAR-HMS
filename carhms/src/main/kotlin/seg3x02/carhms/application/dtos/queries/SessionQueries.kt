package seg3x02.carhms.application.dtos.queries

import java.time.LocalDate

/** Commande Se connecter. Le mot de passe ne quitte jamais la couche applicative. */
data class SignInQuery(val email: String, val password: String)

/** Commande Se deconnecter. */
data class SignOutQuery(val email: String)

/**
 * Commande Generer un rapport d'utilisation des sentiers. La periode est
 * inclusive; `trailName` restreint le rapport a un seul sentier.
 */
data class TrailUsageReportQuery(
    val from: LocalDate,
    val to: LocalDate,
    val trailName: String? = null,
    val requestedBy: String,
)
