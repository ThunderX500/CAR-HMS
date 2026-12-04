package seg3x02.carhms.domain.trails

import java.time.LocalDate
import java.util.UUID

class TrailFacade(private val repository: TrailRepository) {

    fun synchronizeFromCcn(published: List<Trail>): List<Trail> =
        published.mapNotNull { absorb(it) }

    fun listTrails(): List<Trail> = repository.findAll().sortedBy { it.name.normalized }

    fun snapshotForHikeOn(name: TrailName, date: LocalDate): TrailSnapshot {
        val trail = repository.findByName(name)
            ?: throw NoSuchElementException("Unknown trail: $name")
        check(trail.permitsHiking) { "Hiking is not permitted on trail ${trail.name}" }
        check(trail.isOpenOn(date)) {
            "$date falls outside the opening season ${trail.openingSeason} of ${trail.name}"
        }
        return trail.snapshot()
    }

    fun nextTrailId(): TrailId = TrailId(UUID.randomUUID().toString())

    private fun absorb(candidate: Trail): Trail? {
        val held = repository.findByName(candidate.name)
            ?: return candidate.also { repository.save(it) }
        if (!held.isSupersededBy(candidate)) {
            return null
        }
        held.refresh(candidate)
        repository.save(held)
        return held
    }
}
