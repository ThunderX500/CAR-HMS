package seg3x02.carhms.application.usecases.implementation

import seg3x02.carhms.application.dtos.queries.*
import seg3x02.carhms.application.services.*
import seg3x02.carhms.application.usecases.*
import seg3x02.carhms.domain.hikeevents.*
import seg3x02.carhms.domain.hikeevents.Difficulty as EventDifficulty
import seg3x02.carhms.domain.hikeevents.EmailAddress as EventEmail
import seg3x02.carhms.domain.hikers.*
import seg3x02.carhms.domain.hikers.Difficulty as HikerDifficulty
import seg3x02.carhms.domain.hikers.EmailAddress as HikerEmail
import seg3x02.carhms.domain.notifications.NotificationService
import seg3x02.carhms.domain.trails.TrailApplicationService
import seg3x02.carhms.domain.weather.WeatherService
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime

// Implements the existing Livrable 1 interfaces using the domain facades
// and behavior already expressed by the group's Cucumber contracts.
class ContractUseCases(
    private val hikers: HikerFacade,
    private val hikes: HikeEventsFacade,
    private val trails: TrailApplicationService,
    private val administrators: AdministratorService,
    private val notifications: NotificationService,
    private val weather: WeatherService,
    private val clock: Clock,
) : BrowseHikes, CancelHike, CancelSignUp, CloseHike, CreateHike,
    RegisterHiker, SendHikeReminder, SignUpForHike, UpdateHiker {

    private fun hiker(email: String): Hiker =
        hikers.findByEmail(HikerEmail(email))
            ?: throw NoSuchElementException("Randonneur inconnu: $email")

    private fun hikerDifficulty(label: String): HikerDifficulty =
        when (label.trim().lowercase()) {
            "debutant" -> HikerDifficulty.EASY
            "intermediaire" -> HikerDifficulty.MODERATE
            else -> HikerDifficulty.fromLabel(label)
                ?: throw IllegalArgumentException("Niveau inconnu: $label")
        }

    private fun authorized(requester: String, target: String) {
        check(requester == target || administrators.isAdmin(requester)) {
            "Acces non autorise"
        }
    }

    override fun listOpenHikes(): List<HikeEvent> = hikes.listOpenHikes()

    override fun searchHikes(query: SearchHikesQuery): List<HikeEvent> =
        hikes.searchHikes(query.trailName, query.date,
            query.difficulty?.let { EventDifficulty.valueOf(hikerDifficulty(it).name) })

    override fun viewHikeDetails(query: HikeDetailsQuery): HikeEvent =
        hikes.viewHikeDetails(HikeEventId(query.hikeId))

    override fun listHikesMatchingSkillLevel(query: MatchingHikesQuery): List<HikeEvent> {
        val member = hiker(query.hikerEmail)
        return hikes.listHikesMatchingSkillLevel(EventDifficulty.valueOf(member.skillLevel.name))
    }

    override fun createHike(query: CreateHikeQuery): HikeEventId {
        require(query.description.isNotBlank()) { "Description obligatoire" }
        val organizer = hiker(query.organizerEmail)
        val snapshot = trails.snapshotForHikeOn(query.trailName, query.date)
            ?: throw NoSuchElementException("Sentier indisponible: ${query.trailName}")
        check(organizer.isOrganizer) { "Organisateur requis" }
        check(organizer.canOrganizeHikeOfDifficulty(
            HikerDifficulty.valueOf(snapshot.difficulty.name), query.date)) {
            "Certification ou niveau d'organisateur invalide"
        }
        require((query.meetingLatitude == null) == (query.meetingLongitude == null)) { "Point de rencontre incomplet" }
        val meeting = query.meetingLatitude?.let { MeetingPoint(it, requireNotNull(query.meetingLongitude)) }
        return hikes.createHike(
            OrganizerRef(organizer.id, EventEmail(query.organizerEmail), organizer.name.fullName),
            HikeTitle(query.title), query.description, snapshot,
            HikeSchedule(query.date, query.startTime, query.expectedDuration),
            SignUpWindow(query.date, query.signUpDeadline), HikeEventCapacity(query.capacity), meeting)
    }

    override fun registerHiker(query: RegisterHikerQuery): HikerId =
        RegistrationCommand(hikers, clock).registerHiker(query)

    override fun signUpForHike(query: SignUpForHikeQuery): SignUpId {
        val member = hiker(query.hikerEmail)
        val hike = hikes.viewHikeDetails(HikeEventId(query.hikeId))
        check(member.canSignUpForHikes) { "Adhesion inactive" }
        check(member.canJoinHikeOfDifficulty(HikerDifficulty.valueOf(hike.trail.difficulty.name))) {
            "Niveau d'habilete insuffisant"
        }
        val id = hikes.signUpForHike(HikerRef(member.id, EventEmail(query.hikerEmail), member.name.fullName),
            hike.id, SignUpTime(LocalDateTime.now(clock)))
        val updated = hikes.viewHikeDetails(hike.id)
        val signUp = updated.signUpsOf(member.id).first { it.id == id }
        if (signUp.status == SignUpStatus.CONFIRMED) {
            notifications.send(query.hikerEmail, "confirmation")
        } else {
            val position = requireNotNull(updated.waitlistPositionOf(id)).value
            notifications.send(query.hikerEmail, "liste-attente", "Position: $position")
        }
        return id
    }

    override fun listHikerSignUps(query: HikerSignUpsQuery): List<SignUp> =
        hikes.listHikerSignUps(hiker(query.hikerEmail).id)

    override fun cancelSignUp(query: CancelSignUpQuery): SignUpStatus {
        val id = SignUpId(query.signUpId)
        val hike = hikes.findBySignUpId(id)
            ?: throw NoSuchElementException("Inscription inconnue: $id")
        val first = hike.waitlist.firstOrNull { it.id != id }
        val status = hikes.cancelSignUp(hiker(query.hikerEmail).id, id)
        if (first != null) {
            val updated = hikes.viewHikeDetails(hike.id)
            val promoted = updated.signUpsOf(first.hiker.hikerId).firstOrNull { it.id == first.id }
            if (promoted?.status == SignUpStatus.CONFIRMED) {
                notifications.send(first.hiker.email.value, "promotion")
            }
        }
        return status
    }

    override fun closeHike(query: CloseHikeQuery): StatusChangeRecord =
        hikes.closeHike(HikeEventId(query.hikeId), ActorRef.process("fermeture-automatique"))

    override fun cancelHike(query: CancelHikeQuery): CancellationRecord {
        val hike = hikes.viewHikeDetails(HikeEventId(query.hikeId))
        check(administrators.isAdmin(query.cancelledBy) ||
            hikers.findByEmail(HikerEmail(query.cancelledBy))?.id == hike.organizer.hikerId) { "Annulation non autorisee" }
        require(query.reason.isNotBlank()) { "Motif obligatoire" }
        val recipients = hike.activeSignUps.map { it.hiker.email.value }
        val record = hikes.cancelHike(hike.id, ActorRef.user(EventEmail(query.cancelledBy)), query.reason)
        recipients.forEach { notifications.send(it, "annulation", query.reason) }
        return record
    }

    override fun sendHikeReminder(query: SendHikeReminderQuery): List<String> {
        val hike = hikes.viewHikeDetails(HikeEventId(query.hikeId))
        check(hike.status != HikeStatus.CANCELLED) { "Randonnee annulee" }
        check(hike.schedule.date == LocalDate.now(clock).plusDays(1)) { "Rappel reserve a la veille" }
        val warning = runCatching { weather.forecastAt(hike.trail.trailhead, hike.schedule.date) }
            .getOrNull()?.takeIf { it.adverse }
        val body = buildString {
            append("Rappel: ${hike.title}")
            append(" | date=${hike.schedule.date}")
            append(" | depart=${hike.schedule.startTime}")
            append(" | sentier=${hike.trail.name}")
            append(" | point de depart=${hike.trail.trailhead.description}")
            append(" | rendez-vous=${hike.meetingPoint.latitude},${hike.meetingPoint.longitude}")
            if (warning != null) append(" | avertissement-meteo=${warning.name}")
        }
        return hike.activeSignUps.filter { it.status == SignUpStatus.CONFIRMED }
            .map { it.hiker.email.value }.also { recipients ->
                recipients.forEach { notifications.send(it, "rappel", body) }
            }
    }

    override fun viewHikerDetails(query: HikerDetailsQuery): Hiker =
        ProfileCommands(hikers, administrators).viewHikerDetails(query)

    override fun updateHikerInfo(query: UpdateHikerInfoQuery): Hiker =
        ProfileCommands(hikers, administrators).updateHikerInfo(query)

    override fun updateMembershipStatus(query: UpdateMembershipStatusQuery): Hiker =
        ProfileCommands(hikers, administrators).updateMembershipStatus(query)

    override fun registerLeaderCertification(query: RegisterLeaderCertificationQuery): Hiker =
        ProfileCommands(hikers, administrators).registerLeaderCertification(query)
}
