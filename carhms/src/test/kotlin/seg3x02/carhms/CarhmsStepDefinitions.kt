package seg3x02.carhms

import seg3x02.carhms.application.dtos.queries.*
import seg3x02.carhms.domain.DomainEventEmitter
import seg3x02.carhms.domain.DomainStateChange
import seg3x02.carhms.application.services.*
import seg3x02.carhms.application.usecases.implementation.ContractUseCases
import seg3x02.carhms.domain.notifications.NotificationService
import seg3x02.carhms.domain.weather.Forecast
import seg3x02.carhms.domain.weather.WeatherService
import ch.qos.logback.classic.Level
import ch.qos.logback.classic.Logger as LogbackLogger
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.read.ListAppender
import io.cucumber.java.After
import io.cucumber.java.Before
import io.cucumber.java.en.Given
import io.cucumber.java.en.Then
import io.cucumber.java.en.When
import org.slf4j.LoggerFactory
import seg3x02.carhms.domain.hikeevents.ActorKind
import seg3x02.carhms.domain.hikeevents.ActorRef
import seg3x02.carhms.domain.hikeevents.CancellationRecord
import seg3x02.carhms.domain.hikeevents.HikeEvent
import seg3x02.carhms.domain.hikeevents.HikeEventCapacity
import seg3x02.carhms.domain.hikeevents.HikeEventId
import seg3x02.carhms.domain.hikeevents.HikeEventRepository
import seg3x02.carhms.domain.hikeevents.HikeEventsFacade
import seg3x02.carhms.domain.hikeevents.StubHikeEventsFactory
import seg3x02.carhms.domain.hikeevents.HikeSchedule
import seg3x02.carhms.domain.hikeevents.HikeStatus
import seg3x02.carhms.domain.hikeevents.HikeTitle
import seg3x02.carhms.domain.hikeevents.HikerRef
import seg3x02.carhms.domain.hikeevents.OrganizerRef
import seg3x02.carhms.domain.hikeevents.SignUp
import seg3x02.carhms.domain.hikeevents.SignUpId
import seg3x02.carhms.domain.hikeevents.SignUpStatus
import seg3x02.carhms.domain.hikeevents.SignUpTime
import seg3x02.carhms.domain.hikeevents.SignUpWindow
import seg3x02.carhms.domain.hikeevents.StatusChangeRecord
import seg3x02.carhms.domain.hikeevents.Difficulty as EventDifficulty
import seg3x02.carhms.domain.hikeevents.EmailAddress as EventEmail
import seg3x02.carhms.domain.hikers.CertificationNumber
import seg3x02.carhms.domain.hikers.CertificationValidity
import seg3x02.carhms.domain.hikers.DateOfBirth
import seg3x02.carhms.domain.hikers.EmergencyContact
import seg3x02.carhms.domain.hikers.Hiker
import seg3x02.carhms.domain.hikers.HikerFacade
import seg3x02.carhms.domain.hikers.StubHikerFactory
import seg3x02.carhms.domain.hikers.HikerId
import seg3x02.carhms.domain.hikers.HikerRepository
import seg3x02.carhms.domain.hikers.Invitation
import seg3x02.carhms.domain.hikers.InvitationCode
import seg3x02.carhms.domain.hikers.InvitationId
import seg3x02.carhms.domain.hikers.InvitationRepository
import seg3x02.carhms.domain.hikers.HomeAddress
import seg3x02.carhms.domain.hikers.LeaderCertification
import seg3x02.carhms.domain.hikers.MembershipStatus
import seg3x02.carhms.domain.hikers.PersonName
import seg3x02.carhms.domain.hikers.PhoneNumber
import seg3x02.carhms.domain.hikers.WaiverAcceptance
import seg3x02.carhms.domain.hikers.Difficulty as HikerDifficulty
import seg3x02.carhms.domain.hikers.EmailAddress as HikerEmail
import seg3x02.carhms.domain.trails.CcnPublication
import seg3x02.carhms.domain.trails.HikingPermission
import seg3x02.carhms.domain.trails.OpeningSeason
import seg3x02.carhms.domain.trails.ParkingAvailability
import seg3x02.carhms.domain.trails.Trail
import seg3x02.carhms.domain.trails.CcnTrailApi
import seg3x02.carhms.domain.trails.TrailLocation
import seg3x02.carhms.domain.trails.TrailName
import seg3x02.carhms.domain.trails.TrailApplicationService
import seg3x02.carhms.domain.trails.TrailRoute
import seg3x02.carhms.domain.trails.TrailSector
import seg3x02.carhms.domain.trails.TrailSurface
import seg3x02.carhms.domain.trails.TrailType
import seg3x02.carhms.domain.trails.TrailZone
import seg3x02.carhms.domain.trails.TrailheadLocation
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.MonthDay
import java.time.ZoneId
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MutableClock(private var current: Instant, private val zone: ZoneId) : Clock() {

    override fun getZone(): ZoneId = zone

    override fun withZone(zone: ZoneId): Clock = MutableClock(current, zone)

    override fun instant(): Instant = current

    fun today(): LocalDate = LocalDate.ofInstant(current, zone)

    fun setTo(dateTime: LocalDateTime) {
        current = dateTime.atZone(zone).toInstant()
    }
}

class InMemoryHikerRepository : HikerRepository {

    private val hikers = LinkedHashMap<String, Hiker>()

    val count: Int
        get() = hikers.size

    override fun save(hiker: Hiker) {
        hikers[hiker.id.value] = hiker
    }

    override fun findById(hikerId: HikerId): Hiker? = hikers[hikerId.value]

    override fun findByEmail(email: HikerEmail): Hiker? = hikers.values.firstOrNull { it.email == email }
}

class InMemoryHikeEventRepository : HikeEventRepository {

    private val events = LinkedHashMap<String, HikeEvent>()
    private val signUpIndex = LinkedHashMap<String, String>()

    val count: Int
        get() = events.size

    override fun save(hikeEvent: HikeEvent) {
        events[hikeEvent.id.value] = hikeEvent
        hikeEvent.activeSignUps.forEach { signUpIndex[it.id.value] = hikeEvent.id.value }
    }

    override fun findById(hikeId: HikeEventId): HikeEvent? = events[hikeId.value]

    override fun findByStatus(status: HikeStatus): List<HikeEvent> = events.values.filter { it.status == status }

    override fun findBySignUpId(signUpId: SignUpId): HikeEvent? = signUpIndex[signUpId.value]?.let { events[it] }

    override fun findByHiker(hikerId: HikerId): List<HikeEvent> =
        events.values.filter { it.signUpsOf(hikerId).isNotEmpty() }
}

class LogCapture(loggerName: String) {

    private val logger = LoggerFactory.getLogger(loggerName) as LogbackLogger
    private val appender = ListAppender<ILoggingEvent>()

    fun attach() {
        appender.list.clear()
        appender.start()
        logger.addAppender(appender)
    }

    fun detach() {
        logger.detachAppender(appender)
        appender.stop()
    }

    fun has(level: Level, fragment: String): Boolean =
        appender.list.any { it.level == level && it.formattedMessage.contains(fragment) }
}

class StubCcnTrailApi : CcnTrailApi {

    private val trails = LinkedHashMap<String, Trail>()

    fun publish(trail: Trail) {
        trails[trail.name.normalized] = trail
    }

    override fun getAllTrails(): List<Trail> = trails.values.toList()

    override fun getTrailByName(name: TrailName): Trail? = trails[name.normalized]
}

class InvitationLedger : InvitationRepository {
    private val issued = LinkedHashMap<InvitationCode, Invitation>()

    fun issue(code: String, email: String) {
        val typed = InvitationCode(code)
        save(Invitation(InvitationId(java.util.UUID.randomUUID().toString()), typed, HikerEmail(email)))
    }

    override fun findByCode(code: InvitationCode): Invitation? = issued[code]
    override fun save(invitation: Invitation) { issued[invitation.code] = invitation }
    fun isUsable(code: String, email: String): Boolean =
        findByCode(InvitationCode(code))?.isUsableFor(HikerEmail(email)) == true
    fun markUsed(code: String) { save(requireNotNull(findByCode(InvitationCode(code))).consume()) }
    fun isUsed(code: String): Boolean = findByCode(InvitationCode(code))?.used == true
    fun idOf(code: String): String = requireNotNull(findByCode(InvitationCode(code))).id.value
}

class RecordingNotifier : NotificationService {

    private val sent = mutableListOf<Triple<String, String, String>>()

    override fun send(recipient: String, kind: String, body: String) {
        sent.add(Triple(recipient, kind, body))
    }

    fun sentTo(recipient: String, kind: String): Boolean = sent.any { it.first == recipient && it.second == kind }

    fun recipientsOf(kind: String): List<String> = sent.filter { it.second == kind }.map { it.first }

    fun bodiesOf(kind: String): List<String> = sent.filter { it.second == kind }.map { it.third }
}

class StubWeatherService : WeatherService {

    private var forecast = Forecast.CLEAR
    private var available = true

    fun publish(forecast: Forecast) {
        this.forecast = forecast
        available = true
    }

    fun makeUnavailable() {
        available = false
    }

    var lastRequestedDate: LocalDate? = null
        private set
    var lastRequestedLocation: TrailheadLocation? = null
        private set

    override fun forecastAt(location: TrailheadLocation, date: LocalDate): Forecast {
        lastRequestedDate = date
        lastRequestedLocation = location
        check(available) { "Previsions indisponibles pour ${location.description}" }
        return forecast
    }
}

data class HikerInfo(
    val name: PersonName,
    val phone: PhoneNumber,
    val homeAddress: HomeAddress,
    val emergencyContact: EmergencyContact,
    val skillLevel: HikerDifficulty,
)

class RecordingDomainEventEmitter : DomainEventEmitter {
    val events = mutableListOf<DomainStateChange>()
    override fun emit(event: DomainStateChange) {
        events.add(event)
    }
}

class CarhmsStepDefinitions {

    private lateinit var clock: MutableClock
    private lateinit var eventEmitter: RecordingDomainEventEmitter
    private lateinit var hikerRepository: InMemoryHikerRepository
    private lateinit var hikeEventRepository: InMemoryHikeEventRepository
    private lateinit var trailApi: StubCcnTrailApi
    private lateinit var hikerFacade: HikerFacade
    private lateinit var hikeEventsFacade: HikeEventsFacade
    private lateinit var trailService: TrailApplicationService
    private lateinit var trailLogs: LogCapture
    private lateinit var invitations: InvitationLedger
    private lateinit var notifier: RecordingNotifier
    private lateinit var weather: StubWeatherService
    private lateinit var commands: ContractUseCases

    private var fillerCount = 0
    private var lastResult: Result<Any?> = Result.success(null)
    private var commandEvents: List<DomainStateChange> = emptyList()

    private fun <T> capture(block: () -> T): Result<T> {
        val before = eventEmitter.events.size
        val result = runCatching(block)
        commandEvents = eventEmitter.events.drop(before)
        if (result.isFailure) assertTrue(commandEvents.isEmpty(), "A failed command emitted domain events")
        return result
    }

    private fun assertChange(operation: String, aggregateId: String, subjectId: String = aggregateId,
                             newState: String? = null) {
        assertEquals(1, commandEvents.count { it.operation == operation && it.aggregateId == aggregateId &&
            it.subjectId == subjectId && (newState == null || it.newState == newState) },
            "Expected one event: $operation / $subjectId / $newState")
    }

    private var organizerEmail = ""
    private var hikeTrailName = DEFAULT_TRAIL
    private var hikeDate: LocalDate = LocalDate.EPOCH
    private var signUpDeadline: LocalDate = LocalDate.EPOCH
    private var createdHikeId: HikeEventId? = null
    private var hikeCountBefore = 0

    private var invitationCode = DEFAULT_CODE
    private var memberEmail = DEFAULT_MEMBER_EMAIL
    private var memberDateOfBirth: LocalDate = LocalDate.EPOCH
    private var guardianName: String? = null
    private var hikerCountBefore = 0

    private var actorEmail = ""
    private val adminEmails = LinkedHashSet<String>()
    private var targetHikerEmail = ""
    private var viewedHiker: Hiker? = null
    private var infoBefore: HikerInfo? = null
    private var requestedSkillLevel: HikerDifficulty? = null
    private var requestedMembershipStatus: MembershipStatus? = null
    private var requestedCertification: LeaderCertification? = null

