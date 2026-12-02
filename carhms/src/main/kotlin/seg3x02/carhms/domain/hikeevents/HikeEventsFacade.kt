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

    fun listHikerSignUps(hiker: EmailAddress): List<Any> = TODO("Not yet implemented")

    fun cancelSignUp(
        hiker: EmailAddress,
        signUpId: SignUpId,
    ): SignUpStatus = TODO("Not yet implemented")

    fun sendHikeReminder(hikeId: HikeEventId): List<EmailAddress> = TODO("Not yet implemented")

    fun registerHiker(
        invitationCode: String,
        email: EmailAddress,
        password: String,
        firstName: String,
        lastName: String,
        phoneNumber: String,
        homeAddress: String,
        dateOfBirth: LocalDate,
        emergencyContactName: String,
        emergencyContactPhone: String,
        skillLevel: Difficulty,
        waiverAccepted: Boolean,
        legalGuardianName: String? = null,
    ): HikerRef = TODO("Not yet implemented")

    fun viewHikerDetails(
        hiker: EmailAddress,
        requestedBy: ActorRef,
    ): Any = TODO("Not yet implemented")

    fun updateHikerInfo(
        hiker: EmailAddress,
        firstName: String? = null,
        lastName: String? = null,
        phoneNumber: String? = null,
        homeAddress: String? = null,
        emergencyContactName: String? = null,
        emergencyContactPhone: String? = null,
        skillLevel: Difficulty? = null,
    ): HikerRef = TODO("Not yet implemented")

    fun updateMembershipStatus(
        hiker: EmailAddress,
        membershipStatus: String,
        updatedBy: ActorRef,
    ): Any = TODO("Not yet implemented")

    fun registerLeaderCertification(
        hiker: EmailAddress,
        certificateNumber: String,
        validity: DateRange,
        organizerLevel: Difficulty,
        registeredBy: ActorRef,
    ): OrganizerRef = TODO("Not yet implemented")
}
