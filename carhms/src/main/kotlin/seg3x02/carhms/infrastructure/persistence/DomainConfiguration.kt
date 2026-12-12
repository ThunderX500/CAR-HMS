package seg3x02.carhms.infrastructure.persistence

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Component
import org.springframework.transaction.support.TransactionTemplate
import seg3x02.carhms.application.usecases.implementation.RegistrationCommand
import seg3x02.carhms.domain.DomainEventEmitter
import seg3x02.carhms.domain.hikeevents.*
import seg3x02.carhms.domain.hikers.*
import seg3x02.carhms.domain.hikers.EmailAddress as HikerEmail
import seg3x02.carhms.domain.hikers.Difficulty as HikerDifficulty
import seg3x02.carhms.domain.trails.TrailSnapshot
import java.time.Clock
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.UUID

class PersistentHikerFactory : HikerFactory {
    override fun createHiker(email: HikerEmail, name: PersonName, phone: PhoneNumber, homeAddress: HomeAddress,
        dateOfBirth: DateOfBirth, emergencyContact: EmergencyContact, skillLevel: HikerDifficulty, waiver: WaiverAcceptance): Hiker =
        Hiker(HikerId(UUID.randomUUID().toString()), email, name, phone, homeAddress, dateOfBirth, emergencyContact, skillLevel, waiver)
}

class PersistentHikeFactory(private val clock: Clock) : HikeEventsFactory {
    override fun createHike(organizer: OrganizerRef, title: HikeTitle, description: String, trail: TrailSnapshot,
        schedule: HikeSchedule, signUpWindow: SignUpWindow, capacity: HikeEventCapacity): HikeEvent =
        HikeEvent(HikeEventId(UUID.randomUUID().toString()), organizer, title, description, trail, schedule, signUpWindow, capacity,
            StatusChangeRecord(null, HikeStatus.INITIAL, ActorRef.user(organizer.email), LocalDateTime.now(clock)))
    override fun createSignUp(hikeId: HikeEventId, hiker: HikerRef, requestedAt: SignUpTime, status: SignUpStatus): SignUp =
        SignUp(SignUpId(UUID.randomUUID().toString()), hikeId, hiker, requestedAt, status)
}

/** Serializes mutation commands across instances via a DB row lock, including reads before writes. */
@Component
class CommandTransaction(private val jdbc: JdbcTemplate, private val transactions: TransactionTemplate) {
    fun <T : Any> write(action: () -> T): T = requireNotNull(transactions.execute {
        jdbc.queryForObject("SELECT id FROM walky_write_lock WHERE id=1 FOR UPDATE", Int::class.java)
        action()
    })
    fun <T : Any> read(action: () -> T): T = write(action)
}

@Configuration
class DomainConfiguration {
    @Bean fun walkyClock(): Clock = Clock.system(ZoneId.of("America/Toronto"))
    @Bean fun hikerFactory(): HikerFactory = PersistentHikerFactory()
    @Bean fun hikeEventsFactory(clock: Clock): HikeEventsFactory = PersistentHikeFactory(clock)
    @Bean fun hikerFacade(factory: HikerFactory, repository: HikerRepository, clock: Clock,
        events: DomainEventEmitter, invitations: InvitationRepository): HikerFacade =
        HikerFacade(factory, repository, clock, events, invitations)
    @Bean fun hikeEventsFacade(factory: HikeEventsFactory, repository: HikeEventRepository, clock: Clock,
        events: DomainEventEmitter): HikeEventsFacade = HikeEventsFacade(factory, repository, clock, events)
    @Bean fun registrationCommand(hikers: HikerFacade, clock: Clock): RegistrationCommand = RegistrationCommand(hikers, clock)
}
