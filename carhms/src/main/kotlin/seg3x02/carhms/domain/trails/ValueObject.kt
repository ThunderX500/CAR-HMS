package seg3x02.carhms.domain.trails

import seg3x02.carhms.domain.hikeevents.Difficulty

data class TrailheadLocation(
    val description: String,
    val latitude: Double,
    val longitude: Double,
) {
    init {
        require(description.isNotBlank()) { "Trailhead description cannot be blank" }
        require(latitude in -90.0..90.0) { "Latitude out of range: $latitude" }
        require(longitude in -180.0..180.0) { "Longitude out of range: $longitude" }
    }
}

data class TrailSnapshot(
    val trailId: String,
    val name: String,
    val difficulty: Difficulty,
    val trailhead: TrailheadLocation,
) {
    init {
        require(trailId.isNotBlank()) { "Trail id cannot be blank" }
        require(name.isNotBlank()) { "Trail name cannot be blank" }
    }
}
