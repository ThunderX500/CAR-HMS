package seg3x02.carhms.domain.hikeevents

import seg3x02.carhms.domain.trails.TrailSnapshot

class HikeEvent(
    val id: HikeEventId,
    val organizer: OrganizerRef,
    val title: HikeTitle,
    val description: String,
    val trail: TrailSnapshot,
    val schedule: HikeSchedule,
    val signUpWindow: SignUpWindow,
    val capacity: HikeEventCapacity,
    creation: StatusChangeRecord,
) {
    private val history = mutableListOf<StatusChangeRecord>()

    init {
        require(creation.isCreation) { "A hike event must start with a creation record" }
        require(signUpWindow.hikeDate == schedule.date) {
            "Sign-up window must refer to the hike date"
        }
        history.add(creation)
    }

    val status: HikeStatus
        get() = history.last().to

    val statusHistory: List<StatusChangeRecord>
        get() = history.toList()
}
