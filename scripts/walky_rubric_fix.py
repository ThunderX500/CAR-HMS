#!/usr/bin/env python3
"""Prepare a local, reviewable CAR-HMS rubric-hardening branch.

Requires a clean clone at the audited revision, Python 3, the existing Gradle
wrapper, Java, Graphviz and PlantUML (VS Code extension jar or --plantuml-jar).
Never pushes or merges. Source edits are guarded; tests and rendering must pass.
On a failed test/render, the local branch is retained for debugging.
"""
from __future__ import annotations
import argparse, hashlib, os, re, subprocess, sys, tempfile
from pathlib import Path
import xml.etree.ElementTree as ET

BASE = '9f8c9dd2ffa6b306610a5b92967058ae40abec6f'
BRANCH = 'livrable2-rubric-hardening-local'
MAIN = 'carhms/src/main/kotlin/seg3x02/carhms/'
TEST = 'carhms/src/test/kotlin/seg3x02/carhms/'
HASHES = {
 MAIN+'application/services/ContractServices.kt':'312ff6b23b391802d5196edf32c04f134cd37c5c',
 MAIN+'application/usecases/implementation/ContractUseCases.kt':'bfd117ad94ea9aac0727616df779cd3159d5e187',
 MAIN+'domain/hikeevents/HikeEvent.kt':'78e878a4a0a018cb52a3c4ddccb49035924a62bd',
 MAIN+'domain/hikeevents/HikeEventRepository.kt':'c645fdc80f31dc2ed85d808f2495c71a6351a6ff',
 MAIN+'domain/hikeevents/HikeEventsFacade.kt':'326610fd2038c24ecd19eaea7915bf4c0493bf75',
 MAIN+'domain/hikeevents/HikeEventsFactory.kt':'479716811b5659696950003a8a8530fa54f10613',
 MAIN+'domain/hikeevents/ValueObject.kt':'f1097d297d80c870d510b30d66c5c1432cc91a18',
 MAIN+'domain/hikers/HikerFacade.kt':'4f3f7994c0b47b1318bf95e5047492628439732d',
 TEST+'CarhmsStepDefinitions.kt':'1451b7a0ab338ad8f6b80c68333d635987a6592c',
 TEST+'domain/hikeevents/StubHikeEventsFactory.kt':'f978cc8eb6ae5340c808bb5d84a39612497b2653',
 'diagramme/BrowseHikesLevel1.puml':'6058e30b3c00c9682441797e91f85c79ed8a85f6',
 'diagramme/BrowsHikesLevel2.puml':'c808bc459481afb9d5087701a6bc29241bbfa3a4',
 'diagramme/CancelHikeLevel1.puml':'fb6e59925f3cb06d83be44a1666248422219a2d4',
 'diagramme/CancelHikeLevel2.puml':'23fcd6fca4696f80a9f8c044e61a84e924890b85',
 'diagramme/CancelSignUpLevel1.puml':'7ecb655ce68ec4858586bbc721e120b5433dc0e0',
 'diagramme/CancelSignUpLevel2.puml':'291edda9c2a041025550acb7d8eeb51385dd97b3',
 'diagramme/HikeEventClassDiagramme.puml':'133f6255aa9fce449c86710c025168dbcb89b201',
 'diagramme/HikerClasseDiagramme.puml':'13e1812d725a09b52c98cc4fa92671081df9cb57',
 'diagramme/RegisterHikerLevel1.puml':'5c52d48ea030ba3010de2f0bfc108fed5bbdfe19',
 'diagramme/RegisterHikerLevel2.puml':'b80eb0aaaccfa8498cd2303ca9a3af03e773693c',
 'diagramme/SignUpForHikeLevel2.puml':'a23e0e776726315a4e8517ff4d4397d1159e8427',
 'diagramme/TrailClasseDiagram.puml':'e49b0d12c59b4816ddc5780801e98458b8832bb1',
 'diagramme/UpdateHikerLevel2.puml':'3e9dab2c0325a6408d5060f260e7eddb9e6e37a0',
 'docs/livrable-2.md':'2b869c2f8497428a7514009589a1a213cffefa12',
}

def run(args,cwd=None,capture=False):
    return subprocess.run([str(x) for x in args],cwd=cwd,check=True,
                          stdout=subprocess.PIPE if capture else None).stdout

def blob_hash(s):
    b=s.encode('utf-8');return hashlib.sha1(f'blob {len(b)}\0'.encode()+b).hexdigest()

