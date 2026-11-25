package io.github.degipe.youtubewhitelist.core.xtream

import java.net.URLEncoder

/** Server + login for an Xtream Codes compatible server. Supplied by the parent, never hardcoded. */
class XtreamCredentials(serverUrl: String, val username: String, val password: String) {

    val baseUrl: String

    init {
        require(serverUrl.isNotBlank()) { "Server URL is required" }
        require(username.isNotBlank()) { "Username is required" }
        require(password.isNotBlank()) { "Password is required" }
        val trimmed = serverUrl.trim().trimEnd('/')
        baseUrl = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) trimmed else "http://$trimmed"
    }

    fun apiUrl(action: String, vararg params: Pair<String, String>): String {
        val query = buildList {
            add("username" to username)
            add("password" to password)
            add("action" to action)
            addAll(params)
        }.joinToString("&") { (k, v) -> "$k=${encode(v)}" }
        return "$baseUrl/player_api.php?$query"
    }

    fun episodeUrl(episodeId: String, container: String): String =
        "$baseUrl/series/${encode(username)}/${encode(password)}/$episodeId.$container"

    override fun toString(): String = "XtreamCredentials(baseUrl=$baseUrl, username=$username, password=***)"

    private fun encode(value: String) = URLEncoder.encode(value, "UTF-8").replace("+", "%20")
}