    private var currentHikeId: HikeEventId? = null
    private var requestedHikeId: HikeEventId? = null
    private var viewedHike: HikeEvent? = null
    private var currentSignUpId: SignUpId? = null
    private val signUpOwners = LinkedHashMap<String, Pair<HikeEventId, String>>()
    private var waitlistBefore: List<String> = emptyList()
    private var waitlistOthersBefore: List<String> = emptyList()
    private var promotedSignUpId: SignUpId? = null
    private var cancelledSignUpId: SignUpId? = null
    private var signUpStatusesBefore: Map<String, SignUpStatus> = emptyMap()
    private var closeRecord: StatusChangeRecord? = null
    private var cancellationRecord: CancellationRecord? = null
    private var cancellationReason = ""
    private var cancellationRecipients: List<String> = emptyList()
    private var reminderRecipients: List<String> = emptyList()
    private var waitlistedEmails: List<String> = emptyList()

    private var listedSignUps: List<SignUp> = emptyList()
    private var listedHikes: List<HikeEvent> = emptyList()
    private var lastQueryResult: List<Any> = emptyList()
    private var expectedActiveSignUpIds: Set<String> = emptySet()
    private var expectedOpenHikeIds: Set<String> = emptySet()
    private var searchTrailName: String? = null
    private var lookedUpTrailName = DEFAULT_TRAIL
    private var searchDate: LocalDate? = null
    private var searchDifficulty: EventDifficulty? = null

    @Before
    fun prepareScenario() {
        clock = MutableClock(FIXED_NOW.atZone(ZONE).toInstant(), ZONE)
        hikerRepository = InMemoryHikerRepository()
        hikeEventRepository = InMemoryHikeEventRepository()
        trailApi = StubCcnTrailApi()
        eventEmitter = RecordingDomainEventEmitter()
        invitations = InvitationLedger()
        hikerFacade = HikerFacade(StubHikerFactory(), hikerRepository, clock, eventEmitter, invitations)
        hikeEventsFacade = HikeEventsFacade(StubHikeEventsFactory(clock), hikeEventRepository, clock, eventEmitter)
        trailService = TrailApplicationService(trailApi)
        notifier = RecordingNotifier()
        weather = StubWeatherService()
        commands = ContractUseCases(hikerFacade, hikeEventsFacade,
            trailService, AdministratorService { isAdmin(it) }, notifier, weather, clock)
        fillerCount = 0
        lastResult = Result.success(null)
        commandEvents = emptyList()
        organizerEmail = ""
        hikeTrailName = DEFAULT_TRAIL
        hikeDate = clock.today().plusMonths(1)
        signUpDeadline = hikeDate.minusWeeks(1)
        createdHikeId = null
        hikeCountBefore = 0
        invitationCode = DEFAULT_CODE
        memberEmail = DEFAULT_MEMBER_EMAIL
        memberDateOfBirth = clock.today().minusYears(30)
        guardianName = null
        hikerCountBefore = 0
        actorEmail = ""
        adminEmails.clear()
        targetHikerEmail = ""
        viewedHiker = null
        infoBefore = null
        requestedSkillLevel = null
        requestedMembershipStatus = null
        requestedCertification = null
        currentHikeId = null
        requestedHikeId = null
        viewedHike = null
        currentSignUpId = null
        signUpOwners.clear()
        waitlistBefore = emptyList()
        waitlistOthersBefore = emptyList()
        promotedSignUpId = null
        cancelledSignUpId = null
        signUpStatusesBefore = emptyMap()
        closeRecord = null
        cancellationRecord = null
        cancellationReason = ""
        cancellationRecipients = emptyList()
        reminderRecipients = emptyList()
        waitlistedEmails = emptyList()
        listedSignUps = emptyList()
        listedHikes = emptyList()
        lastQueryResult = emptyList()
        expectedActiveSignUpIds = emptySet()
        expectedOpenHikeIds = emptySet()
        searchTrailName = null
        lookedUpTrailName = DEFAULT_TRAIL
        searchDate = null
        searchDifficulty = null
        trailLogs = LogCapture(TRAIL_SERVICE_LOGGER)
        trailLogs.attach()
    }

    @After
    fun tearDownScenario() {
        trailLogs.detach()
    }

    @Given("un organisateur de randonnee connecte a une certification valide a la date de la randonnee")
    fun organizerWithCertificationValidOnHikeDate() {
        seedOrganizer(HikerDifficulty.VERY_DIFFICULT, hikeDate.plusMonths(1))
    }

    @Given("un organisateur de randonnee connecte a une certification valide")
    fun organizerWithValidCertification() {
        seedOrganizer(HikerDifficulty.VERY_DIFFICULT, hikeDate.plusMonths(1))
    }

    @Given("un organisateur de randonnee connecte dont la certification expire avant la date de la randonnee")
    fun organizerWithCertificationExpiringBeforeHikeDate() {
        seedOrganizer(HikerDifficulty.VERY_DIFFICULT, hikeDate.minusDays(1))
    }

    @Given("un organisateur de randonnee connecte a le niveau d'organisateur {string}")
    fun organizerWithLevel(level: String) {
        seedOrganizer(skillLevel(level), hikeDate.plusMonths(1))
    }

    @Given("son niveau d'organisateur est au moins egal a la difficulte du sentier")
    fun organizerLevelCoversTrailDifficulty() {
        seedOrganizer(HikerDifficulty.VERY_DIFFICULT, hikeDate.plusMonths(1))
    }

    @Given("le sentier est un sentier de la CCN sur lequel la randonnee est permise")
    fun trailPermitsHiking() {
        seedDefaultTrail()
        hikeTrailName = DEFAULT_TRAIL
        assertTrue(trailApi.getTrailByName(TrailName(hikeTrailName))!!.permitsHiking)
    }

    @Given("la date de la randonnee se situe dans la saison d'ouverture du sentier")
    fun hikeDateWithinOpeningSeason() {
        assertTrue(trailApi.getTrailByName(TrailName(hikeTrailName))!!.isOpenOn(hikeDate))
    }

    @Given("la date limite d'inscription ne precede pas de plus de deux semaines la date de la randonnee")
    fun deadlineWithinTwoWeeksOfHikeDate() {
        signUpDeadline = hikeDate.minusWeeks(1)
    }

    @Given("le sentier choisi n'autorise pas la randonnee selon les donnees de la CCN")
    fun trailForbidsHiking() {
        hikeTrailName = FORBIDDEN_TRAIL
        seedTrail(
            FORBIDDEN_TRAIL,
            EventDifficulty.MODERATE,
            HikingPermission.NOT_PERMITTED,
            OpeningSeason.YEAR_ROUND,
        )
    }

    @Given("le sentier choisi ne figure pas dans les donnees publiees par la CCN")
    fun trailIsNotPublished() {
        hikeTrailName = UNKNOWN_TRAIL
        assertNull(trailApi.getTrailByName(TrailName(hikeTrailName)))
    }

    @Given("la date de la randonnee se situe hors de la saison d'ouverture du sentier")
    fun hikeDateOutsideOpeningSeason() {
        hikeTrailName = WINTER_TRAIL
        seedTrail(
            WINTER_TRAIL,
            EventDifficulty.MODERATE,
            HikingPermission.PERMITTED,
            OpeningSeason(MonthDay.of(12, 1), MonthDay.of(3, 31)),
        )
        hikeDate = LocalDate.of(clock.today().year, 7, 15)
        signUpDeadline = hikeDate.minusWeeks(1)
        assertFalse(trailApi.getTrailByName(TrailName(hikeTrailName))!!.isOpenOn(hikeDate))
    }

    @Given("la date limite d'inscription precede de plus de deux semaines la date de la randonnee")
    fun deadlinePrecedesHikeDateByMoreThanTwoWeeks() {
        signUpDeadline = hikeDate.minusWeeks(3)
    }

    @Given("le sentier choisi est de difficulte {string}")
    fun trailWithDifficulty(label: String) {
        val difficulty = eventDifficulty(label)
        hikeTrailName = "Sentier ${difficulty.label}"
        seedTrail(hikeTrailName, difficulty, HikingPermission.PERMITTED, OpeningSeason.YEAR_ROUND)
    }

    @Given("un randonneur connecte n'est pas organisateur de randonnee")
    fun loggedInHikerIsNotOrganizer() {
        seedDefaultTrail()
        organizerEmail = ACTOR_EMAIL
        actorEmail = ACTOR_EMAIL
        registerHikerIfAbsent(organizerEmail, HikerDifficulty.MODERATE)
        assertFalse(hikerRepository.findByEmail(HikerEmail(organizerEmail))!!.isOrganizer)
    }

    @When("l'organisateur soumet les informations de la randonnee")
    fun organizerSubmitsHikeInformation() {
        submitCreateHike()
    }

    @When("le randonneur tente de creer une randonnee")
    fun hikerAttemptsToCreateHike() {
        submitCreateHike()
    }

    @Then("le systeme attribue un identifiant unique a la randonnee")
    fun systemAssignsUniqueHikeId() {
        val id = lastResult.getOrThrow() as HikeEventId
        createdHikeId = id
        assertTrue(id.value.isNotBlank())
        assertNotNull(hikeEventRepository.findById(id))
    }

    @Then("la randonnee est enregistree avec le statut ouverte")
    fun hikeIsStoredAsOpen() {
        assertEquals(HikeStatus.OPEN, createdHike().status)
        assertChange("HikeCreated", createdHike().id.value, newState = HikeStatus.OPEN.label)
    }

    @Then("la difficulte de la randonnee est celle de son sentier publiee par la CCN")
    fun hikeDifficultyComesFromTrail() {
        val published = trailApi.getTrailByName(TrailName(hikeTrailName))!!
        assertEquals(published.difficulty, createdHike().trail.difficulty)
    }

    @Then("l'organisateur ayant cree la randonnee est consigne")
    fun creatingOrganizerIsRecorded() {
        val hike = createdHike()
        assertEquals(organizerEmail, hike.organizer.email.value)
        assertEquals(organizerEmail, hike.statusHistory.first().actor.identifier)
    }

    @Then("les randonneurs peuvent s'y inscrire")
    fun hikersCanSignUp() {
        assertTrue(createdHike().status.acceptsSignUps)
    }

    @Then("le systeme refuse la creation")
    fun systemRefusesCreation() {
        assertTrue(lastResult.isFailure, "La creation aurait du etre refusee")
    }

    @Then("aucune randonnee n'est creee")
    fun noHikeIsCreated() {
        assertEquals(hikeCountBefore, hikeEventRepository.count)
    }

    @Given("un code d'invitation valide et non utilise a ete emis pour le courriel {string}")
    fun unusedInvitationIssuedFor(email: String) {
        memberEmail = email
        invitations.issue(invitationCode, email)
    }

    @Given("un code d'invitation valide et non utilise a ete emis pour le courriel du membre")
    fun unusedInvitationIssuedForMember() {
        invitations.issue(invitationCode, memberEmail)
    }

    @Given("un code d'invitation valide a ete emis pour le courriel {string}")
    fun invitationIssuedFor(email: String) {
        memberEmail = email
        invitations.issue(invitationCode, email)
    }

    @Given("aucun randonneur n'est enregistre avec ce courriel")
    fun noHikerRegisteredWithThatEmail() {
        assertNull(hikerRepository.findByEmail(HikerEmail(memberEmail)))
    }

    @Given("la date de naissance du membre indique qu'il a moins de 18 ans")
    fun memberIsAMinor() {
        memberDateOfBirth = clock.today().minusYears(15)
        assertTrue(DateOfBirth(memberDateOfBirth).isMinorOn(clock.today()))
    }

    @Given("aucun code d'invitation ne correspond au code saisi")
    fun noInvitationMatchesTheCode() {
        invitationCode = UNKNOWN_CODE
        assertFalse(invitations.isUsable(invitationCode, memberEmail))
    }

    @Given("un code d'invitation a deja ete utilise")
    fun invitationAlreadyUsed() {
        invitations.issue(invitationCode, memberEmail)
        invitations.markUsed(invitationCode)
    }

