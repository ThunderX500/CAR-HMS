package seg3x02.carhms.config

import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.CommandLineRunner
import org.springframework.stereotype.Component
import seg3x02.carhms.application.dtos.TrailDTO
import seg3x02.carhms.infrastructure.web.TrailController
import java.time.format.DateTimeFormatter
import java.util.Locale

@Component
class CcnTrailConsoleRunner(
    private val controller: TrailController,
    @Value("\${ccn.api.base-url}") private val baseUrl: String,
) : CommandLineRunner {
    override fun run(vararg args: String) {
        println()
        println("=".repeat(RULE_WIDTH))
        println("Catalogue de sentiers de la CCN")
        println("Source: $baseUrl")
        println("=".repeat(RULE_WIDTH))

        val trails = controller.getAllTrails()
        println(header())
        println("-".repeat(RULE_WIDTH))
        trails.forEach { println(row(it)) }
        println("-".repeat(RULE_WIDTH))
        println("${trails.size} sentiers ou la randonnee est permise")

        println()
        println("Recherche par nom: \"$SAMPLE_TRAIL\"")
        val sample = controller.getTrailByName(SAMPLE_TRAIL).body
        if (sample == null) {
            println("  aucun sentier trouve")
        } else {
            detail(sample).forEach { println("  $it") }
        }
        println("=".repeat(RULE_WIDTH))
        println()
    }

    private fun header(): String = buildString {
        append("NOM".padEnd(NAME_WIDTH))
        append("TYPE".padEnd(TYPE_WIDTH))
        append("SURFACE".padEnd(SURFACE_WIDTH))
        append("DIFFICULTE".padEnd(DIFFICULTY_WIDTH))
        append("SAISON".padEnd(SEASON_WIDTH))
        append("ZONE (SECTEUR)".padEnd(LOCATION_WIDTH))
        append("STATION.".padEnd(PARKING_WIDTH))
        append("KM".padStart(LENGTH_WIDTH))
        append("  ")
        append("DEPART (LAT, LON)".padEnd(TRAILHEAD_WIDTH))
        append("PUBLICATION")
    }

    private fun row(trail: TrailDTO): String = buildString {
        append(trail.name.truncate(NAME_WIDTH).padEnd(NAME_WIDTH))
        append(trail.type.truncate(TYPE_WIDTH).padEnd(TYPE_WIDTH))
        append(trail.surface.truncate(SURFACE_WIDTH).padEnd(SURFACE_WIDTH))
        append(trail.difficulty.truncate(DIFFICULTY_WIDTH).padEnd(DIFFICULTY_WIDTH))
        append(trail.season().padEnd(SEASON_WIDTH))
        append(trail.location().truncate(LOCATION_WIDTH).padEnd(LOCATION_WIDTH))
        append(trail.parking.truncate(PARKING_WIDTH).padEnd(PARKING_WIDTH))
        append(String.format(Locale.ROOT, "%.1f", trail.lengthKm).padStart(LENGTH_WIDTH))
        append("  ")
        append(trail.trailhead().padEnd(TRAILHEAD_WIDTH))
        append("${trail.publicationReference} (${trail.publishedOn})")
    }

    private fun detail(trail: TrailDTO): List<String> = listOf(
        "nom                : ${trail.name}",
        "type / surface     : ${trail.type} / ${trail.surface}",
        "difficulte         : ${trail.difficulty}",
        "saison d'ouverture : ${trail.season()}",
        "localisation       : ${trail.location()}",
        "stationnement      : ${trail.parking}",
        "trace              : ${String.format(Locale.ROOT, "%.2f", trail.lengthKm)} km, " +
            "denivele ${trail.elevationGainMeters} m, boucle=${trail.loop}",
        "depart             : ${trail.trailheadDescription} (${trail.trailhead()})",
        "randonnee permise  : ${trail.hikingPermitted}",
        "publication CCN    : ${trail.publicationReference} (${trail.publishedOn})",
    )

    private fun TrailDTO.season(): String =
        "${openingSeasonFrom.format(MONTH_DAY)}..${openingSeasonTo.format(MONTH_DAY)}"

    private fun TrailDTO.location(): String = "$zone ($sector)"

    private fun TrailDTO.trailhead(): String =
        String.format(Locale.ROOT, "%.5f, %.5f", trailheadLatitude, trailheadLongitude)

    private fun String.truncate(width: Int): String =
        if (length <= width - 1) this else take(width - 2) + "."

    companion object {
        private const val SAMPLE_TRAIL = "Pinecrest Creek Pathway"
        private val MONTH_DAY: DateTimeFormatter = DateTimeFormatter.ofPattern("MM-dd")
        private const val NAME_WIDTH = 34
        private const val TYPE_WIDTH = 12
        private const val SURFACE_WIDTH = 18
        private const val DIFFICULTY_WIDTH = 15
        private const val SEASON_WIDTH = 14
        private const val LOCATION_WIDTH = 38
        private const val PARKING_WIDTH = 11
        private const val LENGTH_WIDTH = 7
        private const val TRAILHEAD_WIDTH = 22
        private const val RULE_WIDTH = 190
    }
}
