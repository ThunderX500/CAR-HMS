package seg3x02.carhms.config

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import seg3x02.carhms.domain.trails.CcnTrailApi
import seg3x02.carhms.domain.weather.TrailForecastService
import seg3x02.carhms.domain.weather.WeatherService

@Configuration
class WeatherWiringConfig {
    @Bean
    fun trailForecastService(trails: CcnTrailApi, weather: WeatherService): TrailForecastService =
        TrailForecastService(trails, weather)
}
