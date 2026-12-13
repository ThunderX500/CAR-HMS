package seg3x02.carhms.application.dtos.responses

import seg3x02.carhms.domain.hikeevents.ActorRef
import seg3x02.carhms.domain.hikeevents.CancellationRecord
import seg3x02.carhms.domain.hikeevents.HikeEvent
import seg3x02.carhms.domain.hikeevents.HikeEventId
import seg3x02.carhms.domain.hikeevents.HikeStatus
import seg3x02.carhms.domain.hikeevents.SignUp
import seg3x02.carhms.domain.hikeevents.SignUpId
import seg3x02.carhms.domain.hikeevents.SignUpStatus
import seg3x02.carhms.domain.hikeevents.StatusChangeRecord
import seg3x02.carhms.domain.hikeevents.Difficulty as EventDifficulty
import seg3x02.carhms.domain.hikers.Hiker
import seg3x02.carhms.domain.hikers.HikerId
import seg3x02.carhms.domain.hikers.LeaderCertification
import seg3x02.carhms.domain.hikers.MembershipStatus
import seg3x02.carhms.domain.hikers.Difficulty as HikerDifficulty
import seg3x02.carhms.domain.trails.TrailheadLocation
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

// DTO de reponse du livrable 3. Ils forment la frontiere web : l'adaptateur
// infrastructure.web ne nomme que ces types, jamais ceux du domaine.

/**
 * Valeur enumeree du domaine. `code` est stable (destine au code client),
 * `label` est le libelle francais des contrats (destine a l'affichage).
 */
data class LabelDTO(val code: String, val label: String)

/** Identifiant attribue par une commande de creation. */
data class IdDTO(val id: String)

data class TrailheadDTO(val description: String, val latitude: Double, val longitude: Double)

data class ActorDTO(val kind: String, val identifier: String)

/**
 * Une randonnee. Sert a la fois la liste et la fiche detaillee : les contrats
 * list_open_hikes et view_hike_details demandent les memes champs, plus
 * l'organisateur et le nombre de places restantes.
 *
 * L'identite des participants est volontairement absente (attribut de qualite :
 * confidentialite des informations des randonneurs).
 */
data class HikeDTO(
    val id: String,
    val title: String,
    val description: String,
    val trail: String,
    val difficulty: LabelDTO,
    val date: LocalDate,
    val startTime: LocalTime,
    val expectedDuration: Duration,
    val signUpDeadline: LocalDate,
    val capacity: Int,
    val remainingPlaces: Int,
    val full: Boolean,
    val status: LabelDTO,
    val organizer: String,
    val trailhead: TrailheadDTO,
    val cancellation: HikeStatusDTO? = null,
)

data class CertificationDTO(
    val number: String,
    val issuedOn: LocalDate,
    val expiresOn: LocalDate,
    val organizerLevel: LabelDTO,
    val valid: Boolean,
)

/** Un randonneur. Retourne au randonneur lui-meme ou a un administrateur. */
data class HikerDTO(
    val id: String,
    val email: String,
    val firstName: String,
    val lastName: String,
    val fullName: String,
    val phoneNumber: String,
    val homeAddress: String,
    val dateOfBirth: LocalDate,
    val emergencyContactName: String,
    val emergencyContactPhone: String,
    val skillLevel: LabelDTO,
    val membershipStatus: LabelDTO,
    val organizer: Boolean,
    val canSignUpForHikes: Boolean,
    val waiverAcceptedOn: LocalDate,
    val legalGuardianName: String?,
    val certification: CertificationDTO?,
)

data class SignUpDTO(
    val id: String,
    val hikeId: String,
    val hiker: String,
    val requestedAt: LocalDateTime,
    val status: LabelDTO,
)

/** Changement de statut ou annulation d'une randonnee. */
data class HikeStatusDTO(
    val from: LabelDTO?,
    val to: LabelDTO,
    val actor: ActorDTO,
    val occurredAt: LocalDateTime,
    val reason: String? = null,
)

/** Resultat de l'envoi d'un rappel : les destinataires effectivement avises. */
data class ReminderDTO(val hikeId: String, val recipients: List<String>) {
    val count: Int = recipients.size
}

data class SessionDTO(val email: String, val roles: Set<String>, val authenticated: Boolean)

data class TrailUsageRow(
    val trail: String,
    val hikesHeld: Int,
    val hikesCancelled: Int,
    val participants: Int,
    val averageFillRate: Double,
)

