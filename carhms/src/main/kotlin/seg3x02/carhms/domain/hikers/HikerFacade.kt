package seg3x02.carhms.domain.hikers

import java.time.Clock
import java.time.LocalDateTime

class HikerFacade(private val factory: HikerFactory,
                  private val repository: HikerRepository,
                  private val clock: Clock = Clock.systemDefaultZone()) {

    fun registerHiker(
        invitationCode: String,
        email: EmailAddress,
        name: PersonName,
        phone: PhoneNumber,
        homeAddress: HomeAddress,
        dateOfBirth: DateOfBirth,
        emergencyContact: EmergencyContact,
        skillLevel: Difficulty,
        waiver: WaiverAcceptance,
    ): HikerId {
        require(invitationCode.isNotBlank()) { "An invitation code is mandatory" }
        require(repository.findByEmail(email) == null) {
            "A hiker is already registered with $email"
        }
        val hiker = factory.createHiker(
            email,
            name,
            phone,
            homeAddress,
            dateOfBirth,
            emergencyContact,
            skillLevel,
            waiver,
        )
        repository.save(hiker)
        return hiker.id
    }

    fun viewHikerDetails(
        hikerId: HikerId,
        requestedBy: EmailAddress,
    ): Hiker = requireHiker(hikerId)

    fun updateHikerInfo(
        hikerId: HikerId,
        name: PersonName? = null,
        phone: PhoneNumber? = null,
        homeAddress: HomeAddress? = null,
        emergencyContact: EmergencyContact? = null,
        skillLevel: Difficulty? = null,
    ): Hiker {
        val hiker = requireHiker(hikerId)
        hiker.updateInfo(name, phone, homeAddress, emergencyContact, skillLevel)
        repository.save(hiker)
        return hiker
    }

    fun updateMembershipStatus(
        hikerId: HikerId,
        membershipStatus: MembershipStatus,
        updatedBy: EmailAddress,
    ): Hiker {
        val hiker = requireHiker(hikerId)
        hiker.changeMembershipStatus(membershipStatus, updatedBy, LocalDateTime.now(clock))
        repository.save(hiker)
        return hiker
    }

    fun registerLeaderCertification(
        hikerId: HikerId,
        certification: LeaderCertification,
        registeredBy: EmailAddress,
    ): Hiker {
        val hiker = requireHiker(hikerId)
        hiker.registerCertification(certification, registeredBy, LocalDateTime.now(clock))
        repository.save(hiker)
        return hiker
    }

    fun findByEmail(email: EmailAddress): Hiker? = repository.findByEmail(email)

    private fun requireHiker(hikerId: HikerId): Hiker =
        repository.findById(hikerId)
            ?: throw NoSuchElementException("Unknown hiker: $hikerId")
}
