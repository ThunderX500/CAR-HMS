package seg3x02.carhms.domain.trails

import seg3x02.carhms.domain.hikeevents.Difficulty
import java.time.LocalDate

class Trail(
    val id: TrailId,
    name: TrailName,
    type: TrailType,
    surface: TrailSurface,
    difficulty: Difficulty,
    openingSeason: OpeningSeason,
    location: TrailLocation,
    parking: ParkingAvailability,
    route: TrailRoute,
    trailhead: TrailheadLocation,
    hikingPermission: HikingPermission,
    publication: CcnPublication,
) {
    var name: TrailName = name
        private set

    var type: TrailType = type
        private set

    var surface: TrailSurface = surface
        private set

    var difficulty: Difficulty = difficulty
        private set

    var openingSeason: OpeningSeason = openingSeason
        private set

    var location: TrailLocation = location
        private set

    var parking: ParkingAvailability = parking
        private set

    var route: TrailRoute = route
        private set

    var trailhead: TrailheadLocation = trailhead
        private set

    var hikingPermission: HikingPermission = hikingPermission
        private set

    var publication: CcnPublication = publication
        private set

    val permitsHiking: Boolean
        get() = hikingPermission.isPermitted

    fun isOpenOn(date: LocalDate): Boolean = openingSeason.covers(date)

    fun snapshot(): TrailSnapshot = TrailSnapshot(id, name.value, difficulty, trailhead)

    fun isSupersededBy(other: Trail): Boolean =
        other.name.isSameAs(name) && other.publication.publishedOn.isAfter(publication.publishedOn)

    fun refresh(other: Trail) {
        require(other.name.isSameAs(name)) {
            "Cannot refresh $name from the data published for ${other.name}"
        }
        check(!other.publication.publishedOn.isBefore(publication.publishedOn)) {
            "Publication ${other.publication} predates $publication"
        }
        name = other.name
        type = other.type
        surface = other.surface
        difficulty = other.difficulty
        openingSeason = other.openingSeason
        location = other.location
        parking = other.parking
        route = other.route
        trailhead = other.trailhead
        hikingPermission = other.hikingPermission
        publication = other.publication
    }
}
