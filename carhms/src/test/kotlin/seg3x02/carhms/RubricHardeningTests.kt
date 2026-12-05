package seg3x02.carhms

import seg3x02.carhms.domain.hikeevents.*
import seg3x02.carhms.domain.hikeevents.EmailAddress as EventEmail
import seg3x02.carhms.domain.hikeevents.Difficulty as EventDifficulty
import seg3x02.carhms.domain.hikers.*
import seg3x02.carhms.domain.hikers.EmailAddress as HikerEmail
import seg3x02.carhms.domain.hikers.Difficulty as HikerDifficulty
import seg3x02.carhms.domain.trails.TrailSnapshot
import seg3x02.carhms.domain.trails.TrailheadLocation
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset
import kotlin.test.*

class RubricHardeningTests {
    private val clock = Clock.fixed(Instant.parse("2026-10-01T12:00:00Z"), ZoneOffset.UTC)
    private val date = LocalDate.now(clock).plusDays(7)
    private val time = SignUpTime(LocalDateTime.now(clock))

    @Test
    fun `factory creates only valid signups and ownership uses hiker ID`() {
        val delegate = StubHikeEventsFactory(clock)
        var creations = 0
        val factory = object : HikeEventsFactory by delegate {
            override fun createSignUp(hikeId: HikeEventId, hiker: HikerRef, requestedAt: SignUpTime,
                                      status: SignUpStatus): SignUp {
                creations++
                return delegate.createSignUp(hikeId, hiker, requestedAt, status)
            }
        }
        val hike = factory.createHike(OrganizerRef(HikerId("organizer"), EventEmail("guide@example.com"), "Guide"),
            HikeTitle("Trail hike"), "Description", TrailSnapshot("Trail", EventDifficulty.EASY,
                TrailheadLocation("Entrance", 45.0, -75.0)), HikeSchedule(date, LocalTime.NOON, Duration.ofHours(2)),
            SignUpWindow(date, date.minusDays(1)), HikeEventCapacity(2))
        val member = HikerId("member")
        val first = hike.register(HikerRef(member, EventEmail("old@example.com"), "Member"), time, factory)
        assertEquals(1, creations)
        assertEquals(first, hike.signUpsOf(member).single())
        assertFailsWith<IllegalArgumentException> {
            hike.register(HikerRef(member, EventEmail("new@example.com"), "New name"), time, factory)
        }
        assertEquals(1, creations, "A rejected registration must not invoke the factory")
        assertFailsWith<IllegalArgumentException> { hike.cancelSignUp(HikerId("other"), first.id, time.value) }
        assertEquals(SignUpStatus.CONFIRMED, first.status)
        assertEquals(SignUpStatus.CANCELLED, hike.cancelSignUp(member, first.id, time.value))
    }

    @Test
    fun `invitation consumption emits once and identical updates do not change history`() {
        val ledger = InvitationLedger()
        val repository = InMemoryHikerRepository()
        val emitter = RecordingDomainEventEmitter()
        val facade = HikerFacade(StubHikerFactory(), repository, clock, emitter, ledger)
        val email = HikerEmail("member@example.com")
        val dob = DateOfBirth(LocalDate.now(clock).minusYears(30))
        fun register(code: String, address: HikerEmail = email): HikerId = facade.registerHiker(code, address,
            PersonName("Given", "Family"), PhoneNumber("6135550100"), HomeAddress("Ottawa"), dob,
            EmergencyContact("Contact", PhoneNumber("6135550101")), HikerDifficulty.EASY,
            WaiverAcceptance.accept(dob, LocalDate.now(clock)))
        ledger.issue("code", email.value)
        assertFailsWith<IllegalArgumentException> { register("code", HikerEmail("other@example.com")) }
        assertFalse(ledger.isUsed("code"))
        assertTrue(emitter.events.isEmpty())
        val id = register("code")
        assertTrue(ledger.isUsed("code"))
        assertEquals(1, emitter.events.count { it.operation == "InvitationConsumed" && it.aggregateId == ledger.idOf("code") })
        assertEquals(1, emitter.events.count { it.operation == "HikerRegistered" && it.aggregateId == id.value })
        assertFailsWith<IllegalArgumentException> { register("code") }
        assertEquals(2, emitter.events.size)
        assertEquals(1, repository.count)
        val before = emitter.events.size
        val hiker = facade.updateMembershipStatus(id, MembershipStatus.ACTIVE, email)
        assertTrue(hiker.membershipHistory.isEmpty())
        assertEquals(before, emitter.events.size)
        val cert = LeaderCertification(CertificationNumber("CERT"), CertificationValidity(date.minusDays(30), date.plusDays(30)), HikerDifficulty.EASY)
        facade.registerLeaderCertification(id, cert, email)
        val after = emitter.events.size
        facade.registerLeaderCertification(id, cert, email)
        assertEquals(after, emitter.events.size)
    }
}
