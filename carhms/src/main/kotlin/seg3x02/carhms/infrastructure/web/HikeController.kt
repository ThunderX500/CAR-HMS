package seg3x02.carhms.infrastructure.web

import org.springframework.format.annotation.DateTimeFormat
import org.springframework.web.bind.annotation.*
import java.security.Principal
import java.time.LocalDate

@RestController
@RequestMapping("/api")
class HikeController(private val app:HikeApplicationService) {
    @GetMapping("/trails",params=["!name"]) fun trails()=app.catalogue()
    @GetMapping("/trails",params=["name"]) fun trailByName(@RequestParam name:String)=app.trailByName(name)
    @GetMapping("/trails/geometry") fun trailGeometry(@RequestParam name:String)=app.trailGeometry(name)
    @GetMapping("/hikes/open/{id}/geometry") fun openGeometry(@PathVariable id:String)=app.openGeometry(id)
    @GetMapping("/hikes/{id}/geometry") fun hikeGeometry(actor:Principal,@PathVariable id:String)=app.hikeGeometry(actor.name,id)
    @GetMapping("/hikes/matching") fun matching(actor:Principal)=app.matching(actor.name)
    @GetMapping("/hikes/available") fun available(actor:Principal)=app.available(actor.name)
    @GetMapping("/hikes/managed") fun managed(actor:Principal)=app.managed(actor.name)
    @PostMapping("/hikes") fun create(actor:Principal,@RequestBody input:CreateInput)=mapOf("id" to app.create(actor.name,input))
    @PostMapping("/hikes/{id}/signups") fun signup(actor:Principal,@PathVariable id:String)=app.signUp(actor.name,id)
    @GetMapping("/signups/mine") fun mine(actor:Principal)=app.mySignUps(actor.name)
    @DeleteMapping("/signups/{id}") fun cancelSignUp(actor:Principal,@PathVariable id:String)=mapOf("status" to app.cancelSignUp(actor.name,id))
    @PostMapping("/hikes/{id}/cancel") fun cancelHike(actor:Principal,@PathVariable id:String,@RequestBody input:CancelInput)=mapOf("reason" to app.cancelHike(actor.name,id,input.reason))
    @GetMapping("/admin/reports/trail-usage") fun report(actor:Principal,
        @RequestParam @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) from:LocalDate,
        @RequestParam @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) to:LocalDate)=app.report(actor.name,from,to)
}
data class CancelInput(val reason:String)
