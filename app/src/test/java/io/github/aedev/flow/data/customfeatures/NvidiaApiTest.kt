package io.github.aedev.flow.data.customfeatures

import android.util.Log
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import kotlinx.coroutines.test.runTest
import okhttp3.Call
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.io.IOException

class NvidiaApiTest {
    private val httpClient = mockk<OkHttpClient>()
    private val mockedCall = mockk<Call>()
    private val api = NvidiaApi(httpClient)

    @Before
    fun setUp() {
        mockkStatic(Log::class)
        every { Log.w(any(), any<String>()) } returns 0
    }

    @After
    fun tearDown() = unmockkAll()

    private fun response(
        code: Int,
        body: String,
    ): Response {
        val request = Request.Builder().url("https://integrate.api.nvidia.com/v1/chat/completions").build()
        return Response
            .Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(code)
            .message("message")
            .body(body.toResponseBody("application/json".toMediaType()))
            .build()
    }

    private fun stubReply(
        code: Int,
        body: String,
    ) {
        every { httpClient.newCall(any<Request>()) } returns mockedCall
        every { mockedCall.execute() } returns response(code, body)
    }

    private fun requestBodyOf(request: Request): String {
        val buffer = Buffer()
        request.body?.writeTo(buffer)
        return buffer.readUtf8()
    }

    @Test
    fun `listModels parses the documented shape`() =
        runTest {
            stubReply(
                200,
                """{"object":"list","data":[{"id":"bigcode/starcoder2-15b","object":"model","created":123,"owned_by":"bigcode"},{"id":"meta/llama-3.1-8b-instruct","object":"model","created":124,"owned_by":"meta"}]}""",
            )

            val models = api.listModels("test-key")

            assertThat(models)
                .containsExactly(
                    NvidiaModel("bigcode/starcoder2-15b", "bigcode"),
                    NvidiaModel("meta/llama-3.1-8b-instruct", "meta"),
                ).inOrder()
        }

    @Test
    fun `defineWord returns Success for a 200 with content`() =
        runTest {
            stubReply(
                200,
                """{"id":"chatcmpl-1","object":"chat.completion","created":123,"model":"nvidia/nemotron-3.5-lightning-30b-a3b","choices":[{"message":{"role":"assistant","content":"Is the present indicative form used for both.","reasoning_content":"thinking","refusal":null},"finish_reason":"stop"}],"usage":{"total_tokens":396}}""",
            )

            val result = api.defineWord("are", null, "nvidia/nemotron-3.5-lightning-30b-a3b", "test-key")

            assertThat(result).isEqualTo(
                DefinitionResult.Success("Is the present indicative form used for both."),
            )
        }

    @Test
    fun `defineWord returns EmptyContent when content is null`() =
        runTest {
            stubReply(
                200,
                """{"id":"chatcmpl-1","choices":[{"message":{"role":"assistant","content":null,"reasoning_content":"a long chain of thought","refusal":null},"finish_reason":"length"}]}""",
            )

            val result = api.defineWord("are", null, "nvidia/nemotron-3.5-lightning-30b-a3b", "test-key")

            assertThat(result).isEqualTo(DefinitionResult.EmptyContent("length"))
        }

    @Test
    fun `defineWord maps 403 to Unauthorized`() =
        runTest {
            stubReply(403, """{"status":403,"title":"Forbidden","detail":"Authorization failed"}""")

            val result = api.defineWord("are", null, "nvidia/nemotron-3.5-lightning-30b-a3b", "test-key")

            assertThat(result).isInstanceOf(DefinitionResult.Unauthorized::class.java)
            assertThat((result as DefinitionResult.Unauthorized).detail).isEqualTo("Authorization failed")
        }

    @Test
    fun `defineWord maps 404 to ModelNotFound`() =
        runTest {
            stubReply(404, """{"status":404,"title":"Not Found","detail":"Model not found"}""")

            val result = api.defineWord("are", null, "google/gemma-3-4b-it", "test-key")

            assertThat(result).isEqualTo(DefinitionResult.ModelNotFound("google/gemma-3-4b-it"))
        }

    @Test
    fun `defineWord maps an unparseable 500 to HttpError`() =
        runTest {
            stubReply(500, "this is not json at all")

            val result = api.defineWord("are", null, "nvidia/nemotron-3.5-lightning-30b-a3b", "test-key")

            assertThat(result).isInstanceOf(DefinitionResult.HttpError::class.java)
            assertThat((result as DefinitionResult.HttpError).code).isEqualTo(500)
        }

    @Test
    fun `defineWord maps a thrown IOException to NetworkError`() =
        runTest {
            every { httpClient.newCall(any<Request>()) } throws IOException("boom")

            val result = api.defineWord("are", null, "nvidia/nemotron-3.5-lightning-30b-a3b", "test-key")

            assertThat(result).isInstanceOf(DefinitionResult.NetworkError::class.java)
            assertThat((result as DefinitionResult.NetworkError).message).isEqualTo("boom")
        }

    @Test
    fun `models response with unknown extra fields still parses`() =
        runTest {
            stubReply(
                200,
                """{"object":"list","data":[{"id":"bigcode/starcoder2-15b","object":"model","created":123,"owned_by":"bigcode","pricing":"free"},{"id":"meta/llama-3.1-8b-instruct","owned_by":"meta","context_length":8192,"custom_field":{"nested":true}}]}""",
            )

            val models = api.listModels("test-key")

            assertThat(models)
                .containsExactly(
                    NvidiaModel("bigcode/starcoder2-15b", "bigcode"),
                    NvidiaModel("meta/llama-3.1-8b-instruct", "meta"),
                ).inOrder()
        }

    @Test
    fun `defineWord sends the fixed prompt and max token budget`() =
        runTest {
            val captured = mutableListOf<Request>()
            every { httpClient.newCall(any<Request>()) } answers {
                captured += firstArg<Request>()
                mockedCall
            }
            every { mockedCall.execute() } returns
                response(
                    200,
                    """{"choices":[{"message":{"content":"ok"},"finish_reason":"stop"}]}""",
                )

            api.defineWord("are", "I am well.", "nvidia/nemotron-3.5-lightning-30b-a3b", "test-key")

            val body = requestBodyOf(captured.single())
            assertThat(body).contains("\"max_tokens\":1000")
            assertThat(body).contains("\"model\":\"nvidia/nemotron-3.5-lightning-30b-a3b\"")
            assertThat(body)
                .contains(
                    """You are a dictionary. Define the word \"are\" as it is used in the sentence: \"I am well.\". If no sentence is given, define the word on its own. Reply with a single short definition (1-2 sentences, plain text, no preamble, no markdown).""",
                )
        }
}
