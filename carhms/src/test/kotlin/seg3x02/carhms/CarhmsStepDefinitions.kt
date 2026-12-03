package seg3x02.carhms

import io.cucumber.java.Before
import io.cucumber.java.en.Given
import io.cucumber.java.en.Then
import io.cucumber.java.en.When
import seg3x02.carhms.domain.hikeevents.HikeEvent
import seg3x02.carhms.domain.hikeevents.HikeEventCapacity
import seg3x02.carhms.domain.hikeevents.HikeEventId
import seg3x02.carhms.domain.hikeevents.HikeEventRepository
import seg3x02.carhms.domain.hikeevents.HikeEventsFacade
import seg3x02.carhms.domain.hikeevents.HikeEventsFactory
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
import seg3x02.carhms.domain.hikeevents.Difficulty as EventDifficulty
import seg3x02.carhms.domain.hikeevents.EmailAddress as EventEmail
import seg3x02.carhms.domain.hikers.CertificationNumber
import seg3x02.carhms.domain.hikers.CertificationValidity
import seg3x02.carhms.domain.hikers.DateOfBirth
import seg3x02.carhms.domain.hikers.EmergencyContact
import seg3x02.carhms.domain.hikers.Hiker
import seg3x02.carhms.domain.hikers.HikerFacade
import seg3x02.carhms.domain.hikers.HikerFactory
import seg3x02.carhms.domain.hikers.HikerId
import seg3x02.carhms.domain.hikers.HikerRepository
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
import seg3x02.carhms.domain.trails.PublishedTrailData
import seg3x02.carhms.domain.trails.Trail
import seg3x02.carhms.domain.trails.TrailFacade
import seg3x02.carhms.domain.trails.TrailLocation
import seg3x02.carhms.domain.trails.TrailName
import seg3x02.carhms.domain.trails.TrailRepository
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

    override fun findByHiker(hiker: EventEmail): List<HikeEvent> =
        events.values.filter { it.signUpsOf(hiker).isNotEmpty() }
}

class InMemoryTrailRepository : TrailRepository {

    private val trails = LinkedHashMap<String, Trail>()

    override fun save(trail: Trail) {
        trails[trail.name.normalized] = trail
    }

    override fun findByName(name: TrailName): Trail? = trails[name.normalized]

    override fun findAll(): List<Trail> = trails.values.toList()
}

class InvitationLedger {

    private val issued = LinkedHashMap<String, String>()
    private val used = LinkedHashSet<String>()

    fun issue(code: String, email: String) {
        issued[code] = email
    }

    fun isUsable(code: String, email: String): Boolean = issued[code] == email && code !in used

    fun markUsed(code: String) {
        used.add(code)
    }

    fun isUsed(code: String): Boolean = code in used
}

class RecordingNotifier {

    private val sent = mutableListOf<Pair<String, String>>()

    fun send(recipient: String, kind: String) {
        sent.add(recipient to kind)
    }

    fun sentTo(recipient: String, kind: String): Boolean = sent.contains(recipient to kind)
}

class CarhmsStepDefinitions {

    private lateinit var clock: MutableClock
    private lateinit var hikerRepository: InMemoryHikerRepository
    private lateinit var hikeEventRepository: InMemoryHikeEventRepository
    private lateinit var trailRepository: InMemoryTrailRepository
    private lateinit var hikerFacade: HikerFacade
    private lateinit var hikeEventsFacade: HikeEventsFacade
    private lateinit var trailFacade: TrailFacade
    private lateinit var invitations: InvitationLedger
    private lateinit var notifier: RecordingNotifier

    private var fillerCount = 0
    private var lastResult: Result<Any?> = Result.success(null)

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
    private var currentHikeId: HikeEventId? = null
    private var currentSignUpId: SignUpId? = null
    private val signUpOwners = LinkedHashMap<String, Pair<HikeEventId, String>>()
    private var waitlistBefore: List<String> = emptyList()
    private var waitlistOthersBefore: List<String> = emptyList()
    private var promotedSignUpId: SignUpId? = null
    private var listedSignUps: List<SignUp> = emptyList()
    private var expectedActiveSignUpIds: Set<String> = emptySet()
    private var cancelledSignUpId: SignUpId? = null

