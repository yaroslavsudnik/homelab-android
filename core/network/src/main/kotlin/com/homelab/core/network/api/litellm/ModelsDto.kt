package com.homelab.core.network.api.litellm

import kotlinx.serialization.Serializable

/** Response of `GET /v1/models`; only the model count matters for a connection check. */
@Serializable
data class ModelsDto(
    val data: List<ModelDto> = emptyList(),
)

@Serializable
data class ModelDto(
    val id: String = "",
)
