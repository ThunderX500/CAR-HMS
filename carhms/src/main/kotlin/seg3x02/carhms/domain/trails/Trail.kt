package seg3x02.carhms.domain.trails

import seg3x02.carhms.domain.hikeevents.Difficulty
import java.time.LocalDate

class Trail(
    val name: TrailName,
    val type: TrailType,
    val surface: TrailSurface,
    val difficulty: Difficulty,
    val openingSeason: OpeningSeason,
    val location: TrailLocation,
    val parking: ParkingAvailability,
    val route: TrailRoute,
    val trailhead: TrailheadLocation,
    val hikingPermission: HikingPermission,
    val publication: CcnPublication,
) {
    val permitsHiking: Boolean
        get() = hikingPermission.isPermitted

    fun isOpenOn(date: LocalDate): Boolean = openingSeason.covers(date)

    fun snapshot(): TrailSnapshot = TrailSnapshot(name.value, difficulty, trailhead)
}