    @Before
    fun prepareScenario() {
        clock = MutableClock(FIXED_NOW.atZone(ZONE).toInstant(), ZONE)
        hikerRepository = InMemoryHikerRepository()
        hikeEventRepository = InMemoryHikeEventRepository()
        trailRepository = InMemoryTrailRepository()
        hikerFacade = HikerFacade(HikerFactory(), hikerRepository, clock)
        hikeEventsFacade = HikeEventsFacade(HikeEventsFactory(clock), hikeEventRepository, clock)
        trailFacade = TrailFacade(trailRepository)
        invitations = InvitationLedger()
        notifier = RecordingNotifier()
        fillerCount = 0
        lastResult = Result.success(null)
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
        currentHikeId = null
        currentSignUpId = null
        signUpOwners.clear()
        waitlistBefore = emptyList()
        waitlistOthersBefore = emptyList()
        promotedSignUpId = null
        listedSignUps = emptyList()
        expectedActiveSignUpIds = emptySet()
        cancelledSignUpId = null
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
        assertTrue(trailRepository.findByName(TrailName(hikeTrailName))!!.permitsHiking)
    }

    @Given("la date de la randonnee se situe dans la saison d'ouverture du sentier")
    fun hikeDateWithinOpeningSeason() {
        assertTrue(trailRepository.findByName(TrailName(hikeTrailName))!!.isOpenOn(hikeDate))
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
        assertNull(trailRepository.findByName(TrailName(hikeTrailName)))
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
        assertFalse(trailRepository.findByName(TrailName(hikeTrailName))!!.isOpenOn(hikeDate))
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
        registerHiker(organizerEmail, HikerDifficulty.MODERATE)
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
    }

    @Then("la difficulte de la randonnee est celle de son sentier publiee par la CCN")
    fun hikeDifficultyComesFromTrail() {
        val published = trailRepository.findByName(TrailName(hikeTrailName))!!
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
    }

    @Then("le code d'invitation devient utilise")
    fun invitationBecomesUsed() {
        assertTrue(invitations.isUsed(invitationCode))
    }

    @Then("le randonneur peut s'inscrire a des randonnees")
    fun hikerMaySignUpForHikes() {
        assertTrue(registeredHiker().canSignUpForHikes)
    }

    @Then("le nom du tuteur legal est consigne")
    fun guardianNameIsRecorded() {
        val waiver = registeredHiker().waiver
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
        registerHiker(actorEmail, HikerDifficulty.MODERATE)
        assertTrue(hikerRepository.findByEmail(HikerEmail(actorEmail))!!.canSignUpForHikes)
    }

    @Given("un randonneur connecte a une adhesion expiree")
    fun loggedInHikerWithExpiredMembership() {
        actorEmail = ACTOR_EMAIL
        val id = registerHiker(actorEmail, HikerDifficulty.MODERATE)
        hikerFacade.updateMembershipStatus(id, MembershipStatus.EXPIRED, HikerEmail(ADMIN_EMAIL))
    }

    @Given("un randonneur connecte a le niveau d'habilete {string}")
    fun loggedInHikerWithSkillLevel(label: String) {
        actorEmail = ACTOR_EMAIL
        registerHiker(actorEmail, skillLevel(label))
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
    }

    @Then("le systeme enregistre une inscription au statut en liste d'attente")
    fun systemRecordsWaitlistedSignUp() {
        lastResult.getOrThrow()
        assertEquals(SignUpStatus.WAITLISTED, signUpOf(currentSignUpId!!).status)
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
    }

    @Then("le systeme refuse l'inscription")
    fun systemRefusesSignUp() {
        assertTrue(lastResult.isFailure, "L'inscription aurait du etre refusee")
    }

    @Then("aucune inscription n'est creee")
    fun noSignUpIsCreated() {
        assertTrue(currentHike().signUpsOf(EventEmail(actorEmail)).isEmpty())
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
        registerHiker(actorEmail, HikerDifficulty.MODERATE)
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
    }

