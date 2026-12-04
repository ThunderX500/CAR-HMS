package seg3x02.carhms.domain.trails

import seg3x02.carhms.application.dtos.TrailDTO
import seg3x02.carhms.application.dtos.toDTO
import java.time.LocalDate

class TrailApplicationService(private val api: CcnTrailApi) {

    fun getAllTrails(): List<TrailDTO> =
        api.getAllTrails().sortedBy { it.name.normalized }.map { it.toDTO() }

    fun getTrailByName(name: String): TrailDTO? =
        api.getTrailByName(TrailName(name))?.toDTO()

    fun snapshotForHikeOn(trailName: String, date: LocalDate): TrailSnapshot {
        val trail = api.getTrailByName(TrailName(trailName))
            ?: throw NoSuchElementException("Unknown trail: $trailName")
        check(trail.permitsHiking) { "Hiking is not permitted on trail ${trail.name}" }
        check(trail.isOpenOn(date)) {
            "$date falls outside the opening season ${trail.openingSeason} of ${trail.name}"
        }
        return trail.snapshot()
    }
}
