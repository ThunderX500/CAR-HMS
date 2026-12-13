package seg3x02.carhms.infrastructure.security

import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.ApplicationRunner
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.core.RowMapper
import org.springframework.security.access.AccessDeniedException
import org.springframework.security.authentication.dao.DaoAuthenticationProvider
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity
import org.springframework.security.core.userdetails.User
import org.springframework.security.core.userdetails.UserDetailsService
import org.springframework.security.core.userdetails.UsernameNotFoundException
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.security.web.SecurityFilterChain
import org.springframework.stereotype.Repository
import org.springframework.stereotype.Service
import seg3x02.carhms.application.services.AdministratorService
import seg3x02.carhms.application.usecases.implementation.*
import seg3x02.carhms.domain.hikers.*
import seg3x02.carhms.domain.hikeevents.HikeEventsFacade
import seg3x02.carhms.infrastructure.persistence.CommandTransaction
import java.time.Clock
import java.time.LocalDate
import java.util.Locale

internal fun normalizedEmail(raw: String): String = raw.trim().lowercase(Locale.ROOT)
internal fun validPassword(password: String) {
    require(password.length >= 12 && password.toByteArray(Charsets.UTF_8).size <= 72) {
        "Password must contain at least 12 characters and at most 72 UTF-8 bytes"
    }
}

data class StoredAccount(val email: String, val passwordHash: String, val role: String)
@Repository
class JdbcAccountRepository(private val jdbc: JdbcTemplate) {
    fun find(email: String): StoredAccount? = jdbc.query("SELECT email,password_hash,account_role FROM accounts WHERE email=?",
        RowMapper { rs, _ -> StoredAccount(rs.getString(1), rs.getString(2), rs.getString(3)) },
        normalizedEmail(email)).singleOrNull()
    fun insert(email: String, hash: String, role: String) {
        require(role == "ADMIN" || role == "HIKER")
        jdbc.update("INSERT INTO accounts(email,password_hash,account_role) VALUES (?,?,?)", normalizedEmail(email), hash, role)
    }
}

@Service
class AccountRoles(private val accounts: JdbcAccountRepository, private val hikers: HikerFacade, private val clock: Clock) : AdministratorService {
    override fun isAdmin(email: String): Boolean = accounts.find(email)?.role == "ADMIN"
    fun roles(email: String): Set<String> {
        val account = accounts.find(email) ?: return emptySet()
        if (account.role == "ADMIN") return setOf("ADMIN")
        val hiker = hikers.findByEmail(EmailAddress(account.email)) ?: return emptySet()
        return buildSet {
            add("HIKER")
            if (hiker.canSignUpForHikes && hiker.certification?.isValidOn(LocalDate.now(clock)) == true) add("ORGANIZER")
        }
    }
    fun requireAdmin(email: String) { if (!isAdmin(email)) throw AccessDeniedException("Forbidden") }
    fun requireHiker(email: String) { if ("HIKER" !in roles(email)) throw AccessDeniedException("Forbidden") }
    fun requireOrganizer(email: String) { if ("ORGANIZER" !in roles(email)) throw AccessDeniedException("Forbidden") }
    fun requireProfile(actor: String, target: String) {
        if (!isAdmin(actor) && (normalizedEmail(actor) != normalizedEmail(target) || "HIKER" !in roles(actor)))
            throw AccessDeniedException("Forbidden")
    }
}

@Configuration
@EnableWebSecurity
class AccountSecurity {
    @Bean fun passwordEncoder(): PasswordEncoder = BCryptPasswordEncoder(12)
    @Bean fun userDetailsService(accounts: JdbcAccountRepository, roles: AccountRoles,
        tx: CommandTransaction): UserDetailsService = UserDetailsService { name ->
        tx.read {
            val account = accounts.find(name) ?: throw UsernameNotFoundException("Unknown account")
            val authorities = roles.roles(account.email)
            if (authorities.isEmpty()) throw UsernameNotFoundException("Unknown account")
            User.withUsername(account.email).password(account.passwordHash).roles(*authorities.toTypedArray()).build()
        }
    }
    @Bean fun authenticationProvider(users: UserDetailsService, encoder: PasswordEncoder): DaoAuthenticationProvider =
        DaoAuthenticationProvider(users).also { it.setPasswordEncoder(encoder) }

    @Bean fun securityFilterChain(http: HttpSecurity, provider: DaoAuthenticationProvider): SecurityFilterChain {
        http.authenticationProvider(provider)
        http.authorizeHttpRequests { rules ->
            rules.requestMatchers("/api/auth/csrf", "/api/auth/login", "/api/auth/register", "/api/hikes/open", "/api/hikes/open/**").permitAll()
            rules.requestMatchers("/api/admin/**").hasRole("ADMIN")
            rules.requestMatchers("/api/auth/me", "/api/auth/logout", "/api/hikers/**", "/api/hikes/**", "/api/trails/**", "/api/weather", "/api/signups/**").authenticated()
            // Fail closed: later web adapters must explicitly declare permissions.
            rules.anyRequest().denyAll()
        }
        // Keep Spring Security's default session-based CSRF protection enabled.
        http.formLogin { login ->
            login.loginProcessingUrl("/api/auth/login").usernameParameter("email")
                .successHandler { _, response, _ -> response.status = 204 }
                .failureHandler { _, response, _ -> response.status = 401 }
        }
        http.logout { logout ->
            logout.logoutUrl("/api/auth/logout").invalidateHttpSession(true).clearAuthentication(true)
                .deleteCookies("JSESSIONID").logoutSuccessHandler { _, response, _ -> response.status = 204 }
        }
        http.requestCache { it.disable() }
        http.exceptionHandling { errors ->
            errors.authenticationEntryPoint { _, response, _ -> response.status = 401 }
            errors.accessDeniedHandler { _, response, _ -> response.status = 403 }
        }
        return http.build()
    }

    @Bean fun profileCommands(hikers: HikerFacade, roles: AccountRoles): ProfileCommands = ProfileCommands(hikers, roles)
    @Bean fun openHikeQueries(hikes: HikeEventsFacade): OpenHikeQueries = OpenHikeQueries(hikes)
    @Bean
    @org.springframework.core.annotation.Order(0)
    fun adminBootstrap(accounts: JdbcAccountRepository, encoder: PasswordEncoder, tx: CommandTransaction,
        @Value("\${walky.admin.email:}") email: String,
        @Value("\${walky.admin.password:}") password: String): ApplicationRunner = ApplicationRunner {
        if (email.isNotBlank() || password.isNotBlank()) {
            val key = normalizedEmail(email)
            EmailAddress(key)
            validPassword(password)
            tx.write {
                val existing = accounts.find(key)
                if (existing == null) accounts.insert(key, requireNotNull(encoder.encode(password)), "ADMIN")
                else check(existing.role == "ADMIN") { "Bootstrap account already exists with another role" }
            }
        }
    }
}
