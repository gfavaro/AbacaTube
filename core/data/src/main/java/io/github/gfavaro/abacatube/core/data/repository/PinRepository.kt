package io.github.gfavaro.abacatube.core.data.repository

import io.github.gfavaro.abacatube.core.data.model.PinVerificationResult

interface PinRepository {
    suspend fun setupPin(pin: String)
    suspend fun verifyPin(pin: String): PinVerificationResult
    suspend fun changePin(oldPin: String, newPin: String): PinVerificationResult
    suspend fun isPinSet(): Boolean
}
