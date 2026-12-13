package seg3x02.carhms.application.services

/** The geometry provider is replaceable; coordinates are [latitude, longitude]. */
fun interface TrailGeometryService {
    fun geometry(trailName: String): List<List<List<Double>>>
}
