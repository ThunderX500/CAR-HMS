package seg3x02.carhms.application.dtos

import seg3x02.carhms.domain.trails.Trail
import java.time.LocalDate
import java.time.MonthDay

data class TrailDTO(
    val trailId: String,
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
    trailId = id.value,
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
