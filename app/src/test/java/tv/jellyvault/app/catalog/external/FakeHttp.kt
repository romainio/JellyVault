package tv.jellyvault.app.catalog.external

import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import java.io.IOException

/** A canned answer: status, body and headers */
data class FakeResponse(
    val code: Int,
    val body: String = "",
    val headers: Map<String, String> = emptyMap(),
)

/**
 * Answers requests by the end of their path, records them; unknown paths get a 404
 */
class FakeHttp(
    var routes: Map<String, FakeResponse> = emptyMap(),
    var failWith: IOException? = null,
) : Interceptor {
    val requests = mutableListOf<Request>()

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        requests += request
        failWith?.let { throw it }
        val answer = routes.entries.firstOrNull { request.url.encodedPath.endsWith(it.key) }?.value ?: FakeResponse(404, "{}")
        return Response
            .Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(answer.code)
            .message("test")
            .apply { answer.headers.forEach { (k, v) -> header(k, v) } }
            .body(answer.body.toResponseBody("application/json".toMediaType()))
            .build()
    }

    fun client(): OkHttpClient = OkHttpClient.Builder().addInterceptor(this).build()
}

fun fixture(path: String): String = FakeHttp::class.java.getResource("/$path")!!.readText()
