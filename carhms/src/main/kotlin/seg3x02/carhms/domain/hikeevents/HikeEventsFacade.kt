package seg3x02.carhms.domain.hikeevents

import java.time.LocalDate

class HikeEventsFacade {

    fun createHike(
        organizer: OrganizerRef,
        title: HikeTitle,
        description: String,
        trail: TrailSnapshot,
        schedule: HikeSchedule,
        signUpWindow: SignUpWindow,
        capacity: HikeEventCapacity,
    ): HikeEventId = TODO("Not yet implemented")

    fun closeHike(
        hikeId: HikeEventId,
        closedBy: ActorRef,
    ): StatusChangeRecord = TODO("Not yet implemented")

    fun cancelHike(
        hikeId: HikeEventId,
        cancelledBy: ActorRef,
        reason: String,
    ): CancellationRecord = TODO("Not yet implemented")

    fun listOpenHikes(): List<Any> = TODO("Not yet implemented")

    fun searchHikes(
        trailName: String? = null,
        date: LocalDate? = null,
        difficulty: Difficulty? = null,
    ): List<Any> = TODO("Not yet implemented")

    fun viewHikeDetails(hikeId: HikeEventId): Any = TODO("Not yet implemented")

    fun getOccupancy(hikeId: HikeEventId): Occupancy = TODO("Not yet implemented")

    fun listHikesMatchingSkillLevel(hiker: EmailAddress): List<Any> = TODO("Not yet implemented")

    fun signUpForHike(
        hiker: HikerRef,
        hikeId: HikeEventId,
        requestedAt: SignUpTime,
    ): SignUpId = TODO("Not yet implemented")

    fun listHikerSignUps(hiker: EmailAddress): List<SignUpId> = TODO("Not yet implemented")

    fun cancelSignUp(
        hiker: EmailAddress,
        signUpId: SignUpId,
    ): SignUpStatus = TODO("Not yet implemented")



    
}
