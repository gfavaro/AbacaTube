package io.github.degipe.youtubewhitelist.core.data.repository

import android.content.Context
import io.github.degipe.youtubewhitelist.core.data.model.AuthState
import kotlinx.coroutines.flow.StateFlow

interface AuthRepository {
    val authState: StateFlow<AuthState>
    suspend fun signIn(activityContext: Context)

    /** Creates (or reuses) a local-only parent account without Google sign-in. */
    suspend fun signInLocally()
    suspend fun signOut()
    suspend fun checkAuthState()
}
