package com.homelab.core.network.chat

import com.homelab.core.model.ConnectionFailure

/** Result of listing available chat models. */
sealed interface ChatModelsResult {
    data class Success(val models: List<String>) : ChatModelsResult
    data class Failure(val failure: ConnectionFailure) : ChatModelsResult
}
