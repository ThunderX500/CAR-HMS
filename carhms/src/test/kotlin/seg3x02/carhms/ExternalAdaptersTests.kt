package seg3x02.carhms

import com.sun.net.httpserver.HttpServer
import org.junit.jupiter.api.Test
import org.springframework.core.io.ClassPathResource
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.datasource.DriverManagerDataSource
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator
import seg3x02.carhms.domain.trails.TrailheadLocation
import seg3x02.carhms.domain.weather.Forecast
import seg3x02.carhms.infrastructure.external.NccCatalogue
import seg3x02.carhms.infrastructure.external.OpenMeteoAdapter
import java.net.InetSocketAddress
import java.time.LocalDate
import java.util.UUID
import kotlin.test.*

class ExternalAdaptersTests {
    @Test fun catalogueParsesProviderGeometryAndRestoresCacheWithoutNetwork() {
        val ds=DriverManagerDataSource("jdbc:h2:mem:ncc-"+UUID.randomUUID()+";DB_CLOSE_DELAY=-1","sa","")
        ResourceDatabasePopulator(ClassPathResource("schema.sql")).execute(ds)
        val jdbc=JdbcTemplate(ds)
        // Synthetic provider response for testing the adapter only; not a production route.
        val response="""{"features":[{"attributes":{"OBJECTID":123,"TRAIL_NAME":"Fixture path","DIFFICULTY":"Easy / Facile","SEASON":"Year-Round / Toute l'année","SURFACE":"Gravel","PARKING":"Y","SECTOR":"Test","HIKING":"Y","PORTFOLIO":"Gatineau Park / Parc de la Gatineau"},"geometry":{"paths":[[[-75.8,45.5],[-75.81,45.51]]]}}],"exceededTransferLimit":false}"""
        val server=HttpServer.create(InetSocketAddress("127.0.0.1",0),0)
        server.createContext("/query") { ex ->
            val query=java.net.URLDecoder.decode(ex.requestURI.rawQuery, Charsets.UTF_8)
            val valid = !query.contains("NCC_PRIVATE") && query.contains("HIKING='Y'") && query.contains("PORTFOLIO LIKE 'Gatineau%'") && query.contains("outSR=4326")
            val bytes=(if(valid) response else """{"error":{"code":400,"message":"Invalid query parameters"}}""").toByteArray()
            ex.sendResponseHeaders(200,bytes.size.toLong())
            ex.responseBody.use { it.write(bytes) }
        }
        server.start()
        val url="http://127.0.0.1:"+server.address.port+"/query"
        val name:String
        try {
            val adapter=NccCatalogue(url,jdbc)
            val trail=adapter.getAllTrails().single()
            name=trail.name.value
            assertEquals("Fixture path", trail.name.value)
            assertTrue(trail.permitsHiking)
            assertEquals(2,adapter.geometry("Fixture path · NCC 123").single().size)
            assertNotNull(adapter.getTrailByName(seg3x02.carhms.domain.trails.TrailName("Fixture path · NCC 123")))
            assertTrue(trail.route.lengthKm>0)
            assertEquals(listOf(listOf(listOf(45.5,-75.8),listOf(45.51,-75.81))),adapter.geometry(name))
        } finally { server.stop(0) }
        val restored=NccCatalogue("http://127.0.0.1:1/query",jdbc)
        assertEquals(name,restored.getAllTrails().single().name.value)
        assertEquals(2,restored.geometry(name).single().size)
    }

    @Test fun publicCatalogueRejectsNonHikingUnknownSeasonAndOutsidePark() {
        val a=seg3x02.carhms.infrastructure.ccn.CcnAttributes(objectId=7,trailName="Lauriault",trailType=7,
            hiking="Y",portfolio="Gatineau Park / Parc de la Gatineau",difficulty="Easy / Facile",season="Year-Round / Toute l’année")
        val geometry=seg3x02.carhms.infrastructure.ccn.CcnGeometry(listOf(listOf(listOf(-75.8,45.5),listOf(-75.81,45.51))))
        val feature=seg3x02.carhms.infrastructure.ccn.CcnFeature(a,geometry)
        val mapper=seg3x02.carhms.infrastructure.ccn.CcnTrailFeatureMapper
        assertTrue(mapper.eligible(feature))
        assertFalse(mapper.eligible(feature.copy(attributes=a.copy(hiking="N"))))
        assertFalse(mapper.eligible(feature.copy(attributes=a.copy(season="Unknown / Inconnu"))))
        assertFalse(mapper.eligible(feature.copy(attributes=a.copy(portfolio="Greenbelt / Ceinture de verdure"))))
    }

    @Test fun teammateWeatherCodesCoverRainSnowAndUnknown() {
        val mapper=seg3x02.carhms.infrastructure.weather.WmoWeatherCodeMapper
        assertEquals(Forecast.RAIN,mapper.toForecast(95))
        assertEquals(Forecast.SNOW,mapper.toForecast(85))
        assertEquals(Forecast.CLEAR,mapper.toForecast(0))
        assertFailsWith<IllegalArgumentException>{mapper.toForecast(999)}
    }

    @Test fun weatherParsesDailyResponseAndRejectsUnavailableProvider() {
        val server=HttpServer.create(InetSocketAddress("127.0.0.1",0),0)
        server.createContext("/forecast") { ex ->
            val bytes="""{"daily":{"weather_code":[95],"rain_sum":[0.0],"snowfall_sum":[0.0]}}""".toByteArray()
            ex.sendResponseHeaders(200,bytes.size.toLong())
            ex.responseBody.use { it.write(bytes) }
        }
        server.start()
        try {
            val adapter=OpenMeteoAdapter("http://127.0.0.1:"+server.address.port+"/forecast")
            val location=TrailheadLocation("Fixture",45.5,-75.8)
            assertEquals(Forecast.RAIN,adapter.forecastAt(location,LocalDate.now()))
            adapter.simulateFailure=true
            assertFailsWith<IllegalStateException>{adapter.forecastAt(location,LocalDate.now())}
        } finally { server.stop(0) }
    }
}
