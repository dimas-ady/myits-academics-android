package id.its.mia.core.network.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class AuthUserDto(
    @SerialName("active_role") val activeRole: String? = null,
    val name: String? = null,
    @SerialName("preferred_username") val preferredUsername: String? = null,
    val picture: String? = null,
    @SerialName("need_biodata_verification") val needBiodataVerification: Boolean? = null,
    val sub: String? = null,
    val roles: List<AuthRoleDto> = emptyList(),
)

@Serializable
data class AuthRoleDto(
    val name: String? = null,
    val role: String? = null,
    @SerialName("org_id") val orgId: String? = null,
)