def transformations(src):
    """Pure transformation: fails closed if the reviewed anchors are absent."""
    out=dict(src)
    def rep(path,old,new,n=1):
        actual=out[path].count(old)
        if actual != n: raise RuntimeError(f'{path}: expected {n} anchor(s), got {actual}: {old[:140]!r}')
        out[path]=out[path].replace(old,new)
    def regex(path,pattern,new,n=None):
        result,actual=re.subn(pattern,new,out[path],flags=re.M)
        if not actual or (n is not None and actual != n): raise RuntimeError(f'{path}: unexpected pattern count {actual}: {pattern}')
        out[path]=result
    # 1. Explicit typed cross-aggregate references. Retain immutable notification/display snapshots.
    p=MAIN+'domain/hikeevents/ValueObject.kt'
    rep(p,'import java.time.Duration','import seg3x02.carhms.domain.hikers.HikerId\nimport java.time.Duration')
    rep(p,'data class HikerRef(val email: EmailAddress, val displayName: String)', 'data class HikerRef(val hikerId: HikerId, val email: EmailAddress, val displayName: String)')
    rep(p,'data class OrganizerRef(val email: EmailAddress, val displayName: String)', 'data class OrganizerRef(val hikerId: HikerId, val email: EmailAddress, val displayName: String)')
    p=MAIN+'domain/hikeevents/HikeEvent.kt'
    rep(p,'import seg3x02.carhms.domain.trails.TrailSnapshot','import seg3x02.carhms.domain.trails.TrailSnapshot\nimport seg3x02.carhms.domain.hikers.HikerId')
    rep(p,'require(creation.isCreation)', 'require(description.isNotBlank()) { "Description is mandatory" }\n        require(creation.isCreation)')
    rep(p,'fun signUpsOf(hiker: EmailAddress): List<SignUp> = signUps.filter { it.hiker.email == hiker }','fun signUpsOf(hikerId: HikerId): List<SignUp> = signUps.filter { it.hiker.hikerId == hikerId }')
    rep(p,'fun register(signUpId: SignUpId, hiker: HikerRef, requestedAt: SignUpTime): SignUp {','fun register(hiker: HikerRef, requestedAt: SignUpTime, factory: HikeEventsFactory): SignUp {')
    rep(p,'signUpsOf(hiker.email).none','signUpsOf(hiker.hikerId).none')
    rep(p,'''val signUp = SignUp(
            id = signUpId,
            hikeId = id,
            hiker = hiker,
            requestedAt = requestedAt,
            status = if (occupancy.hasFreePlaces) SignUpStatus.CONFIRMED else SignUpStatus.WAITLISTED,
        )''','''val initialStatus = if (occupancy.hasFreePlaces) SignUpStatus.CONFIRMED else SignUpStatus.WAITLISTED
        // The aggregate chooses the status; the factory creates the entity after all guards pass.
        val signUp = factory.createSignUp(id, hiker, requestedAt, initialStatus)
        require(signUp.hikeId == id && signUp.hiker == hiker &&
            signUp.requestedAt == requestedAt && signUp.status == initialStatus) { "Invalid sign-up from factory" }
        require(signUps.none { it.id == signUp.id }) { "Duplicate sign-up identifier" }''')
    rep(p,'        hiker: EmailAddress,\n        signUpId: SignUpId,','        hikerId: HikerId,\n        signUpId: SignUpId,')
    rep(p,'require(signUp.hiker.email == hiker)', 'require(signUp.hiker.hikerId == hikerId)')
    rep(p,'"Sign-up $signUpId does not belong to $hiker"','"Sign-up $signUpId does not belong to $hikerId"')
    rep(p,'syncStatusWithOccupancy(ActorRef.user(hiker), occurredAt)','syncStatusWithOccupancy(ActorRef.user(signUp.hiker.email), occurredAt)')
    p=MAIN+'domain/hikeevents/HikeEventsFactory.kt'
    rep(p,'fun nextSignUpId(): SignUpId','''fun createSignUp(hikeId: HikeEventId, hiker: HikerRef, requestedAt: SignUpTime,
                     status: SignUpStatus): SignUp''')
    p=MAIN+'domain/hikeevents/HikeEventRepository.kt'
    rep(p,'interface HikeEventRepository','import seg3x02.carhms.domain.hikers.HikerId\n\ninterface HikeEventRepository')
    rep(p,'findByHiker(hiker: EmailAddress)','findByHiker(hikerId: HikerId)')
    p=MAIN+'domain/hikeevents/HikeEventsFacade.kt'
    rep(p,'import seg3x02.carhms.domain.trails.TrailSnapshot','import seg3x02.carhms.domain.trails.TrailSnapshot\nimport seg3x02.carhms.domain.hikers.HikerId')
    # Matching is a pure query already resolved by the application; eliminate the unused identity parameter.
    rep(p,'        hiker: EmailAddress,\n        skillLevel: Difficulty,','        skillLevel: Difficulty,')
    rep(p,'hikeEvent.register(factory.nextSignUpId(), hiker, requestedAt)','hikeEvent.register(hiker, requestedAt, factory)')
    rep(p,'fun listHikerSignUps(hiker: EmailAddress): List<SignUp> =\n        repository.findByHiker(hiker)\n            .flatMap { it.signUpsOf(hiker) }','fun listHikerSignUps(hikerId: HikerId): List<SignUp> =\n        repository.findByHiker(hikerId)\n            .flatMap { it.signUpsOf(hikerId) }')
    rep(p,'        hiker: EmailAddress,\n        signUpId: SignUpId,','        hikerId: HikerId,\n        signUpId: SignUpId,')
    rep(p,'hikeEvent.cancelSignUp(hiker, signUpId, LocalDateTime.now(clock))','hikeEvent.cancelSignUp(hikerId, signUpId, LocalDateTime.now(clock))')
    p=TEST+'domain/hikeevents/StubHikeEventsFactory.kt'
    rep(p,'override fun nextSignUpId(): SignUpId = SignUpId(UUID.randomUUID().toString())','''override fun createSignUp(hikeId: HikeEventId, hiker: HikerRef, requestedAt: SignUpTime,
                              status: SignUpStatus): SignUp =
        SignUp(SignUpId(UUID.randomUUID().toString()), hikeId, hiker, requestedAt, status)''')
    # 2. Invitation issuance occurs outside the system, but stored invitations are a domain aggregate.
    out[MAIN+'domain/hikers/Invitation.kt']='''package seg3x02.carhms.domain.hikers

@JvmInline
value class InvitationId(val value: String) {
    init { require(value.isNotBlank()) }
}

@JvmInline
value class InvitationCode(val value: String) {
    init { require(value.isNotBlank()) { "An invitation code is mandatory" } }
    override fun toString(): String = "[redacted]"
}

/** A stored invitation, identified independently of its secret code. */
class Invitation(val id: InvitationId, val code: InvitationCode, val email: EmailAddress,
                 val used: Boolean = false) {
    fun isUsableFor(requestedEmail: EmailAddress): Boolean = !used && email == requestedEmail

    fun consume(): Invitation {
        check(!used) { "Invitation already used" }
        return Invitation(id, code, email, used = true)
    }
}

interface InvitationRepository {
    fun findByCode(code: InvitationCode): Invitation?
    fun save(invitation: Invitation)
}
'''
    p=MAIN+'domain/hikers/HikerFacade.kt'
    rep(p,'private val events: DomainEventEmitter) {','private val events: DomainEventEmitter,\n                  private val invitations: InvitationRepository) {')
    rep(p,'require(invitationCode.isNotBlank()) { "An invitation code is mandatory" }','''val invitation = invitations.findByCode(InvitationCode(invitationCode))
        require(invitation != null && invitation.isUsableFor(email)) { "Code d'invitation inutilisable" }''')
    rep(p,'''repository.save(hiker)
        emit(hiker.id, "HikerRegistered", null, hiker.membershipStatus.label)
        return hiker.id''','''// The two in-memory repositories are saved before publishing either event.
        // Production persistence will need a transaction spanning both writes.
        val consumed = invitation.consume()
        repository.save(hiker)
        invitations.save(consumed)
        emit(hiker.id, "HikerRegistered", null, hiker.membershipStatus.label)
        events.emit(DomainStateChange(consumed.id.value, "InvitationConsumed", LocalDateTime.now(clock),
            previousState = "available", newState = "used"))
        return hiker.id''')
    # No-op calls should not create unreported audit records.
    rep(p,'val change = hiker.changeMembershipStatus(membershipStatus, updatedBy, LocalDateTime.now(clock))','if (hiker.membershipStatus == membershipStatus) return hiker\n        val change = hiker.changeMembershipStatus(membershipStatus, updatedBy, LocalDateTime.now(clock))')
    rep(p,'val before = hiker.certification\n        hiker.registerCertification','val before = hiker.certification\n        if (before == certification) {\n            require(certification.isValidOn(LocalDateTime.now(clock).toLocalDate())) { "Invalid certification" }\n            return hiker\n        }\n        hiker.registerCertification')
    p=MAIN+'application/services/ContractServices.kt'
    rep(p,'''interface InvitationService {
    fun isUsable(code: String, email: String): Boolean
    fun markUsed(code: String)
}

''','')
    p=MAIN+'application/usecases/implementation/ContractUseCases.kt'
    rep(p,'    private val invitations: InvitationService,\n','')
    rep(p,'hikes.listHikesMatchingSkillLevel(EventEmail(query.hikerEmail),\n            EventDifficulty.valueOf(member.skillLevel.name))','hikes.listHikesMatchingSkillLevel(EventDifficulty.valueOf(member.skillLevel.name))')
    rep(p,'OrganizerRef(EventEmail(query.organizerEmail), organizer.name.fullName)','OrganizerRef(organizer.id, EventEmail(query.organizerEmail), organizer.name.fullName)')
    rep(p,'''        require(invitations.isUsable(query.invitationCode, query.email)) {
            "Code d'invitation inutilisable"
        }
''','')
    rep(p,'        invitations.markUsed(query.invitationCode)\n','')
    rep(p,'HikerRef(EventEmail(query.hikerEmail), member.name.fullName)','HikerRef(member.id, EventEmail(query.hikerEmail), member.name.fullName)')
    rep(p,'updated.signUpsOf(EventEmail(query.hikerEmail))','updated.signUpsOf(member.id)')
    rep(p,'hikes.listHikerSignUps(EventEmail(query.hikerEmail))','hikes.listHikerSignUps(hiker(query.hikerEmail).id)')
    rep(p,'hikes.cancelSignUp(EventEmail(query.hikerEmail), id)','hikes.cancelSignUp(hiker(query.hikerEmail).id, id)')
    rep(p,'updated.signUpsOf(first.hiker.email)','updated.signUpsOf(first.hiker.hikerId)')
    rep(p,'query.cancelledBy == hike.organizer.email.value','hikers.findByEmail(HikerEmail(query.cancelledBy))?.id == hike.organizer.hikerId')
    # 3. Preserve and strengthen existing Cucumber assertions; seed real IDs and domain invitations.
    p=TEST+'CarhmsStepDefinitions.kt'
    rep(p,'import seg3x02.carhms.domain.hikers.HikerRepository','''import seg3x02.carhms.domain.hikers.HikerRepository
import seg3x02.carhms.domain.hikers.Invitation
import seg3x02.carhms.domain.hikers.InvitationCode
import seg3x02.carhms.domain.hikers.InvitationId
import seg3x02.carhms.domain.hikers.InvitationRepository''')
    rep(p,'override fun findByHiker(hiker: EventEmail): List<HikeEvent> =\n        events.values.filter { it.signUpsOf(hiker).isNotEmpty() }','override fun findByHiker(hikerId: HikerId): List<HikeEvent> =\n        events.values.filter { it.signUpsOf(hikerId).isNotEmpty() }')
    a=out[p].index('class InvitationLedger : InvitationService {');b=out[p].index('\nclass RecordingNotifier',a)
    out[p]=out[p][:a]+'''class InvitationLedger : InvitationRepository {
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
''' +out[p][b:]
    rep(p,'hikerFacade = HikerFacade(StubHikerFactory(), hikerRepository, clock, eventEmitter)','invitations = InvitationLedger()\n        hikerFacade = HikerFacade(StubHikerFactory(), hikerRepository, clock, eventEmitter, invitations)')
    rep(p,'trailService = TrailApplicationService(trailApi)\n        invitations = InvitationLedger()','trailService = TrailApplicationService(trailApi)')
    rep(p,'trailService, invitations, AdministratorService','trailService, AdministratorService')
    rep(p,'assertTrue(invitations.isUsed(invitationCode))','assertTrue(invitations.isUsed(invitationCode))\n        assertChange("InvitationConsumed", invitations.idOf(invitationCode), newState = "used")')
    rep(p,'assertTrue(currentHike().signUpsOf(EventEmail(actorEmail)).isEmpty())','assertTrue(currentHike().signUpsOf(requireNotNull(hikerRepository.findByEmail(HikerEmail(actorEmail))).id).isEmpty())')
    rep(p,'hikeEventsFacade.cancelSignUp(EventEmail(actorEmail), cancelled)','hikeEventsFacade.cancelSignUp(requireNotNull(hikerRepository.findByEmail(HikerEmail(actorEmail))).id, cancelled)')
    rep(p,'organizer = OrganizerRef(EventEmail(ORGANIZER_EMAIL), "Organisateur du club"),','organizer = OrganizerRef(registerHikerIfAbsent(ORGANIZER_EMAIL, HikerDifficulty.VERY_DIFFICULT), EventEmail(ORGANIZER_EMAIL), "Organisateur du club"),')
    rep(p,'HikerRef(EventEmail(email), hikerRepository.findById(hikerId)!!.name.fullName)','HikerRef(hikerId, EventEmail(email), hikerRepository.findById(hikerId)!!.name.fullName)')
    rep(p,'private fun registerHiker(email: String, skillLevel: HikerDifficulty): HikerId {\n        val dateOfBirth','private fun registerHiker(email: String, skillLevel: HikerDifficulty): HikerId {\n        invitations.issue("INV-$email", email)\n        val dateOfBirth')
    rep(p,'.signUpsOf(EventEmail(email))','.signUpsOf(requireNotNull(hikerRepository.findByEmail(HikerEmail(email))).id)')
    # Additional executable regression tests for the grading-sensitive behavior.
    out[TEST+'RubricHardeningTests.kt'] = """package seg3x02.carhms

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
"""
    # 4. UML: classify Invitation independently, use explicit typed identity, and correct enum multiplicities.
    p='diagramme/HikeEventClassDiagramme.puml'
    rep(p,'signUpsOf(hiker: EmailAddress)','signUpsOf(hikerId: HikerId)')
    rep(p,'register(signUpId: SignUpId, hiker: HikerRef, requestedAt: SignUpTime)','register(hiker: HikerRef, requestedAt: SignUpTime, factory: HikeEventsFactory)')
    rep(p,'cancelSignUp(hiker: EmailAddress,','cancelSignUp(hikerId: HikerId,',2)
    rep(p,'class HikerRef <<value object>> {\n','class HikerRef <<value object>> {\n  + hikerId: HikerId\n')
    rep(p,'class OrganizerRef <<value object>> {\n','class OrganizerRef <<value object>> {\n  + hikerId: HikerId\n')
    rep(p,'class TrailSnapshot <<value object>> {','class HikerId <<value object>> {\n  + value: String\n}\nclass TrailSnapshot <<value object>> {')
    rep(p,'nextSignUpId(): SignUpId','createSignUp(hikeId: HikeEventId, hiker: HikerRef, requestedAt: SignUpTime, status: SignUpStatus): SignUp')
    rep(p,'findByHiker(hiker: EmailAddress)','findByHiker(hikerId: HikerId)')
    rep(p,'listHikesMatchingSkillLevel(hiker: EmailAddress, skillLevel: Difficulty)','listHikesMatchingSkillLevel(skillLevel: Difficulty)')
    rep(p,'listHikerSignUps(hiker: EmailAddress)','listHikerSignUps(hikerId: HikerId)')
    rep(p,'HikeEventsFactory ..> HikeEvent : creates','HikeEventsFactory ..> HikeEvent : creates\nHikeEventsFactory ..> SignUp : creates\nHikeEvent ..> HikeEventsFactory : delegates creation\nHikerRef ..> HikerId : reference by id\nOrganizerRef ..> HikerId : reference by id')
    rep(p,'  Cross-aggregate reference: email and display name,\n  no direct Hiker entity association (existing code).','  HikerId identifies the other aggregate.\n  Email and display name are notification/display snapshots.')
    p='diagramme/HikerClasseDiagramme.puml'
    rep(p,'interface HikerFactory {','''package "Invitation aggregate" {
class Invitation <<aggregate root>> {
  + id: InvitationId
  + code: InvitationCode
  + email: EmailAddress
  + used: Boolean
  + isUsableFor(requestedEmail: EmailAddress): Boolean
  + consume(): Invitation
}
class InvitationId <<value object>> {
  + value: String
}
class InvitationCode <<value object>> {
  + value: String
}
}
interface InvitationRepository {
  + findByCode(code: InvitationCode): Invitation?
  + save(invitation: Invitation): Unit
}
interface HikerFactory {''')
    rep(p,'  - events: DomainEventEmitter\n','  - events: DomainEventEmitter\n  - invitations: InvitationRepository\n')
    rep(p,'HikerFacade "1" --> "1" HikerFactory','''Invitation "1" *-- "1" InvitationId
Invitation "1" *-- "1" InvitationCode
Invitation "0..*" o-- "1" EmailAddress
HikerFacade "1" --> "1" InvitationRepository
InvitationRepository ..> Invitation : stores and retrieves
HikerFacade "1" --> "1" HikerFactory''')
    rep(p,'  MembershipStatusChanged, LeaderCertificationRegistered.','  MembershipStatusChanged, LeaderCertificationRegistered,\n  InvitationConsumed (invitation identity, not secret code).')
    # Enum values and reusable immutable VOs are not exclusive single-owner entities.
    for p in ['diagramme/HikeEventClassDiagramme.puml','diagramme/HikerClasseDiagramme.puml','diagramme/TrailClasseDiagram.puml']:
        regex(p,r'^(\w+) "1" --> "(1|0\.\.1)" (HikeStatus|SignUpStatus|ActorKind|Difficulty|MembershipStatus|TrailType|TrailSurface|ParkingAvailability|HikingPermission)(.*)$',r'\1 "0..*" --> "\2" \3\4')
        # Keep composition of the aggregate root with its actual entity and history records.
        # Shared immutable values can be held by multiple owners; use shared aggregation for those values.
        lines=[]
        for line in out[p].splitlines():
            m=re.match(r'^(\w+) "1" \*-- "1" (EmailAddress|PhoneNumber|ActorRef|HikeEventCapacity|TrailheadLocation)(.*)$',line)
            if m: line=f'{m[1]} "0..*" o-- "1" {m[2]}{m[3]}'
            lines.append(line)
        out[p]='\n'.join(lines)+'\n'
    # 5. Update sequence diagrams to show the revised responsibilities.
    for p in ['diagramme/BrowseHikesLevel1.puml','diagramme/BrowsHikesLevel2.puml']:
        rep(p,'listHikesMatchingSkillLevel(email, skillLevel)','listHikesMatchingSkillLevel(skillLevel)')
    for p in ['diagramme/CancelHikeLevel1.puml','diagramme/CancelHikeLevel2.puml']:
        rep(p,'participant "AdministratorService" as Admin','participant "AdministratorService" as Admin\nparticipant "HikerFacade" as Hikers')
        if 'Level1' in p:
            rep(p,'Admin --> App: Boolean\n','Admin --> App: Boolean\nopt Non administrateur\n App -> Hikers: findByEmail(cancelledBy)\n Hikers --> App: Hiker ou null\n App -> App: comparer HikerId avec organizer.hikerId\nend\n')
        else:
            rep(p,' Admin --> App: Boolean\n',' Admin --> App: Boolean\n opt Non administrateur\n  App -> Hikers: findByEmail(cancelledBy)\n  Hikers --> App: Hiker ou null\n  App -> App: comparer HikerId avec organizer.hikerId\n end\n')
    for p in ['diagramme/CancelSignUpLevel1.puml','diagramme/CancelSignUpLevel2.puml']:
        rep(p,'participant "HikeEventsFacade" as Hikes','participant "HikerFacade" as Hikers\nparticipant "HikeEventsFacade" as Hikes')
        rep(p,' App -> Hikes: listHikerSignUps(email)',' App -> Hikers: findByEmail(email)\n Hikers --> App: Hiker (sinon erreur)\n App -> Hikes: listHikerSignUps(hikerId)')
        rep(p,'App -> Hikes: cancelSignUp(email, id)','App -> Hikers: findByEmail(email)\n  Hikers --> App: Hiker (sinon erreur)\n  App -> Hikes: cancelSignUp(hikerId, id)')
        if 'Level2' in p:
            rep(p,'findByHiker(email)','findByHiker(hikerId)')
            rep(p,'signUpsOf(email)','signUpsOf(hikerId)')
            rep(p,'cancelSignUp(email, id, now)','cancelSignUp(hikerId, id, now)')
            rep(p,'participant "SignUp" as Signup','participant "Inscription annulée: SignUp" as Signup\nparticipant "Premier en attente: SignUp" as Promoted')
            rep(p,'Event -> Signup: changeStatus(CONFIRMED) (premier)','Event -> Promoted: changeStatus(CONFIRMED)')
    p='diagramme/SignUpForHikeLevel2.puml'
    rep(p,' Hikes -> Factory: nextSignUpId()\n Factory --> Hikes: SignUpId\n Hikes -> Event: register(id, hikerRef, requestedAt)',' Hikes -> Event: register(hikerRef, requestedAt, factory)')
    rep(p,'Event -> Event: créer SignUp(CONFIRMED)','Event -> Factory: createSignUp(hikeId, hikerRef, time, CONFIRMED)\n   Factory --> Event: SignUp')
    rep(p,'Event -> Event: créer SignUp(WAITLISTED)','Event -> Factory: createSignUp(hikeId, hikerRef, time, WAITLISTED)\n   Factory --> Event: SignUp')
    rep(p,'  Event -> Event: syncStatusWithOccupancy()','  Event -> Event: valider et ajouter SignUp\n  Event -> Event: syncStatusWithOccupancy()')
    # Invitation now lives in domain, not an external application port.
    out['diagramme/RegisterHikerLevel1.puml']='''@startuml
title Enregistrer un randonneur — niveau 1
skinparam shadowing false
hide footbox
autonumber
actor "Visiteur membre" as User
participant "ContractUseCases" as App
participant "HikerFacade" as Hikers
User -> App: registerHiker(query)
alt Décharge acceptée et données valides
 App -> App: construire objets-valeurs et WaiverAcceptance
 App -> Hikers: registerHiker(code, email, informations, waiver)
 alt Invitation utilisable et courriel libre
  Hikers --> App: HikerId (adhésion ACTIVE, invitation consommée)
  App --> User: HikerId
 else Code inconnu, utilisé, autre courriel ou courriel déjà enregistré
  Hikers --> App: IllegalArgumentException
  App --> User: erreur
 end
else Décharge refusée, tuteur absent ou données invalides
 App --> User: erreur; code non consommé
end
@enduml
'''
    out['diagramme/RegisterHikerLevel2.puml']='''@startuml
title Enregistrer un randonneur — niveau 2
skinparam shadowing false
hide footbox
autonumber
actor "Visiteur membre" as User
participant "ContractUseCases" as App
participant "HikerFacade" as Hikers
database "InvitationRepository" as InvRepo
participant "Invitation" as Invite
database "HikerRepository" as Repo
participant "HikerFactory" as Factory
participant "DomainEventEmitter" as Events
User -> App: registerHiker(query)
App -> App: vérifier décharge et construire objets-valeurs
alt Décharge et données valides
 App -> Hikers: registerHiker(code, email, informations, waiver)
 Hikers -> InvRepo: findByCode(InvitationCode)
 InvRepo --> Hikers: Invitation ou null
 opt Invitation trouvée
  Hikers -> Invite: isUsableFor(email)
  Invite --> Hikers: Boolean
 end
 alt Invitation utilisable
  Hikers -> Repo: findByEmail(email)
  alt Email libre
   Repo --> Hikers: null
   Hikers -> Factory: createHiker(email, informations, waiver)
   Factory --> Hikers: Hiker (ACTIVE)
   Hikers -> Invite: consume()
   Invite --> Hikers: Invitation (used=true)
   Hikers -> Repo: save(hiker)
   Hikers -> InvRepo: save(invitation)
   Hikers -> Events: emit(HikerRegistered, hikerId, ACTIVE)
   Hikers -> Events: emit(InvitationConsumed, invitationId, available, used)
   Hikers --> App: HikerId
   App --> User: HikerId
  else Email déjà utilisé
   Repo --> Hikers: Hiker
   Hikers --> App: IllegalArgumentException
   App --> User: erreur
  end
 else Invitation inconnue, utilisée ou autre courriel
  Hikers --> App: IllegalArgumentException
  App --> User: erreur
 end
else Informations invalides ou tuteur requis
 App --> User: erreur
end
@enduml
'''
    # Ensure the same-status and same-certificate no-op is stated in the detailed sequence.
    p='diagramme/UpdateHikerLevel2.puml'
    rep(p,'''   Hikers -> Hiker: changeMembershipStatus(status, actor, now)
   Hiker --> Hikers: MembershipChange
   Hikers -> Repo: save(hiker)
   opt Ancien statut différent
    Hikers -> Events: emit(MembershipStatusChanged, id, from, to)
   end''','''   opt Ancien statut différent
    Hikers -> Hiker: changeMembershipStatus(status, actor, now)
    Hiker --> Hikers: MembershipChange
    Hikers -> Repo: save(hiker)
    Hikers -> Events: emit(MembershipStatusChanged, id, from, to)
   end''')
    rep(p,'''   Hikers -> Hiker: registerCertification(certification, actor, now)
   alt Certification valide à la date courante
    Hiker --> Hikers: LeaderCertification
    Hikers -> Repo: save(hiker)
    opt Certification différente
     Hikers -> Events: emit(LeaderCertificationRegistered, id)
    end
    Hikers --> App: Hiker
   else Certification invalide
    Hiker --> Hikers: IllegalArgumentException
    Hikers --> App: exception
   end''','''   alt Certification identique et valide
    Hikers --> App: Hiker (aucun changement)
   else Certification différente
    Hikers -> Hiker: registerCertification(certification, actor, now)
    alt Certification valide à la date courante
     Hiker --> Hikers: LeaderCertification
     Hikers -> Repo: save(hiker)
     Hikers -> Events: emit(LeaderCertificationRegistered, id)
     Hikers --> App: Hiker
    else Certification invalide
     Hiker --> Hikers: IllegalArgumentException
     Hikers --> App: exception
    end
   else Certification identique mais invalide
    Hikers --> App: exception
   end''')
    # 6. Update only technical text, preserving user-edited identities and declarations.
    p='docs/livrable-2.md'
    rep(p,'références de randonneur par courriel et nom affiché','références interagrégats par HikerId; courriel et nom affiché conservés comme instantanés de contact et d’affichage')
    rep(p,'| Agrégat Hiker | Racine Hiker, informations personnelles, décharge, adhésion et certification. |','| Agrégat Hiker | Racine Hiker, informations personnelles, décharge, adhésion et certification. |\n| Agrégat Invitation | Identité InvitationId distincte du code secret; courriel et état de consommation; InvitationRepository assure le stockage. L’émission initiale du code est hors périmètre. |')
    rep(p,'| Fabriques et dépôts | Interfaces de domaine et stubs en mémoire pour les contrats. |','| Fabriques et dépôts | Interfaces de domaine et stubs en mémoire; HikeEventsFactory crée HikeEvent et SignUp. La racine HikeEvent valide les invariants et détermine le statut avant de déléguer la création de SignUp. |')
    rep(p,'création et changements d’état effectifs des randonnées, inscriptions, profils, adhésions et certifications.','création et changements d’état effectifs des randonnées, inscriptions, profils, adhésions, certifications et invitations. Les commandes sans changement n’ajoutent pas d’enregistrement d’audit. Le code secret d’invitation n’est pas publié dans les événements.')
    rep(p,'Les références aux randonneurs dans l’agrégat HikeEvent sont représentées par le courriel et le nom affiché, sans association directe à une entité d’un autre agrégat.','Les références aux randonneurs et organisateurs dans HikeEvent utilisent HikerId, sans association directe à une entité d’un autre agrégat. Les instantanés de courriel et de nom servent aux notifications et à l’affichage.')
    rep(p,'La consommation d’invitation utilise un port externe, sans événement de domaine local dédié.','La consommation d’invitation est un changement du domaine Hikers et produit InvitationConsumed après les sauvegardes. Les dépôts de test sont en mémoire; une transaction de persistance et une stratégie de livraison fiable des événements et des notifications relèvent de l’intégration de production.')
    rep(p,'Les sources Kotlin n’ont pas changé lors de la révision UML.','Le code Kotlin et les diagrammes ont été alignés lors de la révision de conformité; les vérifications antérieures restent des preuves historiques de la version précédente.')
    # Do not present historical CI as newly validated. The driver adds actual results after tests and SVG export.
    rep(p,'- 75 tests exécutés, 0 échec, 0 ignoré, 19 fichiers de contrats Cucumber.','- Vérification historique : 75 tests exécutés, 0 échec, 0 ignoré, 19 fichiers de contrats Cucumber.\n- Résultats de la révision de conformité : en attente de l’exécution locale.')
    rep(p,'- 29 fichiers PlantUML validés, 29 SVG générés.','- Vérification historique : 29 fichiers PlantUML validés, 29 SVG générés.')
    # AI use is disclosed as actual, not as a claim of independent design.
    rep(p,'## 7. Références','La révision supplémentaire assistée par ChatGPT (GPT-6.2) porte sur les références par identifiant, la création des inscriptions par fabrique, la modélisation et la consommation des invitations, les événements correspondants et la cohérence des multiplicités et réalisations UML.\n\n## 7. Références')
    # Guard basic cross-file consistency before writing.
    assert 'InvitationService' not in '\n'.join(out[k] for k in out if k.endswith('.kt'))
    assert 'nextSignUpId' not in '\n'.join(out.values())
    for name,s in out.items():
        if name.endswith('.puml'):
            assert s.count('@startuml')==s.count('@enduml')==1, name
            if 'Level' in name:
                depth=0
                for line in s.splitlines():
                    word=line.strip().split(' ',1)[0]
                    if word in ('alt','opt','loop','group','par','break','critical'): depth+=1
                    elif line.strip()=='end': depth-=1
                    if depth<0: raise RuntimeError(f'Unbalanced sequence: {name}')
                if depth: raise RuntimeError(f'Unbalanced sequence: {name}')
    return out

