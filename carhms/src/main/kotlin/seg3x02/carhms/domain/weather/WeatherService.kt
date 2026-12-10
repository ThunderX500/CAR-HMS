package seg3x02.carhms.domain.weather

import seg3x02.carhms.domain.trails.TrailheadLocation
import java.time.LocalDate

fun interface WeatherService {

    fun forecastAt(location: TrailheadLocation, date: LocalDate): Forecast
}
