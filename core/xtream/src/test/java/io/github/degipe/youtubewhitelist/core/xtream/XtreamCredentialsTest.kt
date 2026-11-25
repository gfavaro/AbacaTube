package io.github.degipe.youtubewhitelist.core.xtream

import com.google.common.truth.Truth.assertThat
import org.junit.Assert.assertThrows
import org.junit.Test

class XtreamCredentialsTest {

    @Test
    fun `adds http scheme when missing and strips trailing slash`() {
        val c = XtreamCredentials("example.test:8080/", "user", "pass")
        assertThat(c.baseUrl).isEqualTo("http://example.test:8080")
    }

    @Test
    fun `keeps explicit https scheme`() {
        val c = XtreamCredentials("https://example.test", "user", "pass")
        assertThat(c.baseUrl).isEqualTo("https://example.test")
    }

    @Test
    fun `api url carries encoded credentials and action`() {
        val c = XtreamCredentials("http://example.test", "us er", "p&ss")
        val url = c.apiUrl("get_series", "category_id" to "7")
        assertThat(url).isEqualTo(
            "http://example.test/player_api.php?username=us%20er&password=p%26ss&action=get_series&category_id=7"
        )
    }

    @Test
    fun `episode url uses series path`() {
        val c = XtreamCredentials("http://example.test", "user", "pass")
        assertThat(c.episodeUrl("123", "mkv")).isEqualTo("http://example.test/series/user/pass/123.mkv")
    }

    @Test
    fun `toString never leaks the password`() {
        val c = XtreamCredentials("http://example.test", "user", "secret-pass")
        assertThat(c.toString()).doesNotContain("secret-pass")
    }

    @Test
    fun `blank fields are rejected`() {
        assertThrows(IllegalArgumentException::class.java) { XtreamCredentials("", "u", "p") }
        assertThrows(IllegalArgumentException::class.java) { XtreamCredentials("http://x.test", "", "p") }
        assertThrows(IllegalArgumentException::class.java) { XtreamCredentials("http://x.test", "u", "") }
    }
}
