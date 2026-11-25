package io.github.degipe.youtubewhitelist.core.xtream

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class XtreamCredentialsStoreTest {

    private lateinit var context: Context
    private fun newStore() = SharedPrefsXtreamCredentialsStore(
        context.getSharedPreferences("xtream_test", Context.MODE_PRIVATE)
    )

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("xtream_test", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test
    fun `empty store has no credentials`() {
        assertThat(newStore().credentials.value).isNull()
    }

    @Test
    fun `save publishes and persists credentials`() {
        val store = newStore()
        store.save(XtreamCredentials("example.test:8080", "user", "pass"))

        assertThat(store.credentials.value?.baseUrl).isEqualTo("http://example.test:8080")

        val reloaded = newStore().credentials.value
        assertThat(reloaded?.username).isEqualTo("user")
        assertThat(reloaded?.password).isEqualTo("pass")
    }

    @Test
    fun `clear removes credentials`() {
        val store = newStore()
        store.save(XtreamCredentials("example.test", "user", "pass"))
        store.clear()

        assertThat(store.credentials.value).isNull()
        assertThat(newStore().credentials.value).isNull()
    }

    @Test
    fun `corrupt partial data is treated as not configured`() {
        context.getSharedPreferences("xtream_test", Context.MODE_PRIVATE)
            .edit().putString("server_url", "example.test").commit()

        assertThat(newStore().credentials.value).isNull()
    }
}