    @When("le membre soumet ce code, des informations de randonneur valides et accepte la decharge de responsabilite")
    fun memberSubmitsCodeAndValidInformation() {
        submitRegisterHiker()
    }

    @When("le membre soumet ses informations et le nom du tuteur legal qui accepte la decharge")
    fun memberSubmitsInformationWithGuardian() {
        guardianName = GUARDIAN_NAME
        submitRegisterHiker()
    }

    @When("le membre soumet ses informations sans le nom d'un tuteur legal")
    fun memberSubmitsInformationWithoutGuardian() {
        guardianName = null
        submitRegisterHiker()
    }

    @When("le membre soumet ses informations")
    fun memberSubmitsInformation() {
        submitRegisterHiker()
    }

    @When("le membre soumet ce code et ses informations")
    fun memberSubmitsCodeAndInformation() {
        submitRegisterHiker()
    }

    @When("le membre soumet ce code avec le courriel {string}")
    fun memberSubmitsCodeWithEmail(email: String) {
        memberEmail = email
        submitRegisterHiker()
    }

    @Then("le systeme enregistre le nouveau randonneur avec une adhesion active")
    fun systemRegistersHikerWithActiveMembership() {
        val id = lastResult.getOrThrow() as HikerId
        assertEquals(MembershipStatus.ACTIVE, hikerRepository.findById(id)!!.membershipStatus)
        assertChange("HikerRegistered", id.value, newState = MembershipStatus.ACTIVE.label)
    }

    @Then("le code d'invitation devient utilise")
    fun invitationBecomesUsed() {
        assertTrue(invitations.isUsed(invitationCode))
        assertChange("InvitationConsumed", invitations.idOf(invitationCode), newState = "used")
    }

    @Then("le randonneur peut s'inscrire a des randonnees")
    fun hikerMaySignUpForHikes() {
        assertTrue(subjectHiker().canSignUpForHikes)
    }

    @Then("le randonneur ne peut plus s'inscrire a des randonnees")
    fun hikerMayNoLongerSignUpForHikes() {
        assertFalse(subjectHiker().canSignUpForHikes)
    }

    @Then("le nom du tuteur legal est consigne")
    fun guardianNameIsRecorded() {
        val waiver = subjectHiker().waiver
        assertTrue(waiver.isSignedByGuardian)
        assertEquals(GUARDIAN_NAME, waiver.legalGuardianName)
    }

    @Then("le systeme refuse l'enregistrement")
    fun systemRefusesRegistration() {
        assertTrue(lastResult.isFailure, "L'enregistrement aurait du etre refuse")
    }

    @Then("le code d'invitation reste non utilise")
    fun invitationStaysUnused() {
        assertFalse(invitations.isUsed(invitationCode))
    }

    @Then("aucun randonneur n'est cree")
    fun noHikerIsCreated() {
        assertEquals(hikerCountBefore, hikerRepository.count)
    }

    @Given("un randonneur connecte a une adhesion active")
    fun loggedInHikerWithActiveMembership() {
        actorEmail = ACTOR_EMAIL
        targetHikerEmail = ACTOR_EMAIL
        registerHikerIfAbsent(actorEmail, HikerDifficulty.MODERATE)
        assertTrue(hikerRepository.findByEmail(HikerEmail(actorEmail))!!.canSignUpForHikes)
    }

    @Given("un randonneur connecte a une adhesion expiree")
    fun loggedInHikerWithExpiredMembership() {
        actorEmail = ACTOR_EMAIL
        targetHikerEmail = ACTOR_EMAIL
        val id = registerHikerIfAbsent(actorEmail, HikerDifficulty.MODERATE)
        hikerFacade.updateMembershipStatus(id, MembershipStatus.EXPIRED, HikerEmail(ADMIN_EMAIL))
    }

    @Given("un randonneur connecte a le niveau d'habilete {string}")
    fun loggedInHikerWithSkillLevel(label: String) {
        actorEmail = ACTOR_EMAIL
        targetHikerEmail = ACTOR_EMAIL
        registerHikerIfAbsent(actorEmail, skillLevel(label))
    }

    @Given("une randonnee ouverte a au moins deux places libres")
    fun openHikeWithAtLeastTwoFreePlaces() {
        seedDefaultTrail()
        seedHike(DEFAULT_TRAIL, capacity = 3, confirmed = 1)
        assertEquals(HikeStatus.OPEN, currentHike().status)
        assertTrue(currentHike().occupancy.remainingPlaces >= 2)
    }

    @Given("une randonnee ouverte n'a plus qu'une seule place libre")
    fun openHikeWithASingleFreePlace() {
        seedDefaultTrail()
        seedHike(DEFAULT_TRAIL, capacity = 2, confirmed = 1)
        assertEquals(1, currentHike().occupancy.remainingPlaces)
    }

    @Given("une randonnee ouverte a des places libres")
    fun openHikeWithFreePlaces() {
        seedDefaultTrail()
        seedHike(DEFAULT_TRAIL, capacity = 3, confirmed = 0)
        assertTrue(currentHike().occupancy.hasFreePlaces)
    }

    @Given("une randonnee est complete")
    fun hikeIsFull() {
        seedDefaultTrail()
        seedHike(DEFAULT_TRAIL, capacity = 1, confirmed = 1)
        assertEquals(HikeStatus.FULL, currentHike().status)
    }

    @Given("une randonnee ouverte est de difficulte {string}")
    fun openHikeWithDifficulty(label: String) {
        val difficulty = eventDifficulty(label)
        val name = "Sentier ${difficulty.label}"
        seedTrail(name, difficulty, HikingPermission.PERMITTED, OpeningSeason.YEAR_ROUND)
        seedHike(name, capacity = 3, confirmed = 0)
        assertEquals(HikeStatus.OPEN, currentHike().status)
    }

    @Given("la difficulte de la randonnee est au plus d'un niveau superieur au niveau d'habilete du randonneur")
    fun hikeDifficultyIsWithinReach() {
        val hiker = hikerRepository.findByEmail(HikerEmail(actorEmail))!!
        assertTrue(hiker.skillLevel.permitsHikeOfDifficulty(toHikerDifficulty(currentHike().trail.difficulty)))
    }

    @Given("la date limite d'inscription d'une randonnee est passee")
    fun hikeSignUpDeadlineHasPassed() {
        seedDefaultTrail()
        seedHike(
            DEFAULT_TRAIL,
            capacity = 3,
            confirmed = 1,
            date = clock.today().plusDays(1),
            deadline = clock.today().minusDays(1),
            requestedAt = clock.today().minusDays(5).atTime(9, 0),
        )
        assertTrue(currentHike().signUpWindow.hasPassed(clock.today()))
    }

    @When("le randonneur confirme son inscription a cette randonnee")
    fun hikerConfirmsSignUp() {
        submitSignUp()
    }

    @When("le randonneur tente de s'inscrire a cette randonnee")
    fun hikerAttemptsToSignUp() {
        submitSignUp()
    }

    @Then("le systeme enregistre une inscription au statut confirmee")
    fun systemRecordsConfirmedSignUp() {
        lastResult.getOrThrow()
        assertEquals(SignUpStatus.CONFIRMED, signUpOf(currentSignUpId!!).status)
        assertChange("SignUpCreated", currentHike().id.value, currentSignUpId!!.value, SignUpStatus.CONFIRMED.label)
    }

    @Then("l'heure de l'inscription est consignee")
    fun signUpTimeIsRecorded() {
        assertEquals(LocalDateTime.now(clock), signUpOf(currentSignUpId!!).requestedAt.value)
    }

    @Then("la randonnee reste ouverte")
    fun hikeStaysOpen() {
        assertEquals(HikeStatus.OPEN, currentHike().status)
    }

    @Then("un courriel de confirmation est envoye au randonneur")
    fun confirmationEmailIsSent() {
        assertTrue(notifier.sentTo(actorEmail, CONFIRMATION_EMAIL))
    }

    @Then("la randonnee devient complete")
    fun hikeBecomesFull() {
        assertEquals(HikeStatus.FULL, currentHike().status)
        assertChange("HikeStatusChanged", currentHike().id.value, newState = HikeStatus.FULL.label)
    }

    @Then("le systeme enregistre une inscription au statut en liste d'attente")
    fun systemRecordsWaitlistedSignUp() {
        lastResult.getOrThrow()
        assertEquals(SignUpStatus.WAITLISTED, signUpOf(currentSignUpId!!).status)
        assertChange("SignUpCreated", currentHike().id.value, currentSignUpId!!.value, SignUpStatus.WAITLISTED.label)
    }

    @Then("la position du randonneur suit l'ordre des inscriptions")
    fun waitlistPositionFollowsSignUpOrder() {
        val position = currentHike().waitlistPositionOf(currentSignUpId!!)
        assertNotNull(position)
        assertEquals(waitlistBefore.size + 1, position.value)
    }

    @Then("un courriel indiquant sa position dans la liste d'attente est envoye au randonneur")
    fun waitlistEmailIsSent() {
        assertTrue(notifier.sentTo(actorEmail, WAITLIST_EMAIL))
        val position = requireNotNull(currentHike().waitlistPositionOf(currentSignUpId!!)).value
        assertTrue(notifier.bodiesOf(WAITLIST_EMAIL).any { it == "Position: $position" })
    }

    @Then("le systeme refuse l'inscription")
    fun systemRefusesSignUp() {
        assertTrue(lastResult.isFailure, "L'inscription aurait du etre refusee")
    }

    @Then("aucune inscription n'est creee")
    fun noSignUpIsCreated() {
        assertTrue(currentHike().signUpsOf(requireNotNull(hikerRepository.findByEmail(HikerEmail(actorEmail))).id).isEmpty())
    }

    @Given("un randonneur a une inscription confirmee a cette randonnee")
    fun hikerHasConfirmedSignUpForThatHike() {
        val signUp = currentHike().activeSignUps.first { it.status == SignUpStatus.CONFIRMED }
        actorEmail = signUp.hiker.email.value
        currentSignUpId = signUp.id
    }

    @Given("au moins un randonneur est en liste d'attente")
    fun atLeastOneHikerIsWaitlisted() {
        addSignUp(currentHikeId!!, nextFillerEmail(), LocalDateTime.now(clock).plusHours(1))
        assertTrue(currentHike().waitlist.isNotEmpty())
    }

    @Given("la liste d'attente est vide")
    fun waitlistIsEmpty() {
        assertTrue(currentHike().waitlist.isEmpty())
    }

    @Given("un randonneur a une inscription en liste d'attente")
    fun hikerHasWaitlistedSignUp() {
        seedDefaultTrail()
        val hikeId = seedHike(DEFAULT_TRAIL, capacity = 1, confirmed = 1)
        val base = LocalDateTime.now(clock)
        addSignUp(hikeId, nextFillerEmail(), base.plusHours(1))
        actorEmail = nextFillerEmail()
        currentSignUpId = addSignUp(hikeId, actorEmail, base.plusHours(2))
        addSignUp(hikeId, nextFillerEmail(), base.plusHours(3))
        assertEquals(SignUpStatus.WAITLISTED, signUpOf(currentSignUpId!!).status)
    }

    @Given("une inscription appartient a un autre randonneur")
    fun signUpBelongsToAnotherHiker() {
        seedDefaultTrail()
        seedHike(DEFAULT_TRAIL, capacity = 3, confirmed = 1)
        currentSignUpId = currentHike().activeSignUps.first().id
        actorEmail = nextFillerEmail()
        registerHikerIfAbsent(actorEmail, HikerDifficulty.MODERATE)
    }

    @When("le randonneur confirme l'annulation de son inscription")
    fun hikerConfirmsSignUpCancellation() {
        submitCancelSignUp()
    }

    @When("le randonneur tente d'annuler son inscription")
    fun hikerAttemptsToCancelOwnSignUp() {
        submitCancelSignUp()
    }

    @When("le randonneur tente d'annuler cette inscription")
    fun hikerAttemptsToCancelThatSignUp() {
        submitCancelSignUp()
    }

    @Then("l'inscription du randonneur passe au statut annulee")
    fun signUpBecomesCancelled() {
        lastResult.getOrThrow()
        assertEquals(SignUpStatus.CANCELLED, signUpOf(currentSignUpId!!).status)
        assertChange("SignUpStatusChanged", currentHike().id.value, currentSignUpId!!.value, SignUpStatus.CANCELLED.label)
    }

