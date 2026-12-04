package seg3x02.carhms.domain.hikeevents

import seg3x02.carhms.domain.trails.TrailSnapshot
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime

class HikeEventsFacade(private val factory: HikeEventsFactory,
                       private val repository: HikeEventRepository,
                       private val clock: Clock = Clock.systemDefaultZone()) {

    fun createHike(
        organizer: OrganizerRef,
        title: HikeTitle,
        description: String,
        trail: TrailSnapshot,
        schedule: HikeSchedule,
        signUpWindow: SignUpWindow,
        capacity: HikeEventCapacity,
    ): HikeEventId {
        val hikeEvent = factory.createHike(
            organizer,
            title,
            description,
            trail,
            schedule,
            signUpWindow,
            capacity,
        )
        repository.save(hikeEvent)
        return hikeEvent.id
    }

    fun closeHike(
        hikeId: HikeEventId,
        closedBy: ActorRef,
    ): StatusChangeRecord {
        val hikeEvent = requireHike(hikeId)
        val record = hikeEvent.close(closedBy, LocalDateTime.now(clock))
        repository.save(hikeEvent)
        return record
    }

    fun cancelHike(
        hikeId: HikeEventId,
        cancelledBy: ActorRef,
        reason: String,
    ): CancellationRecord {
        val hikeEvent = requireHike(hikeId)
        val record = hikeEvent.cancel(cancelledBy, reason, LocalDateTime.now(clock))
        repository.save(hikeEvent)
        return record
    }

    fun listOpenHikes(): List<HikeEvent> =
        repository.findByStatus(HikeStatus.OPEN).sortedBy { it.schedule.startDateTime }

    fun searchHikes(
        trailName: String? = null,
        date: LocalDate? = null,
        difficulty: Difficulty? = null,
    ): List<HikeEvent> = listOpenHikes().filter { hikeEvent ->
        (trailName == null || hikeEvent.trail.name.contains(trailName, ignoreCase = true)) &&
            (date == null || hikeEvent.schedule.date == date) &&
            (difficulty == null || hikeEvent.trail.difficulty == difficulty)
    }

    fun viewHikeDetails(hikeId: HikeEventId): HikeEvent = requireHike(hikeId)

    fun getOccupancy(hikeId: HikeEventId): Occupancy = requireHike(hikeId).occupancy

    fun listHikesMatchingSkillLevel(
        hiker: EmailAddress,
        skillLevel: Difficulty,
    ): List<HikeEvent> = listOpenHikes().filter { it.isSuitableFor(skillLevel) }

    fun signUpForHike(
        hiker: HikerRef,
        hikeId: HikeEventId,
        requestedAt: SignUpTime,
    ): SignUpId {
        val hikeEvent = requireHike(hikeId)
        val signUp = hikeEvent.register(factory.nextSignUpId(), hiker, requestedAt)
        repository.save(hikeEvent)
        return signUp.id
    }

    fun listHikerSignUps(hiker: EmailAddress): List<SignUp> =
        repository.findByHiker(hiker)
            .flatMap { it.signUpsOf(hiker) }
            .filter { it.status.isActive }
            .sortedBy { it.requestedAt }

    fun cancelSignUp(
        hiker: EmailAddress,
        signUpId: SignUpId,
    ): SignUpStatus {
        val hikeEvent = repository.findBySignUpId(signUpId)
            ?: throw NoSuchElementException("Unknown sign-up: $signUpId")
        val status = hikeEvent.cancelSignUp(hiker, signUpId, LocalDateTime.now(clock))
        repository.save(hikeEvent)
        return status
    }

    fun findBySignUpId(signUpId: SignUpId): HikeEvent? = repository.findBySignUpId(signUpId)

    private fun requireHike(hikeId: HikeEventId): HikeEvent =
        repository.findById(hikeId)
            ?: throw NoSuchElementException("Unknown hike event: $hikeId")
}
