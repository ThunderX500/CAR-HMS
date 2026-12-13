package seg3x02.carhms.domain.weather

import org.slf4j.LoggerFactory
import seg3x02.carhms.application.dtos.TrailForecastDTO
import seg3x02.carhms.application.dtos.toDTO
import seg3x02.carhms.domain.trails.CcnTrailApi
import seg3x02.carhms.domain.trails.TrailName
import java.time.LocalDate

class TrailForecastService(
    private val trails: CcnTrailApi,
    private val weather: WeatherService,
) {
    fun forecastFor(trailName: String, date: LocalDate): TrailForecastDTO? {
        val trail = trails.getTrailByName(TrailName(trailName))
        if (trail == null) {
            logger.info("Cannot forecast an unknown trail: {}", trailName)
            return null
        }
        return weather.forecastAt(trail.trailhead, date).toDTO(trail.name.value, date)
    }

    companion object {
        private val logger = LoggerFactory.getLogger(TrailForecastService::class.java)
    }
}
