package seg3x02.carhms.infrastructure.web

import org.springframework.http.HttpStatus
import org.springframework.format.annotation.DateTimeFormat
import org.springframework.security.access.AccessDeniedException
import org.springframework.security.web.csrf.CsrfToken
import org.springframework.web.bind.annotation.*
import org.springframework.dao.DataIntegrityViolationException
import seg3x02.carhms.application.dtos.queries.RegisterHikerQuery
import seg3x02.carhms.application.usecases.implementation.OpenHikeQueries
import seg3x02.carhms.infrastructure.persistence.CommandTransaction
import seg3x02.carhms.infrastructure.security.*
import java.security.Principal
import java.time.LocalDate
import jakarta.servlet.http.HttpServletRequest

@RestController
@RequestMapping("/api")
class IdentityController(private val identity: IdentityApplicationService,
    private val openHikes: OpenHikeQueries, private val tx: CommandTransaction) {

    @GetMapping("/auth/csrf")
    fun csrf(request: HttpServletRequest): Map<String, String> {
        val token = request.getAttribute(CsrfToken::class.java.name) as CsrfToken
        return mapOf("headerName" to token.headerName, "parameterName" to token.parameterName, "token" to token.token)
    }
    @GetMapping("/auth/me")
    fun me(actor: Principal) = mapOf("email" to actor.name, "roles" to identity.currentRoles(actor.name))

    @PostMapping("/auth/register")
    @ResponseStatus(HttpStatus.CREATED)
    fun register(@RequestBody input: RegisterHikerQuery) = mapOf("hikerId" to identity.register(input))

    @PostMapping("/admin/invitations")
    @ResponseStatus(HttpStatus.CREATED)
    fun invite(actor: Principal, @RequestBody input: InviteInput) = mapOf("invitationCode" to identity.issueInvitation(actor.name, input.email))

    @GetMapping("/hikers/{email}")
    fun profile(actor: Principal, @PathVariable email: String) = identity.profile(actor.name, email)

    @PatchMapping("/hikers/{email}")
    fun update(actor: Principal, @PathVariable email: String, @RequestBody input: ProfileInput) = identity.updateProfile(actor.name, email, input)

    @PutMapping("/admin/hikers/{email}/membership")
    fun membership(actor: Principal, @PathVariable email: String, @RequestBody input: MembershipInput) =
        identity.membership(actor.name, email, input.status)

    @PutMapping("/admin/hikers/{email}/certification")
    fun certification(actor: Principal, @PathVariable email: String, @RequestBody input: CertificationInput) =
        identity.certification(actor.name, email, input)

    @GetMapping("/hikes/open")
    fun list(@RequestParam(required=false) trail: String?, @RequestParam(required=false) @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) date: LocalDate?,
        @RequestParam(required=false) difficulty: String?) = tx.read { openHikes.list(trail, date, difficulty) }

    @GetMapping("/hikes/open/{id}")
    fun details(@PathVariable id: String) = tx.read { openHikes.details(id) }
}
data class InviteInput(val email: String)
data class MembershipInput(val status: String)

@RestControllerAdvice
class ApiErrors {
    @ExceptionHandler(AccessDeniedException::class)
    @ResponseStatus(HttpStatus.FORBIDDEN)
    fun forbidden() = mapOf("error" to "Forbidden")
    @ExceptionHandler(IllegalArgumentException::class, IllegalStateException::class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    fun invalid() = mapOf("error" to "Invalid request or business rule")
    @ExceptionHandler(NoSuchElementException::class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    fun missing() = mapOf("error" to "Not found")
    @ExceptionHandler(DataIntegrityViolationException::class)
    @ResponseStatus(HttpStatus.CONFLICT)
    fun conflict() = mapOf("error" to "Conflicting data")
}
