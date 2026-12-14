package seg3x02.carhms

import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.http.MediaType
import org.springframework.mock.web.MockHttpSession
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.*
import org.springframework.test.web.servlet.setup.DefaultMockMvcBuilder
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.context.WebApplicationContext
import seg3x02.carhms.infrastructure.security.*
import seg3x02.carhms.domain.hikers.InvitationCode
import seg3x02.carhms.domain.hikers.InvitationRepository
import java.time.Clock
import java.time.LocalDate
import java.util.UUID
import kotlin.test.*

@SpringBootTest(properties=[
    "spring.datasource.url=jdbc:h2:mem:walky-security-tests;DB_CLOSE_DELAY=-1",
    "walky.admin.email=admin@example.test",
    "walky.admin.password=TestAdminPassword2026"
])
class InfrastructureSecurityTests {
    @Autowired lateinit var context: WebApplicationContext
    @Autowired lateinit var identity: IdentityApplicationService
    @Autowired lateinit var accounts: JdbcAccountRepository
    @Autowired lateinit var encoder: PasswordEncoder
    @Autowired lateinit var invitations: InvitationRepository
    @Autowired lateinit var clock: Clock
    @Autowired lateinit var roles: AccountRoles
    private lateinit var mvc: MockMvc
    private val admin = "admin@example.test"
    private val password = "TestHikerPassword2026"

    @BeforeEach fun setup() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply<DefaultMockMvcBuilder>(springSecurity()).build()
    }

    private fun login(email: String, secret: String): MockHttpSession =
        mvc.perform(post("/api/auth/login").with(csrf()).param("email",email).param("password",secret))
            .andExpect(status().isNoContent).andReturn().request.getSession(false) as MockHttpSession

    private fun body(email: String, code: String, password: String) = """
        {"invitationCode":"$code","email":"$email","password":"$password","firstName":"Test","lastName":"Hiker",
        "phoneNumber":"6135550101","homeAddress":"Ottawa","dateOfBirth":"2000-01-01",
        "emergencyContactName":"Contact","emergencyContactPhone":"6135550102","skillLevel":"facile","waiverAccepted":true}
    """.trimIndent()

    @Test fun anonymousAccessAndCsrf() {
        mvc.perform(get("/api/hikes/open")).andExpect(status().isOk)
        mvc.perform(get("/api/auth/csrf")).andExpect(status().isOk).andExpect(jsonPath("$.token").isNotEmpty)
        mvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized)
        mvc.perform(get("/api/weather").param("name","Fixture").param("date","2026-12-12")).andExpect(status().isUnauthorized)
        mvc.perform(get("/api/trails").param("name","Fixture")).andExpect(status().isUnauthorized)
        mvc.perform(get("/api/hikers/user@example.test")).andExpect(status().isUnauthorized)
        mvc.perform(post("/api/auth/login").param("email",admin).param("password","bad")).andExpect(status().isForbidden)
        mvc.perform(post("/api/auth/login").with(csrf()).param("email",admin).param("password","bad")).andExpect(status().isUnauthorized)
    }

    @Test fun registrationLoginOwnershipRolesAndLogout() {
        val email = "hiker-" + UUID.randomUUID() + "@example.test"
        val code = identity.issueInvitation(admin,email)
        mvc.perform(post("/api/auth/register").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body(email,code,password)))
            .andExpect(status().isCreated).andExpect(jsonPath("$.hikerId").isNotEmpty)
        assertTrue(requireNotNull(invitations.findByCode(InvitationCode(code))).used)
        val account = requireNotNull(accounts.find(email))
        assertNotEquals(password,account.passwordHash)
        assertTrue(encoder.matches(password,account.passwordHash))
        mvc.perform(post("/api/auth/register").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body(email,code,password)))
            .andExpect(status().isBadRequest)
        val session = login(email,password)
        mvc.perform(get("/api/auth/me").session(session)).andExpect(status().isOk).andExpect(jsonPath("$.email").value(email))
        mvc.perform(get("/api/hikers/{email}",email).session(session)).andExpect(status().isOk)
        mvc.perform(get("/api/hikers/other@example.test").session(session)).andExpect(status().isForbidden)
        mvc.perform(post("/api/admin/invitations").session(session).with(csrf()).contentType(MediaType.APPLICATION_JSON)
            .content("""{"email":"unauthorized@example.test"}""")).andExpect(status().isForbidden)
        val adminSession = login(admin,"TestAdminPassword2026")
        mvc.perform(get("/api/hikers/{email}",email).session(adminSession)).andExpect(status().isOk)
        val date = LocalDate.now(clock)
        identity.certification(admin,email,CertificationInput("cert-1",date.minusDays(1),date.plusYears(1),"facile"))
        assertTrue("ORGANIZER" in identity.currentRoles(email))
        identity.membership(admin,email,"suspendue")
        assertFalse("ORGANIZER" in identity.currentRoles(email))
        assertFailsWith<org.springframework.security.access.AccessDeniedException> { roles.requireOrganizer(email) }
        mvc.perform(post("/api/auth/logout").session(session).with(csrf())).andExpect(status().isNoContent)
        assertTrue(session.isInvalid)
        mvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized)
    }

    @Test fun invalidInvitationDoesNotCreateAccount() {
        val email = "rejected-" + UUID.randomUUID() + "@example.test"
        mvc.perform(post("/api/auth/register").with(csrf()).contentType(MediaType.APPLICATION_JSON)
            .content(body(email,"invalid-invitation",password))).andExpect(status().isBadRequest)
        assertNull(accounts.find(email))
    }
}
