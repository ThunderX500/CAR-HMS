package seg3x02.carhms.domain.trails

import seg3x02.carhms.domain.hikeevents.Difficulty
import java.time.LocalDate

class Trail(
    val id: TrailId,
    published: PublishedTrailData,
) {
    private var record: PublishedTrailData = published

    val name: TrailName
        get() = record.name

    val type: TrailType
        get() = record.type

    val surface: TrailSurface
        get() = record.surface

    val difficulty: Difficulty
        get() = record.difficulty

    val openingSeason: OpeningSeason
        get() = record.openingSeason

    val location: TrailLocation
        get() = record.location

    val parking: ParkingAvailability
        get() = record.parking

    val route: TrailRoute
        get() = record.route

    val trailhead: TrailheadLocation
        get() = record.trailhead

    val hikingPermission: HikingPermission
        get() = record.hikingPermission

    val publication: CcnPublication
        get() = record.publication

    val permitsHiking: Boolean
        get() = hikingPermission.isPermitted

    fun isOpenOn(date: LocalDate): Boolean = openingSeason.covers(date)

    fun snapshot(): TrailSnapshot = TrailSnapshot(id, name.value, difficulty, trailhead)

    fun isSupersededBy(data: PublishedTrailData): Boolean =
        data.name.isSameAs(name) && data.publication.publishedOn.isAfter(publication.publishedOn)

    fun refresh(data: PublishedTrailData) {
        require(data.name.isSameAs(name)) {
            "Cannot refresh $name from the data published for ${data.name}"
        }
        check(!data.publication.publishedOn.isBefore(publication.publishedOn)) {
            "Publication ${data.publication} predates $publication"
        }
        record = data
    }
}
