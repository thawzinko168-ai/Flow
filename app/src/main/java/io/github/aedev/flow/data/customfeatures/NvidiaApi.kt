package io.github.aedev.flow.data.customfeatures

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "NvidiaApi"

/** NVIDIA's inference API base; BYOK credential comes from the injected client. */
private const val BASE_URL = "https://integrate.api.nvidia.com/v1"

/** Reasoning models burn tokens on [reasoning_content], so definitions need room (T5). */
private const val MAX_TOKENS = 1000

private const val JSON_MEDIA = "application/json"

private val json =
    Json {
        ignoreUnknownKeys = true
    }

/**
 * BYOK NVIDIA client. The API key is never stored here: the caller (the view model, reading it
 * from [CustomFeaturesStore]) passes it per request and it rides along as a Bearer header.
 * This class only knows the base URL and the wire format.
 */
@Singleton
class NvidiaApi
    @Inject
    constructor(
        private val httpClient: OkHttpClient,
    ) {
        /** Lists every model the account can see; any failure falls back to an empty list. */
        suspend fun listModels(apiKey: String): List<NvidiaModel> =
            withContext(Dispatchers.IO) {
                try {
                    val request =
                        Request
                            .Builder()
                            .url("$BASE_URL/models")
                            .header("Authorization", "Bearer $apiKey")
                            .build()
                    httpClient.newCall(request).execute().use { response ->
                        if (!response.isSuccessful) {
                            Log.w(TAG, "Models request failed: HTTP ${response.code}")
                            return@withContext emptyList()
                        }
                        val body = response.body?.string().orEmpty()
                        runCatching { json.decodeFromString<ModelsResponse>(body) }
                            .getOrElse { error ->
                                Log.w(TAG, "Models response unreadable: ${error.message}")
                                return@withContext emptyList()
                            }.data
                            .map { NvidiaModel(id = it.id, ownedBy = it.ownedBy) }
                    }
                } catch (error: Exception) {
                    Log.w(TAG, "Models request failed: ${error.message}")
                    emptyList()
                }
            }

        /**
         * Asks the model to define [word], optionally in the light of [sentence].
         *
         * Branching is HTTP-code first, never parse-then-decide (T4): 2xx parses the completion,
         * 403 is an auth failure (T3), 404 is a model that cannot serve chat (T2) and anything else
         * is an unclassified error.
         */
        suspend fun defineWord(
            word: String,
            sentence: String?,
            model: String,
            apiKey: String,
        ): DefinitionResult =
            withContext(Dispatchers.IO) {
                val request =
                    Request
                        .Builder()
                        .url("$BASE_URL/chat/completions")
                        .header("Authorization", "Bearer $apiKey")
                        .post(buildRequestBody(word, sentence, model).toRequestBody(JSON_MEDIA.toMediaType()))
                        .build()
                try {
                    httpClient.newCall(request).execute().use { response ->
                        when (response.code) {
                            200 -> parseDefinition(response)
                            403 -> DefinitionResult.Unauthorized(parseDetail(response))
                            404 -> DefinitionResult.ModelNotFound(model)
                            else -> DefinitionResult.HttpError(response.code, parseDetail(response))
                        }
                    }
                } catch (error: Exception) {
                    DefinitionResult.NetworkError(error.message ?: error.javaClass.simpleName)
                }
            }

        private fun parseDefinition(response: Response): DefinitionResult {
            val body = response.body?.string().orEmpty()
            val parsed =
                runCatching { json.decodeFromString<ChatCompletionResponse>(body) }
                    .getOrNull()
                    ?: return DefinitionResult.HttpError(response.code, "unreadable response body")
            val choice = parsed.choices.firstOrNull()
            val content = choice?.message?.content?.takeIf { it.isNotBlank() }
            return if (content != null) {
                DefinitionResult.Success(content)
            } else {
                // T1: reasoning models burn tokens on reasoning_content; content stays null on a
                // truncated answer, so this is not a success.
                DefinitionResult.EmptyContent(choice?.finishReason)
            }
        }

        private fun parseDetail(response: Response): String? =
            runCatching {
                json.decodeFromString<ErrorResponse>(response.body?.string().orEmpty()).detail
            }.getOrNull()?.takeIf { it.isNotBlank() }

        private fun buildRequestBody(
            word: String,
            sentence: String?,
            model: String,
        ): String =
            json.encodeToString(
                ChatRequest.serializer(),
                ChatRequest(
                    model = model,
                    messages = listOf(ChatMessage(role = "user", content = prompt(word, sentence))),
                    max_tokens = MAX_TOKENS,
                ),
            )

        private fun prompt(
            word: String,
            sentence: String?,
        ): String =
            if (sentence.isNullOrBlank()) {
                "You are a dictionary. Define the word \"$word\". " +
                    "If no sentence is given, define the word on its own. " +
                    "Reply with a single short definition (1-2 sentences, plain text, no preamble, no markdown)."
            } else {
                "You are a dictionary. Define the word \"$word\" as it is used in the sentence: \"$sentence\". " +
                    "If no sentence is given, define the word on its own. " +
                    "Reply with a single short definition (1-2 sentences, plain text, no preamble, no markdown)."
            }
    }

@Serializable
private data class ModelsResponse(
    val data: List<ModelEntry> = emptyList(),
)

@Serializable
private data class ModelEntry(
    val id: String = "",
    @SerialName("owned_by") val ownedBy: String = "",
)

@Serializable
private data class ChatRequest(
    val model: String,
    val messages: List<ChatMessage>,
    val max_tokens: Int,
)

@Serializable
private data class ChatMessage(
    val role: String,
    val content: String,
)

@Serializable
private data class ChatCompletionResponse(
    val choices: List<Choice> = emptyList(),
)

@Serializable
private data class Choice(
    val message: Message? = null,
    @SerialName("finish_reason") val finishReason: String? = null,
)

@Serializable
private data class Message(
    val content: String? = null,
)

@Serializable
private data class ErrorResponse(
    val detail: String? = null,
)

/** One model the user can see, flattened from the models list. */
data class NvidiaModel(
    val id: String,
    val ownedBy: String,
)

/** The outcomes of a definition request; every branch is a distinct, honest result. */
sealed interface DefinitionResult {
    data class Success(
        val text: String,
    ) : DefinitionResult

    data class Unauthorized(
        val detail: String?,
    ) : DefinitionResult

    data class ModelNotFound(
        val model: String,
    ) : DefinitionResult

    data class EmptyContent(
        val finishReason: String?,
    ) : DefinitionResult

    data class HttpError(
        val code: Int,
        val detail: String?,
    ) : DefinitionResult

    data class NetworkError(
        val message: String,
    ) : DefinitionResult
}
