package seg3x02.carhms.infrastructure.ccn

import org.slf4j.LoggerFactory
import seg3x02.carhms.application.dtos.TrailDTO
import seg3x02.carhms.application.dtos.toDomain
import seg3x02.carhms.domain.hikeevents.Difficulty
import seg3x02.carhms.domain.trails.OpeningSeason
import seg3x02.carhms.domain.trails.ParkingAvailability
import seg3x02.carhms.domain.trails.Trail
import seg3x02.carhms.domain.trails.TrailSurface
import seg3x02.carhms.domain.trails.TrailType
import java.time.LocalDate
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

object CcnTrailFeatureMapper {
    fun toTrails(features: List<CcnFeature>, retrieved: LocalDate = LocalDate.now()): List<Trail> =
        features
            .filter(::eligible)
            .groupBy { it.attributes.trailName!!.trim().lowercase() }
            .values
            .mapNotNull { segments -> toTrailOrNull(segments, retrieved) }

    fun eligible(feature: CcnFeature): Boolean {
        val a = feature.attributes
        return a.trailName.isUsableName() && english(a.hiking) == HIKING_YES &&
            english(a.portfolio) == "Gatineau Park" && difficulty(a.difficulty) != null &&
            openingSeason(a.season) != null && feature.geometry?.paths.orEmpty().any { it.size >= 2 && it.all(::validCoordinate) }
    }

    private fun validCoordinate(c: List<Double>) = c.size >= 2 && c[0] in -180.0..180.0 && c[1] in -90.0..90.0

    private fun toTrailOrNull(segments: List<CcnFeature>, retrieved: LocalDate): Trail? {
        val reference = segments.first().attributes
        return runCatching { toTrailDto(segments, reference, retrieved).toDomain() }
            .onFailure { failure ->
                logger.warn("Skipping CCN trail {}: {}", reference.trailName, failure.message)
            }
            .getOrNull()
    }

    private fun toTrailDto(segments: List<CcnFeature>, reference: CcnAttributes, retrieved: LocalDate): TrailDTO {
        val name = reference.trailName!!.trim()
        val paths = segments.flatMap { it.geometry?.paths.orEmpty() }.filter { it.size >= 2 && it.all(::validCoordinate) }
        val start = paths.firstOrNull()?.firstOrNull()
        require(start != null && start.size >= 2) { "no geometry published for $name" }
        val sector = reference.sector.orFallback()
        val seasons = segments.map { requireNotNull(openingSeason(it.attributes.season)) }.distinct()
        // Mixed seasons are not treated as year-round; exclude ambiguous routes.
        require(seasons.size == 1) { "mixed opening seasons for $name" }
        val season = seasons.single()
        return TrailDTO(
            name = name,
            type = trailType(reference.trailType).label,
            surface = trailSurface(reference.surface).label,
            difficulty = segments.map { requireNotNull(difficulty(it.attributes.difficulty)) }.maxBy { it.rank }.label,
            openingSeasonFrom = season.from,
            openingSeasonTo = season.to,
            sector = sector,
            zone = english(reference.portfolio).orFallback(),
            parking = parking(reference.parking).label,
            lengthKm = paths.sumOf { pathLengthKm(it) },
            elevationGainMeters = 0,
            loop = isLoop(paths),
            trailheadDescription = "$name - secteur $sector",
            trailheadLatitude = start[LATITUDE],
            trailheadLongitude = start[LONGITUDE],
            hikingPermitted = english(reference.hiking) == HIKING_YES,
            publicationReference = publicationReference(reference) + " (date de consultation)",
            publishedOn = retrieved,
        )
    }

    private fun english(raw: String?): String? = raw?.substringBefore(" / ")?.trim()

    private fun String?.isUsableName(): Boolean =
        !isNullOrBlank() && !trim().equals(UNKNOWN_VALUE, ignoreCase = true) && trim().length <= 120

    private fun trailType(code: Int?): TrailType = when (code) {
        TYPE_BIKE_LANE -> TrailType.BIKE_PATH
        TYPE_MULTI_USE, TYPE_MULTI_USE_LINK, TYPE_SEGREGATED, TYPE_SEGREGATED_LINK -> TrailType.MULTI_USE
        TYPE_FOREST_ACCESS_ROAD, TYPE_PARKWAY, TYPE_ROADWAY -> TrailType.MULTI_USE
        else -> TrailType.FOOTPATH
    }

