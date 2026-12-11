package seg3x02.carhms.config

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import seg3x02.carhms.domain.trails.CcnTrailApi
import seg3x02.carhms.domain.trails.TrailApplicationService
import seg3x02.carhms.domain.trails.TrailController

@Configuration
class TrailWiringConfig {
    @Bean
    fun trailApplicationService(api: CcnTrailApi): TrailApplicationService =
        TrailApplicationService(api)

    @Bean
    fun trailController(applicationService: TrailApplicationService): TrailController =
        TrailController(applicationService)
}
