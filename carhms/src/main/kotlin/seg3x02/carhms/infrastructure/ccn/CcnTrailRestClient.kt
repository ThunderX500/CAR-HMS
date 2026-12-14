package seg3x02.carhms.infrastructure.ccn

import org.springframework.web.client.RestClient
import org.springframework.web.client.RestClientException
import org.springframework.web.util.UriComponentsBuilder
import tools.jackson.databind.json.JsonMapper
import tools.jackson.module.kotlin.KotlinModule

/** Based on the API branch's typed ArcGIS client; retrieve all pages for the durable catalogue. */
class CcnTrailRestClient(private val restClient: RestClient, private val baseUrl: String, private val maxRecords: Int = 500) {
    private val mapper = JsonMapper.builder().addModule(KotlinModule.Builder().build()).build()
    fun fetchFeatures(): List<CcnFeature> {
        val all = mutableListOf<CcnFeature>()
        var offset = 0
        while (true) {
            val uri = UriComponentsBuilder.fromUriString(baseUrl.trimEnd('/').let { if (it.endsWith("/query")) it else "$it/query" })
                .queryParam("where", "HIKING='Y' AND PORTFOLIO LIKE 'Gatineau%'")
                .queryParam("outFields", CcnAttributes.OUT_FIELDS)
                .queryParam("returnGeometry", true).queryParam("outSR", 4326).queryParam("geometryPrecision", 5)
                .queryParam("orderByFields", "OBJECTID").queryParam("resultOffset", offset)
                .queryParam("resultRecordCount", maxRecords).queryParam("returnExceededLimitFeatures", true)
                .queryParam("f", "json").build().encode().toUri()
            val raw = restClient.get().uri(uri).retrieve().body(String::class.java)
                ?: throw RestClientException("Empty CCN response")
            val response = mapper.readValue(raw, CcnQueryResponse::class.java)
            response.error?.let { throw RestClientException("CCN query rejected: "+it.code+": "+it.message+"; "+it.details.joinToString("; ")) }
            all.addAll(response.features)
            if (!response.exceededTransferLimit) return all
            check(response.features.isNotEmpty()) { "Incomplete CCN pagination" }
            offset += response.features.size
            check(offset < 100000) { "CCN pagination exceeded safety limit" }
        }
    }
    fun encode(features: List<CcnFeature>): String = mapper.writeValueAsString(features)
    fun decode(payload: String): List<CcnFeature> = mapper.readValue(payload, Array<CcnFeature>::class.java).toList()
}
