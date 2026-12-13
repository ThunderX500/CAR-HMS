package seg3x02.carhms

import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Primary
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.security.access.AccessDeniedException
import seg3x02.carhms.application.dtos.queries.RegisterHikerQuery
import seg3x02.carhms.domain.hikeevents.Difficulty
import seg3x02.carhms.domain.trails.*
import seg3x02.carhms.infrastructure.external.OpenMeteoAdapter
import seg3x02.carhms.infrastructure.jobs.HikeJobs
import seg3x02.carhms.infrastructure.security.*
import seg3x02.carhms.infrastructure.web.*
import java.time.*
import kotlin.test.*

@SpringBootTest(properties=[
    "spring.datasource.url=jdbc:h2:mem:walky-full-system;DB_CLOSE_DELAY=-1",
    "walky.admin.email=admin@example.test",
    "walky.admin.password=TestAdminPassword2026",
    "walky.jobs.enabled=false"
])
class FullSystemTests {
    @TestConfiguration
    class CatalogueFixture {
        @Bean @Primary fun testCatalogue():CcnTrailApi = object:CcnTrailApi {
            val trail=Trail(TrailName("Fixture Trail"),TrailType.FOOTPATH,TrailSurface.NATURAL,Difficulty.EASY,
                OpeningSeason.YEAR_ROUND,TrailLocation(TrailSector("Test"),TrailZone("Test")),ParkingAvailability.AVAILABLE,
                TrailRoute(2.0,0,true),TrailheadLocation("Test trailhead",45.0,-75.0),HikingPermission.PERMITTED,
                CcnPublication("Test fixture, not production data",LocalDate.of(2026,1,1)))
            override fun getAllTrails()=listOf(trail)
            override fun getTrailByName(name:TrailName)=trail.takeIf { it.name.isSameAs(name) }
        }
    }
    @Autowired lateinit var identity:IdentityApplicationService
    @Autowired lateinit var app:HikeApplicationService
    @Autowired lateinit var jobs:HikeJobs
    @Autowired lateinit var weather:OpenMeteoAdapter
    @Autowired lateinit var jdbc:JdbcTemplate
    @Autowired lateinit var clock:Clock

    @Test fun persistentHikeWorkflowWithWaitlistAndWeatherFailure() {
        val admin="admin@example.test"
        val today=LocalDate.now(clock)
        fun register(email:String) {
            val code=identity.issueInvitation(admin,email)
            identity.register(RegisterHikerQuery(code,email,"TestPassword2026!","Test","Member","6135550101",
                "Ottawa",today.minusYears(25),"Contact","6135550102","facile",true))
        }
        val organizer="organizer@example.test"
        val first="first@example.test"
        val second="second@example.test"
        register(organizer);register(first);register(second)
        identity.certification(admin,organizer,CertificationInput("TEST-CERT",today.minusDays(1),today.plusYears(1),"facile"))
        val input=CreateInput("Test hike","Test description","Fixture Trail",today.plusDays(1),LocalTime.NOON,60,today,1,45.1,-75.1)
        assertFailsWith<AccessDeniedException>{ app.create(first,input) }
        val id=app.create(organizer,input)
        assertEquals(id,app.available(first).single().id)
        assertEquals(45.1,app.available(first).single().meetingLatitude)
        assertEquals(-75.1,app.available(first).single().meetingLongitude)
        assertEquals(id,app.matching(first).single().id)
        val a=app.signUp(first,id)
        val b=app.signUp(second,id)
        assertEquals("confirmee",a.status)
        assertEquals(1,b.position)
        assertFailsWith<AccessDeniedException>{ app.cancelSignUp(second,a.id) }
        app.cancelSignUp(first,a.id)
        assertEquals("confirmee",app.mySignUps(second).single().status)
        assertFailsWith<AccessDeniedException>{ app.cancelHike(first,id,"Unauthorized") }
        weather.simulateFailure=true
        try {
            val result=jobs.run()
            assertEquals(1,result["closed"])
            assertEquals(1,result["reminders"])
            assertEquals(0,jobs.run()["reminders"])
            val messages=jdbc.queryForList("SELECT body FROM notification_outbox WHERE kind='rappel' AND recipient=?",String::class.java,second)
            assertEquals(1,messages.size)
            assertFalse(requireNotNull(messages.single()).contains("avertissement-meteo"))
            assertTrue(requireNotNull(messages.single()).contains("Fixture Trail"))
            assertEquals(1,app.report(admin,today,today.plusDays(2)).single().planned)
            assertFailsWith<AccessDeniedException>{app.report(first,today,today.plusDays(2))}
            app.cancelHike(organizer,id,"Cancelled by organizer")
            assertTrue(app.mySignUps(second).isEmpty())
        } finally { weather.simulateFailure=false }
    }
}
