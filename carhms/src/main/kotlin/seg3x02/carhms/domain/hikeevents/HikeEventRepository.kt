package seg3x02.carhms.domain.hikeevents

interface HikeEventRepository {

    fun save(hikeEvent: HikeEvent)

    fun findById(hikeId: HikeEventId): HikeEvent?
}
