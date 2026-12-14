package seg3x02.carhms.infrastructure.external

import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.mail.SimpleMailMessage
import org.springframework.mail.javamail.JavaMailSender
import org.springframework.stereotype.Component
import seg3x02.carhms.application.services.TrailGeometryService
import seg3x02.carhms.config.RestClientConfig
import seg3x02.carhms.domain.notifications.NotificationService
import seg3x02.carhms.domain.trails.*
import seg3x02.carhms.domain.weather.*
import seg3x02.carhms.infrastructure.ccn.*
import seg3x02.carhms.infrastructure.weather.OpenMeteoWeatherService
import seg3x02.carhms.infrastructure.notifications.NotificationSubjects
import java.time.LocalDate
import java.util.UUID

/** Single weather bean: teammate's Open-Meteo client plus existing controlled failure switch. */
@Component
class OpenMeteoAdapter(@Value("\${walky.weather.url}") url: String) : WeatherService {
    private val provider = OpenMeteoWeatherService(RestClientConfig.boundedRestClient(), url)
    @Volatile var simulateFailure = false
    override fun forecastAt(location: TrailheadLocation, date: LocalDate): Forecast {
        check(!simulateFailure) { "Weather unavailable (demonstration)" }
        return provider.forecastAt(location, date)
    }
}

/** Single catalogue bean: teammate's typed client and mapper, with durable cache and bonus geometry. */
@Component
class NccCatalogue(@Value("\${walky.ccn.url}") url: String, private val jdbc: JdbcTemplate) : CcnTrailApi, TrailGeometryService {
    private val client = CcnTrailRestClient(RestClientConfig.boundedRestClient(), url)
    private val log = LoggerFactory.getLogger(javaClass)
    private data class Catalogue(val trails: List<Trail>, val aliases: Map<String,Trail>, val geometries: Map<String,List<List<List<Double>>>>)
    @Volatile private var cached = Catalogue(emptyList(),emptyMap(),emptyMap())
    @Volatile private var nextRefresh = 0L

    @Synchronized override fun getAllTrails(): List<Trail> {
        if(System.currentTimeMillis() < nextRefresh) return cached.trails
        nextRefresh = System.currentTimeMillis() + 60_000
        if(cached.trails.isEmpty()) runCatching {
            val row = jdbc.queryForList("SELECT payload,retrieved_on FROM catalogue_cache WHERE id=1").firstOrNull()
            if(row != null) cached = assemble(client.decode(row["payload"].toString()),LocalDate.parse(row["retrieved_on"].toString()))
        }.onFailure { log.warn("Unable to reload cached CCN data") }
        try {
            val raw = client.fetchFeatures()
            val date = LocalDate.now()
            val fresh = assemble(raw,date)
            if(fresh.trails.isNotEmpty()) {
                val payload = client.encode(raw)
                if(jdbc.update("UPDATE catalogue_cache SET payload=?,retrieved_on=? WHERE id=1",payload,date.toString())==0)
                    jdbc.update("INSERT INTO catalogue_cache(id,payload,retrieved_on) VALUES (1,?,?)",payload,date.toString())
                cached = fresh
                nextRefresh = System.currentTimeMillis() + 3600_000
            } else { log.warn("CCN returned {} segments but no eligible trails; retaining cache", raw.size) }
        } catch(e: Exception) { log.warn("NCC unavailable; retaining last successful catalogue: {}", e.message) }
        return cached.trails
    }
    override fun getTrailByName(name: TrailName): Trail? {
        getAllTrails()
        val snapshot = cached
        return snapshot.trails.firstOrNull { it.name.isSameAs(name) } ?: snapshot.aliases[name.normalized]
    }
    override fun geometry(trailName: String): List<List<List<Double>>> {
        getAllTrails()
        return cached.geometries[TrailName(trailName).normalized] ?: emptyList()
    }
    private fun route(features: List<CcnFeature>): List<List<List<Double>>> =
        features.flatMap { it.geometry?.paths.orEmpty() }
            .filter { path -> path.size>=2 && path.all { it.size>=2 && it[0] in -180.0..180.0 && it[1] in -90.0..90.0 } }
            .map { path -> path.map { listOf(it[1],it[0]) } }

    private fun assemble(raw: List<CcnFeature>, date: LocalDate): Catalogue {
        val features = raw.filter(CcnTrailFeatureMapper::eligible)
        val groups = features.groupBy { it.attributes.trailName!!.trim().lowercase() }
        val grouped = CcnTrailFeatureMapper.toTrails(features,date)
        val aliases = mutableMapOf<String,Trail>()
        val geometries = mutableMapOf<String,List<List<List<Double>>>>()
        val catalogue = grouped.toMutableList()
        grouped.forEach { trail -> geometries[trail.name.normalized] = route(groups[trail.name.normalized].orEmpty()) }
        // Preserve previously stored segment identifiers, even when the catalogue now groups named trails.
        features.forEach { feature ->
            val a = feature.attributes
            val segment = CcnTrailFeatureMapper.toTrails(listOf(feature),date).singleOrNull() ?: return@forEach
            val id = a.objectId ?: return@forEach
            val names = listOfNotNull(a.trailNameFr,a.trailName,a.trailNumber).filter { it.isNotBlank() && !it.equals("N/A",true) }
            names.forEach { label ->
                val legacy = TrailName((label.trim().take(95)+" · NCC "+id).take(120))
                val alias = Trail(legacy,segment.type,segment.surface,segment.difficulty,segment.openingSeason,
                    segment.location,segment.parking,segment.route,segment.trailhead,segment.hikingPermission,segment.publication)
                aliases[legacy.normalized] = alias
                geometries[legacy.normalized] = route(listOf(feature))
                // Mixed seasons: expose eligible individual segments instead of a misleading grouped route.
                if(grouped.none { it.name.normalized==segment.name.normalized } && label==a.trailName)
                    catalogue.add(alias)
            }
        }
        return Catalogue(catalogue.distinctBy { it.name.normalized },aliases,geometries)
    }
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
                    setFrom(from); setTo(row["recipient"].toString()); subject="Walky — "+NotificationSubjects.forKind(row["kind"].toString())
                    text=row["body"].toString().ifBlank { NotificationSubjects.forKind(row["kind"].toString()) }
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
