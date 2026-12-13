package seg3x02.carhms

import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.http.MediaType
import org.springframework.http.converter.json.JacksonJsonHttpMessageConverter
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import seg3x02.carhms.application.dtos.TrailDTO
import seg3x02.carhms.application.dtos.queries.*
import seg3x02.carhms.application.dtos.responses.SessionDTO
import seg3x02.carhms.application.dtos.responses.TrailUsageReportDTO
import seg3x02.carhms.application.services.AdministratorService
import seg3x02.carhms.application.usecases.*
import seg3x02.carhms.domain.hikeevents.*
import seg3x02.carhms.domain.hikeevents.Difficulty as EventDifficulty
import seg3x02.carhms.domain.hikeevents.EmailAddress as EventEmail
import seg3x02.carhms.domain.hikers.*
import seg3x02.carhms.domain.hikers.Difficulty as HikerDifficulty
import seg3x02.carhms.domain.hikers.EmailAddress as HikerEmail
import seg3x02.carhms.domain.trails.TrailSnapshot
import seg3x02.carhms.domain.trails.TrailheadLocation
import seg3x02.carhms.infrastructure.web.CommandCatalog
import seg3x02.carhms.infrastructure.web.WebController
import tools.jackson.databind.cfg.DateTimeFeature
import tools.jackson.module.kotlin.jacksonMapperBuilder
import java.security.Principal
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

/**
 * Contrats de l'adaptateur web commun. Les commandes applicatives sont
 * remplacees par un double, afin de verifier uniquement le routage, le controle
 * d'acces, l'injection de l'acteur, la conversion des DTO et les codes HTTP.
 */
class WebControllerTests {

    private lateinit var mvc: MockMvc

    private val commands = FakeCommands()

    private val hiker: Principal = Principal { "ava@example.com" }
    private val admin: Principal = Principal { ADMIN_EMAIL }

    @BeforeEach
    fun setUp() {
        commands.lastQuery = null
        commands.nextFailure = null
        // Meme configuration Jackson que application.properties : ISO-8601 pour
        // les dates, les heures et les durees.
        val json = jacksonMapperBuilder()
            .disable(DateTimeFeature.WRITE_DATES_AS_TIMESTAMPS)
            .disable(DateTimeFeature.WRITE_DURATIONS_AS_TIMESTAMPS)
            .build()
        val catalog = CommandCatalog(
            browseHikes = commands,
            browseTrails = commands,
            cancelHike = commands,
            cancelSignUp = commands,
            closeHike = commands,
            createHike = commands,
            registerHiker = commands,
            sendHikeReminder = commands,
            signUpForHike = commands,
            updateHiker = commands,
            session = commands,
            trailUsage = commands,
            administrators = AdministratorService { it == ADMIN_EMAIL },
        )
        mvc = MockMvcBuilders.standaloneSetup(WebController(catalog, json))
            .setMessageConverters(JacksonJsonHttpMessageConverter(json))
            .build()
    }

    // --- Routage et conversion des reponses ---------------------------------

