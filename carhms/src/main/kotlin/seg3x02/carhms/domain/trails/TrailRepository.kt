package seg3x02.carhms.domain.trails

interface TrailRepository {

    fun save(trail: Trail)

    fun findByName(name: TrailName): Trail?

    fun findAll(): List<Trail>
}
