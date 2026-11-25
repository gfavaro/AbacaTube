package io.github.degipe.youtubewhitelist.feature.parent.ui.xtream

import com.google.common.truth.Truth.assertThat
import io.github.degipe.youtubewhitelist.core.xtream.XtreamCredentials
import io.github.degipe.youtubewhitelist.core.xtream.XtreamCredentialsStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.junit.Test

class XtreamSettingsViewModelTest {

    private class FakeStore(initial: XtreamCredentials? = null) : XtreamCredentialsStore {
        private val state = MutableStateFlow(initial)
        override val credentials: StateFlow<XtreamCredentials?> = state
        override fun save(credentials: XtreamCredentials) { state.value = credentials }
        override fun clear() { state.value = null }
    }

    @Test
    fun `starts empty and not configured`() {
        val vm = XtreamSettingsViewModel(FakeStore())
        val s = vm.uiState.value
        assertThat(s.isConfigured).isFalse()
        assertThat(s.server).isEmpty()
    }

    @Test
    fun `prefills server and user but never the password`() {
        val vm = XtreamSettingsViewModel(FakeStore(XtreamCredentials("http://x.test", "kid", "secret")))
        val s = vm.uiState.value
        assertThat(s.isConfigured).isTrue()
        assertThat(s.server).isEqualTo("http://x.test")
        assertThat(s.username).isEqualTo("kid")
        assertThat(s.password).isEmpty()
    }

    @Test
    fun `save stores trimmed credentials`() {
        val store = FakeStore()
        val vm = XtreamSettingsViewModel(store)
        vm.onServerChange(" x.test:80 ")
        vm.onUsernameChange(" kid ")
        vm.onPasswordChange("pw")
        vm.save()

        assertThat(store.credentials.value?.baseUrl).isEqualTo("http://x.test:80")
        assertThat(store.credentials.value?.username).isEqualTo("kid")
        assertThat(vm.uiState.value.isSaved).isTrue()
        assertThat(vm.uiState.value.isConfigured).isTrue()
        assertThat(vm.uiState.value.password).isEmpty()
    }

    @Test
    fun `save with missing field shows error and stores nothing`() {
        val store = FakeStore()
        val vm = XtreamSettingsViewModel(store)
        vm.onServerChange("x.test")
        vm.onUsernameChange("kid")
        vm.save()

        assertThat(vm.uiState.value.error).isNotNull()
        assertThat(store.credentials.value).isNull()
    }

    @Test
    fun `blank password keeps the stored one when already configured`() {
        val store = FakeStore(XtreamCredentials("http://x.test", "kid", "secret"))
        val vm = XtreamSettingsViewModel(store)
        vm.onUsernameChange("kid2")
        vm.save()

        assertThat(store.credentials.value?.username).isEqualTo("kid2")
        assertThat(store.credentials.value?.password).isEqualTo("secret")
    }

    @Test
    fun `disconnect clears credentials and form`() {
        val store = FakeStore(XtreamCredentials("http://x.test", "kid", "secret"))
        val vm = XtreamSettingsViewModel(store)
        vm.disconnect()

        assertThat(store.credentials.value).isNull()
        assertThat(vm.uiState.value.isConfigured).isFalse()
        assertThat(vm.uiState.value.server).isEmpty()
        assertThat(vm.uiState.value.username).isEmpty()
    }

    @Test
    fun `editing a field clears previous error and saved flag`() {
        val vm = XtreamSettingsViewModel(FakeStore())
        vm.save()
        assertThat(vm.uiState.value.error).isNotNull()
        vm.onServerChange("x")
        assertThat(vm.uiState.value.error).isNull()
        assertThat(vm.uiState.value.isSaved).isFalse()
    }
}
