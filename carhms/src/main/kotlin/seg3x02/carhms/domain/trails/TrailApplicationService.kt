package seg3x02.carhms.domain.trails

import org.slf4j.LoggerFactory
import seg3x02.carhms.application.dtos.TrailDTO
import seg3x02.carhms.application.dtos.TrailSnapshotDTO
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

    fun snapshotForHikeOn(trailName: String, date: LocalDate): List<TrailSnapshotDTO> {
        val trail = api.getTrailByName(TrailName(trailName))
        if (trail == null) {
            logger.warn("Unknown trail: {}", trailName)
            return emptyList()
        }
        if (!trail.permitsHiking) {
            logger.warn("Hiking is not permitted on trail {}", trail.name)
            return emptyList()
        }
        if (!trail.isOpenOn(date)) {
            logger.warn(
                "{} falls outside the opening season {} of {}",
                date,
                trail.openingSeason,
                trail.name,
            )
            return emptyList()
        }
        return listOf(trail.snapshot().toDTO())
    }

    companion object {
        private val logger = LoggerFactory.getLogger(TrailApplicationService::class.java)
    }
}
