package seg3x02.carhms.domain.trails

import org.slf4j.LoggerFactory
import seg3x02.carhms.application.dtos.TrailDTO
import seg3x02.carhms.application.dtos.toDTO
import java.time.LocalDate

class TrailApplicationService(private val api: CcnTrailApi) {

    fun getAllTrails(): List<TrailDTO> {
        val trails = api.getAllTrails()
        if (trails.isEmpty()) {
            logger.warn("The CCN catalogue returned no trails")
        }
        return trails.sortedBy { it.name.normalized }.map { it.toDTO() }
    }

    fun getTrailByName(name: String): TrailDTO? {
        val trail = api.getTrailByName(TrailName(name))
        if (trail == null) {
            logger.info("No trail found in the CCN catalogue for name: {}", name)
        }
        return trail?.toDTO()
    }

    fun snapshotForHikeOn(trailName: String, date: LocalDate): TrailSnapshot {
        val trail = api.getTrailByName(TrailName(trailName))
            ?: throw NoSuchElementException("Unknown trail: $trailName")
        check(trail.permitsHiking) { "Hiking is not permitted on trail ${trail.name}" }
        check(trail.isOpenOn(date)) {
            "$date falls outside the opening season ${trail.openingSeason} of ${trail.name}"
        }
        return trail.snapshot()
    }

    companion object {
        private val logger = LoggerFactory.getLogger(TrailApplicationService::class.java)
    }
}
