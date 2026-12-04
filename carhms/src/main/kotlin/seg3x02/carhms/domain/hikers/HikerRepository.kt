package seg3x02.carhms.domain.hikers

interface HikerRepository {
    fun save(hiker: Hiker)

    fun findById(hikerId: HikerId): Hiker?

    fun findByEmail(email: EmailAddress): Hiker?
}
