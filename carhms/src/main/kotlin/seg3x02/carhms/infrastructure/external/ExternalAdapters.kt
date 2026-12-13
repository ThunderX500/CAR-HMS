package seg3x02.carhms.infrastructure.external

import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.mail.SimpleMailMessage
import org.springframework.mail.javamail.JavaMailSender
import org.springframework.stereotype.Component
import seg3x02.carhms.domain.hikeevents.Difficulty
import seg3x02.carhms.application.services.TrailGeometryService
import seg3x02.carhms.domain.notifications.NotificationService
import seg3x02.carhms.domain.trails.*
import seg3x02.carhms.domain.weather.*
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper
import java.net.URI
import java.net.URLEncoder
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import java.time.LocalDate
import java.util.UUID
import kotlin.math.*

private val mapper = JsonMapper.builder().build()
private val http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build()
private fun fetch(url: String, params: Map<String,String>): JsonNode {
    val query = params.entries.joinToString("&") { (k,v) -> k + "=" + URLEncoder.encode(v, Charsets.UTF_8) }
    val response = http.send(HttpRequest.newBuilder(URI.create(url + "?" + query))
        .timeout(Duration.ofSeconds(8)).GET().build(), HttpResponse.BodyHandlers.ofString())
    check(response.statusCode() in 200..299) { "External service unavailable" }
    return mapper.readTree(response.body())
}

@Component
class OpenMeteoAdapter(@Value("\${walky.weather.url}") private val url: String) : WeatherService {
    @Volatile var simulateFailure = false
    override fun forecastAt(location: TrailheadLocation, date: LocalDate): Forecast {
        check(!simulateFailure) { "Weather unavailable (demonstration)" }
        val json = fetch(url,mapOf("latitude" to location.latitude.toString(),"longitude" to location.longitude.toString(),
            "daily" to "rain_sum,snowfall_sum","timezone" to "America/Toronto","start_date" to date.toString(),"end_date" to date.toString()))
        val daily = json.path("daily")
        val rain = daily.path("rain_sum").path(0)
        val snow = daily.path("snowfall_sum").path(0)
        check(rain.isNumber && snow.isNumber) { "Weather response incomplete" }
        return when { snow.asDouble() > 0 -> Forecast.SNOW; rain.asDouble() > 0 -> Forecast.RAIN; else -> Forecast.CLEAR }
    }
}

