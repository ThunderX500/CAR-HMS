package seg3x02.carhms.infrastructure.security

import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Service
import seg3x02.carhms.application.dtos.queries.*
import seg3x02.carhms.application.usecases.implementation.*
import seg3x02.carhms.domain.hikers.*
import seg3x02.carhms.infrastructure.persistence.CommandTransaction
import java.time.LocalDate
import java.util.UUID

/** Credential creation, invitation consumption, hiker profile and event writes share a transaction. */
@Service
class IdentityApplicationService(
    private val accounts: JdbcAccountRepository, private val encoder: PasswordEncoder,
    private val invitations: InvitationRepository, private val registration: RegistrationCommand,
    private val profiles: ProfileCommands, private val roles: AccountRoles, private val tx: CommandTransaction
) {
    fun register(input: RegisterHikerQuery): String {
        val email = normalizedEmail(input.email)
        EmailAddress(email)
        validPassword(input.password)
        val hash = requireNotNull(encoder.encode(input.password))
        return tx.write {
            require(accounts.find(email) == null) { "Account unavailable" }
            val id = registration.registerHiker(input.copy(email = email))
            accounts.insert(email, hash, "HIKER")
            id.value
        }
    }

    fun issueInvitation(actor: String, rawEmail: String): String = tx.write {
        roles.requireAdmin(actor)
        val email = normalizedEmail(rawEmail)
        EmailAddress(email)
        require(accounts.find(email) == null) { "Account unavailable" }
        val code = UUID.randomUUID().toString() + UUID.randomUUID().toString()
        invitations.save(Invitation(InvitationId(UUID.randomUUID().toString()), InvitationCode(code), EmailAddress(email)))
        code
    }

    fun currentRoles(actor: String): Set<String> = tx.read { roles.roles(actor) }
    fun profile(actor: String, target: String): ProfileView = tx.read {
        val key = normalizedEmail(target)
        roles.requireProfile(actor, key)
        view(profiles.viewHikerDetails(HikerDetailsQuery(hikerEmail = key, requestedBy = actor)))
    }
    fun updateProfile(actor: String, target: String, input: ProfileInput): ProfileView = tx.write {
        val key = normalizedEmail(target)
        roles.requireProfile(actor, key)
        view(profiles.updateHikerInfo(UpdateHikerInfoQuery(hikerEmail = key, firstName = input.firstName,
            lastName = input.lastName, phoneNumber = input.phoneNumber, homeAddress = input.homeAddress,
            emergencyContactName = input.emergencyContactName, emergencyContactPhone = input.emergencyContactPhone,
            skillLevel = input.skillLevel, requestedBy = actor)))
    }
    fun membership(actor: String, target: String, status: String): ProfileView = tx.write {
        roles.requireAdmin(actor)
        view(profiles.updateMembershipStatus(UpdateMembershipStatusQuery(normalizedEmail(target), status, actor)))
    }
    fun certification(actor: String, target: String, input: CertificationInput): ProfileView = tx.write {
        roles.requireAdmin(actor)
        view(profiles.registerLeaderCertification(RegisterLeaderCertificationQuery(normalizedEmail(target),
            input.certificateNumber, input.issueDate, input.expiryDate, input.organizerLevel, actor)))
    }
    private fun view(h: Hiker) = ProfileView(h.id.value, h.email.value, h.name.firstName, h.name.lastName,
        h.phone.value, h.homeAddress.value, h.dateOfBirth.value.toString(), h.emergencyContact.name,
        h.emergencyContact.phone.value, h.skillLevel.label, h.membershipStatus.label,
        h.certification?.let { CertificationInput(it.number.value, it.validity.issuedOn, it.validity.expiresOn, it.organizerLevel.label) })
}
data class ProfileInput(val firstName: String? = null, val lastName: String? = null,
    val phoneNumber: String? = null, val homeAddress: String? = null, val emergencyContactName: String? = null,
    val emergencyContactPhone: String? = null, val skillLevel: String? = null)
data class CertificationInput(val certificateNumber: String, val issueDate: LocalDate, val expiryDate: LocalDate, val organizerLevel: String)
data class ProfileView(val id: String, val email: String, val firstName: String, val lastName: String,
    val phoneNumber: String, val homeAddress: String, val dateOfBirth: String, val emergencyContactName: String,
    val emergencyContactPhone: String, val skillLevel: String, val membershipStatus: String, val certification: CertificationInput?)
