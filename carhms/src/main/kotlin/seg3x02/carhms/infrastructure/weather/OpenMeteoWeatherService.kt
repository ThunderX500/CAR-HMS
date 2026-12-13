package seg3x02.carhms.infrastructure.weather

import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import seg3x02.carhms.config.RestClientConfig
import tools.jackson.databind.json.JsonMapper
import tools.jackson.module.kotlin.KotlinModule
import org.springframework.web.client.RestClient
import org.springframework.web.util.UriComponentsBuilder
import seg3x02.carhms.domain.trails.TrailheadLocation
import seg3x02.carhms.domain.weather.Forecast
import seg3x02.carhms.domain.weather.WeatherService
import java.time.LocalDate

class OpenMeteoWeatherService(
    private val restClient: RestClient,
    @Value("\${weather.api.base-url}") private val baseUrl: String,
    @Value("\${weather.api.timezone:America/Toronto}") private val timezone: String = "America/Toronto",
) : WeatherService {
    private val mapper = JsonMapper.builder().addModule(KotlinModule.Builder().build()).build()
    override fun forecastAt(location: TrailheadLocation, date: LocalDate): Forecast {
        val uri = UriComponentsBuilder.fromUriString(baseUrl)
            .queryParam("latitude", location.latitude)
            .queryParam("longitude", location.longitude)
            .queryParam("daily", DAILY_VARIABLE)
            .queryParam("start_date", date)
            .queryParam("end_date", date)
            .queryParam("timezone", timezone)
            .build()
            .encode()
            .toUri()

        val response = restClient.get().uri(uri).retrieve().body(String::class.java)?.let {
            mapper.readValue(it, OpenMeteoForecastResponse::class.java)
        }
        check(response != null && !response.error) {
            "The weather service rejected the request for ${location.description}: ${response?.reason}"
        }
        val daily = requireNotNull(response.daily) { "Missing daily forecast" }
        val index = if (daily.time.isEmpty()) 0 else daily.time.indexOf(date.toString())
        check(index >= 0) { "No forecast for requested date" }
        val code = daily.weatherCode.getOrNull(index)
        val rain = daily.rainSum.getOrNull(index)
        val snow = daily.snowfallSum.getOrNull(index)
        val coded = code?.let(WmoWeatherCodeMapper::toForecast)
        val forecast = when {
            coded == Forecast.SNOW || (snow != null && snow > 0) -> Forecast.SNOW
            coded == Forecast.RAIN || (rain != null && rain > 0) -> Forecast.RAIN
            coded != null -> coded
            rain != null && snow != null -> Forecast.CLEAR
            else -> error("No forecast published for requested date")
        }
        logger.info("Forecast for {} on {}: {}", location.description, date, forecast)
        return forecast
    }

    companion object {
        private const val DAILY_VARIABLE = "weather_code,rain_sum,snowfall_sum"
        private val logger = LoggerFactory.getLogger(OpenMeteoWeatherService::class.java)
    }
}
