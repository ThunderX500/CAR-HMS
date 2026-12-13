package seg3x02.carhms.infrastructure.persistence

import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.core.RowMapper
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Transactional
import seg3x02.carhms.domain.DomainEventEmitter
import seg3x02.carhms.domain.DomainStateChange
import seg3x02.carhms.domain.hikeevents.*
import seg3x02.carhms.domain.hikers.*
import seg3x02.carhms.domain.hikeevents.EmailAddress as EventEmail
import seg3x02.carhms.domain.hikers.EmailAddress as HikerEmail
import seg3x02.carhms.domain.hikeevents.Difficulty as EventDifficulty
import seg3x02.carhms.domain.hikers.Difficulty as HikerDifficulty
import seg3x02.carhms.domain.trails.TrailSnapshot
import seg3x02.carhms.domain.trails.TrailheadLocation
import java.sql.ResultSet
import java.time.*
import java.security.MessageDigest
import java.util.HexFormat
import java.util.UUID

internal fun digest(value: String): String =
    HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8)))

private fun ResultSet.s(key: String): String = requireNotNull(getString(key)) { "Missing persisted field: $key" }
private fun ResultSet.date(key: String): LocalDate = LocalDate.parse(s(key))
private fun ResultSet.time(key: String): LocalDateTime = LocalDateTime.parse(s(key))
private fun <T> JdbcTemplate.rows(sql: String, vararg args: Any?, map: (ResultSet) -> T): List<T> =
    query(sql, RowMapper { rs, _ -> map(rs) }, *args)

// The names and columns are constant adapter code, never input from a request.
private fun JdbcTemplate.upsert(table: String, key: String, id: String, fields: Map<String, Any?>) {
    val columns = fields.keys.toList()
    val values = fields.values.toTypedArray()
    if (update("UPDATE $table SET " + columns.joinToString(", ") { "$it=?" } + " WHERE $key=?", *values, id) == 0) {
        update("INSERT INTO $table (" + (listOf(key) + columns).joinToString(",") + ") VALUES (" +
            List(columns.size + 1) { "?" }.joinToString(",") + ")", id, *values)
    }
}

@Repository
class JdbcHikerRepository(private val jdbc: JdbcTemplate) : HikerRepository {
    @Transactional
    override fun save(hiker: Hiker) {
        val id = hiker.id.value
        jdbc.upsert("hikers", "id", id, linkedMapOf(
            "email" to hiker.email.value, "first_name" to hiker.name.firstName, "last_name" to hiker.name.lastName,
            "phone" to hiker.phone.value, "home_address" to hiker.homeAddress.value, "birth_date" to hiker.dateOfBirth.value.toString(),
            "emergency_name" to hiker.emergencyContact.name, "emergency_phone" to hiker.emergencyContact.phone.value,
            "skill" to hiker.skillLevel.name, "waiver_date" to hiker.waiver.acceptedOn.toString(),
            "guardian" to hiker.waiver.legalGuardianName))
        jdbc.update("DELETE FROM membership_history WHERE hiker_id=?", id)
        hiker.membershipHistory.forEachIndexed { i, m ->
            jdbc.update("INSERT INTO membership_history VALUES (?,?,?,?,?,?)", id, i, m.from.name, m.to.name, m.actor.value, m.occurredAt.toString())
        }
        jdbc.update("DELETE FROM certifications WHERE hiker_id=?", id)
        hiker.persistedCertification?.let { c ->
            jdbc.update("INSERT INTO certifications VALUES (?,?,?,?,?,?,?)", id, c.certification.number.value,
                c.certification.validity.issuedOn.toString(), c.certification.validity.expiresOn.toString(),
                c.certification.organizerLevel.name, c.actor.value, c.occurredAt.toString())
        }
    }

    override fun findById(hikerId: HikerId): Hiker? = load("id", hikerId.value)
    override fun findByEmail(email: HikerEmail): Hiker? = load("email", email.value)