/** NCC published GIS lines, not invented routes. Unknown access/difficulty/season is excluded. */
@Component
class NccCatalogue(@Value("\${walky.ccn.url}") private val url: String, private val jdbc: JdbcTemplate) : CcnTrailApi, TrailGeometryService {
    private val log = LoggerFactory.getLogger(javaClass)
    @Volatile private var cached = emptyList<Trail>()
    @Volatile private var nextRefresh = 0L
    private val geometries = java.util.concurrent.ConcurrentHashMap<String,List<List<List<Double>>>>()
    @Synchronized override fun getAllTrails(): List<Trail> {
        if (System.currentTimeMillis() < nextRefresh) return cached
        nextRefresh = System.currentTimeMillis() + 60_000
        if(cached.isEmpty()) runCatching {
            val row=jdbc.queryForList("SELECT payload,retrieved_on FROM catalogue_cache WHERE id=1").firstOrNull()
            if(row!=null) cached=mapper.readTree(row["payload"].toString()).mapNotNull { parse(it, LocalDate.parse(row["retrieved_on"].toString())) }
        }
        try {
            val result = mutableListOf<Trail>()
            val raw = mutableListOf<JsonNode>()
            val retrieved = LocalDate.now()
            var offset = 0
            while (offset < 10000) {
                val root = fetch(url,mapOf("where" to "HIKING='Y' AND NCC_PRIVATE='N' AND PORTFOLIO LIKE 'Gatineau%'",
                    "outFields" to "*","returnGeometry" to "true","outSR" to "4326","f" to "json",
                    "orderByFields" to "OBJECTID","resultOffset" to offset.toString(),"resultRecordCount" to "500"))
                check(!root.has("error") && root.path("features").isArray) { "NCC query failed" }
                val features = root.path("features")
                features.forEach { feature -> parse(feature,retrieved)?.let { result.add(it); raw.add(feature) } }
                if (!root.path("exceededTransferLimit").asBoolean() || features.size() == 0) break
                offset += features.size()
            }
            if (result.isNotEmpty()) {
                cached = result.distinctBy { it.name.normalized }
                nextRefresh = System.currentTimeMillis() + 3600_000
                val payload=mapper.writeValueAsString(raw)
                if(jdbc.update("UPDATE catalogue_cache SET payload=?,retrieved_on=? WHERE id=1",payload,retrieved.toString())==0)
                    jdbc.update("INSERT INTO catalogue_cache(id,payload,retrieved_on) VALUES (1,?,?)",payload,retrieved.toString())
            }
        } catch (e: Exception) { log.warn("NCC unavailable; retaining last successful catalogue") }
        return cached
    }
    override fun getTrailByName(name: TrailName): Trail? = getAllTrails().firstOrNull { it.name.isSameAs(name) }
    override fun geometry(trailName: String): List<List<List<Double>>> {
        getAllTrails()
        return geometries[TrailName(trailName).normalized] ?: emptyList()
    }
    private fun parse(feature: JsonNode, retrieved: LocalDate): Trail? = runCatching {
        val a = feature.path("attributes")
        fun attr(k:String) = a.path(k).asText("").trim()
        val id = attr("OBJECTID")
        val name = listOf(attr("TRAIL_NAME_FR"),attr("TRAIL_NAME"),attr("TRAIL_NUMB"))
            .firstOrNull { it.isNotBlank() && !it.equals("N/A",true) } ?: return null
        val difficulty = when {
            attr("DIFFICULTY").startsWith("Easy",true) -> Difficulty.EASY
            attr("DIFFICULTY").startsWith("Moderate",true) || attr("DIFFICULTY").startsWith("Intermediate",true) -> Difficulty.MODERATE
            attr("DIFFICULTY").startsWith("Difficult",true) -> Difficulty.DIFFICULT
            else -> return null
        }
        val season = when {
            attr("SEASON").startsWith("Year-Round",true) -> OpeningSeason.YEAR_ROUND
            attr("SEASON").startsWith("Summer",true) -> OpeningSeason.of(5,1,11,15)
            else -> return null
        }
        val paths = feature.path("geometry").path("paths")
        val first = paths.path(0).path(0)
        check(first.isArray && first.size() >= 2)
        var km = 0.0
        paths.forEach { path -> for(i in 1 until path.size()) {
            val a1=path.path(i-1); val b1=path.path(i)
            val dlat=Math.toRadians(b1.path(1).asDouble()-a1.path(1).asDouble())
            val dlon=Math.toRadians(b1.path(0).asDouble()-a1.path(0).asDouble())
            val h=sin(dlat/2).pow(2)+cos(Math.toRadians(a1.path(1).asDouble()))*cos(Math.toRadians(b1.path(1).asDouble()))*sin(dlon/2).pow(2)
            km += 6371*2*asin(sqrt(h.coerceIn(0.0,1.0)))
        } }
        val surface = when {
            attr("SURFACE").contains("asphalt",true) -> TrailSurface.ASPHALT
            attr("SURFACE").contains("gravel",true) -> TrailSurface.GRAVEL
            attr("SURFACE").contains("boardwalk",true) -> TrailSurface.BOARDWALK
            else -> TrailSurface.NATURAL
        }
        val trailName=TrailName((name.take(95)+" · NCC "+id).take(120))
        geometries[trailName.normalized]=(0 until paths.size()).map { i ->
            val path=paths.path(i)
            (0 until path.size()).map { j ->
                val coordinate=path.path(j)
                listOf(coordinate.path(1).asDouble(),coordinate.path(0).asDouble())
            }
        }
        Trail(trailName,TrailType.FOOTPATH,surface,difficulty,season,
            TrailLocation(TrailSector("Gatineau Park"),TrailZone(attr("SECTOR").ifBlank{"Parc de la Gatineau"})),
            if(attr("PARKING")=="Y") ParkingAvailability.AVAILABLE else ParkingAvailability.NONE,
            TrailRoute(km,0,false),TrailheadLocation("Extrémité du segment CCN "+id,first.path(1).asDouble(),first.path(0).asDouble()),
            HikingPermission.PERMITTED,CcnPublication("NCC Paths and Trails, segment "+id+" (date de consultation)",retrieved))
    }.getOrNull()
}

/** Transactional outbox: no network request during a business mutation. */
@Component
class SmtpOutbox(private val jdbc: JdbcTemplate, private val mail: JavaMailSender,
    @Value("\${walky.mail.from:walky@example.test}") private val from: String) : NotificationService {
    private val log = LoggerFactory.getLogger(javaClass)
    override fun send(recipient: String, kind: String, body: String) {
        jdbc.update("INSERT INTO notification_outbox(id,recipient,kind,body,sent,attempts) VALUES (?,?,?,?,FALSE,0)",
            UUID.randomUUID().toString(),recipient,kind,body)
    }
    @Synchronized fun deliver(): Int {
        var count=0
        val rows=jdbc.queryForList("SELECT id,recipient,kind,body FROM notification_outbox WHERE sent=FALSE ORDER BY attempts,id LIMIT 100")
        rows.forEach { row ->
            val id=row["id"].toString()
            try {
                mail.send(SimpleMailMessage().apply {
                    setFrom(from); setTo(row["recipient"].toString()); subject="Walky — "+row["kind"]
                    text=row["body"].toString().ifBlank { "Votre inscription Walky : "+row["kind"] }
                })
                jdbc.update("UPDATE notification_outbox SET sent=TRUE WHERE id=?",id); count++
            } catch(e: Exception) {
                jdbc.update("UPDATE notification_outbox SET attempts=attempts+1 WHERE id=?",id)
                log.warn("Mail unavailable; message remains queued")
            }
        }
        return count
    }
}
