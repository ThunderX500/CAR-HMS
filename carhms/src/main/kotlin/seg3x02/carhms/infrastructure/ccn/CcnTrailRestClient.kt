package seg3x02.carhms.infrastructure.ccn

import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component
import org.springframework.web.client.RestClient
import org.springframework.web.client.RestClientException
import org.springframework.web.util.UriComponentsBuilder
import seg3x02.carhms.domain.trails.CcnTrailApi
import seg3x02.carhms.domain.trails.Trail
import seg3x02.carhms.domain.trails.TrailName

@Component
class CcnTrailRestClient(
    private val restClient: RestClient,
    @Value("\${ccn.api.base-url}") private val baseUrl: String,
    @Value("\${ccn.api.max-records:2000}") private val maxRecords: Int,
) : CcnTrailApi {
    override fun getAllTrails(): List<Trail> = query(HIKING_ONLY)

    override fun getTrailByName(name: TrailName): Trail? {
        val escaped = name.value.trim().replace("'", "''")
        return query("$HIKING_ONLY AND UPPER(TRAIL_NAME) = UPPER('$escaped')").firstOrNull()
    }

    private fun query(where: String): List<Trail> {
        val uri = UriComponentsBuilder.fromUriString(baseUrl)
            .path("/query")
            .queryParam("where", where)
            .queryParam("outFields", CcnAttributes.OUT_FIELDS)
            .queryParam("returnGeometry", true)
            .queryParam("outSR", WGS_84)
            .queryParam("geometryPrecision", GEOMETRY_PRECISION)
            .queryParam("resultRecordCount", maxRecords)
            .queryParam("returnExceededLimitFeatures", true)
            .queryParam("f", "json")
            .build()
            .encode()
            .toUri()

        val response = runCatching {
            restClient.get().uri(uri).retrieve().body(CcnQueryResponse::class.java)
        }.onFailure { failure ->
            when (failure) {
                is RestClientException -> logger.error(
                    "The CCN trail service could not be reached: {}",
                    failure.cause?.message ?: failure.message,
                )

                else -> throw failure
            }
        }.getOrNull() ?: return emptyList()

        response.error?.let { error ->
            logger.error(
                "The CCN trail service rejected the query (code {}): {}",
                error.code,
                error.message,
            )
            return emptyList()
        }
        if (response.exceededTransferLimit) {
            logger.warn(
                "The CCN trail service truncated the result set at {} segments",
                maxRecords,
            )
        }

        val trails = CcnTrailFeatureMapper.toTrails(response.features)
        logger.info(
            "Fetched {} CCN segments, mapped to {} trails",
            response.features.size,
            trails.size,
        )
        return trails
    }

    companion object {
        private const val HIKING_ONLY = "HIKING='Y'"
        private const val WGS_84 = 4326
        private const val GEOMETRY_PRECISION = 5
        private val logger = LoggerFactory.getLogger(CcnTrailRestClient::class.java)
    }
}
