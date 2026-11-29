package com.example.mcp

import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import tools.jackson.databind.JsonNode
import tools.jackson.databind.ObjectMapper
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.file.Files
import java.nio.file.Path
import java.time.Duration
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ConversationNoteMcpTests {
    @LocalServerPort
    private var port: Int = 0

    @Autowired
    private lateinit var mapper: ObjectMapper

    companion object {
        @TempDir
        @JvmField
        var directory: Path? = null

        @DynamicPropertySource
        @JvmStatic
        fun properties(registry: DynamicPropertyRegistry) {
            registry.add("conversation.notes.directory") { directory!!.toString() }
        }
    }

    @Test
    fun `MCP client can discover and save a note and invalid input is rejected`() {
        val client = HttpClient.newHttpClient()
        var session: String? = null

        fun request(body: String): HttpResponse<String> {
            val builder = HttpRequest.newBuilder(URI("http://127.0.0.1:$port/mcp"))
                .timeout(Duration.ofSeconds(10))
                .header("Content-Type", "application/json")
                .header("Accept", "application/json, text/event-stream")
                .header("MCP-Protocol-Version", "2025-03-26")
            session?.let { builder.header("Mcp-Session-Id", it) }
            return client.send(builder.POST(HttpRequest.BodyPublishers.ofString(body)).build(),
                HttpResponse.BodyHandlers.ofString())
        }

        fun result(response: HttpResponse<String>): JsonNode {
            assertEquals(200, response.statusCode(), response.body())
            val body = response.body()
            val json = if (body.trimStart().startsWith("{")) body else
                body.lineSequence().first { it.startsWith("data:") }.removePrefix("data:").trim()
            return mapper.readTree(json).path("result")
        }

        val initialized = request("""{"jsonrpc":"2.0","id":1,"method":"initialize","params":{"protocolVersion":"2025-03-26","capabilities":{},"clientInfo":{"name":"test","version":"1.0"}}}""")
        assertEquals("conversation-notes", result(initialized).path("serverInfo").path("name").asText())
        session = initialized.headers().firstValue("Mcp-Session-Id").orElseThrow()
        assertTrue(request("""{"jsonrpc":"2.0","method":"notifications/initialized"}""").statusCode() in 200..299)

        val tools = result(request("""{"jsonrpc":"2.0","id":2,"method":"tools/list"}""")).path("tools")
        val tool = tools.first { it.path("name").asText() == "save_conversation_note" }
        assertEquals(setOf("topic", "category", "content"),
            tool.path("inputSchema").path("required").iterator().asSequence().map { it.asText() }.toSet())

        val saved = result(request("""{"jsonrpc":"2.0","id":3,"method":"tools/call","params":{"name":"save_conversation_note","arguments":{"topic":"Kotlin null 안전성","category":"개발","content":"nullable 타입은 ?로 표시한다."}}}"""))
        assertFalse(saved.path("isError").asBoolean(), saved.toString())
        val payload = mapper.readTree(saved.path("content")[0].path("text").asText())
        val stored = mapper.readTree(Files.readString(directory!!.resolve("${payload.path("id").asText()}.json")))
        assertEquals("nullable 타입은 ?로 표시한다.", stored.path("note").path("content").asText())

        val invalid = result(request("""{"jsonrpc":"2.0","id":4,"method":"tools/call","params":{"name":"save_conversation_note","arguments":{"topic":" ","category":"개발","content":"내용"}}}"""))
        assertTrue(invalid.path("isError").asBoolean())
        Files.list(directory!!).use { assertEquals(1L, it.count()) }
    }
}
