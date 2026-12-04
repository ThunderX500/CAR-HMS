package seg3x02.carhms.domain.hikeevents

import seg3x02.carhms.domain.trails.TrailSnapshot
import java.time.Clock
import java.time.LocalDateTime
import java.util.UUID

class HikeEventsFactory(private val clock: Clock = Clock.systemDefaultZone()) {
    fun createHike(
        organizer: OrganizerRef,
        title: HikeTitle,
        description: String,
        trail: TrailSnapshot,
        schedule: HikeSchedule,
        signUpWindow: SignUpWindow,
        capacity: HikeEventCapacity,
    ): HikeEvent = HikeEvent(
        id = HikeEventId(UUID.randomUUID().toString()),
        organizer = organizer,
        title = title,
        description = description,
        trail = trail,
        schedule = schedule,
        signUpWindow = signUpWindow,
        capacity = capacity,
        creation = StatusChangeRecord(
            from = null,
            to = HikeStatus.INITIAL,
            actor = ActorRef.user(organizer.email),
            occurredAt = LocalDateTime.now(clock),
        ),
    )

    fun nextSignUpId(): SignUpId = SignUpId(UUID.randomUUID().toString())
}
