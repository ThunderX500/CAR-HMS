package seg3x02.carhms.domain.trails

import seg3x02.carhms.application.dtos.TrailDTO
import seg3x02.carhms.application.dtos.toDTO
import java.time.LocalDate

class TrailApplicationService(private val facade: TrailFacade) {

    fun listTrails(): List<TrailDTO> = facade.listTrails().map { it.toDTO() }

    fun snapshotForHikeOn(trailName: String, date: LocalDate): TrailSnapshot =
        facade.snapshotForHikeOn(TrailName(trailName), date)
}
