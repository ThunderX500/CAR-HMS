package seg3x02.carhms

import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.springframework.core.io.ClassPathResource
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.datasource.DriverManagerDataSource
import org.springframework.jdbc.datasource.DataSourceTransactionManager
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator
import org.springframework.transaction.support.TransactionTemplate
import seg3x02.carhms.domain.hikeevents.*
import seg3x02.carhms.domain.hikers.*
import seg3x02.carhms.domain.hikeevents.EmailAddress as EventEmail
import seg3x02.carhms.domain.hikers.EmailAddress as HikerEmail
import seg3x02.carhms.domain.hikeevents.Difficulty as EventDifficulty
import seg3x02.carhms.domain.hikers.Difficulty as HikerDifficulty
import seg3x02.carhms.domain.trails.TrailSnapshot
import seg3x02.carhms.domain.trails.TrailheadLocation
import seg3x02.carhms.domain.DomainStateChange
import seg3x02.carhms.infrastructure.persistence.*
import java.nio.file.Path
import java.time.*
import kotlin.test.*

class InfrastructurePersistenceTests {
    @TempDir lateinit var folder: Path
    private fun dataSource() = DriverManagerDataSource("jdbc:h2:file:" + folder.resolve("walky").toAbsolutePath(), "sa", "")
    private val clock = Clock.fixed(Instant.parse("2026-12-01T12:00:00Z"), ZoneOffset.UTC)

    @Test
    fun persistedAggregatesSurviveNewConnection() {
        val ds = dataSource()
        ResourceDatabasePopulator(ClassPathResource("schema.sql")).execute(ds)
        val jdbc = JdbcTemplate(ds)
        val tx = CommandTransaction(jdbc, TransactionTemplate(DataSourceTransactionManager(ds)))
        val hikers = JdbcHikerRepository(jdbc)
        val hikes = JdbcHikeEventRepository(jdbc)
        val invitations = JdbcInvitationRepository(jdbc)
        val day = LocalDate.now(clock)
        val stamp = LocalDateTime.now(clock)
        val member = PersistentHikerFactory().createHiker(HikerEmail("member@example.test"), PersonName("Test", "Hiker"),
            PhoneNumber("6135550101"), HomeAddress("Ottawa"), DateOfBirth(day.minusYears(25)),
            EmergencyContact("Contact", PhoneNumber("6135550102")), HikerDifficulty.EASY, WaiverAcceptance(day))
        member.changeMembershipStatus(MembershipStatus.EXPIRED, member.email, stamp)
        member.changeMembershipStatus(MembershipStatus.ACTIVE, member.email, stamp.plusMinutes(1))
        member.registerCertification(LeaderCertification(CertificationNumber("cert-1"),
            CertificationValidity(day.minusDays(1), day.plusYears(1)), HikerDifficulty.DIFFICULT), member.email, stamp)
        val factory = PersistentHikeFactory(clock)
        val hike = factory.createHike(OrganizerRef(member.id, EventEmail(member.email.value), "Test Hiker"),
            HikeTitle("Trail hike"), "Description", TrailSnapshot("Trail", EventDifficulty.EASY, TrailheadLocation("Entrance",45.0,-75.0)),
            HikeSchedule(day.plusDays(7), LocalTime.NOON, Duration.ofHours(2)), SignUpWindow(day.plusDays(7), day.plusDays(6)), HikeEventCapacity(1))
        val first = hike.register(HikerRef(HikerId("first"), EventEmail("first@example.test"), "First Hiker"), SignUpTime(stamp), factory)
        val second = hike.register(HikerRef(HikerId("second"), EventEmail("second@example.test"), "Second Hiker"), SignUpTime(stamp.plusMinutes(1)), factory)
        val third = hike.register(HikerRef(HikerId("third"), EventEmail("third@example.test"), "Third Hiker"), SignUpTime(stamp.plusMinutes(2)), factory)
        hike.cancelSignUp(first.hiker.hikerId, first.id, stamp.plusMinutes(3))
        val code = InvitationCode("secret-test-invitation")
        val invitation = Invitation(InvitationId("inv-1"), code, member.email, true)
        tx.write {
            hikers.save(member)
            hikes.save(hike)
            invitations.save(invitation)
            JdbcDomainEventEmitter(jdbc).emit(DomainStateChange(hike.id.value,"TestEvent",stamp))
        }
        // No object cache or shared JDBC connection: load using new adapters and a file DB.
        val reopened = JdbcTemplate(dataSource())
        val restoredMember = requireNotNull(JdbcHikerRepository(reopened).findByEmail(member.email))
        assertEquals(member.id, restoredMember.id)
        assertEquals(member.membershipHistory, restoredMember.membershipHistory)
        assertEquals(member.certification, restoredMember.certification)
        assertEquals(member.persistedCertification, restoredMember.persistedCertification)
        val restored = requireNotNull(JdbcHikeEventRepository(reopened).findBySignUpId(first.id))
        assertEquals(hike.statusHistory, restored.statusHistory)
        assertEquals(SignUpStatus.CANCELLED, restored.signUpsOf(first.hiker.hikerId).single().status)
        assertEquals(second.id, restored.activeSignUps.single { it.status == SignUpStatus.CONFIRMED }.id)
        assertEquals(third.id, restored.waitlist.single().id)
        assertEquals(1, restored.waitlistPositionOf(third.id)?.value)
        assertTrue(requireNotNull(JdbcInvitationRepository(reopened).findByCode(code)).used)
        assertNotEquals(code.value, reopened.queryForObject("SELECT code_hash FROM invitations WHERE id='inv-1'",String::class.java))
        assertEquals(1, reopened.queryForObject("SELECT COUNT(*) FROM domain_events",Int::class.java))
        restored.close(ActorRef.process("test"), day.plusDays(6).atStartOfDay())
        restored.cancel(ActorRef.user(EventEmail(member.email.value)),"Cancelled",day.plusDays(6).atTime(9,0))
        tx.write { hikes.save(restored) }
        val cancelled = requireNotNull(JdbcHikeEventRepository(reopened).findById(hike.id))
        assertEquals(HikeStatus.CANCELLED, cancelled.status)
        assertEquals(restored.cancellationRecord, cancelled.cancellationRecord)
        assertTrue(cancelled.activeSignUps.isEmpty())
        assertEquals(3, cancelled.persistedSignUps.size)
    }

    @Test
    fun transactionRollsBackOnFailure() {
        val ds = dataSource()
        ResourceDatabasePopulator(ClassPathResource("schema.sql")).execute(ds)
        val jdbc = JdbcTemplate(ds)
        val tx = CommandTransaction(jdbc,TransactionTemplate(DataSourceTransactionManager(ds)))
        assertFailsWith<IllegalStateException> {
            tx.write {
                JdbcInvitationRepository(jdbc).save(Invitation(InvitationId("rollback"),InvitationCode("secret"),HikerEmail("test@example.test")))
                error("rollback")
            }
        }
        assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM invitations",Int::class.java))
    }
}
