package seg3x02.carhms.infrastructure.weather

import seg3x02.carhms.domain.weather.Forecast

object WmoWeatherCodeMapper {
    fun toForecast(code: Int): Forecast = when (code) {
        in DRIZZLE, in RAIN, in RAIN_SHOWERS, in THUNDERSTORM -> Forecast.RAIN
        in SNOW, in SNOW_SHOWERS -> Forecast.SNOW
        in 0..3, 45, 48 -> Forecast.CLEAR
        else -> throw IllegalArgumentException("Unknown WMO weather code: $code")
    }

    private val DRIZZLE = 51..57
    private val RAIN = 61..67
    private val SNOW = 71..77
    private val RAIN_SHOWERS = 80..82
    private val SNOW_SHOWERS = 85..86
    private val THUNDERSTORM = 95..99
}
