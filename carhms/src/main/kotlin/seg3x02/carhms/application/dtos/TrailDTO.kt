package seg3x02.carhms.application.dtos

import seg3x02.carhms.domain.hikeevents.Difficulty
import seg3x02.carhms.domain.trails.CcnPublication
import seg3x02.carhms.domain.trails.HikingPermission
import seg3x02.carhms.domain.trails.OpeningSeason
import seg3x02.carhms.domain.trails.ParkingAvailability
import seg3x02.carhms.domain.trails.Trail
import seg3x02.carhms.domain.trails.TrailLocation
import seg3x02.carhms.domain.trails.TrailName
import seg3x02.carhms.domain.trails.TrailRoute
import seg3x02.carhms.domain.trails.TrailSector
import seg3x02.carhms.domain.trails.TrailSurface
import seg3x02.carhms.domain.trails.TrailType
import seg3x02.carhms.domain.trails.TrailZone
import seg3x02.carhms.domain.trails.TrailheadLocation
import java.time.LocalDate
import java.time.MonthDay

data class TrailDTO(
    val name: String,
    val type: String,
    val surface: String,
    val difficulty: String,
    val openingSeasonFrom: MonthDay,
    val openingSeasonTo: MonthDay,
    val sector: String,
    val zone: String,
    val parking: String,
    val lengthKm: Double,
    val elevationGainMeters: Int,
    val loop: Boolean,
    val trailheadDescription: String,
    val trailheadLatitude: Double,
    val trailheadLongitude: Double,
    val hikingPermitted: Boolean,
    val publicationReference: String,
    val publishedOn: LocalDate,
)

fun Trail.toDTO(): TrailDTO = TrailDTO(
    name = name.value,
    type = type.label,
    surface = surface.label,
    difficulty = difficulty.label,
    openingSeasonFrom = openingSeason.from,
    openingSeasonTo = openingSeason.to,
    sector = location.sector.value,
    zone = location.zone.value,
    parking = parking.label,
    lengthKm = route.lengthKm,
    elevationGainMeters = route.elevationGainMeters,
    loop = route.loop,
    trailheadDescription = trailhead.description,
    trailheadLatitude = trailhead.latitude,
    trailheadLongitude = trailhead.longitude,
    hikingPermitted = permitsHiking,
    publicationReference = publication.reference,
    publishedOn = publication.publishedOn,
)

fun TrailDTO.toDomain(): Trail = Trail(
    name = TrailName(name),
    type = requireNotNull(TrailType.fromLabel(type)) { "Unknown trail type: $type" },
    surface = requireNotNull(TrailSurface.fromLabel(surface)) { "Unknown surface: $surface" },
    difficulty = requireNotNull(Difficulty.fromLabel(difficulty)) {
        "Unknown difficulty: $difficulty"
    },
    openingSeason = OpeningSeason(openingSeasonFrom, openingSeasonTo),
    location = TrailLocation(sector = TrailSector(sector), zone = TrailZone(zone)),
    parking = requireNotNull(ParkingAvailability.fromLabel(parking)) {
        "Unknown parking availability: $parking"
    },
    route = TrailRoute(
        lengthKm = lengthKm,
        elevationGainMeters = elevationGainMeters,
        loop = loop,
    ),
    trailhead = TrailheadLocation(
        description = trailheadDescription,
        latitude = trailheadLatitude,
        longitude = trailheadLongitude,
    ),
    hikingPermission = HikingPermission.of(hikingPermitted),
    publication = CcnPublication(reference = publicationReference, publishedOn = publishedOn),
)
