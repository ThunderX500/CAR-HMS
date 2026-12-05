package seg3x02.carhms.domain.hikeevents

import seg3x02.carhms.domain.trails.TrailSnapshot
import java.time.LocalDateTime

class HikeEvent(
    val id: HikeEventId,
    val organizer: OrganizerRef,
    val title: HikeTitle,
    val description: String,
    val trail: TrailSnapshot,
    val schedule: HikeSchedule,
    val signUpWindow: SignUpWindow,
    val capacity: HikeEventCapacity,
    creation: StatusChangeRecord,
) {
    private val history = mutableListOf<StatusChangeRecord>()
    private val signUps = mutableListOf<SignUp>()
    private var cancellation: CancellationRecord? = null

    init {
        require(creation.isCreation) { "A hike event must start with a creation record" }
        require(signUpWindow.hikeDate == schedule.date) {
            "Sign-up window must refer to the hike date"
        }
        history.add(creation)
    }

    val status: HikeStatus
        get() = history.last().to

    // Livrable 1: completion is derived from the date and cancellation state.
    fun isCompletedOn(date: java.time.LocalDate): Boolean =
        status != HikeStatus.CANCELLED && schedule.date.isBefore(date)

    val statusHistory: List<StatusChangeRecord>
        get() = history.toList()

    val cancellationRecord: CancellationRecord?
        get() = cancellation

    val occupancy: Occupancy
        get() = Occupancy(capacity, signUps.count { it.status == SignUpStatus.CONFIRMED })

    val activeSignUps: List<SignUp>
        get() = signUps.filter { it.status.isActive }

    val waitlist: List<SignUp>
        get() = signUps.filter { it.status == SignUpStatus.WAITLISTED }.sortedBy { it.requestedAt }

    fun signUpsOf(hiker: EmailAddress): List<SignUp> = signUps.filter { it.hiker.email == hiker }

    fun waitlistPositionOf(signUpId: SignUpId): WaitlistPosition? =
        waitlist.indexOfFirst { it.id == signUpId }
            .takeIf { it >= 0 }
            ?.let { WaitlistPosition.fromIndex(it) }

    fun isSuitableFor(skillLevel: Difficulty): Boolean =
        trail.difficulty.rank <= skillLevel.rank + MAX_DIFFICULTY_STRETCH

    fun register(signUpId: SignUpId, hiker: HikerRef, requestedAt: SignUpTime): SignUp {
        check(status.acceptsSignUps) {
            "A hike with status ${status.label} does not accept sign-ups"
        }
        check(!signUpWindow.hasPassed(requestedAt.value.toLocalDate())) {
            "The sign-up deadline of ${signUpWindow.deadline} has passed"
        }
        require(signUpsOf(hiker.email).none { it.status.isActive }) {
            "${hiker.email} already has an active sign-up for this hike"
        }
        val signUp = SignUp(
            id = signUpId,
            hikeId = id,
            hiker = hiker,
            requestedAt = requestedAt,
            status = if (occupancy.hasFreePlaces) SignUpStatus.CONFIRMED else SignUpStatus.WAITLISTED,
        )
        signUps.add(signUp)
        syncStatusWithOccupancy(ActorRef.user(hiker.email), requestedAt.value)
        return signUp
    }

    fun cancelSignUp(
        hiker: EmailAddress,
        signUpId: SignUpId,
        occurredAt: LocalDateTime,
    ): SignUpStatus {
        check(status.acceptsSignUpCancellations) {
            "A hike with status ${status.label} does not accept sign-up cancellations"
        }
        check(!signUpWindow.hasPassed(occurredAt.toLocalDate())) {
            "The sign-up deadline of ${signUpWindow.deadline} has passed"
        }
        val signUp = signUps.firstOrNull { it.id == signUpId }
            ?: throw NoSuchElementException("Unknown sign-up for this hike: $signUpId")
        require(signUp.hiker.email == hiker) {
            "Sign-up $signUpId does not belong to $hiker"
        }
        val freesAConfirmedPlace = signUp.status == SignUpStatus.CONFIRMED
        signUp.changeStatus(SignUpStatus.CANCELLED)
        if (freesAConfirmedPlace) {
            promoteFirstWaitlisted()
        }
        syncStatusWithOccupancy(ActorRef.user(hiker), occurredAt)
        return signUp.status
    }

    fun close(closedBy: ActorRef, occurredAt: LocalDateTime): StatusChangeRecord {
        check(status.canBeClosed) { "A hike with status ${status.label} cannot be closed" }
        check(signUpWindow.isReached(occurredAt.toLocalDate())) {
            "The sign-up deadline of ${signUpWindow.deadline} is not reached yet"
        }
        return recordStatusChange(HikeStatus.CLOSED, closedBy, occurredAt)
    }

    fun cancel(
        cancelledBy: ActorRef,
        reason: String,
        occurredAt: LocalDateTime,
    ): CancellationRecord {
        check(status.canBeCancelled) { "A hike with status ${status.label} cannot be cancelled" }
        check(!schedule.hasStarted(occurredAt)) {
            "A hike that started on ${schedule.startDateTime} cannot be cancelled"
        }
        val record = CancellationRecord(reason, cancelledBy, occurredAt)
        recordStatusChange(HikeStatus.CANCELLED, cancelledBy, occurredAt)
        activeSignUps.forEach { it.changeStatus(SignUpStatus.CANCELLED) }
        cancellation = record
        return record
    }

    private fun promoteFirstWaitlisted() {
        if (occupancy.hasFreePlaces) {
            waitlist.firstOrNull()?.changeStatus(SignUpStatus.CONFIRMED)
        }
    }

    private fun syncStatusWithOccupancy(actor: ActorRef, occurredAt: LocalDateTime) {
        val target = when {
            status == HikeStatus.OPEN && occupancy.isFull -> HikeStatus.FULL
            status == HikeStatus.FULL && occupancy.hasFreePlaces -> HikeStatus.OPEN
            else -> return
        }
        recordStatusChange(target, actor, occurredAt)
    }

    private fun recordStatusChange(
        target: HikeStatus,
        actor: ActorRef,
        occurredAt: LocalDateTime,
    ): StatusChangeRecord =
        StatusChangeRecord(status, target, actor, occurredAt).also { history.add(it) }

    private companion object {
        const val MAX_DIFFICULTY_STRETCH = 1
    }
}
