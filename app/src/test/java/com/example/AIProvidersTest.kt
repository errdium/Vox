package com.example

import com.example.data.providers.AIException
import com.example.data.providers.custom.CustomProvider
import com.example.data.providers.opencode.OpenCodeZenProvider
import com.example.data.providers.openrouter.OpenRouterProvider
import com.example.domain.ai.AIError
import com.example.domain.ai.AIMessage
import com.example.domain.ai.AIParameters
import com.example.domain.ai.AIRequest
import com.example.domain.ai.AIRole
import com.example.domain.ai.ApiProtocol
import com.example.domain.ai.ModelDiscoveryResult
import com.example.domain.ai.ProviderConfig
import com.example.domain.ai.ProviderPresetType
import kotlinx.coroutines.test.runTest
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AIProvidersTest {

    private fun mockClient(handler: (Request) -> Pair<Int, String>): OkHttpClient {
        return OkHttpClient.Builder()
            .addInterceptor(Interceptor { chain ->
                val req = chain.request()
                val (code, body) = handler(req)
                Response.Builder()
                    .request(req)
                    .protocol(Protocol.HTTP_1_1)
                    .code(code)
                    .message(if (code in 200..299) "OK" else "Error")
                    .body(body.toResponseBody("application/json; charset=utf-8".toMediaType()))
                    .build()
            })
            .build()
    }

    @Test
    fun `OpenRouterProvider parses models catalog with pricing, context length, and modalities`() = runTest {
        val sampleCatalog = """
            {
              "data": [
                {
                  "id": "openai/gpt-4.1-mini",
                  "name": "GPT-4.1 Mini",
                  "description": "Fast multimodal chat model",
                  "context_length": 1047576,
                  "architecture": {
                    "input_modalities": ["text", "image"],
                    "output_modalities": ["text"]
                  },
                  "pricing": {
                    "prompt": "0.0000004",
                    "completion": "0.0000016"
                  },
                  "top_provider": {
                    "max_completion_tokens": 32768
                  },
                  "supported_parameters": ["temperature", "max_tokens"]
                },
                {
                  "id": "example/image-only-gen",
                  "name": "Image Generator",
                  "architecture": {
                    "input_modalities": ["text"],
                    "output_modalities": ["image"]
                  }
                }
              ]
            }
        """.trimIndent()

        var capturedUrl = ""
        var capturedAuth = ""
        val provider = OpenRouterProvider(
            mockClient { req ->
                capturedUrl = req.url.toString()
                capturedAuth = req.header("Authorization").orEmpty()
                200 to sampleCatalog
            }
        )

        val result = provider.fetchModels("or-test-key")
        assertTrue(result is ModelDiscoveryResult.Success)
        val models = (result as ModelDiscoveryResult.Success).models
        assertEquals(1, models.size) // image-only filtered out
        val model = models.first()
        assertEquals("openai/gpt-4.1-mini", model.id)
        assertEquals("GPT-4.1 Mini", model.name)
        assertEquals(1047576, model.contextLength)
        assertEquals(32768, model.maxOutputTokens)
        assertEquals(listOf("text", "image"), model.inputModalities)
        assertEquals("https://openrouter.ai/api/v1/models", capturedUrl)
        assertEquals("Bearer or-test-key", capturedAuth)
    }

    @Test
    fun `OpenRouterProvider maps 401 to InvalidApiKey and executes chat completions`() = runTest {
        val failProvider = OpenRouterProvider(
            mockClient { _ -> 401 to """{"error":{"message":"Invalid token"}}""" }
        )
        val errRes = failProvider.fetchModels("bad-key")
        assertTrue(errRes is ModelDiscoveryResult.Error)
        assertTrue((errRes as ModelDiscoveryResult.Error).error is AIError.InvalidApiKey)

        val okProvider = OpenRouterProvider(
            mockClient { req ->
                assertTrue(req.url.toString().endsWith("/chat/completions"))
                200 to """
                    {
                      "choices": [
                        { "message": { "role": "assistant", "content": "Привет!" }, "finish_reason": "stop" }
                      ],
                      "usage": { "prompt_tokens": 12, "completion_tokens": 3 }
                    }
                """.trimIndent()
            }
        )
        val comp = okProvider.complete(
            AIRequest(
                modelId = "openai/gpt-4.1-mini",
                messages = listOf(AIMessage(AIRole.USER, "Hi")),
                parameters = AIParameters(stream = false)
            ),
            apiKey = "or-valid-key"
        )
        assertTrue(comp.isSuccess)
        assertEquals("Привет!", comp.getOrNull()?.text)
        assertEquals(12, comp.getOrNull()?.promptTokens)
    }

    @Test
    fun `OpenCodeZenProvider reports UnsupportedEndpoint on 404 without inventing models and supports Responses API`() = runTest {
        var capturedRequestBody = ""
        val provider = OpenCodeZenProvider(
            mockClient { req ->
                if (req.url.toString().endsWith("/models")) {
                    404 to """{"error":{"message":"Not found"}}"""
                } else {
                    val buf = Buffer()
                    req.body?.writeTo(buf)
                    capturedRequestBody = buf.readUtf8()
                    200 to """
                        {
                          "status": "completed",
                          "output": [
                            {
                              "type": "message",
                              "content": [
                                { "type": "output_text", "text": "Hello from Zen" }
                              ]
                            }
                          ],
                          "usage": { "input_tokens": 9, "output_tokens": 4 }
                        }
                    """.trimIndent()
                }
            }
        )

        val modelsRes = provider.fetchModels("zen-key")
        assertTrue(modelsRes is ModelDiscoveryResult.Error)
        assertTrue((modelsRes as ModelDiscoveryResult.Error).error is AIError.UnsupportedEndpoint)

        val completion = provider.complete(
            AIRequest(
                modelId = "manual-zen-model",
                systemPrompt = "Translate accurately",
                messages = listOf(AIMessage(AIRole.USER, "Привет")),
                parameters = AIParameters(stream = false)
            ),
            apiKey = "zen-key"
        )
        assertTrue(completion.isSuccess)
        assertEquals("Hello from Zen", completion.getOrNull()?.text)
        assertTrue(capturedRequestBody.contains("\"instructions\":\"Translate accurately\""))
        assertTrue(capturedRequestBody.contains("\"model\":\"manual-zen-model\""))
    }

    @Test
    fun `CustomProvider sends custom headers and routes Responses vs Chat Completions endpoints`() = runTest {
        var capturedUrl = ""
        var capturedHeader = ""
        val customConfig = ProviderConfig(
            id = "custom_local",
            displayName = "My Gateway",
            presetType = ProviderPresetType.CUSTOM,
            baseUrl = "https://gateway.example.com/v1",
            protocol = ApiProtocol.OPENAI_RESPONSES_API,
            customHeaders = mapOf("X-Custom-Header" to "vox-123"),
            isBuiltIn = false
        )
        val provider = CustomProvider(
            mockClient { req ->
                capturedUrl = req.url.toString()
                capturedHeader = req.header("X-Custom-Header").orEmpty()
                200 to """{"output_text":"Gateway OK"}"""
            },
            config = customConfig
        )

        val res = provider.complete(
            AIRequest(
                modelId = "custom-model",
                messages = listOf(AIMessage(AIRole.USER, "Test")),
                parameters = AIParameters(stream = false)
            ),
            apiKey = "secret-token"
        )
        assertTrue(res.isSuccess)
        assertEquals("Gateway OK", res.getOrNull()?.text)
        assertEquals("https://gateway.example.com/v1/responses", capturedUrl)
        assertEquals("vox-123", capturedHeader)

        val errRes = CustomProvider(
            mockClient { _ -> 429 to """{"error":{"message":"Slow down"}}""" },
            customConfig
        ).complete(
            AIRequest(modelId = "m", messages = listOf(AIMessage(AIRole.USER, "x"))),
            apiKey = "k"
        )
        assertTrue(errRes.isFailure)
        val exc = errRes.exceptionOrNull() as? AIException
        assertTrue(exc?.error is AIError.RateLimit)
    }
}