    @Then("le premier randonneur de la liste d'attente passe au statut confirmee")
    fun firstWaitlistedBecomesConfirmed() {
        val promoted = promotedSignUpId
        assertNotNull(promoted)
        assertEquals(SignUpStatus.CONFIRMED, signUpOf(promoted).status)
        assertChange("SignUpStatusChanged", currentHike().id.value, promoted.value, SignUpStatus.CONFIRMED.label)
    }

    @Then("un courriel est envoye au randonneur promu")
    fun promotionEmailIsSent() {
        val promoted = promotedSignUpId
        assertNotNull(promoted)
        assertTrue(notifier.sentTo(signUpOf(promoted).hiker.email.value, PROMOTION_EMAIL))
    }

    @Then("la randonnee redevient ouverte")
    fun hikeBecomesOpenAgain() {
        assertEquals(HikeStatus.OPEN, currentHike().status)
        assertChange("HikeStatusChanged", currentHike().id.value, newState = HikeStatus.OPEN.label)
    }

    @Then("l'ordre des autres randonneurs en liste d'attente est preserve")
    fun remainingWaitlistOrderIsPreserved() {
        assertEquals(waitlistOthersBefore, currentHike().waitlist.map { it.id.value })
    }

    @Then("le systeme refuse l'annulation")
    fun systemRefusesCancellation() {
        assertTrue(lastResult.isFailure, "L'annulation aurait du etre refusee")
    }

    @Then("l'inscription reste confirmee")
    fun signUpStaysConfirmed() {
        assertEquals(SignUpStatus.CONFIRMED, signUpOf(currentSignUpId!!).status)
    }

    @Given("un randonneur connecte a des inscriptions confirmees, en liste d'attente et annulees")
    fun hikerWithConfirmedWaitlistedAndCancelledSignUps() {
        seedDefaultTrail()
        actorEmail = ACTOR_EMAIL
        registerHikerIfAbsent(actorEmail, HikerDifficulty.VERY_DIFFICULT)
        val confirmedHike = seedHike(DEFAULT_TRAIL, capacity = 3, confirmed = 0)
        val confirmed = addSignUp(confirmedHike, actorEmail, LocalDateTime.now(clock))
        val fullHike = seedHike(DEFAULT_TRAIL, capacity = 1, confirmed = 1)
        val waitlisted = addSignUp(fullHike, actorEmail, LocalDateTime.now(clock).plusHours(1))
        val cancelledHike = seedHike(DEFAULT_TRAIL, capacity = 3, confirmed = 0)
        val cancelled = addSignUp(cancelledHike, actorEmail, LocalDateTime.now(clock).plusHours(2))
        hikeEventsFacade.cancelSignUp(requireNotNull(hikerRepository.findByEmail(HikerEmail(actorEmail))).id, cancelled)
        cancelledSignUpId = cancelled
        expectedActiveSignUpIds = setOf(confirmed.value, waitlisted.value)
    }

    @Given("un randonneur connecte n'a aucune inscription")
    fun hikerWithoutAnySignUp() {
        actorEmail = ACTOR_EMAIL
        registerHikerIfAbsent(actorEmail, HikerDifficulty.MODERATE)
    }

    @When("le randonneur demande la liste de ses inscriptions")
    fun hikerRequestsOwnSignUps() {
        listedSignUps = commands.listHikerSignUps(HikerSignUpsQuery(actorEmail))
        lastQueryResult = listedSignUps
    }

    @Then("le systeme retourne ses inscriptions confirmees et en liste d'attente")
    fun systemReturnsActiveSignUps() {
        assertEquals(expectedActiveSignUpIds, listedSignUps.map { it.id.value }.toSet())
        assertTrue(listedSignUps.all { it.status.isActive })
    }

    @Then("les inscriptions deja annulees ne sont pas retournees")
    fun cancelledSignUpsAreNotReturned() {
        assertTrue(listedSignUps.none { it.status == SignUpStatus.CANCELLED })
        assertTrue(listedSignUps.none { it.id == cancelledSignUpId })
    }

    @Then("le systeme retourne une liste vide")
    fun systemReturnsAnEmptyList() {
        assertTrue(lastQueryResult.isEmpty())
    }

    @Given("le systeme contient des randonnees ouvertes et des randonnees fermees")
    fun systemHasOpenAndClosedHikes() {
        seedDefaultTrail()
        val open = listOf(3L, 1L, 2L).map { months ->
            seedHike(DEFAULT_TRAIL, capacity = 4, confirmed = 1, date = clock.today().plusMonths(months))
        }
        expectedOpenHikeIds = open.map { it.value }.toSet()
        val closed = seedHike(
            DEFAULT_TRAIL,
            capacity = 4,
            confirmed = 0,
            date = clock.today().plusDays(2),
            deadline = clock.today(),
        )
        hikeEventsFacade.closeHike(closed, ActorRef.process(CLOSING_PROCESS))
        assertEquals(HikeStatus.CLOSED, hikeEventRepository.findById(closed)!!.status)
    }

    @Given("le systeme ne contient aucune randonnee ouverte")
    fun systemHasNoOpenHike() {
        seedDefaultTrail()
        val closed = seedHike(
            DEFAULT_TRAIL,
            capacity = 4,
            confirmed = 0,
            date = clock.today().plusDays(2),
            deadline = clock.today(),
        )
        hikeEventsFacade.closeHike(closed, ActorRef.process(CLOSING_PROCESS))
        expectedOpenHikeIds = emptySet()
    }

    @When("un visiteur demande la liste des randonnees ouvertes")
    fun visitorRequestsOpenHikes() {
        listedHikes = commands.listOpenHikes()
        lastQueryResult = listedHikes
    }

    @Then("le systeme retourne uniquement les randonnees ouvertes")
    fun systemReturnsOnlyOpenHikes() {
        assertTrue(listedHikes.isNotEmpty())
        assertTrue(listedHikes.all { it.status == HikeStatus.OPEN })
        assertEquals(expectedOpenHikeIds, listedHikes.map { it.id.value }.toSet())
    }

    @Then("les randonnees sont triees par date croissante")
    fun hikesAreSortedByAscendingDate() {
        val dates = listedHikes.map { it.schedule.startDateTime }
        assertEquals(dates.sorted(), dates)
    }

    @Then("chaque randonnee indique son organisateur et son nombre de places restantes")
    fun eachHikeShowsOrganizerAndRemainingPlaces() {
        assertTrue(listedHikes.isNotEmpty())
        listedHikes.forEach { hike ->
            assertTrue(hike.organizer.email.value.isNotBlank())
            assertTrue(hike.organizer.displayName.isNotBlank())
            assertEquals(hike.capacity.capacity - hike.occupancy.confirmedCount, hike.occupancy.remainingPlaces)
        }
    }

    @Given("le systeme contient des randonnees ouvertes sur plusieurs sentiers")
    fun systemHasOpenHikesOnSeveralTrails() {
        seedDefaultTrail()
        seedTrail(SECOND_TRAIL, EventDifficulty.DIFFICULT, HikingPermission.PERMITTED, OpeningSeason.YEAR_ROUND)
        seedHike(DEFAULT_TRAIL, capacity = 4, confirmed = 0)
        seedHike(SECOND_TRAIL, capacity = 4, confirmed = 0)
    }

    @Given("le systeme contient des randonnees ouvertes a differentes dates")
    fun systemHasOpenHikesOnDifferentDates() {
        seedDefaultTrail()
        seedHike(DEFAULT_TRAIL, capacity = 4, confirmed = 0, date = SEARCH_DATE)
        seedHike(DEFAULT_TRAIL, capacity = 4, confirmed = 0, date = SEARCH_DATE.plusMonths(1))
    }

    @Given("le systeme contient des randonnees ouvertes de differentes difficultes")
    fun systemHasOpenHikesOfDifferentDifficulties() {
        seedDefaultTrail()
        seedTrail(SECOND_TRAIL, EventDifficulty.VERY_DIFFICULT, HikingPermission.PERMITTED, OpeningSeason.YEAR_ROUND)
        seedHike(DEFAULT_TRAIL, capacity = 4, confirmed = 0)
        seedHike(SECOND_TRAIL, capacity = 4, confirmed = 0)
    }

    @Given("le systeme ne contient aucune randonnee ouverte correspondant aux criteres")
    fun systemHasNoOpenHikeMatchingCriteria() {
        seedDefaultTrail()
        seedHike(DEFAULT_TRAIL, capacity = 4, confirmed = 0)
        searchTrailName = UNKNOWN_TRAIL
    }

    @When("un utilisateur recherche les randonnees sur le sentier {string}")
    fun userSearchesByTrail(trailName: String) {
        searchTrailName = trailName
        runSearch()
    }

    @When("un utilisateur recherche les randonnees du {string}")
    fun userSearchesByDate(date: String) {
        searchDate = LocalDate.parse(date)
        runSearch()
    }

    @When("un utilisateur recherche les randonnees de difficulte {string}")
    fun userSearchesByDifficulty(label: String) {
        searchDifficulty = eventDifficulty(label)
        runSearch()
    }

    @When("un utilisateur lance la recherche")
    fun userRunsTheSearch() {
        runSearch()
    }

    @Then("le systeme retourne uniquement les randonnees ouvertes sur ce sentier")
    fun systemReturnsOnlyOpenHikesOnThatTrail() {
        assertTrue(listedHikes.isNotEmpty())
        assertTrue(listedHikes.all { it.status == HikeStatus.OPEN })
        assertTrue(listedHikes.all { it.trail.name.contains(searchTrailName!!, ignoreCase = true) })
    }

    @Then("le systeme retourne uniquement les randonnees ouvertes de cette date")
    fun systemReturnsOnlyOpenHikesOnThatDate() {
        assertTrue(listedHikes.isNotEmpty())
        assertTrue(listedHikes.all { it.status == HikeStatus.OPEN })
        assertTrue(listedHikes.all { it.schedule.date == searchDate })
    }

    @Then("le systeme retourne uniquement les randonnees ouvertes de cette difficulte")
    fun systemReturnsOnlyOpenHikesOfThatDifficulty() {
        assertTrue(listedHikes.isNotEmpty())
        assertTrue(listedHikes.all { it.status == HikeStatus.OPEN })
        assertTrue(listedHikes.all { it.trail.difficulty == searchDifficulty })
    }

    @Given("une randonnee ouverte existe")
    fun anOpenHikeExists() {
        seedDefaultTrail()
        requestedHikeId = seedHike(DEFAULT_TRAIL, capacity = 4, confirmed = 0)
        assertEquals(HikeStatus.OPEN, currentHike().status)
    }

    @Given("aucune randonnee ne porte l'identifiant demande")
    fun noHikeCarriesTheRequestedId() {
        requestedHikeId = HikeEventId(UNKNOWN_HIKE_ID)
        assertNull(hikeEventRepository.findById(requestedHikeId!!))
    }

    @When("un utilisateur demande les details de cette randonnee")
    fun userRequestsHikeDetails() {
        lastResult = capture { commands.viewHikeDetails(HikeDetailsQuery(requestedHikeId!!.value)) }
        viewedHike = lastResult.getOrNull() as? HikeEvent
    }

    @Then("le systeme retourne le titre, la description, le sentier, la date, l'heure de depart, la duree prevue, la date limite d'inscription et la capacite")
    fun systemReturnsHikeDetails() {
        val hike = viewedHike!!
        val expected = requireNotNull(hikeEventRepository.findById(requestedHikeId!!))
        assertEquals(expected.id, hike.id)
        assertEquals(expected.title, hike.title)
        assertEquals(expected.description, hike.description)
        assertEquals(expected.trail, hike.trail)
        assertEquals(expected.schedule, hike.schedule)
        assertEquals(expected.signUpWindow, hike.signUpWindow)
        assertEquals(expected.capacity, hike.capacity)
    }

    @Then("le systeme retourne les informations de l'organisateur")
    fun systemReturnsOrganizerInformation() {
        val organizer = viewedHike!!.organizer
        assertTrue(organizer.email.value.isNotBlank())
        assertTrue(organizer.displayName.isNotBlank())
    }

