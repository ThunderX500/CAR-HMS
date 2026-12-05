package seg3x02.carhms.domain.hikeevents

import seg3x02.carhms.domain.trails.TrailSnapshot

interface HikeEventsFactory {
    fun createHike(
        organizer: OrganizerRef,
        title: HikeTitle,
        description: String,
        trail: TrailSnapshot,
        schedule: HikeSchedule,
        signUpWindow: SignUpWindow,
        capacity: HikeEventCapacity,
    ): HikeEvent

    fun createSignUp(hikeId: HikeEventId, hiker: HikerRef, requestedAt: SignUpTime,
                     status: SignUpStatus): SignUp
}
