package seg3x02.carhms.infrastructure.ccn

import com.fasterxml.jackson.annotation.JsonIgnoreProperties
import com.fasterxml.jackson.annotation.JsonProperty

@JsonIgnoreProperties(ignoreUnknown = true)
data class CcnQueryResponse(
    val features: List<CcnFeature> = emptyList(),
    val exceededTransferLimit: Boolean = false,
    val error: CcnError? = null,
)

@JsonIgnoreProperties(ignoreUnknown = true)
data class CcnError(
    val code: Int? = null,
    val message: String? = null,
    val details: List<String> = emptyList(),
)

@JsonIgnoreProperties(ignoreUnknown = true)
data class CcnFeature(
    val attributes: CcnAttributes = CcnAttributes(),
    val geometry: CcnGeometry? = null,
)

@JsonIgnoreProperties(ignoreUnknown = true)
data class CcnAttributes(
    @JsonProperty("OBJECTID") val objectId: Int? = null,
    @JsonProperty("TRAIL_NAME") val trailName: String? = null,
    @JsonProperty("TRAIL_NAME_FR") val trailNameFr: String? = null,
    @JsonProperty("NCC_PRIVATE") val privateTrail: String? = null,
    @JsonProperty("TRAIL_TYPE") val trailType: Int? = null,
    @JsonProperty("SURFACE") val surface: String? = null,
    @JsonProperty("PARKING") val parking: String? = null,
    @JsonProperty("SEASON") val season: String? = null,
    @JsonProperty("HIKING") val hiking: String? = null,
    @JsonProperty("DIFFICULTY") val difficulty: String? = null,
    @JsonProperty("SECTOR") val sector: String? = null,
    @JsonProperty("PORTFOLIO") val portfolio: String? = null,
    @JsonProperty("TRAIL_NUMB") val trailNumber: String? = null,
    @JsonProperty("DATE_BUILT") val dateBuilt: String? = null,
) {
    companion object {
        val OUT_FIELDS = listOf(
            "OBJECTID",
            "TRAIL_NAME",
            "NCC_PRIVATE",
            "TRAIL_TYPE",
            "SURFACE",
            "PARKING",
            "SEASON",
            "HIKING",
            "DIFFICULTY",
            "SECTOR",
            "PORTFOLIO",
            "TRAIL_NUMB",
            "DATE_BUILT",
        ).joinToString(",")
    }
}

@JsonIgnoreProperties(ignoreUnknown = true)
data class CcnGeometry(
    val paths: List<List<List<Double>>> = emptyList(),
)