    private fun trailSurface(raw: String?): TrailSurface = when (english(raw)) {
        "Asphalt", "Concrete", "Conrete", "Brick", "Chipseal" -> TrailSurface.ASPHALT
        "Gravel", "Stonedust" -> TrailSurface.GRAVEL
        "Wood", "Woodchip" -> TrailSurface.BOARDWALK
        else -> TrailSurface.NATURAL
    }

    private fun difficulty(raw: String?): Difficulty? = when (english(raw)) {
        "Easy" -> Difficulty.EASY
        "Difficult" -> Difficulty.DIFFICULT
        "Most Difficult", "Very Difficult" -> Difficulty.VERY_DIFFICULT
        "Moderate", "Intermediate" -> Difficulty.MODERATE
        else -> null
    }

    private fun openingSeason(raw: String?): OpeningSeason? = when (english(raw)) {
        "Summer" -> OpeningSeason.of(5, 1, 10, 31)
        "Winter" -> OpeningSeason.of(12, 1, 3, 31)
        "Year-Round", "Year Round", "All Seasons" -> OpeningSeason.YEAR_ROUND
        else -> null
    }

    private fun String?.orFallback(): String {
        val trimmed = this?.trim()
        return if (trimmed.isNullOrBlank() || trimmed.equals(UNKNOWN_VALUE, ignoreCase = true)) {
            FALLBACK_LABEL
        } else {
            trimmed
        }
    }

    private fun parking(raw: String?): ParkingAvailability = when (english(raw)) {
        HIKING_YES -> ParkingAvailability.AVAILABLE
        PARKING_NONE -> ParkingAvailability.NONE
        else -> ParkingAvailability.LIMITED
    }

    private fun pathLengthKm(path: List<List<Double>>): Double =
        path.zipWithNext { from, to -> distanceKm(from, to) }.sum()

    private fun isLoop(paths: List<List<List<Double>>>): Boolean {
        val first = paths.firstOrNull()?.firstOrNull() ?: return false
        val last = paths.lastOrNull()?.lastOrNull() ?: return false
        return distanceKm(first, last) <= LOOP_TOLERANCE_KM
    }

    private fun distanceKm(from: List<Double>, to: List<Double>): Double {
        if (from.size < 2 || to.size < 2) return 0.0
        val latitudeFrom = Math.toRadians(from[LATITUDE])
        val latitudeTo = Math.toRadians(to[LATITUDE])
        val deltaLatitude = latitudeTo - latitudeFrom
        val deltaLongitude = Math.toRadians(to[LONGITUDE] - from[LONGITUDE])
        val haversine = sin(deltaLatitude / 2).pow(2) +
            cos(latitudeFrom) * cos(latitudeTo) * sin(deltaLongitude / 2).pow(2)
        return 2 * EARTH_RADIUS_KM * asin(min(1.0, sqrt(haversine.coerceAtLeast(0.0))))
    }

    private fun publicationReference(attributes: CcnAttributes): String {
        val number = attributes.trailNumber?.trim()
        return if (number.isNullOrBlank() || number.equals(UNKNOWN_VALUE, ignoreCase = true)) {
            "NCC-OBJECTID-${attributes.objectId ?: FALLBACK_LABEL}"
        } else {
            number
        }
    }


    private const val UNKNOWN_VALUE = "N/A"
    private const val FALLBACK_LABEL = "Inconnu"
    private const val HIKING_YES = "Y"
    private const val PARKING_NONE = "N"
    private const val EARTH_RADIUS_KM = 6371.0088
    private const val LOOP_TOLERANCE_KM = 0.05
    private const val LONGITUDE = 0
    private const val LATITUDE = 1

    private const val TYPE_BIKE_LANE = 1
    private const val TYPE_FOREST_ACCESS_ROAD = 2
    private const val TYPE_PARKWAY = 3
    private const val TYPE_MULTI_USE = 4
    private const val TYPE_MULTI_USE_LINK = 5
    private const val TYPE_ROADWAY = 6
    private const val TYPE_SEGREGATED = 9
    private const val TYPE_SEGREGATED_LINK = 10

    private val logger = LoggerFactory.getLogger(CcnTrailFeatureMapper::class.java)
}
