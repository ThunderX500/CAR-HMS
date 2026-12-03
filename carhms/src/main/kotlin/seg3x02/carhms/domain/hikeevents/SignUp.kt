package seg3x02.carhms.domain.hikeevents

class SignUp(
    val id: SignUpId,
    val hikeId: HikeEventId,
    val hiker: HikerRef,
    val requestedAt: SignUpTime,
    status: SignUpStatus,
) {
    var status: SignUpStatus = status
        private set

    init {
        require(status.isActive) {
            "A sign-up cannot be created with status ${status.label}"
        }
    }

    fun changeStatus(target: SignUpStatus) {
        require(status.canTransitionTo(target)) {
            "Illegal sign-up status transition: ${status.label} -> ${target.label}"
        }
        status = target
    }
}
