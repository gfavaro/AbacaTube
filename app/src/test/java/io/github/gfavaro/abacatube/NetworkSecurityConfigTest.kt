package io.github.gfavaro.abacatube

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.w3c.dom.Document
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Android ignores `android:usesCleartextTraffic` whenever the app also declares a network
 * security config, and the config in `src/main` applies to every flavor. A flavor that needs
 * plain HTTP therefore has to override the config itself. The sideload flavor (Xtream servers)
 * relied on the manifest flag alone, and its series stopped loading once `src/main` gained a
 * config for the TV allowlist.
 */
class NetworkSecurityConfigTest {

    private val moduleDir: File = generateSequence(File(System.getProperty("user.dir") ?: ".")) { it.parentFile }
        .first { File(it, "src/main/AndroidManifest.xml").isFile }

    private val sourceSetDir: File get() = moduleDir.resolve("src")

    @Test
    fun `store builds refuse cleartext traffic by default`() {
        val config = parse(sourceSetDir.resolve("main/res/xml/network_security_config.xml"))

        assertThat(baseConfigOf(config).getAttribute("cleartextTrafficPermitted")).isEqualTo("false")
    }

    @Test
    fun `sideload builds allow cleartext to any host`() {
        // The Xtream server is entered by the user at runtime, so it cannot be whitelisted here.
        val override = sourceSetDir.resolve("sideload/res/xml/network_security_config.xml")
        assertThat(override.isFile).isTrue()

        val config = parse(override)
        assertThat(baseConfigOf(config).getAttribute("cleartextTrafficPermitted")).isEqualTo("true")
    }

    @Test
    fun `every flavor that allows cleartext in its manifest also overrides the network security config`() {
        val mainManifest = parse(sourceSetDir.resolve("main/AndroidManifest.xml"))
        // The rule below only matters because main declares a config for all flavors.
        assertThat(applicationOf(mainManifest).getAttribute("android:networkSecurityConfig")).isNotEmpty()

        val flavors = sourceSetDir.listFiles { file ->
            file.isDirectory && file.name != "main" && !file.name.startsWith("test") && file.name != "androidTest"
        }.orEmpty()

        flavors.filter { File(it, "AndroidManifest.xml").isFile }.forEach { flavor ->
            val manifest = parse(File(flavor, "AndroidManifest.xml"))
            val allowsCleartext = applicationOf(manifest).getAttribute("android:usesCleartextTraffic") == "true"
            val overridesConfig = File(flavor, "res/xml/network_security_config.xml").isFile

            if (allowsCleartext) {
                assertThat(overridesConfig).isTrue()
            }
        }
    }

    private fun parse(file: File): Document =
        DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file).apply {
            documentElement.normalize()
        }

    private fun baseConfigOf(config: Document): Element =
        config.getElementsByTagName("base-config").item(0) as Element

    private fun applicationOf(manifest: Document): Element =
        manifest.getElementsByTagName("application").item(0) as Element
}