def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--plantuml-jar',type=Path)
    parser.add_argument('--check-only',action='store_true',help='Check source anchors without editing or running tests')
    args=parser.parse_args()
    root=Path(run(['git','rev-parse','--show-toplevel'],capture=True).decode().strip())
    def git(*a): return run(['git',*a],root,capture=True).decode().strip()
    if git('status','--porcelain'): raise RuntimeError('Working tree is not clean. Save your work first; no files modified.')
    src={}
    for path,h in HASHES.items():
        actual=git('rev-parse',f'HEAD:{path}')
        if actual!=h: raise RuntimeError(f'{path}: different source revision ({actual}). No changes applied.')
        src[path]=run(['git','show',f'HEAD:{path}'],root,capture=True).decode('utf-8')
        assert blob_hash(src[path])==h,path
    out=transformations(src)
    changed={p:s for p,s in out.items() if src.get(p)!=s}
    print(f'Preflight passed: {len(changed)} guarded source changes.')
    if args.check_only: return
    if any((root/p).exists() for p in changed if p not in src): raise RuntimeError('A new file already exists; no changes applied.')
    jar=args.plantuml_jar
    if jar is None:
        ext=Path.home()/'.vscode'/'extensions'
        jars=sorted(ext.glob('jebbs.plantuml-*/**/plantuml.jar'),reverse=True)
        if not jars: raise RuntimeError('PlantUML jar not found. Supply --plantuml-jar with the installed jar path. No changes applied.')
        jar=jars[0]
    jar=jar.resolve()
    if not jar.is_file(): raise RuntimeError(f'Jar not found: {jar}. No changes applied.')
    run(['java','-version'],root)
    run(['dot','-V'],root)
    run(['git','switch','-c',BRANCH],root)
    for p,s in changed.items():
        f=root/p;f.parent.mkdir(parents=True,exist_ok=True);f.write_text(s,encoding='utf-8',newline='\n')
    print('Local changes written. Running the actual Gradle tests; no remote changes.')
    gradle=root/'carhms'/('gradlew.bat' if os.name=='nt' else 'gradlew')
    cmd=['cmd','/c','gradlew.bat','clean','test','--no-daemon'] if os.name=='nt' else ['bash',str(gradle),'clean','test','--no-daemon']
    run(cmd,root/'carhms')
    totals={k:0 for k in ('tests','failures','errors','skipped')}
    reports=list((root/'carhms/build/test-results/test').glob('TEST-*.xml'))
    if not reports: raise RuntimeError('No Gradle JUnit XML results found.')
    for f in reports:
        suite=ET.parse(f).getroot()
        for k in totals: totals[k]+=int(suite.get(k,'0'))
    if totals['tests']<77 or any(totals[k] for k in ('failures','errors','skipped')): raise RuntimeError(f'Test validation failed: {totals}')
    print('Verified Gradle results:',totals)
    diagrams=sorted((root/'diagramme').glob('*.puml'))
    if len(diagrams)!=29: raise RuntimeError(f'Expected 29 diagrams; found {len(diagrams)}')
    with tempfile.TemporaryDirectory(prefix='walky-svg-') as tmp:
        run(['java','-DPLANTUML_LIMIT_SIZE=16384','-jar',jar,'-charset','UTF-8','-failfast2','-tsvg','-o',tmp,*diagrams],root)
        exports={x.stem:x for x in Path(tmp).glob('*.svg')}
        if set(exports)!={x.stem for x in diagrams}: raise RuntimeError('SVG names do not match sources')
        for x in exports.values():
            if not ET.parse(x).getroot().tag.endswith('svg') or x.stat().st_size<1000: raise RuntimeError(f'Invalid SVG {x.name}')
        for x in exports.values(): (root/'docs/diagrams'/x.name).write_bytes(x.read_bytes())
    report=root/'docs/livrable-2.md';s=report.read_text(encoding='utf-8')
    s=s.replace('Résultats de la révision de conformité : en attente de l’exécution locale.',f'Résultats de la révision de conformité : {totals["tests"]} tests exécutés, 0 échec, 0 erreur, 0 ignoré (exécution locale avec `gradlew clean test`).')
    s=s.replace('Vérification historique : 29 fichiers PlantUML validés, 29 SVG générés.','Révision de conformité : 29 fichiers PlantUML rendus, 29 SVG valides générés à partir des sources révisées.')
    report.write_text(s,encoding='utf-8',newline='\n')
    print('SUCCESS: tests passed and 29 SVG files rendered. Changes are local and uncommitted.')
    run(['git','status','--short'],root)
    print('Review git diff before committing; do not submit the older commit link after these changes.')

if __name__=='__main__':
    try: main()
    except (RuntimeError,subprocess.CalledProcessError,AssertionError) as e:
        print(f'ERROR: {e}',file=sys.stderr)
        print('No remote commit was made. If changes were written, they remain on the local branch for review.',file=sys.stderr)
        sys.exit(1)