    private fun load(column: String, value: String): Hiker? {
        val h = jdbc.rows("SELECT * FROM hikers WHERE $column=?", value) { rs ->
            Hiker(HikerId(rs.s("id")), HikerEmail(rs.s("email")), PersonName(rs.s("first_name"), rs.s("last_name")),
                PhoneNumber(rs.s("phone")), HomeAddress(rs.s("home_address")), DateOfBirth(rs.date("birth_date")),
                EmergencyContact(rs.s("emergency_name"), PhoneNumber(rs.s("emergency_phone"))),
                HikerDifficulty.valueOf(rs.s("skill")), WaiverAcceptance(rs.date("waiver_date"), rs.getString("guardian")))
        }.singleOrNull() ?: return null
        jdbc.rows("SELECT * FROM membership_history WHERE hiker_id=? ORDER BY seq", h.id.value) { rs ->
            MembershipChange(MembershipStatus.valueOf(rs.s("from_status")), MembershipStatus.valueOf(rs.s("to_status")),
                HikerEmail(rs.s("actor")), rs.time("occurred_at"))
        }.forEach { m ->
            check(h.membershipStatus == m.from) { "Invalid persisted membership history" }
            h.changeMembershipStatus(m.to, m.actor, m.occurredAt)
        }
        jdbc.rows("SELECT * FROM certifications WHERE hiker_id=?", h.id.value) { rs ->
            CertificationRegistration(LeaderCertification(CertificationNumber(rs.s("certificate_number")),
                CertificationValidity(rs.date("issued_on"), rs.date("expires_on")), HikerDifficulty.valueOf(rs.s("organizer_level"))),
                HikerEmail(rs.s("actor")), rs.time("occurred_at"))
        }.singleOrNull()?.let { h.registerCertification(it.certification, it.actor, it.occurredAt) }
        return h
    }
}

@Repository
class JdbcInvitationRepository(private val jdbc: JdbcTemplate) : InvitationRepository {
    override fun findByCode(code: InvitationCode): Invitation? =
        jdbc.rows("SELECT * FROM invitations WHERE code_hash=?", digest(code.value)) { rs ->
            Invitation(InvitationId(rs.s("id")), code, HikerEmail(rs.s("email")), rs.getBoolean("used"))
        }.singleOrNull()

    @Transactional
    override fun save(invitation: Invitation) {
        jdbc.upsert("invitations", "id", invitation.id.value, linkedMapOf("code_hash" to digest(invitation.code.value),
            "email" to invitation.email.value, "used" to invitation.used))
    }
}

@Repository
class JdbcHikeEventRepository(private val jdbc: JdbcTemplate) : HikeEventRepository {
    @Transactional
    override fun save(hikeEvent: HikeEvent) {
        val h = hikeEvent
        val id = h.id.value
        val c = h.cancellationRecord
        jdbc.upsert("hikes", "id", id, linkedMapOf(
            "organizer_id" to h.organizer.hikerId.value, "organizer_email" to h.organizer.email.value,
            "organizer_name" to h.organizer.displayName, "title" to h.title.value, "description" to h.description,
            "trail_name" to h.trail.name, "difficulty" to h.trail.difficulty.name, "trailhead" to h.trail.trailhead.description,
            "latitude" to h.trail.trailhead.latitude, "longitude" to h.trail.trailhead.longitude,
            "meeting_latitude" to h.meetingPoint.latitude, "meeting_longitude" to h.meetingPoint.longitude,
            "hike_date" to h.schedule.date.toString(), "start_time" to h.schedule.startTime.toString(),
            "duration_iso" to h.schedule.expectedDuration.toString(), "deadline" to h.signUpWindow.deadline.toString(),
            "capacity" to h.capacity.capacity, "status" to h.status.name, "cancel_reason" to c?.reason,
            "cancel_actor_kind" to c?.actor?.kind?.name, "cancel_actor_id" to c?.actor?.identifier, "cancelled_at" to c?.occurredAt?.toString()))
        jdbc.update("DELETE FROM hike_status_history WHERE hike_id=?", id)
        h.statusHistory.forEachIndexed { i, record ->
            jdbc.update("INSERT INTO hike_status_history VALUES (?,?,?,?,?,?,?)", id, i, record.from?.name, record.to.name,
                record.actor.kind.name, record.actor.identifier, record.occurredAt.toString())
        }
        jdbc.update("DELETE FROM signups WHERE hike_id=?", id)
        h.persistedSignUps.forEachIndexed { i, signup ->
            jdbc.update("INSERT INTO signups VALUES (?,?,?,?,?,?,?,?)", signup.id.value, id, i, signup.hiker.hikerId.value,
                signup.hiker.email.value, signup.hiker.displayName, signup.requestedAt.value.toString(), signup.status.name)
        }
    }

