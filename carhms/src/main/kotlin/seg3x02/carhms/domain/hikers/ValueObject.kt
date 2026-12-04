package seg3x02.carhms.domain.hikers

import java.time.LocalDate
import java.time.temporal.ChronoUnit

@JvmInline
value class HikerId(val value: String) {
    init {
        require(value.isNotBlank()) { "HikerId cannot be blank" }
    }

    override fun toString(): String = value
}

@JvmInline
value class EmailAddress(val value: String) {
    init {
        require(PATTERN.matches(value)) { "Invalid email address: $value" }
    }

    override fun toString(): String = value

    companion object {
        private val PATTERN = Regex("""^[^@\s]+@[^@\s]+\.[^@\s]+$""")
    }
}

data class PersonName(val firstName: String, val lastName: String) {
    init {
        require(firstName.isNotBlank()) { "First name cannot be blank" }
        require(lastName.isNotBlank()) { "Last name cannot be blank" }
    }

    val fullName: String
        get() = "${firstName.trim()} ${lastName.trim()}"

    override fun toString(): String = fullName
}

@JvmInline
value class PhoneNumber(val value: String) {
    init {
        require(value.count { it.isDigit() } == DIGITS) {
            "Invalid phone number: $value"
        }
        require(value.none { !it.isDigit() && it !in SEPARATORS }) {
            "Invalid phone number: $value"
        }
    }

    val digits: String
        get() = value.filter { it.isDigit() }

    override fun toString(): String = value

    companion object {
        const val DIGITS = 10
        private const val SEPARATORS = " ()-.+"
    }
}

@JvmInline
value class HomeAddress(val value: String) {
    init {
        require(value.isNotBlank()) { "Home address cannot be blank" }
    }

    override fun toString(): String = value.trim()
}

@JvmInline
value class DateOfBirth(val value: LocalDate) {

    fun ageOn(today: LocalDate): Int {
        require(!today.isBefore(value)) { "Date of birth $value is after $today" }
        return ChronoUnit.YEARS.between(value, today).toInt()
    }

    fun isMinorOn(today: LocalDate): Boolean = ageOn(today) < ADULT_AGE

    override fun toString(): String = value.toString()

    companion object {
        const val ADULT_AGE = 18
    }
}

data class EmergencyContact(val name: String, val phone: PhoneNumber) {
    init {
        require(name.isNotBlank()) { "Emergency contact name cannot be blank" }
    }
}

enum class Difficulty(val rank: Int, val label: String) {
    EASY(1, "facile"),
    MODERATE(2, "modere"),
    DIFFICULT(3, "difficile"),
    VERY_DIFFICULT(4, "tres difficile"),
    ;

    fun permitsHikeOfDifficulty(trail: Difficulty): Boolean = trail.rank <= rank + MAX_STRETCH

    fun permitsOrganizing(trail: Difficulty): Boolean = trail.rank <= rank

    companion object {
        const val MAX_STRETCH = 1

        fun fromLabel(label: String): Difficulty? =
            entries.firstOrNull { it.label.equals(label.trim(), ignoreCase = true) }
    }
}

enum class MembershipStatus(val label: String) {
    ACTIVE("active"),
    EXPIRED("expiree"),
    SUSPENDED("suspendue"),
    ;

    val allowsSignUp: Boolean
        get() = this == ACTIVE

    companion object {
        val INITIAL: MembershipStatus = ACTIVE

        fun fromLabel(label: String): MembershipStatus? =
            entries.firstOrNull { it.label.equals(label.trim(), ignoreCase = true) }
    }
}

data class WaiverAcceptance(
    val acceptedOn: LocalDate,
    val legalGuardianName: String? = null,
) {
    init {
        require(legalGuardianName == null || legalGuardianName.isNotBlank()) {
            "Legal guardian name cannot be blank"
        }
    }

    val isSignedByGuardian: Boolean
        get() = legalGuardianName != null

    companion object {
        fun accept(
            dateOfBirth: DateOfBirth,
            acceptedOn: LocalDate,
            legalGuardianName: String? = null,
        ): WaiverAcceptance {
            require(!dateOfBirth.isMinorOn(acceptedOn) || !legalGuardianName.isNullOrBlank()) {
                "A hiker under ${DateOfBirth.ADULT_AGE} needs a legal guardian to accept the waiver"
            }
            return WaiverAcceptance(acceptedOn, legalGuardianName?.trim())
        }
    }
}

@JvmInline
value class CertificationNumber(val value: String) {
    init {
        require(value.isNotBlank()) { "Certification number cannot be blank" }
    }

    override fun toString(): String = value.trim()
}

data class CertificationValidity(val issuedOn: LocalDate, val expiresOn: LocalDate) {
    init {
        require(!expiresOn.isBefore(issuedOn)) {
            "Certification expiry $expiresOn cannot precede its issue date $issuedOn"
        }
    }

    fun isValidOn(date: LocalDate): Boolean = !date.isBefore(issuedOn) && !date.isAfter(expiresOn)
}

data class LeaderCertification(
    val number: CertificationNumber,
    val validity: CertificationValidity,
    val organizerLevel: Difficulty,
) {
    fun isValidOn(date: LocalDate): Boolean = validity.isValidOn(date)

    fun permitsHikeOfDifficulty(trail: Difficulty): Boolean = organizerLevel.permitsOrganizing(trail)
}
