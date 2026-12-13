package seg3x02.carhms.application.usecases.implementation

import seg3x02.carhms.domain.hikeevents.*
import java.time.LocalDate

/** Public read model deliberately excludes participants' identities and personal details. */
data class PublicHike(
    val id: String, val title: String, val description: String, val trail: String, val difficulty: String,
    val date: String, val startTime: String, val duration: String, val deadline: String,
    val capacity: Int, val placesRemaining: Int, val organizer: String, val trailhead: String,
    val latitude: Double, val longitude: Double, val status: String,
    val meetingLatitude: Double, val meetingLongitude: Double
)
class OpenHikeQueries(private val hikes: HikeEventsFacade) {
    fun publicView(h: HikeEvent) = PublicHike(h.id.value, h.title.value, h.description, h.trail.name,
        h.trail.difficulty.label, h.schedule.date.toString(), h.schedule.startTime.toString(),
        h.schedule.expectedDuration.toString(), h.signUpWindow.deadline.toString(), h.capacity.capacity,
        h.occupancy.remainingPlaces, h.organizer.displayName, h.trail.trailhead.description,
        h.trail.trailhead.latitude, h.trail.trailhead.longitude, h.status.name, h.meetingPoint.latitude, h.meetingPoint.longitude)
    fun list(trail: String?, date: LocalDate?, difficulty: String?): List<PublicHike> {
        val level = difficulty?.let { Difficulty.fromLabel(it) ?: throw IllegalArgumentException("Niveau inconnu") }
        return hikes.searchHikes(trail, date, level).map(::publicView)
    }
    fun details(id: String): PublicHike {
        val h = hikes.viewHikeDetails(HikeEventId(id))
        if (h.status != HikeStatus.OPEN) throw NoSuchElementException("Randonnee non disponible")
        return publicView(h)
    }
}
