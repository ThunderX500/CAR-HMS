package seg3x02.carhms.domain.hikers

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