data class TrailUsageReportDTO(
    val from: LocalDate,
    val to: LocalDate,
    val rows: List<TrailUsageRow>,
)

// --- Conversions domaine -> DTO -------------------------------------------

fun EventDifficulty.toDTO(): LabelDTO = LabelDTO(name, label)

fun HikerDifficulty.toDTO(): LabelDTO = LabelDTO(name, label)

fun HikeStatus.toDTO(): LabelDTO = LabelDTO(name, label)

fun SignUpStatus.toDTO(): LabelDTO = LabelDTO(name, label)

fun MembershipStatus.toDTO(): LabelDTO = LabelDTO(name, label)

fun ActorRef.toDTO(): ActorDTO = ActorDTO(kind.name, identifier)

fun TrailheadLocation.toDTO(): TrailheadDTO = TrailheadDTO(description, latitude, longitude)

fun HikeEvent.toDTO(): HikeDTO = HikeDTO(
    id = id.value,
    title = title.value,
    description = description,
    trail = trail.name,
    difficulty = trail.difficulty.toDTO(),
    date = schedule.date,
    startTime = schedule.startTime,
    expectedDuration = schedule.expectedDuration,
    signUpDeadline = signUpWindow.deadline,
    capacity = capacity.capacity,
    remainingPlaces = occupancy.remainingPlaces,
    full = occupancy.isFull,
    status = status.toDTO(),
    organizer = organizer.displayName,
    trailhead = trail.trailhead.toDTO(),
    cancellation = cancellationRecord?.toDTO(),
)

fun LeaderCertification.toDTO(today: LocalDate): CertificationDTO = CertificationDTO(
    number = number.value,
    issuedOn = validity.issuedOn,
    expiresOn = validity.expiresOn,
    organizerLevel = organizerLevel.toDTO(),
    valid = isValidOn(today),
)

fun Hiker.toDTO(today: LocalDate = LocalDate.now()): HikerDTO = HikerDTO(
    id = id.value,
    email = email.value,
    firstName = name.firstName,
    lastName = name.lastName,
    fullName = name.fullName,
    phoneNumber = phone.value,
    homeAddress = homeAddress.value,
    dateOfBirth = dateOfBirth.value,
    emergencyContactName = emergencyContact.name,
    emergencyContactPhone = emergencyContact.phone.value,
    skillLevel = skillLevel.toDTO(),
    membershipStatus = membershipStatus.toDTO(),
    organizer = isOrganizer,
    canSignUpForHikes = canSignUpForHikes,
    waiverAcceptedOn = waiver.acceptedOn,
    legalGuardianName = waiver.legalGuardianName,
    certification = certification?.toDTO(today),
)

fun SignUp.toDTO(): SignUpDTO = SignUpDTO(
    id = id.value,
    hikeId = hikeId.value,
    hiker = hiker.displayName,
    requestedAt = requestedAt.value,
    status = status.toDTO(),
)

fun StatusChangeRecord.toDTO(): HikeStatusDTO = HikeStatusDTO(
    from = from?.toDTO(),
    to = to.toDTO(),
    actor = actor.toDTO(),
    occurredAt = occurredAt,
)

fun CancellationRecord.toDTO(): HikeStatusDTO = HikeStatusDTO(
    from = null,
    to = HikeStatus.CANCELLED.toDTO(),
    actor = actor.toDTO(),
    occurredAt = occurredAt,
    reason = reason,
)

/**
 * Convertit en DTO n'importe quel resultat de commande applicative, en
 * descendant dans les listes. Une seule fonction polymorphe absorbe toute la
 * richesse des agregats Hiker et HikeEvent, ce qui dispense l'adaptateur web
 * d'une conversion par commande, et lui evite d'importer le domaine.
 */
fun toResponse(result: Any?): Any? = when (result) {
    null -> null
    is HikeEvent -> result.toDTO()
    is Hiker -> result.toDTO()
    is SignUp -> result.toDTO()
    is StatusChangeRecord -> result.toDTO()
    is CancellationRecord -> result.toDTO()
    is HikeEventId -> IdDTO(result.value)
    is HikerId -> IdDTO(result.value)
    is SignUpId -> IdDTO(result.value)
    is SignUpStatus -> result.toDTO()
    is HikeStatus -> result.toDTO()
    is EventDifficulty -> result.toDTO()
    is HikerDifficulty -> result.toDTO()
    is MembershipStatus -> result.toDTO()
    is List<*> -> result.map(::toResponse)
    else -> result
}