    @Then("le systeme retourne le nombre de places restantes")
    fun systemReturnsRemainingPlaces() {
        val hike = viewedHike!!
        assertEquals(hike.capacity.capacity - hike.occupancy.confirmedCount, hike.occupancy.remainingPlaces)
    }

    @Then("le systeme signale que la randonnee est introuvable")
    fun systemReportsHikeNotFound()
    {
        assertTrue(lastResult.isFailure, "La randonnee aurait du etre introuvable")
        assertTrue(lastResult.exceptionOrNull() is NoSuchElementException)
    }

    @Given("le systeme contient des randonnees ouvertes de difficultes variees")
    fun systemHasOpenHikesOfVariedDifficulties() {
        EventDifficulty.entries.forEach { difficulty ->
            val name = "Sentier ${difficulty.label}"
            seedTrail(name, difficulty, HikingPermission.PERMITTED, OpeningSeason.YEAR_ROUND)
            seedHike(name, capacity = 4, confirmed = 0)
        }
    }

    @Given("toutes les randonnees ouvertes sont de difficulte {string}")
    fun allOpenHikesHaveDifficulty(label: String) {
        val difficulty = eventDifficulty(label)
        val name = "Sentier ${difficulty.label}"
        seedTrail(name, difficulty, HikingPermission.PERMITTED, OpeningSeason.YEAR_ROUND)
        seedHike(name, capacity = 4, confirmed = 0)
        seedHike(name, capacity = 4, confirmed = 0, date = clock.today().plusMonths(2))
    }

    @When("le randonneur demande les randonnees correspondant a son niveau")
    fun hikerRequestsHikesMatchingSkillLevel() {
        listedHikes = commands.listHikesMatchingSkillLevel(MatchingHikesQuery(actorEmail))
        lastQueryResult = listedHikes
    }

    @Then("le systeme retourne uniquement les randonnees ouvertes dont la difficulte est au plus d'un niveau superieur a son niveau d'habilete")
    fun systemReturnsOnlyHikesWithinOneLevel() {
        val hiker = hikerRepository.findByEmail(HikerEmail(actorEmail))!!
        val skill = toEventDifficulty(hiker.skillLevel)
        assertTrue(listedHikes.isNotEmpty())
        assertTrue(listedHikes.all { it.status == HikeStatus.OPEN })
        assertTrue(listedHikes.all { it.isSuitableFor(skill) })
        val expected = hikeEventsFacade.listOpenHikes().filter { it.isSuitableFor(skill) }
        assertEquals(expected.map { it.id.value }.toSet(), listedHikes.map { it.id.value }.toSet())
    }

    @Given("un administrateur est connecte")
    fun anAdministratorIsLoggedIn() {
        actorEmail = ADMIN_EMAIL
        adminEmails.add(ADMIN_EMAIL)
        registerHikerIfAbsent(ADMIN_EMAIL, HikerDifficulty.VERY_DIFFICULT)
    }

    @Given("un randonneur connecte est enregistre dans le systeme")
    fun aLoggedInHikerIsRegistered() {
        actorEmail = ACTOR_EMAIL
        targetHikerEmail = ACTOR_EMAIL
        registerHikerIfAbsent(ACTOR_EMAIL, HikerDifficulty.MODERATE)
    }

    @Given("un randonneur est enregistre dans le systeme")
    fun aHikerIsRegistered() {
        targetHikerEmail = MEMBER_EMAIL
        registerHikerIfAbsent(MEMBER_EMAIL, HikerDifficulty.MODERATE)
    }

    @Given("un randonneur connecte n'est pas administrateur")
    fun aLoggedInHikerIsNotAdministrator() {
        actorEmail = ACTOR_EMAIL
        targetHikerEmail = ACTOR_EMAIL
        registerHikerIfAbsent(ACTOR_EMAIL, HikerDifficulty.MODERATE)
        assertFalse(isAdmin(actorEmail))
    }

    @Given("un randonneur n'est pas organisateur de randonnee")
    fun aHikerIsNotAnOrganizer() {
        targetHikerEmail = MEMBER_EMAIL
        registerHikerIfAbsent(MEMBER_EMAIL, HikerDifficulty.MODERATE)
        assertFalse(subjectHiker().isOrganizer)
    }

    @Given("un randonneur a une adhesion active")
    fun aHikerHasActiveMembership() {
        targetHikerEmail = MEMBER_EMAIL
        registerHikerIfAbsent(MEMBER_EMAIL, HikerDifficulty.MODERATE)
        assertEquals(MembershipStatus.ACTIVE, subjectHiker().membershipStatus)
    }

    @Given("un randonneur a une adhesion expiree")
    fun aHikerHasExpiredMembership() {
        targetHikerEmail = MEMBER_EMAIL
        val id = registerHikerIfAbsent(MEMBER_EMAIL, HikerDifficulty.MODERATE)
        hikerFacade.updateMembershipStatus(id, MembershipStatus.EXPIRED, HikerEmail(ADMIN_EMAIL))
        assertEquals(MembershipStatus.EXPIRED, subjectHiker().membershipStatus)
    }

    @When("le randonneur demande ses informations")
    fun hikerRequestsOwnInformation() {
        targetHikerEmail = actorEmail
        submitViewHikerDetails()
    }

    @When("l'administrateur demande les informations de ce randonneur")
    fun administratorRequestsHikerInformation() {
        submitViewHikerDetails()
    }

    @When("le randonneur demande les informations d'un autre randonneur")
    fun hikerRequestsAnotherHikersInformation() {
        targetHikerEmail = OTHER_EMAIL
        registerHikerIfAbsent(OTHER_EMAIL, HikerDifficulty.MODERATE)
        submitViewHikerDetails()
    }

    @Then("le systeme retourne ses informations actuelles pour pre-remplir le formulaire")
    fun systemReturnsOwnCurrentInformation() {
        val hiker = viewedHiker!!
        assertEquals(actorEmail, hiker.email.value)
        assertTrue(hiker.name.fullName.isNotBlank())
        assertTrue(hiker.phone.value.isNotBlank())
        assertTrue(hiker.homeAddress.value.isNotBlank())
        assertTrue(hiker.emergencyContact.name.isNotBlank())
    }

    @Then("le systeme retourne les informations actuelles du randonneur, son statut d'adhesion et sa certification s'il en a une")
    fun systemReturnsHikerInformationMembershipAndCertification() {
        val hiker = viewedHiker!!
        assertEquals(targetHikerEmail, hiker.email.value)
        assertTrue(hiker.name.fullName.isNotBlank())
        assertNotNull(hiker.membershipStatus)
        assertEquals(hiker.isOrganizer, hiker.certification != null)
    }

    @Then("le systeme refuse l'acces")
    fun systemRefusesAccess() {
        assertTrue(lastResult.isFailure, "L'acces aurait du etre refuse")
    }

    @When("le randonneur soumet le formulaire avec un nouveau numero de telephone et une nouvelle adresse")
    fun hikerSubmitsNewPhoneAndAddress() {
        submitUpdateHikerInfo(phone = NEW_PHONE, homeAddress = NEW_ADDRESS)
    }

    @When("le randonneur soumet le formulaire avec un numero de telephone invalide")
    fun hikerSubmitsInvalidPhone() {
        submitUpdateHikerInfo(phone = INVALID_PHONE)
    }

    @When("le randonneur soumet le niveau d'habilete {string}")
    fun hikerSubmitsSkillLevel(label: String) {
        requestedSkillLevel = skillLevel(label)
        submitUpdateHikerInfo(skill = requestedSkillLevel)
    }

    @When("le randonneur soumet une mise a jour pour un autre randonneur")
    fun hikerSubmitsUpdateForAnotherHiker() {
        targetHikerEmail = OTHER_EMAIL
        registerHikerIfAbsent(OTHER_EMAIL, HikerDifficulty.MODERATE)
        submitUpdateHikerInfo(phone = NEW_PHONE)
    }

    @Then("le systeme enregistre les nouvelles informations")
    fun systemStoresNewInformation() {
        lastResult.getOrThrow()
        val hiker = subjectHiker()
        assertEquals(NEW_PHONE, hiker.phone.value)
        assertEquals(NEW_ADDRESS, hiker.homeAddress.value)
        assertChange("HikerInfoUpdated", hiker.id.value)
    }

    @Then("les champs non modifies conservent leur valeur actuelle")
    fun untouchedFieldsKeepTheirValue() {
        val before = infoBefore!!
        val hiker = subjectHiker()
        assertEquals(before.name, hiker.name)
        assertEquals(before.emergencyContact, hiker.emergencyContact)
        assertEquals(before.skillLevel, hiker.skillLevel)
    }

    @Then("le systeme enregistre le nouveau niveau d'habilete")
    fun systemStoresNewSkillLevel() {
        lastResult.getOrThrow()
        assertEquals(requestedSkillLevel, subjectHiker().skillLevel)
        if (infoBefore?.skillLevel != requestedSkillLevel) assertChange("HikerInfoUpdated", subjectHiker().id.value)
    }

    @Then("le systeme refuse la mise a jour")
    fun systemRefusesUpdate() {
        assertTrue(lastResult.isFailure, "La mise a jour aurait du etre refusee")
    }

    @Then("les informations du randonneur restent inchangees")
    fun hikerInformationStaysUnchanged() {
        assertEquals(infoBefore, infoOf(subjectHiker()))
    }

    @When("l'administrateur met le statut d'adhesion a {string}")
    fun administratorSetsMembershipStatus(label: String) {
        submitUpdateMembershipStatus(label)
    }

    @When("l'administrateur soumet un statut d'adhesion qui n'est ni active, ni expiree, ni suspendue")
    fun administratorSubmitsUnknownMembershipStatus() {
        submitUpdateMembershipStatus(UNKNOWN_MEMBERSHIP)
    }

    @When("le randonneur tente de modifier un statut d'adhesion")
    fun hikerAttemptsToChangeMembershipStatus() {
        submitUpdateMembershipStatus(MembershipStatus.SUSPENDED.label)
    }

    @Then("le systeme enregistre le nouveau statut d'adhesion")
    fun systemStoresNewMembershipStatus() {
        lastResult.getOrThrow()
        val hiker = subjectHiker()
        assertEquals(requestedMembershipStatus, hiker.membershipStatus)
        assertEquals(requestedMembershipStatus, hiker.membershipHistory.last().to)
        val change = hiker.membershipHistory.last()
        if (change.from != change.to) assertChange("MembershipStatusChanged", hiker.id.value, newState = change.to.label)
    }

    @When("l'administrateur enregistre un numero de certificat, une date de delivrance, une date d'expiration future et un niveau d'organisateur")
    fun administratorRegistersValidCertification() {
        submitRegisterCertification(
            number = CERTIFICATE_NUMBER,
            issuedOn = clock.today().minusMonths(1),
            expiresOn = clock.today().plusYears(1),
            level = HikerDifficulty.VERY_DIFFICULT.label,
        )
    }

    @When("l'administrateur enregistre une certification dont la date d'expiration precede la date de delivrance")
    fun administratorRegistersCertificationWithInvertedDates() {
        submitRegisterCertification(
            number = CERTIFICATE_NUMBER,
            issuedOn = clock.today(),
            expiresOn = clock.today().minusDays(1),
            level = HikerDifficulty.MODERATE.label,
        )
    }

    @When("l'administrateur enregistre une certification avec un niveau d'organisateur qui n'est pas une difficulte connue")
    fun administratorRegistersCertificationWithUnknownLevel() {
        submitRegisterCertification(
            number = CERTIFICATE_NUMBER,
            issuedOn = clock.today().minusMonths(1),
            expiresOn = clock.today().plusYears(1),
            level = UNKNOWN_LEVEL,
        )
    }

    @When("le randonneur tente d'enregistrer une certification de chef de randonnee")
    fun hikerAttemptsToRegisterCertification() {
        submitRegisterCertification(
            number = CERTIFICATE_NUMBER,
            issuedOn = clock.today().minusMonths(1),
            expiresOn = clock.today().plusYears(1),
            level = HikerDifficulty.MODERATE.label,
        )
    }

    @Then("le systeme enregistre la certification et le niveau d'organisateur")
    fun systemStoresCertificationAndLevel() {
        lastResult.getOrThrow()
        val held = subjectHiker().certification!!
        assertEquals(requestedCertification!!.number, held.number)
        assertEquals(requestedCertification!!.organizerLevel, held.organizerLevel)
        assertEquals(requestedCertification!!.validity, held.validity)
        assertChange("LeaderCertificationRegistered", subjectHiker().id.value)
    }

