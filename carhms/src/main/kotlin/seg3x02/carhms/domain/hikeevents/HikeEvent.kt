package seg3x02.carhms.domain.hikeevents

import seg3x02.carhms.domain.trails.TrailSnapshot
import seg3x02.carhms.domain.hikers.HikerId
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
    meeting: MeetingPoint = MeetingPoint(trail.trailhead.latitude, trail.trailhead.longitude),
) {
    private val history = mutableListOf<StatusChangeRecord>()
    private val signUps = mutableListOf<SignUp>()
    private var cancellation: CancellationRecord? = null

    init {
        require(description.isNotBlank()) { "Description is mandatory" }
        require(creation.isCreation) { "A hike event must start with a creation record" }
        require(signUpWindow.hikeDate == schedule.date) {
            "Sign-up window must refer to the hike date"
        }
        history.add(creation)
    }

    var meetingPoint: MeetingPoint = meeting
        private set

    internal fun chooseMeetingPoint(point: MeetingPoint) {
        check(history.size == 1 && signUps.isEmpty()) { "Meeting point is chosen at creation" }
        meetingPoint = point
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

    // Persistence-only access: includes cancelled registrations, not just active ones.
    internal val persistedSignUps: List<SignUp>
        get() = signUps.toList()

    /** Restore a trusted database snapshot without replaying commands or emitting events. */
    internal fun restoreState(records: List<StatusChangeRecord>, registrations: List<SignUp>,
                              cancelled: CancellationRecord?) {
        require(records.isNotEmpty() && records.first() == history.first())
        require(records.zipWithNext().all { (a, b) -> a.to == b.from })
        require(registrations.all { it.hikeId == id })
        require(registrations.map { it.id }.distinct().size == registrations.size)
        require((records.last().to == HikeStatus.CANCELLED) == (cancelled != null))
        require(registrations.count { it.status == SignUpStatus.CONFIRMED } <= capacity.capacity)
        require(records.last().to != HikeStatus.CANCELLED || registrations.none { it.status.isActive })
        history.clear()
        history.addAll(records)
        signUps.clear()
        signUps.addAll(registrations)
        cancellation = cancelled
    }

    val activeSignUps: List<SignUp>
        get() = signUps.filter { it.status.isActive }

    val waitlist: List<SignUp>
        get() = signUps.filter { it.status == SignUpStatus.WAITLISTED }.sortedBy { it.requestedAt }

    fun signUpsOf(hikerId: HikerId): List<SignUp> = signUps.filter { it.hiker.hikerId == hikerId }

    fun waitlistPositionOf(signUpId: SignUpId): WaitlistPosition? =
        waitlist.indexOfFirst { it.id == signUpId }
            .takeIf { it >= 0 }
            ?.let { WaitlistPosition.fromIndex(it) }

    fun isSuitableFor(skillLevel: Difficulty): Boolean =
        trail.difficulty.rank <= skillLevel.rank + MAX_DIFFICULTY_STRETCH

    fun register(hiker: HikerRef, requestedAt: SignUpTime, factory: HikeEventsFactory): SignUp {
        check(status.acceptsSignUps) {
            "A hike with status ${status.label} does not accept sign-ups"
        }
        check(!signUpWindow.hasPassed(requestedAt.value.toLocalDate())) {
            "The sign-up deadline of ${signUpWindow.deadline} has passed"
        }
        require(signUpsOf(hiker.hikerId).none { it.status.isActive }) {
            "${hiker.email} already has an active sign-up for this hike"
        }
        val initialStatus = if (occupancy.hasFreePlaces) SignUpStatus.CONFIRMED else SignUpStatus.WAITLISTED
        // The aggregate chooses the status; the factory creates the entity after all guards pass.
        val signUp = factory.createSignUp(id, hiker, requestedAt, initialStatus)
        require(signUp.hikeId == id && signUp.hiker == hiker &&
            signUp.requestedAt == requestedAt && signUp.status == initialStatus) { "Invalid sign-up from factory" }
        require(signUps.none { it.id == signUp.id }) { "Duplicate sign-up identifier" }
        signUps.add(signUp)
        syncStatusWithOccupancy(ActorRef.user(hiker.email), requestedAt.value)
        return signUp
    }

    fun cancelSignUp(
        hikerId: HikerId,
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
        require(signUp.hiker.hikerId == hikerId) {
            "Sign-up $signUpId does not belong to $hikerId"
        }
        val freesAConfirmedPlace = signUp.status == SignUpStatus.CONFIRMED
        signUp.changeStatus(SignUpStatus.CANCELLED)
        if (freesAConfirmedPlace) {
            promoteFirstWaitlisted()
        }
        syncStatusWithOccupancy(ActorRef.user(signUp.hiker.email), occurredAt)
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
