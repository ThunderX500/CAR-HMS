package seg3x02.carhms.infrastructure.web

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.security.access.AccessDeniedException
import org.springframework.stereotype.Service
import seg3x02.carhms.application.dtos.queries.*
import seg3x02.carhms.application.services.TrailGeometryService
import seg3x02.carhms.application.usecases.implementation.*
import seg3x02.carhms.domain.hikeevents.*
import seg3x02.carhms.domain.hikers.HikerFacade
import seg3x02.carhms.domain.notifications.NotificationService
import seg3x02.carhms.domain.trails.*
import seg3x02.carhms.domain.weather.WeatherService
import seg3x02.carhms.infrastructure.persistence.CommandTransaction
import seg3x02.carhms.infrastructure.security.AccountRoles
import java.time.*

@Configuration
class CommandWiring {
    @Bean fun trailApplicationService(api:CcnTrailApi)=TrailApplicationService(api)
    @Bean fun trailForecastService(api:CcnTrailApi,weather:WeatherService)=seg3x02.carhms.domain.weather.TrailForecastService(api,weather)
    @Bean fun contractUseCases(hikers:HikerFacade,hikes:HikeEventsFacade,trails:TrailApplicationService,
        roles:AccountRoles,notifications:NotificationService,weather:WeatherService,clock:Clock)=
        ContractUseCases(hikers,hikes,trails,roles,notifications,weather,clock)
}

/** Authenticated application boundary. All actor identities are taken from the authenticated session. */
@Service
class HikeApplicationService(private val commands:ContractUseCases,private val hikes:HikeEventsFacade,
    private val trails:TrailApplicationService,private val publicView:OpenHikeQueries,
    private val roles:AccountRoles,private val tx:CommandTransaction,private val clock:Clock,private val geometry:TrailGeometryService) {
    fun catalogue() = trails.getAllTrails()
    fun trailByName(name:String)=trails.getTrailByName(name) ?: throw NoSuchElementException("Unknown trail")
    fun trailGeometry(name:String)=geometry.geometry(name)
    fun openGeometry(id:String)=tx.read { geometry.geometry(publicView.details(id).trail) }
    fun hikeGeometry(actor:String,id:String)=tx.read {
        val h=commands.viewHikeDetails(HikeDetailsQuery(id))
        if(!roles.isAdmin(actor) && h.organizer.email.value!=actor && !("HIKER" in roles.roles(actor) && h.status.acceptsSignUps)) throw AccessDeniedException("Forbidden")
        geometry.geometry(h.trail.name)
    }
    fun matching(actor:String)=tx.read { roles.requireHiker(actor); commands.listHikesMatchingSkillLevel(MatchingHikesQuery(actor)).map(publicView::publicView) }
    fun available(actor:String)=tx.read {
        roles.requireHiker(actor)
        hikes.listAllHikes().filter { it.status.acceptsSignUps && !it.signUpWindow.hasPassed(LocalDate.now(clock)) }.map(publicView::publicView)
    }
    fun managed(actor:String)=tx.read {
        if(!roles.isAdmin(actor)) roles.requireOrganizer(actor)
        hikes.listAllHikes().filter { roles.isAdmin(actor) || it.organizer.email.value==actor }.map(publicView::publicView)
    }
    fun create(actor:String,input:CreateInput)=tx.write {
        roles.requireOrganizer(actor)
        require(!input.date.isBefore(LocalDate.now(clock)))
        commands.createHike(CreateHikeQuery(actor,input.title,input.description,input.trailName,input.date,input.startTime,
            Duration.ofMinutes(input.durationMinutes),input.signUpDeadline,input.capacity,input.meetingLatitude,input.meetingLongitude)).value
    }
    fun signUp(actor:String,id:String)=tx.write {
        roles.requireHiker(actor)
        val result=commands.signUpForHike(SignUpForHikeQuery(actor,id))
        val hike=commands.viewHikeDetails(HikeDetailsQuery(id))
        val signup=hike.activeSignUps.first { it.id==result }
        SignUpView(result.value,id,hike.title.value,signup.status.label,hike.waitlistPositionOf(result)?.value)
    }
    fun mySignUps(actor:String)=tx.read {
        roles.requireHiker(actor)
        commands.listHikerSignUps(HikerSignUpsQuery(actor)).map {
            val hike=commands.viewHikeDetails(HikeDetailsQuery(it.hikeId.value))
            SignUpView(it.id.value,it.hikeId.value,hike.title.value,it.status.label,hike.waitlistPositionOf(it.id)?.value)
        }
    }
    fun cancelSignUp(actor:String,id:String)=tx.write {
        roles.requireHiker(actor)
        val h=hikes.findBySignUpId(SignUpId(id)) ?: throw NoSuchElementException()
        if(h.activeSignUps.none { it.id.value==id && it.hiker.email.value==actor }) throw AccessDeniedException("Forbidden")
        commands.cancelSignUp(CancelSignUpQuery(actor,id)).label
    }
    fun cancelHike(actor:String,id:String,reason:String)=tx.write {
        val h=commands.viewHikeDetails(HikeDetailsQuery(id))
        if(!roles.isAdmin(actor) && h.organizer.email.value!=actor) throw AccessDeniedException("Forbidden")
        commands.cancelHike(CancelHikeQuery(id,actor,reason)).reason
    }
    fun report(actor:String,from:LocalDate,to:LocalDate)=tx.read {
        roles.requireAdmin(actor)
        require(!to.isBefore(from))
        hikes.listAllHikes().filter { it.schedule.date in from..to }.groupBy { it.trail.name }.map { (trail,events) ->
            val completed=events.filter { it.isCompletedOn(LocalDate.now(clock)) }
            TrailUsage(trail,events.size,completed.size,events.count { it.status==HikeStatus.CANCELLED },
                completed.sumOf { it.occupancy.confirmedCount })
        }.sortedBy { it.trail }
    }
}
data class CreateInput(val title:String,val description:String,val trailName:String,val date:LocalDate,
    val startTime:LocalTime,val durationMinutes:Long,val signUpDeadline:LocalDate,val capacity:Int,
    val meetingLatitude:Double?=null,val meetingLongitude:Double?=null)
data class SignUpView(val id:String,val hikeId:String,val title:String,val status:String,val position:Int?)
data class TrailUsage(val trail:String,val planned:Int,val completed:Int,val cancelled:Int,val participants:Int)