    @Then("le premier randonneur de la liste d'attente passe au statut confirmee")
    fun firstWaitlistedBecomesConfirmed() {
        val promoted = promotedSignUpId
        assertNotNull(promoted)
        assertEquals(SignUpStatus.CONFIRMED, signUpOf(promoted).status)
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
        hikeEventsFacade.cancelSignUp(EventEmail(actorEmail), cancelled)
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
        listedSignUps = hikeEventsFacade.listHikerSignUps(EventEmail(actorEmail))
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
        assertTrue(listedSignUps.isEmpty())
    }

    private fun submitCreateHike() {
        hikeCountBefore = hikeEventRepository.count
        lastResult = runCatching {
            val organizer = hikerRepository.findByEmail(HikerEmail(organizerEmail))
                ?: throw NoSuchElementException("Organisateur inconnu: $organizerEmail")
            val snapshot = trailFacade.snapshotForHikeOn(TrailName(hikeTrailName), hikeDate)
            check(organizer.isOrganizer) { "$organizerEmail n'est pas organisateur de randonnee" }
            val certification = organizer.certification!!
            check(certification.isValidOn(hikeDate)) {
                "La certification de $organizerEmail n'est pas valide le $hikeDate"
            }
            check(organizer.canOrganizeHikeOfDifficulty(toHikerDifficulty(snapshot.difficulty), hikeDate)) {
                "$organizerEmail ne peut pas organiser une randonnee de difficulte ${snapshot.difficulty.label}"
            }
            hikeEventsFacade.createHike(
                organizer = OrganizerRef(EventEmail(organizerEmail), organizer.name.fullName),
                title = HikeTitle("Randonnee $hikeTrailName"),
                description = "Randonnee guidee sur le sentier $hikeTrailName",
                trail = snapshot,
                schedule = HikeSchedule(hikeDate, LocalTime.of(9, 0), Duration.ofHours(4)),
                signUpWindow = SignUpWindow(hikeDate, signUpDeadline),
                capacity = HikeEventCapacity(10),
            )
        }
        createdHikeId = lastResult.getOrNull() as? HikeEventId
    }

    private fun submitRegisterHiker() {
        hikerCountBefore = hikerRepository.count
        lastResult = runCatching {
            require(invitations.isUsable(invitationCode, memberEmail)) {
                "Le code d'invitation $invitationCode n'est pas utilisable pour $memberEmail"
            }
            val dateOfBirth = DateOfBirth(memberDateOfBirth)
            val waiver = WaiverAcceptance.accept(dateOfBirth, clock.today(), guardianName)
            val hikerId = hikerFacade.registerHiker(
                invitationCode = invitationCode,
                email = HikerEmail(memberEmail),
                name = PersonName("Ava", "Tremblay"),
                phone = PhoneNumber(DEFAULT_PHONE),
                homeAddress = HomeAddress("12 rue Principale, Gatineau"),
                dateOfBirth = dateOfBirth,
                emergencyContact = EmergencyContact("Contact d'urgence", PhoneNumber(DEFAULT_PHONE)),
                skillLevel = HikerDifficulty.MODERATE,
                waiver = waiver,
            )
            invitations.markUsed(invitationCode)
            hikerId
        }
    }

    private fun submitSignUp() {
        val hike = currentHike()
        waitlistBefore = hike.waitlist.map { it.id.value }
        lastResult = runCatching {
            val hiker = hikerRepository.findByEmail(HikerEmail(actorEmail))
                ?: throw NoSuchElementException("Randonneur inconnu: $actorEmail")
            check(hiker.canSignUpForHikes) { "L'adhesion de $actorEmail ne permet pas de s'inscrire" }
            check(hiker.canJoinHikeOfDifficulty(toHikerDifficulty(hike.trail.difficulty))) {
                "Le niveau de $actorEmail ne permet pas la difficulte ${hike.trail.difficulty.label}"
            }
            val signUpId = hikeEventsFacade.signUpForHike(
                HikerRef(EventEmail(actorEmail), hiker.name.fullName),
                hike.id,
                SignUpTime(LocalDateTime.now(clock)),
            )
            signUpOwners[signUpId.value] = hike.id to actorEmail
            currentSignUpId = signUpId
            notifier.send(
                actorEmail,
                if (signUpOf(signUpId).status == SignUpStatus.CONFIRMED) CONFIRMATION_EMAIL else WAITLIST_EMAIL,
            )
            signUpId
        }
    }

