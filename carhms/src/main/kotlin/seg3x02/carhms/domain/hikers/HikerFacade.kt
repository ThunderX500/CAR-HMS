package seg3x02.carhms.domain.hikers

import seg3x02.carhms.domain.DomainEventEmitter
import seg3x02.carhms.domain.DomainStateChange
import java.time.Clock
import java.time.LocalDateTime

class HikerFacade(private val factory: HikerFactory,
                  private val repository: HikerRepository,
                  private val clock: Clock,
                  private val events: DomainEventEmitter) {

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
        emit(hiker.id, "HikerRegistered", null, hiker.membershipStatus.label)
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
        val before = listOf(hiker.name, hiker.phone, hiker.homeAddress, hiker.emergencyContact, hiker.skillLevel)
        hiker.updateInfo(name, phone, homeAddress, emergencyContact, skillLevel)
        repository.save(hiker)
        if (before != listOf(hiker.name, hiker.phone, hiker.homeAddress, hiker.emergencyContact, hiker.skillLevel)) {
            emit(hiker.id, "HikerInfoUpdated")
        }
        return hiker
    }

    fun updateMembershipStatus(
        hikerId: HikerId,
        membershipStatus: MembershipStatus,
        updatedBy: EmailAddress,
    ): Hiker {
        val hiker = requireHiker(hikerId)
        val change = hiker.changeMembershipStatus(membershipStatus, updatedBy, LocalDateTime.now(clock))
        repository.save(hiker)
        if (change.from != change.to) emit(hiker.id, "MembershipStatusChanged", change.from.label, change.to.label)
        return hiker
    }

    fun registerLeaderCertification(
        hikerId: HikerId,
        certification: LeaderCertification,
        registeredBy: EmailAddress,
    ): Hiker {
        val hiker = requireHiker(hikerId)
        val before = hiker.certification
        hiker.registerCertification(certification, registeredBy, LocalDateTime.now(clock))
        repository.save(hiker)
        if (before != certification) emit(hiker.id, "LeaderCertificationRegistered")
        return hiker
    }

    private fun emit(id: HikerId, operation: String, from: String? = null, to: String? = null) {
        events.emit(DomainStateChange(id.value, operation, LocalDateTime.now(clock),
            previousState = from, newState = to))
    }

    fun findByEmail(email: EmailAddress): Hiker? = repository.findByEmail(email)

    private fun requireHiker(hikerId: HikerId): Hiker =
        repository.findById(hikerId)
            ?: throw NoSuchElementException("Unknown hiker: $hikerId")
}
