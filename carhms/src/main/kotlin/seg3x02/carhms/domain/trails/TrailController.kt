package seg3x02.carhms.domain.trails

import seg3x02.carhms.application.dtos.TrailDTO

class TrailController(private val applicationService: TrailApplicationService) {

    fun listTrails(): List<TrailDTO> = applicationService.listTrails()
}
