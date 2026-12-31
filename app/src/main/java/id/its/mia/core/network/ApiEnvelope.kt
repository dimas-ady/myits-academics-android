package id.its.mia.core.network

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@OptIn(ExperimentalSerializationApi::class)
val MiaJson: Json = Json {
    ignoreUnknownKeys = true
    isLenient = true
    coerceInputValues = true
    explicitNulls = false
}

@Serializable
data class ApiEnvelope<T>(
    val code: Int = 200,
    val message: String = "",
    val data: T? = null,
    val links: PaginationLinks? = null,
    val meta: PaginationMeta? = null,
)

@Serializable
data class PaginationLinks(
    val next: String? = null,
    val prev: String? = null,
    val first: String? = null,
    val last: String? = null,
)

@Serializable
data class PaginationMeta(
    val total: Int? = null,
    val current_page: Int? = null,
    val last_page: Int? = null,
    val per_page: Int? = null,
)