    private fun submitCancelSignUp() {
        val signUpId = currentSignUpId!!
        val hike = hikeEventRepository.findBySignUpId(signUpId)!!
        currentHikeId = hike.id
        waitlistOthersBefore = hike.waitlist.filter { it.id != signUpId }.map { it.id.value }
        val firstWaitlisted = hike.waitlist.firstOrNull { it.id != signUpId }?.id
        promotedSignUpId = null
        lastResult = runCatching {
            val status = hikeEventsFacade.cancelSignUp(EventEmail(actorEmail), signUpId)
            promotedSignUpId = firstWaitlisted?.takeIf { signUpOf(it).status == SignUpStatus.CONFIRMED }
            promotedSignUpId?.let { notifier.send(signUpOf(it).hiker.email.value, PROMOTION_EMAIL) }
            status
        }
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
        if (trailRepository.findByName(TrailName(DEFAULT_TRAIL)) == null) {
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
        trailFacade.synchronizeFromCcn(
            listOf(
                PublishedTrailData(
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
        val snapshot = trailFacade.snapshotForHikeOn(TrailName(trailName), date)
        val hikeId = hikeEventsFacade.createHike(
            organizer = OrganizerRef(EventEmail(ORGANIZER_EMAIL), "Organisateur du club"),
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
            HikerRef(EventEmail(email), hikerRepository.findById(hikerId)!!.name.fullName),
            hikeId,
            SignUpTime(requestedAt),
        )
        signUpOwners[signUpId.value] = hikeId to email
        return signUpId
    }

    private fun registerHiker(email: String, skillLevel: HikerDifficulty): HikerId {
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

    private fun nextFillerEmail(): String {
        fillerCount += 1
        return "randonneur$fillerCount@example.com"
    }

    private fun currentHike(): HikeEvent = hikeEventRepository.findById(currentHikeId!!)!!

    private fun createdHike(): HikeEvent = hikeEventRepository.findById(createdHikeId!!)!!

    private fun registeredHiker(): Hiker = hikerRepository.findByEmail(HikerEmail(memberEmail))!!

    private fun signUpOf(signUpId: SignUpId): SignUp {
        val (hikeId, email) = signUpOwners.getValue(signUpId.value)
        return hikeEventRepository.findById(hikeId)!!
            .signUpsOf(EventEmail(email))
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

    private companion object {
        val ZONE: ZoneId = ZoneId.of("America/Toronto")
        val FIXED_NOW: LocalDateTime = LocalDateTime.of(2026, 6, 15, 10, 0)
        const val DEFAULT_TRAIL = "Lac Pink"
        const val FORBIDDEN_TRAIL = "Marais Interdit"
        const val UNKNOWN_TRAIL = "Sentier Fantome"
        const val WINTER_TRAIL = "Piste Hivernale"
        const val DEFAULT_CODE = "INV-2026-0001"
        const val UNKNOWN_CODE = "INV-INCONNU"
        const val DEFAULT_MEMBER_EMAIL = "ava@example.com"
        const val ACTOR_EMAIL = "rio@example.com"
        const val ORGANIZER_EMAIL = "organisateur@example.com"
        const val ADMIN_EMAIL = "admin@example.com"
        const val GUARDIAN_NAME = "Nadia Tremblay"
        const val DEFAULT_PHONE = "613-555-0199"
        const val CONFIRMATION_EMAIL = "confirmation"
        const val WAITLIST_EMAIL = "liste-attente"
        const val PROMOTION_EMAIL = "promotion"
    }
}
