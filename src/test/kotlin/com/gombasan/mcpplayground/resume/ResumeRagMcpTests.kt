package com.gombasan.mcpplayground.resume

import com.sun.net.httpserver.HttpServer
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.Test
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import tools.jackson.databind.ObjectMapper
import java.net.InetSocketAddress
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.file.Files
import java.time.Duration
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = ["spring.profiles.active=rag"])
class ResumeRagMcpTests {
    @LocalServerPort
    private var port = 0

    companion object {
        private val directory = Files.createTempDirectory("resume-rag-mcp-")
        private val apiCalls = AtomicInteger()
        private val mapper = ObjectMapper()
        private val api = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
            createContext("/v1/embeddings") { exchange ->
                assertEquals("Bearer test-key", exchange.requestHeaders.getFirst("Authorization"))
                val body = mapper.readTree(exchange.requestBody.readBytes())
                assertEquals("text-embedding-3-small", body.path("model").asText())
                apiCalls.incrementAndGet()
                val input = body.path("input")
                val texts = if (input.isArray) input.iterator().asSequence().map { it.asText() }.toList() else listOf(input.asText())
                val data = texts.mapIndexed { index, _ -> mapOf("object" to "embedding", "index" to index, "embedding" to listOf(1.0, 0.0)) }
                val response = mapper.writeValueAsBytes(mapOf("object" to "list", "data" to data,
                    "model" to "text-embedding-3-small", "usage" to mapOf("prompt_tokens" to 1, "total_tokens" to 1)))
                exchange.responseHeaders.add("Content-Type", "application/json")
                exchange.sendResponseHeaders(200, response.size.toLong())
                exchange.responseBody.use { it.write(response) }
            }
            start()
        }

        @DynamicPropertySource
        @JvmStatic
        fun properties(registry: DynamicPropertyRegistry) {
            registry.add("resume.rag.api-key") { "test-key" }
            registry.add("resume.rag.base-url") { "http://127.0.0.1:${api.address.port}/v1" }
            registry.add("resume.rag.documents-directory") { directory.resolve("resumes").toString() }
            registry.add("resume.rag.index-directory") { directory.resolve("index").toString() }
        }

        @AfterAll
        @JvmStatic
        fun cleanup() {
            api.stop(0)
            directory.toFile().deleteRecursively()
        }
    }

    @Test
    fun `MCP indexes local resumes through embedding API and returns source context`() {
        Files.createDirectories(directory.resolve("resumes"))
        Files.writeString(directory.resolve("resumes/backend.md"), "# API 성능 개선\n실행 계획을 분석해 응답 시간을 2130ms에서 667ms로 개선했다.")
        val client = HttpClient.newHttpClient()
        var session: String? = null
        var id = 0
        fun request(method: String, params: Map<String, Any> = emptyMap(), notification: Boolean = false): tools.jackson.databind.JsonNode {
            val body = mutableMapOf<String, Any>("jsonrpc" to "2.0", "method" to method, "params" to params)
            if (!notification) body["id"] = ++id
            val builder = HttpRequest.newBuilder(URI("http://127.0.0.1:$port/mcp"))
                .timeout(Duration.ofSeconds(20))
                .header("Content-Type", "application/json").header("Accept", "application/json, text/event-stream")
                .header("MCP-Protocol-Version", "2025-03-26")
            session?.let { builder.header("Mcp-Session-Id", it) }
            val response = client.send(builder.POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body))).build(),
                HttpResponse.BodyHandlers.ofString())
            assertTrue(response.statusCode() in 200..299, response.body())
            response.headers().firstValue("Mcp-Session-Id").ifPresent { session = it }
            if (notification) return mapper.createObjectNode()
            val text = response.body().let { value -> if (value.trimStart().startsWith("{")) value else
                value.lineSequence().first { it.startsWith("data:") }.removePrefix("data:").trim() }
            return mapper.readTree(text).path("result")
        }
        request("initialize", mapOf("protocolVersion" to "2025-03-26", "capabilities" to emptyMap<String, Any>(),
            "clientInfo" to mapOf("name" to "rag-test", "version" to "1")))
        request("notifications/initialized", notification = true)
        val tools = request("tools/list").path("tools").iterator().asSequence().toList()
        assertTrue(tools.any { it.path("name").asText() == "index_resume_documents" })
        val searchTool = tools.first { it.path("name").asText() == "search_resume_experiences" }
        assertEquals(listOf("query"), searchTool.path("inputSchema").path("required").iterator().asSequence().map { it.asText() }.toList())
        fun call(name: String, arguments: Map<String, Any> = emptyMap()) = request("tools/call", mapOf("name" to name, "arguments" to arguments))
        assertEquals(0, apiCalls.get())
        val beforeIndex = call("search_resume_experiences", mapOf("query" to "성능 개선"))
        assertTrue(beforeIndex.path("isError").asBoolean())
        val indexed = call("index_resume_documents")
        assertFalse(indexed.path("isError").asBoolean(), indexed.toString())
        assertEquals(1, mapper.readTree(indexed.path("content")[0].path("text").asText()).path("fileCount").asInt())
        val searched = call("search_resume_experiences", mapOf("query" to "성능 개선"))
        assertFalse(searched.path("isError").asBoolean(), searched.toString())
        val match = mapper.readTree(searched.path("content")[0].path("text").asText())[0]
        assertTrue("667ms" in match.path("content").asText())
        assertEquals("backend.md", match.path("metadata").path("source").asText())
        assertTrue(apiCalls.get() >= 2)
    }
}
