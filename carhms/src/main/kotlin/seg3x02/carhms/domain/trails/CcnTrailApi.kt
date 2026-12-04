package seg3x02.carhms.domain.trails

interface CcnTrailApi {

    fun getAllTrails(): List<Trail>

    fun getTrailByName(name: TrailName): Trail?
}
