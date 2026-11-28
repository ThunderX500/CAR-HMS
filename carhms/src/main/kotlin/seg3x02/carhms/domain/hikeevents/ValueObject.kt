package seg3x02.carhms.domain.hikeevents

import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

@JvmInline
value class HikeEventId(val value: String) {
    init {
        require(value.isNotBlank()) { "HikeEventId cannot be blank" }
    }

    override fun toString(): String = value
}

@JvmInline
value class SignUpId(val value: String) {
    init {
        require(value.isNotBlank()) { "SignUpId cannot be blank" }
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

data class HikerRef(val email: EmailAddress, val displayName: String) {
    init {
        require(displayName.isNotBlank()) { "Hiker display name cannot be blank" }
    }
}

data class OrganizerRef(val email: EmailAddress, val displayName: String) {
    init {
        require(displayName.isNotBlank()) { "Organizer display name cannot be blank" }
    }
}

enum class Difficulty(val rank: Int, val label: String) {
    EASY(1, "facile"),
    MODERATE(2, "modere"),
    DIFFICULT(3, "difficile"),
    VERY_DIFFICULT(4, "tres difficile"),
    ;

    companion object {
        fun fromLabel(label: String): Difficulty? =
            entries.firstOrNull { it.label.equals(label.trim(), ignoreCase = true) }
    }
}

data class TrailheadLocation(
    val description: String,
    val latitude: Double,
    val longitude: Double,
) {
    init {
        require(description.isNotBlank()) { "Trailhead description cannot be blank" }
        require(latitude in -90.0..90.0) { "Latitude out of range: $latitude" }
        require(longitude in -180.0..180.0) { "Longitude out of range: $longitude" }
    }
}

data class TrailSnapshot(
    val trailId: String,
    val name: String,
    val difficulty: Difficulty,
    val trailhead: TrailheadLocation,
) {
    init {
        require(trailId.isNotBlank()) { "Trail id cannot be blank" }
        require(name.isNotBlank()) { "Trail name cannot be blank" }
    }
}

data class DateRange(val start: LocalDate, val end: LocalDate) {
    init {
        require(!end.isBefore(start)) { "Date range end cannot precede its start" }
    }

    operator fun contains(date: LocalDate): Boolean = !date.isBefore(start) && !date.isAfter(end)
}

data class HikeSchedule(
    val date: LocalDate,
    val startTime: LocalTime,
    val expectedDuration: Duration,
) {
    init {
        require(!expectedDuration.isZero && !expectedDuration.isNegative) {
            "Expected duration must be positive"
        }
    }

    val startDateTime: LocalDateTime
        get() = LocalDateTime.of(date, startTime)

    val expectedEndDateTime: LocalDateTime
        get() = startDateTime.plus(expectedDuration)

    fun hasStarted(now: LocalDateTime): Boolean = !now.isBefore(startDateTime)

    fun occursWithin(lead: Duration, now: LocalDateTime): Boolean =
        !hasStarted(now) && !startDateTime.isAfter(now.plus(lead))
}

data class SignUpWindow(
    val hikeDate: LocalDate,
    val deadline: LocalDate,
) {
    init {
        require(!deadline.isAfter(hikeDate)) {
            "Sign-up deadline cannot be after the hike date"
        }
        require(!deadline.isBefore(hikeDate.minusWeeks(MAX_LEAD_WEEKS))) {
            "Sign-up deadline cannot precede the hike date by more than $MAX_LEAD_WEEKS weeks"
        }
    }

    fun isReached(today: LocalDate): Boolean = !today.isBefore(deadline)

    fun hasPassed(today: LocalDate): Boolean = today.isAfter(deadline)

    companion object {
        const val MAX_LEAD_WEEKS = 2L
    }
}

@JvmInline
value class HikeEventCapacity(val capacity: Int) {
    init {
        require(capacity > 0) { "Capacity must be greater than zero" }
    }

    fun isFilledBy(confirmedCount: Int): Boolean = confirmedCount >= capacity

    fun remainingFor(confirmedCount: Int): Int = (capacity - confirmedCount).coerceAtLeast(0)
}

data class Occupancy(val capacity: HikeEventCapacity, val confirmedCount: Int) {
    init {
        require(confirmedCount >= 0) { "Confirmed count cannot be negative" }
        require(confirmedCount <= capacity.capacity) {
            "Invariant violated: $confirmedCount confirmed sign-ups for ${capacity.capacity} places"
        }
    }

    val remainingPlaces: Int
        get() = capacity.remainingFor(confirmedCount)

    val isFull: Boolean
        get() = capacity.isFilledBy(confirmedCount)

    val hasFreePlaces: Boolean
        get() = !isFull
}

enum class HikeStatus(val label: String) {
    OPEN("ouverte"),
    FULL("complete"),
    CLOSED("fermee"),
    CANCELLED("annulee"),
    ;

    val acceptsSignUps: Boolean
        get() = this == OPEN || this == FULL

    val acceptsSignUpCancellations: Boolean
        get() = this == OPEN || this == FULL

    val canBeClosed: Boolean
        get() = this == OPEN || this == FULL

    val canBeCancelled: Boolean
        get() = this != CANCELLED

    val isTerminal: Boolean
        get() = this == CANCELLED

    fun canTransitionTo(target: HikeStatus): Boolean = when (this) {
        OPEN -> target == FULL || target == CLOSED || target == CANCELLED
        FULL -> target == OPEN || target == CLOSED || target == CANCELLED
        CLOSED -> target == CANCELLED
        CANCELLED -> false
    }

    companion object {
        val INITIAL: HikeStatus = OPEN
    }
}

enum class SignUpStatus(val label: String) {
    CONFIRMED("confirmee"),
    WAITLISTED("en liste d'attente"),
    CANCELLED("annulee"),
    ;

    val isActive: Boolean
        get() = this == CONFIRMED || this == WAITLISTED

    fun canTransitionTo(target: SignUpStatus): Boolean = when (this) {
        CONFIRMED -> target == CANCELLED
        WAITLISTED -> target == CONFIRMED || target == CANCELLED
        CANCELLED -> false
    }
}

@JvmInline
value class SignUpTime(val value: LocalDateTime) : Comparable<SignUpTime> {
    override fun compareTo(other: SignUpTime): Int = value.compareTo(other.value)

    override fun toString(): String = value.toString()
}

@JvmInline
value class WaitlistPosition(val value: Int) : Comparable<WaitlistPosition> {
    init {
        require(value >= FIRST) { "Waitlist position starts at $FIRST" }
    }

    override fun compareTo(other: WaitlistPosition): Int = value.compareTo(other.value)

    override fun toString(): String = value.toString()

    companion object {
        const val FIRST = 1

        fun fromIndex(index: Int): WaitlistPosition = WaitlistPosition(index + FIRST)
    }
}

enum class ActorKind { USER, PROCESS }

data class ActorRef(val kind: ActorKind, val identifier: String) {
    init {
        require(identifier.isNotBlank()) { "Actor identifier cannot be blank" }
    }

    companion object {
        fun user(email: EmailAddress): ActorRef = ActorRef(ActorKind.USER, email.value)

        fun process(name: String): ActorRef = ActorRef(ActorKind.PROCESS, name)
    }
}

data class StatusChangeRecord(
    val from: HikeStatus?,
    val to: HikeStatus,
    val actor: ActorRef,
    val occurredAt: LocalDateTime,
) {
    init {
        if (from == null) {
            require(to == HikeStatus.INITIAL) {
                "A hike can only be created with status ${HikeStatus.INITIAL.label}"
            }
        } else {
            require(from.canTransitionTo(to)) {
                "Illegal status transition: ${from.label} -> ${to.label}"
            }
        }
    }

    val isCreation: Boolean
        get() = from == null
}

data class CancellationRecord(
    val reason: String,
    val actor: ActorRef,
    val occurredAt: LocalDateTime,
) {
    init {
        require(reason.isNotBlank()) { "Cancellation reason is mandatory" }
    }
}

@JvmInline
value class HikeTitle(val value: String) {
    init {
        require(value.isNotBlank()) { "Hike title cannot be blank" }
        require(value.length <= MAX_LENGTH) { "Hike title exceeds $MAX_LENGTH characters" }
    }

    override fun toString(): String = value

    companion object {
        const val MAX_LENGTH = 120
    }
}
