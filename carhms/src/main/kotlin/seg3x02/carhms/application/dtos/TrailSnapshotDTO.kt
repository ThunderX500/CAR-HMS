package seg3x02.carhms.application.dtos

import seg3x02.carhms.domain.hikeevents.Difficulty
import seg3x02.carhms.domain.trails.TrailSnapshot
import seg3x02.carhms.domain.trails.TrailheadLocation

data class TrailSnapshotDTO(
    val name: String,
    val difficulty: String,
    val trailheadDescription: String,
    val trailheadLatitude: Double,
    val trailheadLongitude: Double,
)

fun TrailSnapshot.toDTO(): TrailSnapshotDTO = TrailSnapshotDTO(
    name = name,
    difficulty = difficulty.label,
    trailheadDescription = trailhead.description,
    trailheadLatitude = trailhead.latitude,
    trailheadLongitude = trailhead.longitude,
)

fun TrailSnapshotDTO.toDomain(): TrailSnapshot = TrailSnapshot(
    name = name,
    difficulty = requireNotNull(Difficulty.fromLabel(difficulty)) {
        "Unknown difficulty: $difficulty"
    },
    trailhead = TrailheadLocation(
        description = trailheadDescription,
        latitude = trailheadLatitude,
        longitude = trailheadLongitude,
    ),
)
