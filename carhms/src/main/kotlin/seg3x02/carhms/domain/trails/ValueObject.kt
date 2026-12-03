package seg3x02.carhms.domain.trails

import seg3x02.carhms.domain.hikeevents.Difficulty
import java.time.LocalDate
import java.time.MonthDay

@JvmInline
value class TrailId(val value: String) {
    init {
        require(value.isNotBlank()) { "TrailId cannot be blank" }
    }

    override fun toString(): String = value
}

@JvmInline
value class TrailName(val value: String) {
    init {
        require(value.isNotBlank()) { "Trail name cannot be blank" }
        require(value.trim().length <= MAX_LENGTH) {
            "Trail name cannot exceed $MAX_LENGTH characters"
        }
    }

    val normalized: String
        get() = value.trim().lowercase()

    fun isSameAs(other: TrailName): Boolean = normalized == other.normalized

    override fun toString(): String = value.trim()

    companion object {
        const val MAX_LENGTH = 120
    }
}

@JvmInline
value class TrailSector(val value: String) {
    init {
        require(value.isNotBlank()) { "Trail sector cannot be blank" }
    }

    override fun toString(): String = value
}

@JvmInline
value class TrailZone(val value: String) {
    init {
        require(value.isNotBlank()) { "Trail zone cannot be blank" }
    }

    override fun toString(): String = value
}

data class TrailLocation(val sector: TrailSector, val zone: TrailZone) {
    override fun toString(): String = "$zone ($sector)"
}

enum class TrailType(val label: String) {
    FOOTPATH("pedestre"),
    MULTI_USE("polyvalent"),
    BIKE_PATH("cyclable"),
    CROSS_COUNTRY_SKI("ski de fond"),
    SNOWSHOE("raquette"),
    ;

    companion object {
        fun fromLabel(label: String): TrailType? =
            entries.firstOrNull { it.label.equals(label.trim(), ignoreCase = true) }
    }
}

enum class TrailSurface(val label: String) {
    NATURAL("naturel"),
    GRAVEL("gravier"),
    ASPHALT("asphalte"),
    BOARDWALK("trottoir de bois"),
    ;

    companion object {
        fun fromLabel(label: String): TrailSurface? =
            entries.firstOrNull { it.label.equals(label.trim(), ignoreCase = true) }
    }
}

enum class HikingPermission(val label: String) {
    PERMITTED("permise"),
    NOT_PERMITTED("interdite"),
    ;

    val isPermitted: Boolean
        get() = this == PERMITTED

    companion object {
        fun of(permitted: Boolean): HikingPermission = if (permitted) PERMITTED else NOT_PERMITTED

        fun fromLabel(label: String): HikingPermission? =
            entries.firstOrNull { it.label.equals(label.trim(), ignoreCase = true) }
    }
}

enum class ParkingAvailability(val label: String) {
    AVAILABLE("disponible"),
    LIMITED("limite"),
    NONE("aucun"),
    ;

    val isAvailable: Boolean
        get() = this != NONE

    companion object {
        fun fromLabel(label: String): ParkingAvailability? =
            entries.firstOrNull { it.label.equals(label.trim(), ignoreCase = true) }
    }
}

data class OpeningSeason(val from: MonthDay, val to: MonthDay) {

    val wrapsYearEnd: Boolean
        get() = to < from

    fun covers(date: LocalDate): Boolean {
        val day = MonthDay.from(date)
        return if (wrapsYearEnd) day >= from || day <= to else day in from..to
    }

    override fun toString(): String = "$from .. $to"

    companion object {
        val YEAR_ROUND = OpeningSeason(MonthDay.of(1, 1), MonthDay.of(12, 31))

        fun of(fromMonth: Int, fromDay: Int, toMonth: Int, toDay: Int): OpeningSeason =
            OpeningSeason(MonthDay.of(fromMonth, fromDay), MonthDay.of(toMonth, toDay))
    }
}

data class TrailRoute(
    val lengthKm: Double,
    val elevationGainMeters: Int,
    val loop: Boolean,
) {
    init {
        require(lengthKm > 0.0) { "Trail length must be positive: $lengthKm" }
        require(elevationGainMeters >= 0) {
            "Trail elevation gain cannot be negative: $elevationGainMeters"
        }
    }
}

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

data class CcnPublication(val reference: String, val publishedOn: LocalDate) {
    init {
        require(reference.isNotBlank()) { "CCN publication reference cannot be blank" }
    }

    override fun toString(): String = "$reference ($publishedOn)"
}

data class PublishedTrailData(
    val name: TrailName,
    val type: TrailType,
    val surface: TrailSurface,
    val difficulty: Difficulty,
    val openingSeason: OpeningSeason,
    val location: TrailLocation,
    val parking: ParkingAvailability,
    val route: TrailRoute,
    val trailhead: TrailheadLocation,
    val hikingPermission: HikingPermission,
    val publication: CcnPublication,
)

data class TrailSnapshot(
    val trailId: TrailId,
    val name: String,
    val difficulty: Difficulty,
    val trailhead: TrailheadLocation,
) {
    init {
        require(name.isNotBlank()) { "Trail name cannot be blank" }
    }
}
