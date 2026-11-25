package io.github.degipe.youtubewhitelist.core.xtream

import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Where the parent-supplied Xtream login lives. Null means the source is not configured (off). */
interface XtreamCredentialsStore {
    val credentials: StateFlow<XtreamCredentials?>
    fun save(credentials: XtreamCredentials)
    fun clear()
}

/** Backed by any [SharedPreferences]; production wires an encrypted instance (see XtreamModule). */
class SharedPrefsXtreamCredentialsStore(
    private val prefs: SharedPreferences
) : XtreamCredentialsStore {

    private val state = MutableStateFlow(load())
    override val credentials: StateFlow<XtreamCredentials?> = state.asStateFlow()

    override fun save(credentials: XtreamCredentials) {
        prefs.edit()
            .putString(KEY_SERVER, credentials.baseUrl)
            .putString(KEY_USER, credentials.username)
            .putString(KEY_PASS, credentials.password)
            .commit()
        state.value = credentials
    }

    override fun clear() {
        prefs.edit().clear().commit()
        state.value = null
    }

    private fun load(): XtreamCredentials? {
        val server = prefs.getString(KEY_SERVER, null)
        val user = prefs.getString(KEY_USER, null)
        val pass = prefs.getString(KEY_PASS, null)
        if (server == null || user == null || pass == null) return null
        return runCatching { XtreamCredentials(server, user, pass) }.getOrNull()
    }

    private companion object {
        const val KEY_SERVER = "server_url"
        const val KEY_USER = "username"
        const val KEY_PASS = "password"
    }
}
