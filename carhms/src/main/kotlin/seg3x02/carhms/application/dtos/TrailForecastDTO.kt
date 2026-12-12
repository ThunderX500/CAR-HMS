package seg3x02.carhms.application.dtos

import seg3x02.carhms.domain.weather.Forecast
import java.time.LocalDate

data class TrailForecastDTO(
    val trail: String,
    val date: LocalDate,
    val forecast: String,
    val adverse: Boolean,
)

fun Forecast.toDTO(trailName: String, date: LocalDate): TrailForecastDTO = TrailForecastDTO(
    trail = trailName,
    date = date,
    forecast = name,
    adverse = adverse,
)
