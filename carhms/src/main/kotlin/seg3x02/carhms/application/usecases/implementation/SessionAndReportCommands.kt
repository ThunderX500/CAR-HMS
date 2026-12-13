package seg3x02.carhms.application.usecases.implementation

import seg3x02.carhms.application.dtos.queries.SignInQuery
import seg3x02.carhms.application.dtos.queries.SignOutQuery
import seg3x02.carhms.application.dtos.queries.TrailUsageReportQuery
import seg3x02.carhms.application.dtos.responses.SessionDTO
import seg3x02.carhms.application.dtos.responses.TrailUsageReportDTO
import seg3x02.carhms.application.dtos.responses.TrailUsageRow
import seg3x02.carhms.application.services.AdministratorService
import seg3x02.carhms.application.services.CredentialService
import seg3x02.carhms.application.usecases.ManageSession
import seg3x02.carhms.application.usecases.ReportTrailUsage
import seg3x02.carhms.domain.hikeevents.HikeEvent
import seg3x02.carhms.domain.hikeevents.HikeEventsFacade
import seg3x02.carhms.domain.hikeevents.HikeStatus
import kotlin.math.round

/**
 * Cas d'utilisation Se connecter / Se deconnecter, realises au-dessus du port
 * `CredentialService`.
 *
 * Classe distincte de `ContractUseCases` a dessein : ajouter un parametre au
 * constructeur de celle-ci casserait le point d'appel des contrats Cucumber.
 */
class SessionCommands(
    private val credentials: CredentialService = CredentialService.DENY_ALL,
) : ManageSession {

    override fun signIn(query: SignInQuery): SessionDTO {
        require(query.email.isNotBlank() && query.password.isNotBlank()) {
            "Courriel et mot de passe obligatoires"
        }
        // Un echec ne revele jamais si le compte existe (attribut de qualite :
        // authentification). SecurityException est traduite en 401 par l'adaptateur.
        val roles = credentials.authenticate(query.email, query.password)
            ?: throw SecurityException("Identifiants invalides")
        return SessionDTO(query.email, roles, authenticated = true)
    }

    override fun signOut(query: SignOutQuery): SessionDTO {
        credentials.invalidate(query.email)
        return SessionDTO(query.email, emptySet(), authenticated = false)
    }
}

/**
 * Cas d'utilisation Generer un rapport d'utilisation des sentiers. Reserve aux
 * administrateurs.
 */
class TrailUsageReportCommand(
    private val hikes: HikeEventsFacade,
    private val administrators: AdministratorService,
) : ReportTrailUsage {

    override fun generateTrailUsageReport(query: TrailUsageReportQuery): TrailUsageReportDTO {
        check(administrators.isAdmin(query.requestedBy)) { "Administrateur requis" }
        require(!query.from.isAfter(query.to)) { "Periode invalide" }

        val rows = hikes.listHikes()
            .filter { it.schedule.date >= query.from && it.schedule.date <= query.to }
            .filter { query.trailName == null || it.trail.name.equals(query.trailName, ignoreCase = true) }
            .groupBy { it.trail.name }
            .map { (trail, onTrail) -> row(trail, onTrail) }
            .sortedByDescending { it.participants }

        return TrailUsageReportDTO(query.from, query.to, rows)
    }

    private fun row(trail: String, onTrail: List<HikeEvent>): TrailUsageRow {
        val (cancelled, held) = onTrail.partition { it.status == HikeStatus.CANCELLED }
        val participants = held.sumOf { it.occupancy.confirmedCount }
        val offeredPlaces = held.sumOf { it.capacity.capacity }
        return TrailUsageRow(
            trail = trail,
            hikesHeld = held.size,
            hikesCancelled = cancelled.size,
            participants = participants,
            averageFillRate = if (offeredPlaces == 0) 0.0 else {
                round(participants.toDouble() / offeredPlaces * 100) / 100
            },
        )
    }
}