    @Then("le randonneur devient organisateur de randonnee")
    fun hikerBecomesAnOrganizer() {
        assertTrue(subjectHiker().isOrganizer)
    }

    @Then("le randonneur ne devient pas organisateur de randonnee")
    fun hikerDoesNotBecomeAnOrganizer() {
        assertFalse(subjectHiker().isOrganizer)
    }

    @Then("le randonneur peut creer des randonnees")
    fun hikerMayCreateHikes() {
        val hiker = subjectHiker()
        assertTrue(hiker.canOrganizeHikeOfDifficulty(HikerDifficulty.MODERATE, clock.today().plusMonths(1)))
    }

    @Given("une randonnee est ouverte")
    fun aHikeIsOpen() {
        seedDefaultTrail()
        seedHike(DEFAULT_TRAIL, capacity = 3, confirmed = 1)
        assertEquals(HikeStatus.OPEN, currentHike().status)
    }

    @Given("sa date limite d'inscription est atteinte")
    fun itsSignUpDeadlineIsReached() {
        clock.setTo(currentHike().signUpWindow.deadline.atTime(8, 0))
        assertTrue(currentHike().signUpWindow.isReached(clock.today()))
    }

    @Given("sa date limite d'inscription n'est pas atteinte")
    fun itsSignUpDeadlineIsNotReached() {
        assertFalse(currentHike().signUpWindow.isReached(clock.today()))
    }

    @Given("une randonnee est annulee")
    fun aHikeIsCancelled() {
        seedDefaultTrail()
        seedHike(DEFAULT_TRAIL, capacity = 3, confirmed = 1)
        hikeEventsFacade.cancelHike(
            currentHikeId!!,
            ActorRef.user(EventEmail(ORGANIZER_EMAIL)),
            DEFAULT_CANCEL_REASON,
        )
        assertEquals(HikeStatus.CANCELLED, currentHike().status)
    }

    @When("le systeme ferme la randonnee")
    fun systemClosesTheHike() {
        submitCloseHike()
    }

    @When("le systeme tente de fermer la randonnee")
    fun systemAttemptsToCloseTheHike() {
        submitCloseHike()
    }

    @Then("le statut de la randonnee passe a fermee")
    fun hikeStatusBecomesClosed() {
        lastResult.getOrThrow()
        assertEquals(HikeStatus.CLOSED, currentHike().status)
        assertChange("HikeStatusChanged", currentHike().id.value, newState = HikeStatus.CLOSED.label)
    }

    @Then("l'utilisateur ou le processus ayant effectue l'etape est consigne")
    fun theActorOfTheStepIsRecorded() {
        val record = closeRecord!!
        assertEquals(ActorKind.PROCESS, record.actor.kind)
        assertEquals(CLOSING_PROCESS, record.actor.identifier)
        assertEquals(record, currentHike().statusHistory.last())
    }

    @Then("aucune inscription n'est plus acceptee")
    fun noFurtherSignUpIsAccepted() {
        assertFalse(currentHike().status.acceptsSignUps)
    }

    @Then("aucune annulation d'inscription n'est plus acceptee")
    fun noFurtherSignUpCancellationIsAccepted() {
        assertFalse(currentHike().status.acceptsSignUpCancellations)
    }

    @Then("les inscriptions confirmees et en liste d'attente restent inchangees")
    fun activeSignUpsStayUnchanged() {
        assertEquals(signUpStatusesBefore, statusesOf(currentHikeId!!))
    }

    @Then("le systeme refuse la fermeture")
    fun systemRefusesClosing() {
        assertTrue(lastResult.isFailure, "La fermeture aurait du etre refusee")
    }

    @Then("la randonnee reste annulee")
    fun hikeStaysCancelled() {
        assertEquals(HikeStatus.CANCELLED, currentHike().status)
    }

    @Given("une randonnee non annulee a lieu dans un jour")
    fun aNonCancelledHikeHappensInOneDay() {
        seedDefaultTrail()
        seedHike(
            DEFAULT_TRAIL,
            capacity = 5,
            confirmed = 0,
            date = clock.today().plusDays(1),
            deadline = clock.today(),
        )
        val hike = currentHike()
        assertTrue(hike.status != HikeStatus.CANCELLED)
        assertTrue(hike.schedule.occursWithin(Duration.ofDays(1), LocalDateTime.now(clock)))
    }

    @Given("des randonneurs ont une inscription confirmee a cette randonnee")
    fun hikersHaveConfirmedSignUpsForThatHike() {
        val hikeId = currentHikeId!!
        repeat(2) { index ->
            addSignUp(hikeId, nextFillerEmail(), LocalDateTime.now(clock).plusMinutes(index.toLong()))
        }
        assertEquals(2, currentHike().activeSignUps.count { it.status == SignUpStatus.CONFIRMED })
    }

    @Given("des randonneurs sont en liste d'attente pour cette randonnee")
    fun hikersAreWaitlistedForThatHike() {
        val hikeId = currentHikeId!!
        val base = LocalDateTime.now(clock)
        var offset = 0L
        while (currentHike().occupancy.hasFreePlaces) {
            addSignUp(hikeId, nextFillerEmail(), base.plusMinutes(offset))
            offset += 1
        }
        waitlistedEmails = (1..2).map { index ->
            val email = nextFillerEmail()
            addSignUp(hikeId, email, base.plusHours(index.toLong()))
            email
        }
        assertEquals(2, currentHike().waitlist.size)
    }

    @Given("les previsions au point de depart du sentier ne prevoient ni pluie ni neige")
    fun forecastPredictsNoRainOrSnow() {
        weather.publish(Forecast.CLEAR)
    }

    @Given("les previsions au point de depart du sentier prevoient de la pluie")
    fun forecastPredictsRain() {
        weather.publish(Forecast.RAIN)
    }

    @Given("les previsions ne peuvent pas etre obtenues")
    fun forecastCannotBeRetrieved() {
        weather.makeUnavailable()
    }

    @When("le systeme envoie le rappel de randonnee")
    fun systemSendsTheHikeReminder() {
        lastResult = capture {
            commands.sendHikeReminder(SendHikeReminderQuery(currentHike().id.value))
                .also { reminderRecipients = it }
        }
    }

    @Then("un courriel est envoye a chaque randonneur ayant une inscription confirmee")
    fun anEmailIsSentToEachConfirmedHiker() {
        lastResult.getOrThrow()
        val confirmed = currentHike().activeSignUps
            .filter { it.status == SignUpStatus.CONFIRMED }
            .map { it.hiker.email.value }
        assertTrue(confirmed.isNotEmpty())
        assertEquals(confirmed.sorted(), notifier.recipientsOf(REMINDER_EMAIL).sorted())
        assertEquals(confirmed.sorted(), reminderRecipients.sorted())
        assertEquals(currentHike().schedule.date, weather.lastRequestedDate)
        assertEquals(currentHike().trail.trailhead, weather.lastRequestedLocation)
    }

    @Then("le courriel indique la date, l'heure de depart, le sentier et le point de depart")
    fun theEmailStatesDateTimeTrailAndTrailhead() {
        val hike = currentHike()
        val bodies = notifier.bodiesOf(REMINDER_EMAIL)
        assertTrue(bodies.isNotEmpty())
        bodies.forEach { body ->
            assertTrue(body.contains(hike.schedule.date.toString()))
            assertTrue(body.contains(hike.schedule.startTime.toString()))
            assertTrue(body.contains(hike.trail.name))
            assertTrue(body.contains(hike.trail.trailhead.description))
        }
    }

    @Then("le courriel ne contient aucun avertissement meteorologique")
    fun theEmailCarriesNoWeatherWarning() {
        val bodies = notifier.bodiesOf(REMINDER_EMAIL)
        assertTrue(bodies.isNotEmpty())
        assertTrue(bodies.none { it.contains(WEATHER_WARNING) })
    }

    @Then("le courriel contient un avertissement meteorologique")
    fun theEmailCarriesAWeatherWarning() {
        val bodies = notifier.bodiesOf(REMINDER_EMAIL)
        assertTrue(bodies.isNotEmpty())
        assertTrue(bodies.all { it.contains(WEATHER_WARNING) })
    }

    @Then("aucun courriel n'est envoye aux randonneurs en liste d'attente")
    fun noEmailIsSentToWaitlistedHikers()
    {
        lastResult.getOrThrow()
        assertTrue(waitlistedEmails.isNotEmpty())
        val recipients = notifier.recipientsOf(REMINDER_EMAIL)
        assertTrue(waitlistedEmails.none { it in recipients })
        val confirmed = currentHike().activeSignUps
            .filter { it.status == SignUpStatus.CONFIRMED }
            .map { it.hiker.email.value }
        assertEquals(confirmed.sorted(), recipients.sorted())
        assertEquals(confirmed.sorted(), reminderRecipients.sorted())
    }

    @Given("une randonnee ouverte n'a pas encore debute")
    fun anOpenHikeHasNotStartedYet() {
        seedDefaultTrail()
        seedHike(DEFAULT_TRAIL, capacity = 3, confirmed = 0)
        val hike = currentHike()
        assertEquals(HikeStatus.OPEN, hike.status)
        assertFalse(hike.schedule.hasStarted(LocalDateTime.now(clock)))
    }

    @Given("une randonnee complete n'a pas encore debute")
    fun aFullHikeHasNotStartedYet() {
        seedDefaultTrail()
        seedHike(DEFAULT_TRAIL, capacity = 2, confirmed = 2)
        val hike = currentHike()
        assertEquals(HikeStatus.FULL, hike.status)
        assertFalse(hike.schedule.hasStarted(LocalDateTime.now(clock)))
    }

    @Given("une randonnee est fermee et n'a pas encore debute")
    fun aHikeIsClosedAndHasNotStartedYet() {
        seedDefaultTrail()
        seedHike(
            DEFAULT_TRAIL,
            capacity = 3,
            confirmed = 1,
            date = clock.today().plusDays(10),
            deadline = clock.today().minusDays(1),
            requestedAt = clock.today().minusDays(5).atTime(9, 0),
        )
        hikeEventsFacade.closeHike(currentHikeId!!, ActorRef.process(CLOSING_PROCESS))
        val hike = currentHike()
        assertEquals(HikeStatus.CLOSED, hike.status)
        assertFalse(hike.schedule.hasStarted(LocalDateTime.now(clock)))
    }

    @Given("la date et l'heure de depart d'une randonnee sont passees")
    fun theHikeStartDateAndTimeHavePassed() {
        seedDefaultTrail()
        val date = clock.today().plusDays(3)
        seedHike(DEFAULT_TRAIL, capacity = 3, confirmed = 1, date = date, deadline = clock.today())
        clock.setTo(date.atTime(12, 0))
        assertTrue(currentHike().schedule.hasStarted(LocalDateTime.now(clock)))
    }

    @Given("son organisateur est connecte")
    fun itsOrganizerIsLoggedIn() {
        actorEmail = currentHike().organizer.email.value
        registerHikerIfAbsent(actorEmail, HikerDifficulty.VERY_DIFFICULT)
    }

    @Given("un randonneur connecte n'en est ni l'organisateur ni un administrateur")
    fun aLoggedInHikerIsNeitherOrganizerNorAdministrator() {
        actorEmail = INTRUDER_EMAIL
        registerHikerIfAbsent(INTRUDER_EMAIL, HikerDifficulty.MODERATE)
        assertFalse(isAdmin(actorEmail))
        assertTrue(actorEmail != currentHike().organizer.email.value)
    }

    @Given("des randonneurs ont des inscriptions confirmees et en liste d'attente")
    fun hikersHaveConfirmedAndWaitlistedSignUps() {
        val hikeId = currentHikeId!!
        val base = LocalDateTime.now(clock)
        var offset = 0L
        while (currentHike().occupancy.hasFreePlaces) {
            addSignUp(hikeId, nextFillerEmail(), base.plusMinutes(offset))
            offset += 1
        }
        waitlistedEmails = (1..2).map { index ->
            val email = nextFillerEmail()
            addSignUp(hikeId, email, base.plusHours(index.toLong()))
            email
        }
        val hike = currentHike()
        assertTrue(hike.activeSignUps.any { it.status == SignUpStatus.CONFIRMED })
        assertTrue(hike.waitlist.isNotEmpty())
    }

