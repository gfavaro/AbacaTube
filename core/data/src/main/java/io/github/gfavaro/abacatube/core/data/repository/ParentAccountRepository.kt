package io.github.gfavaro.abacatube.core.data.repository

import io.github.gfavaro.abacatube.core.data.model.ParentAccount
import kotlinx.coroutines.flow.Flow

interface ParentAccountRepository {
    fun getAccount(): Flow<ParentAccount?>
    suspend fun hasAccount(): Boolean
}
