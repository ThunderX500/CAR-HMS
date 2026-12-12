package seg3x02.carhms.application.usecases.implementation

import seg3x02.carhms.application.dtos.queries.RegisterHikerQuery
import seg3x02.carhms.application.usecases.RegisterHiker
import seg3x02.carhms.domain.hikers.*
import java.time.Clock
import java.time.LocalDate

/** The existing invitation/waiver rules, shared by the contract and production registration. */
class RegistrationCommand(private val hikers: HikerFacade, private val clock: Clock) : RegisterHiker {
    override fun registerHiker(query: RegisterHikerQuery): HikerId {
        require(query.waiverAccepted) { "La decharge doit etre acceptee" }
        val dob = DateOfBirth(query.dateOfBirth)
        val waiver = WaiverAcceptance.accept(dob, LocalDate.now(clock), query.legalGuardianName)
        val skill = when (query.skillLevel.trim().lowercase()) {
            "debutant" -> Difficulty.EASY
            "intermediaire" -> Difficulty.MODERATE
            else -> Difficulty.fromLabel(query.skillLevel)
                ?: throw IllegalArgumentException("Niveau inconnu")
        }
        return hikers.registerHiker(query.invitationCode, EmailAddress(query.email),
            PersonName(query.firstName, query.lastName), PhoneNumber(query.phoneNumber),
            HomeAddress(query.homeAddress), dob,
            EmergencyContact(query.emergencyContactName, PhoneNumber(query.emergencyContactPhone)), skill, waiver)
    }
}
