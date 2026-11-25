package io.github.degipe.youtubewhitelist.core.xtream

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.IOException

class XtreamApiServiceTest {

    private val creds = XtreamCredentials("http://example.test", "user", "pass")
    private val requested = mutableListOf<String>()

    private fun service(code: Int = 200, body: String): XtreamApiService {
        val client = OkHttpClient.Builder().addInterceptor(Interceptor { chain ->
            requested += chain.request().url.toString()
            Response.Builder()
                .request(chain.request())
                .protocol(Protocol.HTTP_1_1)
                .code(code)
                .message("test")
                .body(body.toResponseBody("application/json".toMediaType()))
                .build()
        }).build()
        return XtreamApiService(client, Json { ignoreUnknownKeys = true })
    }

    @Test
    fun `parses series categories`() = runTest {
        val svc = service(body = """[{"category_id":"12","category_name":"Desenhos","parent_id":0}]""")
        val result = svc.getSeriesCategories(creds)
        assertThat(result).containsExactly(XtreamSeriesCategory("12", "Desenhos"))
        assertThat(requested.single()).contains("action=get_series_categories")
    }

    @Test
    fun `parses series list with loose types`() = runTest {
        val svc = service(
            body = """[{"num":1,"name":"Bluey","series_id":99,"cover":"http://img/c.jpg",
                "plot":"Dogs","genre":"Kids","rating":"8.5","category_id":"12"},
                {"series_id":"100","name":"No Cover"}]"""
        )
        val result = svc.getSeries(creds, "12")
        assertThat(result).hasSize(2)
        assertThat(result[0]).isEqualTo(
            XtreamSeries("99", "Bluey", "http://img/c.jpg", "Dogs", "Kids", "12")
        )
        assertThat(result[1].seriesId).isEqualTo("100")
        assertThat(result[1].coverUrl).isEmpty()
        assertThat(requested.single()).contains("category_id=12")
    }

    @Test
    fun `parses series info episodes grouped by season`() = runTest {
        val svc = service(
            body = """{"info":{"name":"Bluey","cover":"http://img/c.jpg","plot":"Dogs"},
              "episodes":{
                "1":[{"id":"501","episode_num":1,"title":"Ep One","container_extension":"mp4","season":1,
                      "info":{"movie_image":"http://img/e1.jpg","duration_secs":420}}],
                "2":[{"id":"601","episode_num":"1","title":"S2 Ep","container_extension":"mkv","season":2,"info":[]}]
              }}"""
        )
        val detail = svc.getSeriesInfo(creds, "99")
        assertThat(detail.title).isEqualTo("Bluey")
        assertThat(detail.seasons.map { it.number }).containsExactly(1, 2).inOrder()
        val e1 = detail.seasons[0].episodes.single()
        assertThat(e1).isEqualTo(
            XtreamEpisode("501", 1, "Ep One", "mp4", "http://img/e1.jpg", 420)
        )
        val e2 = detail.seasons[1].episodes.single()
        assertThat(e2.container).isEqualTo("mkv")
        assertThat(e2.durationSecs).isEqualTo(0)
    }

    @Test
    fun `empty episodes array yields no seasons`() = runTest {
        val svc = service(body = """{"info":{"name":"X"},"episodes":[]}""")
        assertThat(svc.getSeriesInfo(creds, "1").seasons).isEmpty()
    }

    @Test
    fun `http error throws IOException without leaking password`() = runTest {
        val svc = service(code = 403, body = "")
        val e = runCatching { svc.getSeriesCategories(creds) }.exceptionOrNull()
        assertThat(e).isInstanceOf(IOException::class.java)
        assertThat(e!!.message).doesNotContain("pass")
    }

    @Test
    fun `non array body for categories throws IOException`() = runTest {
        val svc = service(body = """{"user_info":{"auth":0}}""")
        assertThrows(IOException::class.java) {
            kotlinx.coroutines.runBlocking { svc.getSeriesCategories(creds) }
        }
    }
}