    @Test
    fun `lists open hikes for an anonymous visitor`() {
        mvc.perform(post("/api/command/listOpenHikes"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$[0].id").value("hike-1"))
            .andExpect(jsonPath("$[0].title").value("Randonnee Lac Pink"))
            // Le contrat list_open_hikes exige l'organisateur et les places restantes.
            .andExpect(jsonPath("$[0].organizer").value("Rio Lavoie"))
            .andExpect(jsonPath("$[0].remainingPlaces").value(10))
            .andExpect(jsonPath("$[0].status.label").value("ouverte"))
            .andExpect(jsonPath("$[0].difficulty.label").value("modere"))
            // L'identite des participants ne doit jamais etre exposee.
            .andExpect(jsonPath("$[0].signUps").doesNotExist())
    }

    @Test
    fun `serializes dates, times and durations as ISO-8601`() {
        mvc.perform(post("/api/command/listOpenHikes"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$[0].date").value("2026-11-07"))
            .andExpect(jsonPath("$[0].startTime").value("09:00:00"))
            .andExpect(jsonPath("$[0].expectedDuration").value("PT4H"))
    }

    @Test
    fun `converts a value class result into an identifier object`() {
        mvc.perform(
            post("/api/command/createHike").principal(hiker)
                .contentType(MediaType.APPLICATION_JSON)
                .content(CREATE_HIKE_BODY),
        )
            .andExpect(status().isCreated)
            .andExpect(jsonPath("$.id").value("hike-created"))
    }

    @Test
    fun `binds ISO-8601 durations and dates from the request body`() {
        mvc.perform(
            post("/api/command/createHike").principal(hiker)
                .contentType(MediaType.APPLICATION_JSON)
                .content(CREATE_HIKE_BODY),
        ).andExpect(status().isCreated)

        val query = assertIs<CreateHikeQuery>(commands.lastQuery)
        assertEquals(Duration.ofHours(4), query.expectedDuration)
        assertEquals(LocalDate.of(2026, 11, 7), query.date)
        assertEquals(LocalTime.of(9, 0), query.startTime)
        assertEquals(10, query.capacity)
    }

    @Test
    fun `wraps reminder recipients in a response DTO`() {
        mvc.perform(
            post("/api/command/sendHikeReminder").principal(admin)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"hikeId":"hike-1"}"""),
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.hikeId").value("hike-1"))
            .andExpect(jsonPath("$.count").value(2))
            .andExpect(jsonPath("$.recipients[0]").value("ava@example.com"))
    }

    // --- Controle d'acces ----------------------------------------------------

    @Test
    fun `refuses an authenticated command without a principal`() {
        mvc.perform(
            post("/api/command/createHike")
                .contentType(MediaType.APPLICATION_JSON)
                .content(CREATE_HIKE_BODY),
        )
            .andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.error").value("UNAUTHENTICATED"))
        assertNull(commands.lastQuery, "la commande ne doit pas etre invoquee")
    }

    @Test
    fun `refuses an admin command for a plain hiker`() {
        mvc.perform(
            post("/api/command/updateMembershipStatus").principal(hiker)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"hikerEmail":"ava@example.com","membershipStatus":"suspendue"}"""),
        )
            .andExpect(status().isForbidden)
            .andExpect(jsonPath("$.error").value("FORBIDDEN"))
        assertNull(commands.lastQuery, "la commande ne doit pas etre invoquee")
    }

    @Test
    fun `accepts an admin command for an administrator`() {
        mvc.perform(
            post("/api/command/updateMembershipStatus").principal(admin)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"hikerEmail":"ava@example.com","membershipStatus":"suspendue"}"""),
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.email").value("ava@example.com"))
            .andExpect(jsonPath("$.membershipStatus.label").value("active"))
    }

    @Test
    fun `refuses reading another hiker's profile`() {
        mvc.perform(
            post("/api/command/viewHikerDetails").principal(hiker)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"hikerEmail":"someone.else@example.com"}"""),
        )
            .andExpect(status().isForbidden)
        assertNull(commands.lastQuery, "la commande ne doit pas etre invoquee")
    }

