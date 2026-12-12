package seg3x02.carhms.infrastructure.weather

import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component
import org.springframework.web.client.RestClient
import org.springframework.web.util.UriComponentsBuilder
import seg3x02.carhms.domain.trails.TrailheadLocation
import seg3x02.carhms.domain.weather.Forecast
import seg3x02.carhms.domain.weather.WeatherService
import java.time.LocalDate

@Component
class OpenMeteoWeatherService(
    private val restClient: RestClient,
    @Value("\${weather.api.base-url}") private val baseUrl: String,
    @Value("\${weather.api.timezone:America/Toronto}") private val timezone: String,
) : WeatherService {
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

        val response = restClient.get().uri(uri).retrieve().body(OpenMeteoForecastResponse::class.java)
        check(response != null && !response.error) {
            "The weather service rejected the request for ${location.description}: ${response?.reason}"
        }
        val code = response.daily?.weatherCode?.firstOrNull()
        checkNotNull(code) {
            "No forecast published for ${location.description} on $date"
        }

        val forecast = WmoWeatherCodeMapper.toForecast(code)
        logger.info(
            "Forecast for {} on {}: WMO code {} -> {}",
            location.description,
            date,
            code,
            forecast,
        )
        return forecast
    }

    companion object {
        private const val DAILY_VARIABLE = "weather_code"
        private val logger = LoggerFactory.getLogger(OpenMeteoWeatherService::class.java)
    }
}