    @When("l'organisateur annule la randonnee en indiquant un motif")
    fun organizerCancelsTheHikeWithAReason() {
        submitCancelHike(DEFAULT_CANCEL_REASON)
    }

    @When("l'administrateur annule la randonnee en indiquant un motif")
    fun administratorCancelsTheHikeWithAReason() {
        submitCancelHike(DEFAULT_CANCEL_REASON)
    }

    @When("l'organisateur tente d'annuler la randonnee sans indiquer de motif")
    fun organizerAttemptsToCancelWithoutReason() {
        submitCancelHike("")
    }

    @When("son organisateur tente d'annuler la randonnee")
    fun itsOrganizerAttemptsToCancelTheHike() {
        actorEmail = currentHike().organizer.email.value
        registerHikerIfAbsent(actorEmail, HikerDifficulty.VERY_DIFFICULT)
        submitCancelHike(DEFAULT_CANCEL_REASON)
    }

    @When("le randonneur tente d'annuler la randonnee")
    fun hikerAttemptsToCancelTheHike() {
        submitCancelHike(DEFAULT_CANCEL_REASON)
    }

    @Then("le statut de la randonnee passe a annulee")
    fun hikeStatusBecomesCancelled() {
        lastResult.getOrThrow()
        assertEquals(HikeStatus.CANCELLED, currentHike().status)
        assertChange("HikeStatusChanged", currentHike().id.value, newState = HikeStatus.CANCELLED.label)
    }

    @Then("toutes les inscriptions confirmees et en liste d'attente passent au statut annulee")
    fun allActiveSignUpsBecomeCancelled() {
        val previouslyActive = signUpStatusesBefore.filterValues { it.isActive }.keys
        assertTrue(previouslyActive.isNotEmpty())
        val current = statusesOf(currentHikeId!!)
        previouslyActive.forEach { assertEquals(SignUpStatus.CANCELLED, current[it]) }
        previouslyActive.forEach { assertChange("SignUpStatusChanged", currentHike().id.value, it, SignUpStatus.CANCELLED.label) }
    }

    @Then("toutes les inscriptions passent au statut annulee")
    fun allSignUpsBecomeCancelled() {
        val current = statusesOf(currentHikeId!!)
        assertTrue(current.isNotEmpty())
        assertTrue(current.values.all { it == SignUpStatus.CANCELLED })
    }

    @Then("un courriel indiquant le motif est envoye a ces randonneurs")
    fun anEmailStatingTheReasonIsSentToThoseHikers() {
        assertTrue(cancellationRecipients.isNotEmpty())
        assertEquals(cancellationRecipients.sorted(), notifier.recipientsOf(CANCELLATION_EMAIL).sorted())
        assertTrue(notifier.bodiesOf(CANCELLATION_EMAIL).all { it == cancellationReason })
    }

    @Then("l'utilisateur ayant annule la randonnee est consigne")
    fun theUserWhoCancelledIsRecorded() {
        val record = cancellationRecord!!
        assertEquals(ActorKind.USER, record.actor.kind)
        assertEquals(actorEmail, record.actor.identifier)
        assertEquals(cancellationReason, record.reason)
    }

    @When("l'organisateur choisit un point de rencontre sur la carte")
    fun organizerChoosesMeetingPoint() {
        lastResult = capture {
            commands.createHike(CreateHikeQuery(organizerEmail, "Randonnee $hikeTrailName",
                "Randonnee guidee sur le sentier $hikeTrailName", hikeTrailName, hikeDate,
                LocalTime.of(9, 0), Duration.ofHours(4), signUpDeadline, 10, 45.5, -75.8))
        }
        createdHikeId = lastResult.getOrNull() as? HikeEventId
    }

    @Then("les coordonnees du point de rencontre sont conservees")
    fun meetingCoordinatesAreStored() {
        lastResult.getOrThrow()
        assertEquals(45.5, createdHike().meetingPoint.latitude)
        assertEquals(-75.8, createdHike().meetingPoint.longitude)
    }

    private fun submitCreateHike() {
        hikeCountBefore = hikeEventRepository.count
        lastResult = capture {
            commands.createHike(CreateHikeQuery(organizerEmail, "Randonnee $hikeTrailName",
                "Randonnee guidee sur le sentier $hikeTrailName", hikeTrailName, hikeDate,
                LocalTime.of(9, 0), Duration.ofHours(4), signUpDeadline, 10))
        }
        createdHikeId = lastResult.getOrNull() as? HikeEventId
    }

    private fun submitRegisterHiker() {
        hikerCountBefore = hikerRepository.count
        lastResult = capture {
            commands.registerHiker(RegisterHikerQuery(invitationCode, memberEmail, "fixture-password",
                "Ava", "Tremblay", DEFAULT_PHONE, "12 rue Principale, Gatineau", memberDateOfBirth,
                "Contact d'urgence", DEFAULT_PHONE, HikerDifficulty.MODERATE.label, true, guardianName))
                .also { targetHikerEmail = memberEmail }
        }
    }

    private fun submitSignUp() {
        val hike = currentHike()
        waitlistBefore = hike.waitlist.map { it.id.value }
        lastResult = capture {
            commands.signUpForHike(SignUpForHikeQuery(actorEmail, hike.id.value)).also { id ->
                signUpOwners[id.value] = hike.id to actorEmail
                currentSignUpId = id
            }
        }
    }

    private fun submitCancelSignUp() {
        val signUpId = currentSignUpId!!
        val hike = hikeEventRepository.findBySignUpId(signUpId)!!
        currentHikeId = hike.id
        waitlistOthersBefore = hike.waitlist.filter { it.id != signUpId }.map { it.id.value }
        val firstWaitlisted = hike.waitlist.firstOrNull { it.id != signUpId }?.id
        promotedSignUpId = null
        lastResult = capture {
            commands.cancelSignUp(CancelSignUpQuery(actorEmail, signUpId.value)).also {
                promotedSignUpId = firstWaitlisted?.takeIf { signUpOf(it).status == SignUpStatus.CONFIRMED }
            }
        }
    }

    private fun submitViewHikerDetails() {
        viewedHiker = null
        lastResult = capture {
            commands.viewHikerDetails(HikerDetailsQuery(targetHikerEmail, actorEmail)).also { viewedHiker = it }
        }
    }

    private fun submitUpdateHikerInfo(
        phone: String? = null,
        homeAddress: String? = null,
        skill: HikerDifficulty? = null,
    ) {
        val target = hikerRepository.findByEmail(HikerEmail(targetHikerEmail))!!
        infoBefore = infoOf(target)
        lastResult = capture {
            commands.updateHikerInfo(UpdateHikerInfoQuery(targetHikerEmail, phoneNumber = phone,
                homeAddress = homeAddress, skillLevel = skill?.label, requestedBy = actorEmail))
        }
    }

    private fun submitUpdateMembershipStatus(label: String) {
        requestedMembershipStatus = MembershipStatus.fromLabel(label)
        val target = ensureSubjectHiker()
        lastResult = capture {
            commands.updateMembershipStatus(UpdateMembershipStatusQuery(target.email.value, label, actorEmail))
        }
    }

    private fun submitRegisterCertification(
        number: String,
        issuedOn: LocalDate,
        expiresOn: LocalDate,
        level: String,
    ) {
        requestedCertification = null
        val target = ensureSubjectHiker()
        lastResult = capture {
            commands.registerLeaderCertification(RegisterLeaderCertificationQuery(
                target.email.value, number, issuedOn, expiresOn, level, actorEmail))
                .also {
                    requestedCertification = LeaderCertification(CertificationNumber(number),
                        CertificationValidity(issuedOn, expiresOn),
                        requireNotNull(HikerDifficulty.fromLabel(level)))
                }
        }
    }

    private fun submitCloseHike() {
        signUpStatusesBefore = statusesOf(currentHikeId!!)
        closeRecord = null
        lastResult = capture {
            commands.closeHike(CloseHikeQuery(currentHikeId!!.value)).also { closeRecord = it }
        }
    }

    private fun submitCancelHike(reason: String) {
        val hike = currentHike()
        signUpStatusesBefore = statusesOf(hike.id)
        cancellationReason = reason
        cancellationRecord = null
        val recipients = hike.activeSignUps.map { it.hiker.email.value }
        lastResult = capture {
            commands.cancelHike(CancelHikeQuery(hike.id.value, actorEmail, reason)).also {
                cancellationRecord = it
                cancellationRecipients = recipients
            }
        }
    }

    @Given("Des Trails data sont disponible pour recupérer")
    fun ccnTrailDataIsAvailable() {
        seedDefaultTrail()
        seedTrail(SECOND_TRAIL, EventDifficulty.DIFFICULT, HikingPermission.PERMITTED, OpeningSeason.YEAR_ROUND)
    }

    @Then("Des Trails objects sont populer est valide")
    fun ccnTrailObjectsArePopulated() {
        val trails = trailService.getAllTrails()
        assertTrue(trails.isNotEmpty(), "La CCN aurait du retourner des sentiers")
        assertTrue(trails.all { it.name.isNotBlank() })
        assertEquals(trails.map { it.name }.sortedBy { it.lowercase() }, trails.map { it.name })
    }

    @Given("Dest Trails data ne sont pas disponible pour recuoperer")
    fun ccnTrailDataIsNotAvailable() {
        assertTrue(trailApi.getAllTrails().isEmpty(), "La CCN ne doit contenir aucun sentier")
    }

    @Then("Un message de Warning est renvouier")
    fun ccnWarningMessageIsReturned() {
        val trails = trailService.getAllTrails()
        assertTrue(trails.isEmpty(), "La CCN ne devrait retourner aucun sentier")
        assertTrue(
            trailLogs.has(Level.WARN, "returned no trails"),
            "Un avertissement aurait du etre journalise",
        )
    }

    @Given("Des Trails data correspondant a un nom sont disponible pour recup\u00e9rer")
    fun ccnTrailDataForNameIsAvailable() {
        seedDefaultTrail()
        lookedUpTrailName = DEFAULT_TRAIL
    }

    @Then("Des Trails objects correspondant sont populer est  valide")
    fun ccnMatchingTrailObjectIsPopulated() {
        val trail = trailService.getTrailByName(lookedUpTrailName)
        assertNotNull(trail, "Le sentier $lookedUpTrailName aurait du etre trouve")
        assertEquals(lookedUpTrailName, trail.name)
        assertTrue(trail.type.isNotBlank())
        assertTrue(trail.trailheadDescription.isNotBlank())
    }

    @Given("Des Trails data ne sont pas disponible pour recuperer avec un nom")
    fun ccnTrailDataForNameIsNotAvailable() {
        lookedUpTrailName = UNKNOWN_TRAIL
        assertNull(trailApi.getTrailByName(TrailName(lookedUpTrailName)))
    }

    @Then("Un message de Information est renvouier")
    fun ccnInformationMessageIsReturned() {
        assertNull(trailService.getTrailByName(lookedUpTrailName))
        assertTrue(
            trailLogs.has(Level.INFO, "No trail found"),
            "Une information aurait du etre journalisee",
        )
    }

    @Given("Des Trails snapshot sont disponible a un nom et un date")
    fun trailSnapshotIsAvailableForNameAndDate() {
        seedDefaultTrail()
        hikeTrailName = DEFAULT_TRAIL
        hikeDate = clock.today().plusMonths(1)
    }

    @Then("Des Trails sont retourner")
    fun trailSnapshotIsReturned() {
        val snapshot = trailService.snapshotForHikeOn(hikeTrailName, hikeDate)
        assertNotNull(snapshot, "Un snapshot aurait du etre retourne")
        assertEquals(hikeTrailName, snapshot.name)
    }

    @Given("Aucun sentier n'existe pour un nom donn\u00e9 et une date")
    fun noTrailExistsForNameAndDate() {
        hikeTrailName = UNKNOWN_TRAIL
        hikeDate = clock.today().plusMonths(1)
        assertNull(trailApi.getTrailByName(TrailName(hikeTrailName)))
    }