    @Test
    fun `lets an administrator read any hiker's profile`() {
        mvc.perform(
            post("/api/command/viewHikerDetails").principal(admin)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"hikerEmail":"ava@example.com"}"""),
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.fullName").value("Ava Tremblay"))
            .andExpect(jsonPath("$.phoneNumber").value("613 555 0199"))
    }

    // --- Injection de l'acteur authentifie -----------------------------------

    @Test
    fun `overwrites a client-asserted identity with the authenticated caller`() {
        mvc.perform(
            post("/api/command/signUpForHike").principal(hiker)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"hikerEmail":"someone.else@example.com","hikeId":"hike-1"}"""),
        ).andExpect(status().isCreated)

        val query = assertIs<SignUpForHikeQuery>(commands.lastQuery)
        assertEquals("ava@example.com", query.hikerEmail, "l'usurpation doit etre impossible")
    }

    @Test
    fun `supplies the actor for a field the client omitted`() {
        mvc.perform(
            post("/api/command/updateHikerInfo").principal(hiker)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"hikerEmail":"ava@example.com","phoneNumber":"613 555 0111"}"""),
        ).andExpect(status().isOk)

        val query = assertIs<UpdateHikerInfoQuery>(commands.lastQuery)
        assertEquals("ava@example.com", query.requestedBy)
        assertEquals("613 555 0111", query.phoneNumber)
    }

    // --- Traduction des erreurs ---------------------------------------------

    @Test
    fun `maps an unknown aggregate to 404`() {
        commands.nextFailure = NoSuchElementException("Randonnee introuvable")
        mvc.perform(
            post("/api/command/viewHikeDetails")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"hikeId":"absent"}"""),
        )
            .andExpect(status().isNotFound)
            .andExpect(jsonPath("$.error").value("NOT_FOUND"))
            .andExpect(jsonPath("$.message").value("Randonnee introuvable"))
    }

    @Test
    fun `maps invalid data to 400`() {
        commands.nextFailure = IllegalArgumentException("Numero de telephone invalide")
        mvc.perform(
            post("/api/command/viewHikeDetails")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"hikeId":"hike-1"}"""),
        )
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.error").value("INVALID_REQUEST"))
    }

    @Test
    fun `maps a refused business rule to 409`() {
        commands.nextFailure = IllegalStateException("Adhesion inactive")
        mvc.perform(
            post("/api/command/signUpForHike").principal(hiker)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"hikerEmail":"ava@example.com","hikeId":"hike-1"}"""),
        )
            .andExpect(status().isConflict)
            .andExpect(jsonPath("$.error").value("RULE_VIOLATION"))
            .andExpect(jsonPath("$.message").value("Adhesion inactive"))
    }

    @Test
    fun `maps a missing required field to 400`() {
        mvc.perform(
            post("/api/command/viewHikeDetails")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"),
        ).andExpect(status().isBadRequest)
        assertNull(commands.lastQuery, "la commande ne doit pas etre invoquee")
    }

    @Test
    fun `maps an unparseable date to 400`() {
        mvc.perform(
            post("/api/command/createHike").principal(hiker)
                .contentType(MediaType.APPLICATION_JSON)
                .content(CREATE_HIKE_BODY.replace("2026-11-07", "le 7 novembre")),
        ).andExpect(status().isBadRequest)
        assertNull(commands.lastQuery, "la commande ne doit pas etre invoquee")
    }

    @Test
    fun `maps an unknown command to 404`() {
        mvc.perform(post("/api/command/doesNotExist"))
            .andExpect(status().isNotFound)
            .andExpect(jsonPath("$.error").value("UNKNOWN_COMMAND"))
    }

    @Test
    fun `refuses invalid credentials with 401 without revealing the account`() {
        mvc.perform(
            post("/api/command/signIn")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"email":"ava@example.com","password":"wrong-password"}"""),
        )
            .andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.error").value("UNAUTHENTICATED"))
            .andExpect(jsonPath("$.message").value("Identifiants invalides"))
    }

    // --- Lectures par parametres de requete ----------------------------------

    @Test
    fun `binds query parameters for a public read`() {
        mvc.perform(get("/api/query/searchHikes").param("trailName", "Lac Pink").param("date", "2026-11-07"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$[0].trail").value("Lac Pink"))

        val query = assertIs<SearchHikesQuery>(commands.lastQuery)
        assertEquals("Lac Pink", query.trailName)
        assertEquals(LocalDate.of(2026, 11, 7), query.date)
        assertNull(query.difficulty)
    }

    @Test
    fun `reads a command with no input at all`() {
        mvc.perform(get("/api/query/getAllTrails"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$[0].name").value("Lac Pink"))
    }

    @Test
    fun `returns 404 when an optional result is absent`() {
        mvc.perform(get("/api/query/getTrailByName").param("name", "Sentier inconnu"))
            .andExpect(status().isNotFound)
            .andExpect(jsonPath("$.error").value("NOT_FOUND"))
    }

    @Test
    fun `returns the trail when it is published`() {
        mvc.perform(get("/api/query/getTrailByName").param("name", "Lac Pink"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.name").value("Lac Pink"))
            .andExpect(jsonPath("$.trailheadLatitude").value(45.47))
    }

    // --- Manifeste du catalogue ----------------------------------------------

    @Test
    fun `describes every registered command`() {
        mvc.perform(get("/api/commands"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.length()").value(21))
            .andExpect(jsonPath("$[?(@.name == 'listOpenHikes')].access").value("PUBLIC"))
            .andExpect(jsonPath("$[?(@.name == 'closeHike')].access").value("ADMIN"))
            .andExpect(
                jsonPath("$[?(@.name == 'signUpForHike')].serverSuppliedFields[0]").value("hikerEmail"),
            )
            .andExpect(jsonPath("$[?(@.name == 'createHike')].input[?(@.name == 'capacity')]").exists())
    }

    companion object {
        const val ADMIN_EMAIL = "admin@example.com"

        val CREATE_HIKE_BODY = """
            {"organizerEmail":"rio@example.com","title":"Randonnee Lac Pink",
             "description":"Randonnee guidee","trailName":"Lac Pink","date":"2026-11-07",
             "startTime":"09:00","expectedDuration":"PT4H","signUpDeadline":"2026-11-04",
             "capacity":10}
        """.trimIndent()
    }
}

/**
 * Double de toutes les commandes applicatives. Une seule classe les implemente,
 * comme le fait `ContractUseCases`, ce qui suffit a Spring pour satisfaire
 * chaque parametre du catalogue par type.
 */
class FakeCommands :
    BrowseHikes, BrowseTrails, CancelHike, CancelSignUp, CloseHike, CreateHike,
    RegisterHiker, SendHikeReminder, SignUpForHike, UpdateHiker, ManageSession, ReportTrailUsage {

    var lastQuery: Any? = null
    var nextFailure: Throwable? = null

    private fun <T> record(query: Any?, result: () -> T): T {
        lastQuery = query
        nextFailure?.let { throw it }
        return result()
    }

    override fun listOpenHikes(): List<HikeEvent> = record(null) { listOf(hikeEvent()) }

    override fun searchHikes(query: SearchHikesQuery): List<HikeEvent> =
        record(query) { listOf(hikeEvent()) }

    override fun viewHikeDetails(query: HikeDetailsQuery): HikeEvent = record(query) { hikeEvent() }

    override fun listHikesMatchingSkillLevel(query: MatchingHikesQuery): List<HikeEvent> =
        record(query) { listOf(hikeEvent()) }

    override fun getAllTrails(): List<TrailDTO> = record(null) { listOf(trail()) }

    override fun getTrailByName(query: TrailByNameQuery): TrailDTO? =
        record(query) { if (query.name == "Lac Pink") trail() else null }

    override fun cancelHike(query: CancelHikeQuery): CancellationRecord = record(query) {
        CancellationRecord(query.reason, ActorRef.user(EventEmail(query.cancelledBy)), NOW)
    }

    override fun listHikerSignUps(query: HikerSignUpsQuery): List<SignUp> = record(query) {
        listOf(
            SignUp(
                SignUpId("signup-1"), HikeEventId("hike-1"),
                HikerRef(HikerId("hiker-1"), EventEmail(query.hikerEmail), "Ava Tremblay"),
                SignUpTime(NOW), SignUpStatus.CONFIRMED,
            ),
        )
    }

    override fun cancelSignUp(query: CancelSignUpQuery): SignUpStatus =
        record(query) { SignUpStatus.CANCELLED }

    override fun closeHike(query: CloseHikeQuery): StatusChangeRecord = record(query) {
        StatusChangeRecord(HikeStatus.OPEN, HikeStatus.CLOSED, ActorRef.process("fermeture-automatique"), NOW)
    }

    override fun createHike(query: CreateHikeQuery): HikeEventId =
        record(query) { HikeEventId("hike-created") }

    override fun registerHiker(query: RegisterHikerQuery): HikerId =
        record(query) { HikerId("hiker-created") }

    override fun sendHikeReminder(query: SendHikeReminderQuery): List<String> =
        record(query) { listOf("ava@example.com", "rio@example.com") }

    override fun signUpForHike(query: SignUpForHikeQuery): SignUpId =
        record(query) { SignUpId("signup-created") }

    override fun viewHikerDetails(query: HikerDetailsQuery): Hiker = record(query) { hiker() }

    override fun updateHikerInfo(query: UpdateHikerInfoQuery): Hiker = record(query) { hiker() }

    override fun updateMembershipStatus(query: UpdateMembershipStatusQuery): Hiker =
        record(query) { hiker() }

    override fun registerLeaderCertification(query: RegisterLeaderCertificationQuery): Hiker =
        record(query) { hiker() }

    override fun signIn(query: SignInQuery): SessionDTO = record(query) {
        throw SecurityException("Identifiants invalides")
    }

    override fun signOut(query: SignOutQuery): SessionDTO =
        record(query) { SessionDTO(query.email, emptySet(), authenticated = false) }

    override fun generateTrailUsageReport(query: TrailUsageReportQuery): TrailUsageReportDTO =
        record(query) { TrailUsageReportDTO(query.from, query.to, emptyList()) }

    private companion object {
        val NOW: LocalDateTime = LocalDateTime.of(2026, 10, 1, 12, 0)
        val HIKE_DATE: LocalDate = LocalDate.of(2026, 11, 7)

        fun hikeEvent(): HikeEvent = HikeEvent(
            id = HikeEventId("hike-1"),
            organizer = OrganizerRef(HikerId("hiker-org"), EventEmail("rio@example.com"), "Rio Lavoie"),
            title = HikeTitle("Randonnee Lac Pink"),
            description = "Randonnee guidee sur le sentier Lac Pink",
            trail = TrailSnapshot(
                "Lac Pink", EventDifficulty.MODERATE,
                TrailheadLocation("Stationnement P13", 45.47, -75.85),
            ),
            schedule = HikeSchedule(HIKE_DATE, LocalTime.of(9, 0), Duration.ofHours(4)),
            signUpWindow = SignUpWindow(HIKE_DATE, HIKE_DATE.minusDays(3)),
            capacity = HikeEventCapacity(10),
            creation = StatusChangeRecord(
                null, HikeStatus.INITIAL, ActorRef.user(EventEmail("rio@example.com")), NOW,
            ),
        )

        fun hiker(): Hiker = Hiker(
            id = HikerId("hiker-1"),
            email = HikerEmail("ava@example.com"),
            name = PersonName("Ava", "Tremblay"),
            phone = PhoneNumber("613 555 0199"),
            homeAddress = HomeAddress("12 rue Principale, Gatineau"),
            dateOfBirth = DateOfBirth(LocalDate.of(1995, 4, 12)),
            emergencyContact = EmergencyContact("Contact d'urgence", PhoneNumber("613 555 0100")),
            skillLevel = HikerDifficulty.MODERATE,
            waiver = WaiverAcceptance(LocalDate.of(2026, 1, 15)),
        )

        fun trail(): TrailDTO = TrailDTO(
            name = "Lac Pink",
            type = "pedestre",
            surface = "naturel",
            difficulty = "modere",
            openingSeasonFrom = java.time.MonthDay.of(5, 1),
            openingSeasonTo = java.time.MonthDay.of(10, 31),
            sector = "Gatineau Park",
            zone = "Gatineau",
            parking = "disponible",
            lengthKm = 2.5,
            elevationGainMeters = 80,
            loop = true,
            trailheadDescription = "Stationnement P13",
            trailheadLatitude = 45.47,
            trailheadLongitude = -75.85,
            hikingPermitted = true,
            publicationReference = "NCC-1",
            publishedOn = LocalDate.of(2024, 1, 1),
        )
    }
}
