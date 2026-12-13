package seg3x02.carhms.infrastructure.jobs

import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Configuration
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.scheduling.annotation.EnableScheduling
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Service
import org.springframework.web.bind.annotation.*
import org.springframework.security.access.AccessDeniedException
import seg3x02.carhms.application.dtos.queries.CloseHikeQuery
import seg3x02.carhms.application.dtos.queries.SendHikeReminderQuery
import seg3x02.carhms.application.usecases.implementation.ContractUseCases
import seg3x02.carhms.domain.hikeevents.*
import seg3x02.carhms.infrastructure.external.*
import seg3x02.carhms.infrastructure.persistence.CommandTransaction
import java.time.Clock
import java.time.LocalDate

@Configuration
@EnableScheduling
class JobConfiguration

@Service
class HikeJobs(private val hikes:HikeEventsFacade,private val commands:ContractUseCases,private val tx:CommandTransaction,
    private val jdbc:JdbcTemplate,private val mail:SmtpOutbox,private val clock:Clock,
    @Value("\${walky.jobs.enabled:true}") private val enabled:Boolean) {
    @Scheduled(fixedDelay=60000,initialDelay=10000)
    fun tick() { if(enabled) { run(); mail.deliver() } }
    fun run(): Map<String,Int> = tx.write {
        val today=LocalDate.now(clock)
        var closed=0; var reminders=0
        hikes.listAllHikes().forEach { h ->
            if(h.status.canBeClosed && h.signUpWindow.isReached(today)) {
                commands.closeHike(CloseHikeQuery(h.id.value)); closed++
            }
            if(h.status!=HikeStatus.CANCELLED && h.schedule.date==today.plusDays(1)) {
                val exists=jdbc.queryForObject("SELECT COUNT(*) FROM reminder_sent WHERE hike_id=? AND reminder_date=?",
                    Int::class.java,h.id.value,today.toString()) ?: 0
                if(exists==0) {
                    commands.sendHikeReminder(SendHikeReminderQuery(h.id.value))
                    jdbc.update("INSERT INTO reminder_sent VALUES (?,?)",h.id.value,today.toString()); reminders++
                }
            }
        }
        mapOf("closed" to closed,"reminders" to reminders)
    }
    fun deliver()=mail.deliver()
}
@RestController
@RequestMapping("/api/admin/jobs")
class JobController(private val jobs:HikeJobs,private val weather:OpenMeteoAdapter,
    @Value("\${walky.demo.enabled:false}") private val demo:Boolean) {
    @PostMapping("/run") fun run()=jobs.run()+mapOf("emailsDelivered" to jobs.deliver())
    @PostMapping("/weather-failure") fun failure(@RequestBody input:WeatherFailureInput):Map<String,Boolean> {
        if(!demo) throw AccessDeniedException("Demonstration disabled")
        weather.simulateFailure=input.enabled
        return mapOf("enabled" to input.enabled)
    }
}
data class WeatherFailureInput(val enabled:Boolean)
