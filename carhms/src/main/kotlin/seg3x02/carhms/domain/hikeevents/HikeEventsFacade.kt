package seg3x02.carhms.domain.hikeevents

import seg3x02.carhms.domain.trails.TrailSnapshot
import seg3x02.carhms.domain.hikers.HikerId
import seg3x02.carhms.domain.DomainEventEmitter
import seg3x02.carhms.domain.DomainStateChange
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime

class HikeEventsFacade(private val factory: HikeEventsFactory,
                       private val repository: HikeEventRepository,
                       private val clock: Clock,
                       private val events: DomainEventEmitter) {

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
        emitStatus(hikeEvent, 0)
        return hikeEvent.id
    }

    fun closeHike(
        hikeId: HikeEventId,
        closedBy: ActorRef,
    ): StatusChangeRecord {
        val hikeEvent = requireHike(hikeId)
        val historySize = hikeEvent.statusHistory.size
        val record = hikeEvent.close(closedBy, LocalDateTime.now(clock))
        repository.save(hikeEvent)
        emitStatus(hikeEvent, historySize)
        return record
    }

    fun cancelHike(
        hikeId: HikeEventId,
        cancelledBy: ActorRef,
        reason: String,
    ): CancellationRecord {
        val hikeEvent = requireHike(hikeId)
        val historySize = hikeEvent.statusHistory.size
        val before = hikeEvent.activeSignUps.map { it to it.status }
        val record = hikeEvent.cancel(cancelledBy, reason, LocalDateTime.now(clock))
        repository.save(hikeEvent)
        emitStatus(hikeEvent, historySize)
        before.forEach { (signUp, status) -> emitSignUp(hikeEvent, signUp, status) }
        return record
    }

    fun listOpenHikes(): List<HikeEvent> =
        repository.findByStatus(HikeStatus.OPEN).sortedBy { it.schedule.startDateTime }

    /**
     * Liste les randonnees des statuts demandes, triees par date de depart. Sans
     * argument, retourne l'historique complet, ce dont le rapport d'utilisation
     * des sentiers a besoin pour compter les randonnees tenues et annulees.
     */
    fun listHikes(statuses: Set<HikeStatus> = HikeStatus.entries.toSet()): List<HikeEvent> =
        statuses.flatMap { repository.findByStatus(it) }.sortedBy { it.schedule.startDateTime }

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
        skillLevel: Difficulty,
    ): List<HikeEvent> = listOpenHikes().filter { it.isSuitableFor(skillLevel) }

    fun signUpForHike(
        hiker: HikerRef,
        hikeId: HikeEventId,
        requestedAt: SignUpTime,
    ): SignUpId {
        val hikeEvent = requireHike(hikeId)
        val historySize = hikeEvent.statusHistory.size
        val signUp = hikeEvent.register(hiker, requestedAt, factory)
        repository.save(hikeEvent)
        emitSignUp(hikeEvent, signUp, null)
        emitStatus(hikeEvent, historySize)
        return signUp.id
    }

    fun listHikerSignUps(hikerId: HikerId): List<SignUp> =
        repository.findByHiker(hikerId)
            .flatMap { it.signUpsOf(hikerId) }
            .filter { it.status.isActive }
            .sortedBy { it.requestedAt }

    fun cancelSignUp(
        hikerId: HikerId,
        signUpId: SignUpId,
    ): SignUpStatus {
        val hikeEvent = repository.findBySignUpId(signUpId)
            ?: throw NoSuchElementException("Unknown sign-up: $signUpId")
        val historySize = hikeEvent.statusHistory.size
        val before = hikeEvent.activeSignUps.map { it to it.status }
        val status = hikeEvent.cancelSignUp(hikerId, signUpId, LocalDateTime.now(clock))
        repository.save(hikeEvent)
        before.forEach { (signUp, previous) -> emitSignUp(hikeEvent, signUp, previous) }
        emitStatus(hikeEvent, historySize)
        return status
    }

    private fun emitStatus(hike: HikeEvent, historySize: Int) {
        hike.statusHistory.drop(historySize).forEach { record ->
            events.emit(DomainStateChange(hike.id.value,
                if (record.isCreation) "HikeCreated" else "HikeStatusChanged",
                record.occurredAt, previousState = record.from?.label, newState = record.to.label))
        }
    }

    private fun emitSignUp(hike: HikeEvent, signUp: SignUp, previous: SignUpStatus?) {
        if (previous != signUp.status) {
            events.emit(DomainStateChange(hike.id.value,
                if (previous == null) "SignUpCreated" else "SignUpStatusChanged",
                LocalDateTime.now(clock), signUp.id.value, previous?.label, signUp.status.label))
        }
    }

    fun findBySignUpId(signUpId: SignUpId): HikeEvent? = repository.findBySignUpId(signUpId)

    private fun requireHike(hikeId: HikeEventId): HikeEvent =
        repository.findById(hikeId)
            ?: throw NoSuchElementException("Unknown hike event: $hikeId")
}
