package seg3x02.carhms.application.usecases.implementation

import seg3x02.carhms.application.dtos.TrailDTO
import seg3x02.carhms.application.dtos.queries.TrailByNameQuery
import seg3x02.carhms.application.usecases.BrowseTrails
import seg3x02.carhms.domain.trails.TrailApplicationService

/** Adapte le service applicatif des sentiers au port BrowseTrails. */
class TrailQueries(private val trails: TrailApplicationService) : BrowseTrails {

    override fun getAllTrails(): List<TrailDTO> = trails.getAllTrails()

    override fun getTrailByName(query: TrailByNameQuery): TrailDTO? =
        trails.getTrailByName(query.name)
}
