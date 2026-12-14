package seg3x02.carhms.infrastructure.weather

import com.fasterxml.jackson.annotation.JsonIgnoreProperties
import com.fasterxml.jackson.annotation.JsonProperty

@JsonIgnoreProperties(ignoreUnknown = true)
data class OpenMeteoForecastResponse(
    val daily: OpenMeteoDaily? = null,
    val error: Boolean = false,
    val reason: String? = null,
)

@JsonIgnoreProperties(ignoreUnknown = true)
data class OpenMeteoDaily(
    val time: List<String> = emptyList(),
    @JsonProperty("weather_code") val weatherCode: List<Int?> = emptyList(),
    @JsonProperty("rain_sum") val rainSum: List<Double?> = emptyList(),
    @JsonProperty("snowfall_sum") val snowfallSum: List<Double?> = emptyList(),
)
