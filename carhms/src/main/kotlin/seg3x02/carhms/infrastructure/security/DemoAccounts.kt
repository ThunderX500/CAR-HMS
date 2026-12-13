package seg3x02.carhms.infrastructure.security

import org.springframework.boot.ApplicationRunner
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import seg3x02.carhms.application.dtos.queries.RegisterHikerQuery
import seg3x02.carhms.domain.hikers.*
import seg3x02.carhms.infrastructure.persistence.CommandTransaction
import java.time.Clock
import java.time.LocalDate

@Configuration
@ConditionalOnProperty(name=["walky.demo.enabled"],havingValue="true")
class DemoAccounts {
    @Bean
    @org.springframework.core.annotation.Order(10)
    fun demoSetup(identity:IdentityApplicationService,accounts:JdbcAccountRepository,
        invitations:InvitationRepository,tx:CommandTransaction,clock:Clock,
        @org.springframework.beans.factory.annotation.Value("\${walky.admin.email:}") admin:String):ApplicationRunner=ApplicationRunner {
        if (admin.isNotBlank() && accounts.find(admin)?.role=="ADMIN") {
            val day=LocalDate.now(clock)
            for (role in listOf("organizer","hiker","hiker2")) {
                val email="$role@example.test"
                if(accounts.find(email)==null) {
                    val code=identity.issueInvitation(admin,email)
                    identity.register(RegisterHikerQuery(code,email,"WalkyDemo2026!",role.replaceFirstChar{it.uppercase()},"Demo",
                        "6135550101","Ottawa, ON",day.minusYears(30),"Demo contact","6135550102","difficile",true))
                    if(role=="organizer") identity.certification(admin,email,CertificationInput("DEMO-01",day.minusDays(1),day.plusYears(1),"tres difficile"))
                }
            }
            tx.write {
                val code=InvitationCode("WALKY-DEMO-INVITE")
                if(invitations.findByCode(code)==null) invitations.save(Invitation(InvitationId("demo-invite"),code,EmailAddress("newmember@example.test")))
            }
        }
    }
}
