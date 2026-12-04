package seg3x02.carhms.domain.trails

import seg3x02.carhms.application.dtos.TrailDTO

class TrailController(private val applicationService: TrailApplicationService) {

    fun getAllTrails(): List<TrailDTO> = applicationService.getAllTrails()

    fun getTrailByName(name: String): TrailDTO? = applicationService.getTrailByName(name)
}
