package seg3x02.carhms.application.usecases.implementation

import seg3x02.carhms.application.dtos.queries.*
import seg3x02.carhms.application.services.AdministratorService
import seg3x02.carhms.application.usecases.UpdateHiker
import seg3x02.carhms.domain.hikers.*

/** Shared application commands; callers must supply an authenticated actor, not a client-asserted identity. */
class ProfileCommands(private val hikers: HikerFacade, private val administrators: AdministratorService) : UpdateHiker {
    private fun hiker(email: String): Hiker = hikers.findByEmail(EmailAddress(email))
        ?: throw NoSuchElementException("Randonneur inconnu")
    private fun authorized(requester: String, target: String) {
        check(requester == target || administrators.isAdmin(requester)) { "Acces non autorise" }
    }
    private fun difficulty(label: String): Difficulty = when (label.trim().lowercase()) {
        "debutant" -> Difficulty.EASY
        "intermediaire" -> Difficulty.MODERATE
        else -> Difficulty.fromLabel(label) ?: throw IllegalArgumentException("Niveau inconnu")
    }
    override fun viewHikerDetails(query: HikerDetailsQuery): Hiker {
        authorized(query.requestedBy, query.hikerEmail)
        return hikers.viewHikerDetails(hiker(query.hikerEmail).id, EmailAddress(query.requestedBy))
    }
    override fun updateHikerInfo(query: UpdateHikerInfoQuery): Hiker {
        authorized(query.requestedBy, query.hikerEmail)
        val target = hiker(query.hikerEmail)
        val name = if (query.firstName != null || query.lastName != null)
            PersonName(query.firstName ?: target.name.firstName, query.lastName ?: target.name.lastName) else null
        val emergency = if (query.emergencyContactName != null || query.emergencyContactPhone != null)
            EmergencyContact(query.emergencyContactName ?: target.emergencyContact.name,
                query.emergencyContactPhone?.let { PhoneNumber(it) } ?: target.emergencyContact.phone) else null
        return hikers.updateHikerInfo(target.id, name, query.phoneNumber?.let { PhoneNumber(it) },
            query.homeAddress?.let { HomeAddress(it) }, emergency, query.skillLevel?.let(::difficulty))
    }
    override fun updateMembershipStatus(query: UpdateMembershipStatusQuery): Hiker {
        check(administrators.isAdmin(query.updatedBy)) { "Administrateur requis" }
        val status = MembershipStatus.fromLabel(query.membershipStatus)
            ?: throw IllegalArgumentException("Statut inconnu")
        return hikers.updateMembershipStatus(hiker(query.hikerEmail).id, status, EmailAddress(query.updatedBy))
    }
    override fun registerLeaderCertification(query: RegisterLeaderCertificationQuery): Hiker {
        check(administrators.isAdmin(query.registeredBy)) { "Administrateur requis" }
        val level = Difficulty.fromLabel(query.organizerLevel)
            ?: throw IllegalArgumentException("Niveau inconnu")
        return hikers.registerLeaderCertification(hiker(query.hikerEmail).id,
            LeaderCertification(CertificationNumber(query.certificateNumber),
                CertificationValidity(query.issueDate, query.expiryDate), level), EmailAddress(query.registeredBy))
    }
}