    @Then("Un message est journalis\u00e9 pour indiquer que le sentier est inconnu")
    fun unknownTrailIsLogged() {
        captureSnapshotForHike()
        assertTrue(
            trailLogs.has(Level.WARN, "Unknown trail"),
            "Le sentier inconnu aurait du etre journalise",
        )
    }

    @Given("Un sentier existe pour un nom donn\u00e9")
    fun aTrailExistsForName() {
        hikeTrailName = FORBIDDEN_TRAIL
        hikeDate = clock.today().plusMonths(1)
    }

    @Given("La randonn\u00e9e n'est pas permise sur ce sentier")
    fun hikingIsNotPermittedOnThatTrail() {
        seedTrail(
            hikeTrailName,
            EventDifficulty.MODERATE,
            HikingPermission.NOT_PERMITTED,
            OpeningSeason.YEAR_ROUND,
        )
    }

    @Then("Un message est journalis\u00e9 pour indiquer que la randonn\u00e9e n'est pas permise")
    fun hikingNotPermittedIsLogged() {
        captureSnapshotForHike()
        assertTrue(
            trailLogs.has(Level.WARN, "Hiking is not permitted"),
            "L'interdiction de randonnee aurait du etre journalisee",
        )
    }

    @Given("Un sentier existe pour un nom donn\u00e9 et la randonn\u00e9e y est permise")
    fun aTrailExistsForNameAndHikingIsPermitted() {
        hikeTrailName = WINTER_TRAIL
    }

    @Given("La date est en dehors de la saison d'ouverture du sentier")
    fun theDateIsOutsideTheOpeningSeason() {
        seedTrail(
            hikeTrailName,
            EventDifficulty.MODERATE,
            HikingPermission.PERMITTED,
            OpeningSeason.of(12, 1, 3, 31),
        )
        hikeDate = LocalDate.of(clock.today().year, 7, 15)
        assertFalse(trailApi.getTrailByName(TrailName(hikeTrailName))!!.isOpenOn(hikeDate))
    }

    @Then("Un message est journalis\u00e9 pour indiquer que la date est hors saison")
    fun outOfSeasonDateIsLogged() {
        captureSnapshotForHike()
        assertTrue(
            trailLogs.has(Level.WARN, "falls outside the opening season"),
            "La date hors saison aurait du etre journalisee",
        )
    }

    @Then("Aucune erreur n'est lev\u00e9e")
    fun noErrorIsRaised() {
        assertTrue(lastResult.isSuccess, "Aucune erreur n'aurait du etre levee")
        assertNull(lastResult.getOrNull(), "Aucun snapshot n'aurait du etre retourne")
    }

    private fun captureSnapshotForHike() {
        lastResult = capture { trailService.snapshotForHikeOn(hikeTrailName, hikeDate) }
    }

    private fun runSearch() {
        listedHikes = commands.searchHikes(SearchHikesQuery(searchTrailName, searchDate, searchDifficulty?.label))
        lastQueryResult = listedHikes
    }

    private fun seedOrganizer(level: HikerDifficulty, expiresOn: LocalDate) {
        seedDefaultTrail()
        organizerEmail = ORGANIZER_EMAIL
        val hikerId = registerHikerIfAbsent(organizerEmail, HikerDifficulty.VERY_DIFFICULT)
        hikerFacade.registerLeaderCertification(
            hikerId,
            LeaderCertification(
                CertificationNumber("CERT-0001"),
                CertificationValidity(clock.today().minusMonths(6), expiresOn),
                level,
            ),
            HikerEmail(ADMIN_EMAIL),
        )
    }

    private fun seedDefaultTrail() {
        if (trailApi.getTrailByName(TrailName(DEFAULT_TRAIL)) == null) {
            seedTrail(
                DEFAULT_TRAIL,
                EventDifficulty.MODERATE,
                HikingPermission.PERMITTED,
                OpeningSeason.YEAR_ROUND,
            )
        }
    }

    private fun seedTrail(
        name: String,
        difficulty: EventDifficulty,
        permission: HikingPermission,
        season: OpeningSeason,
    ) {
        trailApi.publish(
            Trail(
                name = TrailName(name),
                type = TrailType.FOOTPATH,
                surface = TrailSurface.NATURAL,
                difficulty = difficulty,
                openingSeason = season,
                location = TrailLocation(TrailSector("Gatineau"), TrailZone(name)),
                parking = ParkingAvailability.AVAILABLE,
                route = TrailRoute(5.4, 180, true),
                trailhead = TrailheadLocation("Stationnement du $name", 45.4705, -75.8375),
                hikingPermission = permission,
                publication = CcnPublication("CCN-$name", clock.today().minusMonths(1)),
            ),
        )
    }

    private fun seedHike(
        trailName: String,
        capacity: Int,
        confirmed: Int,
        date: LocalDate = clock.today().plusMonths(1),
        deadline: LocalDate = date.minusWeeks(1),
        requestedAt: LocalDateTime = LocalDateTime.now(clock),
    ): HikeEventId {
        val snapshot = trailService.snapshotForHikeOn(trailName, date)
            ?: error("Sentier indisponible pour le seed: $trailName")
        val hikeId = hikeEventsFacade.createHike(
            organizer = OrganizerRef(registerHikerIfAbsent(ORGANIZER_EMAIL, HikerDifficulty.VERY_DIFFICULT), EventEmail(ORGANIZER_EMAIL), "Organisateur du club"),
            title = HikeTitle("Randonnee $trailName"),
            description = "Randonnee guidee sur le sentier $trailName",
            trail = snapshot,
            schedule = HikeSchedule(date, LocalTime.of(9, 0), Duration.ofHours(4)),
            signUpWindow = SignUpWindow(date, deadline),
            capacity = HikeEventCapacity(capacity),
        )
        repeat(confirmed) { index ->
            addSignUp(hikeId, nextFillerEmail(), requestedAt.plusMinutes(index.toLong()))
        }
        currentHikeId = hikeId
        return hikeId
    }

    private fun addSignUp(hikeId: HikeEventId, email: String, requestedAt: LocalDateTime): SignUpId {
        val hikerId = registerHikerIfAbsent(email, HikerDifficulty.VERY_DIFFICULT)
        val signUpId = hikeEventsFacade.signUpForHike(
            HikerRef(hikerId, EventEmail(email), hikerRepository.findById(hikerId)!!.name.fullName),
            hikeId,
            SignUpTime(requestedAt),
        )
        signUpOwners[signUpId.value] = hikeId to email
        return signUpId
    }

    private fun registerHiker(email: String, skillLevel: HikerDifficulty): HikerId {
        invitations.issue("INV-$email", email)
        val dateOfBirth = DateOfBirth(clock.today().minusYears(30))
        return hikerFacade.registerHiker(
            invitationCode = "INV-$email",
            email = HikerEmail(email),
            name = PersonName("Randonneur", email.substringBefore('@')),
            phone = PhoneNumber(DEFAULT_PHONE),
            homeAddress = HomeAddress("8 chemin du Lac, Gatineau"),
            dateOfBirth = dateOfBirth,
            emergencyContact = EmergencyContact("Contact d'urgence", PhoneNumber(DEFAULT_PHONE)),
            skillLevel = skillLevel,
            waiver = WaiverAcceptance.accept(dateOfBirth, clock.today()),
        )
    }

    private fun registerHikerIfAbsent(email: String, skillLevel: HikerDifficulty): HikerId =
        hikerRepository.findByEmail(HikerEmail(email))?.id ?: registerHiker(email, skillLevel)

    private fun ensureSubjectHiker(): Hiker {
        if (targetHikerEmail.isBlank()) {
            targetHikerEmail = MEMBER_EMAIL
        }
        registerHikerIfAbsent(targetHikerEmail, HikerDifficulty.MODERATE)
        return subjectHiker()
    }

    private fun subjectHiker(): Hiker = hikerRepository.findByEmail(HikerEmail(targetHikerEmail))!!

    private fun isAdmin(email: String): Boolean = email in adminEmails

    private fun infoOf(hiker: Hiker): HikerInfo = HikerInfo(
        hiker.name,
        hiker.phone,
        hiker.homeAddress,
        hiker.emergencyContact,
        hiker.skillLevel,
    )

    private fun nextFillerEmail(): String {
        fillerCount += 1
        return "randonneur$fillerCount@example.com"
    }

    private fun currentHike(): HikeEvent = hikeEventRepository.findById(currentHikeId!!)!!

    private fun createdHike(): HikeEvent = hikeEventRepository.findById(createdHikeId!!)!!

    private fun allSignUpsOf(hikeId: HikeEventId): List<SignUp> =
        signUpOwners.filterValues { it.first == hikeId }.keys.map { signUpOf(SignUpId(it)) }

    private fun statusesOf(hikeId: HikeEventId): Map<String, SignUpStatus> =
        allSignUpsOf(hikeId).associate { it.id.value to it.status }

    private fun signUpOf(signUpId: SignUpId): SignUp {
        val (hikeId, email) = signUpOwners.getValue(signUpId.value)
        return hikeEventRepository.findById(hikeId)!!
            .signUpsOf(requireNotNull(hikerRepository.findByEmail(HikerEmail(email))).id)
            .first { it.id == signUpId }
    }

    private fun skillLevel(label: String): HikerDifficulty = when (label.trim().lowercase()) {
        "debutant" -> HikerDifficulty.EASY
        "intermediaire" -> HikerDifficulty.MODERATE
        else -> HikerDifficulty.fromLabel(label)
            ?: throw IllegalArgumentException("Niveau d'habilete inconnu: $label")
    }

    private fun eventDifficulty(label: String): EventDifficulty =
        EventDifficulty.fromLabel(label) ?: EventDifficulty.valueOf(skillLevel(label).name)

    private fun toHikerDifficulty(difficulty: EventDifficulty): HikerDifficulty =
        HikerDifficulty.valueOf(difficulty.name)

    private fun toEventDifficulty(difficulty: HikerDifficulty): EventDifficulty =
        EventDifficulty.valueOf(difficulty.name)

    private companion object {
        val ZONE: ZoneId = ZoneId.of("America/Toronto")
        val FIXED_NOW: LocalDateTime = LocalDateTime.of(2026, 6, 15, 10, 0)
        val SEARCH_DATE: LocalDate = LocalDate.of(2026, 11, 7)
        const val TRAIL_SERVICE_LOGGER = "seg3x02.carhms.domain.trails.TrailApplicationService"
        const val DEFAULT_TRAIL = "Lac Pink"
        const val SECOND_TRAIL = "Mont King"
        const val FORBIDDEN_TRAIL = "Marais Interdit"
        const val UNKNOWN_TRAIL = "Sentier Fantome"
        const val WINTER_TRAIL = "Piste Hivernale"
        const val UNKNOWN_HIKE_ID = "randonnee-inexistante"
        const val DEFAULT_CODE = "INV-2026-0001"
        const val UNKNOWN_CODE = "INV-INCONNU"
        const val DEFAULT_MEMBER_EMAIL = "ava@example.com"
        const val ACTOR_EMAIL = "rio@example.com"
        const val MEMBER_EMAIL = "membre@example.com"
        const val OTHER_EMAIL = "autre@example.com"
        const val INTRUDER_EMAIL = "intrus@example.com"
        const val ORGANIZER_EMAIL = "organisateur@example.com"
        const val ADMIN_EMAIL = "admin@example.com"
        const val GUARDIAN_NAME = "Nadia Tremblay"
        const val DEFAULT_PHONE = "613-555-0199"
        const val NEW_PHONE = "819-555-0142"
        const val INVALID_PHONE = "123"
        const val NEW_ADDRESS = "45 promenade du Portage, Gatineau"
        const val CERTIFICATE_NUMBER = "CERT-2026-77"
        const val UNKNOWN_LEVEL = "extreme"
        const val UNKNOWN_MEMBERSHIP = "indeterminee"
        const val CLOSING_PROCESS = "fermeture-automatique"
        const val DEFAULT_CANCEL_REASON = "Conditions meteorologiques dangereuses"
        const val CONFIRMATION_EMAIL = "confirmation"
        const val WAITLIST_EMAIL = "liste-attente"
        const val PROMOTION_EMAIL = "promotion"
        const val REMINDER_EMAIL = "rappel"
        const val CANCELLATION_EMAIL = "annulation"
        const val WEATHER_WARNING = "avertissement-meteo"
    }
}
