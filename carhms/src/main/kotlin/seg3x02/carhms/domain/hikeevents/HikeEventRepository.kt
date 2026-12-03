package seg3x02.carhms.domain.hikeevents

interface HikeEventRepository {

    fun save(hikeEvent: HikeEvent)

    fun findById(hikeId: HikeEventId): HikeEvent?

    fun findByStatus(status: HikeStatus): List<HikeEvent>

    fun findBySignUpId(signUpId: SignUpId): HikeEvent?

    fun findByHiker(hiker: EmailAddress): List<HikeEvent>
}
