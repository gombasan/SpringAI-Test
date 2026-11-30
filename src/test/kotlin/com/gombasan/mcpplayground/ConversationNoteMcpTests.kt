package com.gombasan.mcpplayground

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
            registry.add("job.postings.directory") { directory!!.resolve("job-postings").toString() }
        }
    }

    private inner class McpSession {
        val client = HttpClient.newHttpClient()
        private var session: String? = null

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

        init {
            val initialized = request("""{"jsonrpc":"2.0","id":1,"method":"initialize","params":{"protocolVersion":"2025-03-26","capabilities":{},"clientInfo":{"name":"test","version":"1.0"}}}""")
            assertEquals("conversation-notes", result(initialized).path("serverInfo").path("name").asText())
            session = initialized.headers().firstValue("Mcp-Session-Id").orElseThrow()
            assertTrue(request("""{"jsonrpc":"2.0","method":"notifications/initialized"}""").statusCode() in 200..299)
        }
    }

    @Test
    fun `MCP client can discover and save a note and invalid input is rejected`() = with(McpSession()) {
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
        Files.list(directory!!).use { files -> assertEquals(1L, files.filter(Files::isRegularFile).count()) }
    }

    @Test
    fun `MCP saves one posting and appends reviews across calls`() = with(McpSession()) {
        val empty = result(request(
            """{"jsonrpc":"2.0","id":0,"method":"tools/call","params":{"name":"list_job_postings","arguments":{}}}""",
        ))
        assertFalse(empty.path("isError").asBoolean(), empty.toString())
        assertEquals(0, mapper.readTree(empty.path("content")[0].path("text").asText()).size())
        val tools = result(request("""{"jsonrpc":"2.0","id":2,"method":"tools/list"}""")).path("tools")
        val tool = tools.first { it.path("name").asText() == "save_job_posting" }
        val schema = tool.path("inputSchema")
        val required = schema.path("required").iterator().asSequence().map { it.asText() }.toSet()
        assertEquals(setOf("companyName", "title", "sourceUrl"), required)

        fun save(id: Int, additionalArguments: String = ""): JsonNode = result(request(
            """{"jsonrpc":"2.0","id":$id,"method":"tools/call","params":{"name":"save_job_posting","arguments":{"companyName":"Example","title":"백엔드 개발자","sourceUrl":"https://example.com/jobs/backend"$additionalArguments}}}""",
        ))

        fun posting(response: JsonNode): JsonNode {
            assertFalse(response.path("isError").asBoolean(), response.toString())
            return mapper.readTree(response.path("content")[0].path("text").asText())
        }

        val first = posting(save(3))
        assertEquals(0, first.path("notes").size())
        val reviewed = posting(save(4, """, "context":"첫 검토", "takeaway":"지원 후보", "openQuestions":["온콜이 있나요?"], "jobPlanetUrl":"https://www.jobplanet.co.kr/companies/123""""))
        val latest = posting(save(5, """, "context":"면접 준비", "takeaway":"Spring 경험 정리""""))
        assertEquals(first.path("id"), latest.path("id"))
        assertEquals(reviewed.path("notes")[0], latest.path("notes")[0])
        val contexts = latest.path("notes").iterator().asSequence().map { it.path("context").asText() }.toList()
        assertEquals(listOf("첫 검토", "면접 준비"), contexts)
        assertEquals("온콜이 있나요?", latest.path("notes")[0].path("openQuestions")[0].asText())
        assertEquals("https://www.jobplanet.co.kr/companies/123", latest.path("jobPlanetUrl").asText())
        assertTrue(save(6, """, "context":"결론이 없는 기록"""").path("isError").asBoolean())

        val names = tools.iterator().asSequence().map { it.path("name").asText() }.toList()
        assertTrue("list_job_postings" in names)
        assertTrue("get_job_posting" in names)
        val listed = posting(result(request(
            """{"jsonrpc":"2.0","id":7,"method":"tools/call","params":{"name":"list_job_postings","arguments":{}}}""",
        )))
        assertEquals(1, listed.size())
        assertEquals(first.path("id"), listed[0].path("id"))
        assertEquals(2, listed[0].path("noteCount").asInt())
        val detail = posting(result(request(
            """{"jsonrpc":"2.0","id":8,"method":"tools/call","params":{"name":"get_job_posting","arguments":{"id":"${first.path("id").asText()}"}}}""",
        )))
        assertEquals(latest, detail)
        val missing = result(request(
            """{"jsonrpc":"2.0","id":9,"method":"tools/call","params":{"name":"get_job_posting","arguments":{"id":"00000000-0000-0000-0000-000000000000"}}}""",
        ))
        assertTrue(missing.path("isError").asBoolean())
        val invalidId = result(request(
            """{"jsonrpc":"2.0","id":10,"method":"tools/call","params":{"name":"get_job_posting","arguments":{"id":"invalid"}}}""",
        ))
        assertTrue(invalidId.path("isError").asBoolean())

        Files.list(directory!!.resolve("job-postings")).use { files ->
            val saved = files.toList().single()
            assertEquals(latest, mapper.readTree(Files.readString(saved)))
        }
    }
}
