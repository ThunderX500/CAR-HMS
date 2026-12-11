package seg3x02.carhms.infrastructure.web

import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import seg3x02.carhms.application.dtos.TrailDTO
import seg3x02.carhms.domain.trails.TrailApplicationService

@RestController
@RequestMapping("/trails")
class TrailController(private val applicationService: TrailApplicationService) {
    @GetMapping
    fun getAllTrails(): List<TrailDTO> = applicationService.getAllTrails()

    @GetMapping(params = ["name"])
    fun getTrailByName(@RequestParam name: String): ResponseEntity<TrailDTO> =
        applicationService.getTrailByName(name)
            ?.let { trail -> ResponseEntity.ok(trail) }
            ?: ResponseEntity.notFound().build()
}