    override fun findById(hikeId: HikeEventId): HikeEvent? = load(hikeId.value)
    override fun findByStatus(status: HikeStatus): List<HikeEvent> =
        ids("SELECT id FROM hikes WHERE status=?", status.name).mapNotNull(::load)
    override fun findBySignUpId(signUpId: SignUpId): HikeEvent? =
        ids("SELECT hike_id AS id FROM signups WHERE id=?", signUpId.value).singleOrNull()?.let(::load)
    override fun findByHiker(hikerId: HikerId): List<HikeEvent> =
        ids("SELECT DISTINCT hike_id AS id FROM signups WHERE hiker_id=?", hikerId.value).mapNotNull(::load)

    private fun ids(sql: String, value: String): List<String> = jdbc.rows(sql, value) { it.s("id") }
    private fun load(id: String): HikeEvent? {
        val records = jdbc.rows("SELECT * FROM hike_status_history WHERE hike_id=? ORDER BY seq", id) { rs ->
            StatusChangeRecord(rs.getString("from_status")?.let(HikeStatus::valueOf), HikeStatus.valueOf(rs.s("to_status")),
                ActorRef(ActorKind.valueOf(rs.s("actor_kind")), rs.s("actor_id")), rs.time("occurred_at"))
        }
        val registrations = jdbc.rows("SELECT * FROM signups WHERE hike_id=? ORDER BY seq", id) { rs ->
            val target = SignUpStatus.valueOf(rs.s("status"))
            val signUp = SignUp(SignUpId(rs.s("id")), HikeEventId(id),
                HikerRef(HikerId(rs.s("hiker_id")), EventEmail(rs.s("hiker_email")), rs.s("hiker_name")),
                SignUpTime(rs.time("requested_at")), if (target == SignUpStatus.CANCELLED) SignUpStatus.CONFIRMED else target)
            if (target == SignUpStatus.CANCELLED) signUp.changeStatus(target)
            signUp
        }
        return jdbc.rows("SELECT * FROM hikes WHERE id=?", id) { rs ->
            val day = rs.date("hike_date")
            val h = HikeEvent(HikeEventId(id), OrganizerRef(HikerId(rs.s("organizer_id")), EventEmail(rs.s("organizer_email")), rs.s("organizer_name")),
                HikeTitle(rs.s("title")), rs.s("description"), TrailSnapshot(rs.s("trail_name"), EventDifficulty.valueOf(rs.s("difficulty")),
                    TrailheadLocation(rs.s("trailhead"), rs.getDouble("latitude"), rs.getDouble("longitude"))),
                HikeSchedule(day, LocalTime.parse(rs.s("start_time")), Duration.parse(rs.s("duration_iso"))),
                SignUpWindow(day, rs.date("deadline")), HikeEventCapacity(rs.getInt("capacity")), records.first(),
                MeetingPoint((rs.getObject("meeting_latitude") as? Number)?.toDouble() ?: rs.getDouble("latitude"),
                    (rs.getObject("meeting_longitude") as? Number)?.toDouble() ?: rs.getDouble("longitude")))
            val cancellation = rs.getString("cancel_reason")?.let {
                CancellationRecord(it, ActorRef(ActorKind.valueOf(rs.s("cancel_actor_kind")), rs.s("cancel_actor_id")), rs.time("cancelled_at"))
            }
            h.restoreState(records, registrations, cancellation)
            check(h.status.name == rs.s("status")) { "Invalid persisted hike status" }
            h
        }.singleOrNull()
    }
}

@Repository
class JdbcDomainEventEmitter(private val jdbc: JdbcTemplate) : DomainEventEmitter {
    override fun emit(event: DomainStateChange) {
        jdbc.update("INSERT INTO domain_events VALUES (?,?,?,?,?,?,?)", UUID.randomUUID().toString(), event.aggregateId,
            event.operation, event.occurredAt.toString(), event.subjectId, event.previousState, event.newState)
    }
}
