package seg3x02.carhms.infrastructure.web

import org.slf4j.LoggerFactory
import org.springframework.format.annotation.DateTimeFormat
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import seg3x02.carhms.application.dtos.TrailForecastDTO
import seg3x02.carhms.domain.weather.TrailForecastService
import java.time.LocalDate

@RestController
@RequestMapping("/api/weather")
class WeatherController(private val forecasts: TrailForecastService) {
    @GetMapping
    fun forecastFor(
        @RequestParam name: String,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) date: LocalDate,
    ): ResponseEntity<TrailForecastDTO> {
        val forecast = runCatching { forecasts.forecastFor(name, date) }
            .getOrElse { failure ->
                logger.error("Forecast unavailable for {} on {}: {}", name, date, failure.message)
                return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).build()
            }
        return forecast
            ?.let { available -> ResponseEntity.ok(available) }
            ?: ResponseEntity.notFound().build()
    }

    companion object {
        private val logger = LoggerFactory.getLogger(WeatherController::class.java)
    }
}
