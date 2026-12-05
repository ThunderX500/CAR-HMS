package seg3x02.carhms.domain.hikeevents

import seg3x02.carhms.domain.hikers.HikerId

interface HikeEventRepository {

    fun save(hikeEvent: HikeEvent)

    fun findById(hikeId: HikeEventId): HikeEvent?

    fun findByStatus(status: HikeStatus): List<HikeEvent>

    fun findBySignUpId(signUpId: SignUpId): HikeEvent?

    fun findByHiker(hikerId: HikerId): List<HikeEvent>
}
