package seg3x02.carhms.domain.hikers

import java.time.LocalDate
import java.time.LocalDateTime

class Hiker(
    val id: HikerId,
    val email: EmailAddress,
    name: PersonName,
    phone: PhoneNumber,
    homeAddress: HomeAddress,
    val dateOfBirth: DateOfBirth,
    emergencyContact: EmergencyContact,
    skillLevel: Difficulty,
    val waiver: WaiverAcceptance,
) {
    var name: PersonName = name
        private set

    var phone: PhoneNumber = phone
        private set

    var homeAddress: HomeAddress = homeAddress
        private set

    var emergencyContact: EmergencyContact = emergencyContact
        private set

    var skillLevel: Difficulty = skillLevel
        private set

    var membershipStatus: MembershipStatus = MembershipStatus.INITIAL
        private set

    private val membershipChanges = mutableListOf<MembershipChange>()
    private var certificationRegistration: CertificationRegistration? = null

    init {
        require(!dateOfBirth.isMinorOn(waiver.acceptedOn) || waiver.isSignedByGuardian) {
            "A hiker under ${DateOfBirth.ADULT_AGE} needs a legal guardian to accept the waiver"
        }
    }

    val membershipHistory: List<MembershipChange>
        get() = membershipChanges.toList()

    internal val persistedCertification: CertificationRegistration?
        get() = certificationRegistration

    val certification: LeaderCertification?
        get() = certificationRegistration?.certification

    val isOrganizer: Boolean
        get() = certificationRegistration != null

    val canSignUpForHikes: Boolean
        get() = membershipStatus.allowsSignUp

    fun ageOn(today: LocalDate): Int = dateOfBirth.ageOn(today)

    fun isMinorOn(today: LocalDate): Boolean = dateOfBirth.isMinorOn(today)

    fun canJoinHikeOfDifficulty(trail: Difficulty): Boolean =
        canSignUpForHikes && skillLevel.permitsHikeOfDifficulty(trail)

    fun canOrganizeHikeOfDifficulty(trail: Difficulty, on: LocalDate): Boolean {
        val held = certification ?: return false
        return canSignUpForHikes && held.isValidOn(on) && held.permitsHikeOfDifficulty(trail)
    }

    fun updateInfo(
        name: PersonName? = null,
        phone: PhoneNumber? = null,
        homeAddress: HomeAddress? = null,
        emergencyContact: EmergencyContact? = null,
        skillLevel: Difficulty? = null,
    ) {
        this.name = name ?: this.name
        this.phone = phone ?: this.phone
        this.homeAddress = homeAddress ?: this.homeAddress
        this.emergencyContact = emergencyContact ?: this.emergencyContact
        this.skillLevel = skillLevel ?: this.skillLevel
    }

    fun changeMembershipStatus(
        membershipStatus: MembershipStatus,
        actor: EmailAddress,
        occurredAt: LocalDateTime,
    ): MembershipChange {
        val change = MembershipChange(this.membershipStatus, membershipStatus, actor, occurredAt)
        this.membershipStatus = membershipStatus
        membershipChanges.add(change)
        return change
    }

    fun registerCertification(
        certification: LeaderCertification,
        actor: EmailAddress,
        occurredAt: LocalDateTime,
    ): LeaderCertification {
        require(certification.isValidOn(occurredAt.toLocalDate())) {
            "Certification ${certification.number} is not valid on ${occurredAt.toLocalDate()}"
        }
        certificationRegistration = CertificationRegistration(certification, actor, occurredAt)
        return certification
    }
}

data class MembershipChange(
    val from: MembershipStatus,
    val to: MembershipStatus,
    val actor: EmailAddress,
    val occurredAt: LocalDateTime,
)

data class CertificationRegistration(
    val certification: LeaderCertification,
    val actor: EmailAddress,
    val occurredAt: LocalDateTime,
)
