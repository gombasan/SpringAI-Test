package com.gombasan.mcpplayground.resume

import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.springframework.ai.document.Document
import org.springframework.ai.embedding.Embedding
import org.springframework.ai.embedding.EmbeddingModel
import org.springframework.ai.embedding.EmbeddingRequest
import org.springframework.ai.embedding.EmbeddingResponse
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class ResumeIndexTests {
    @TempDir
    lateinit var directory: Path

    // 검색 품질 평가가 아닌 인덱스 생명주기 검증용 결정적 벡터입니다.
    private class TestEmbeddingModel : EmbeddingModel {
        var fail = false
        var calls = 0
        override fun embed(document: Document): FloatArray = embed(document.text.orEmpty())
        override fun call(request: EmbeddingRequest): EmbeddingResponse {
            calls++
            check(!fail) { "임베딩 API 실패" }
            return EmbeddingResponse(request.instructions.mapIndexed { index, text ->
                Embedding(if ("성능" in text) floatArrayOf(1f, 0f) else floatArrayOf(0f, 1f), index)
            })
        }
    }

    @Test
    fun `rebuild persists source context and replaces updated and removed documents`() {
        val input = Files.createDirectory(directory.resolve("resumes"))
        val file = directory.resolve("index/store.json")
        Files.writeString(input.resolve("backend.md"), "# 백엔드 경력\n성능 개선: API 응답 시간을 2130ms에서 667ms로 단축했다.")
        Files.writeString(input.resolve("hr.txt"), "HR 시스템을 개발해 구독 비용을 제거했다.")
        val model = TestEmbeddingModel()
        val index = ResumeIndex(model, input, file)
        assertFailsWith<IllegalStateException> { index.search("성능") }
        assertEquals(ResumeIndexResult(2, 2), index.rebuild())
        val match = index.search("성능", minimumScore = 0.9).single()
        assertEquals("backend.md", match.metadata["source"])
        assertTrue("667ms" in match.content)
        val callsBeforeLoad = model.calls
        val reloaded = ResumeIndex(model, input, file)
        assertEquals(callsBeforeLoad, model.calls)
        assertEquals(match.id, reloaded.search("성능", minimumScore = 0.9).single().id)

        Files.delete(input.resolve("hr.txt"))
        Files.writeString(input.resolve("backend.md"), "성능 개선: API 응답 시간을 500ms로 단축했다.")
        assertEquals(ResumeIndexResult(1, 1), reloaded.rebuild())
        assertTrue("500ms" in reloaded.search("성능").single().content)
        assertTrue(reloaded.search("HR", minimumScore = 0.9).isEmpty())
        assertEquals(ResumeIndexResult(1, 1), reloaded.rebuild())
        assertEquals(1, reloaded.search("성능").size)
    }

    @Test
    fun `failed rebuild preserves previous persisted and in memory index`() {
        val input = Files.createDirectory(directory.resolve("resumes"))
        val file = directory.resolve("store.json")
        Files.writeString(input.resolve("resume.txt"), "성능 개선 경험")
        val model = TestEmbeddingModel()
        val index = ResumeIndex(model, input, file)
        index.rebuild()
        val before = Files.readString(file)
        Files.writeString(input.resolve("resume.txt"), "새로운 성능 개선 경험")
        model.fail = true
        assertFailsWith<IllegalStateException> { index.rebuild() }
        assertEquals(before, Files.readString(file))
        model.fail = false
        assertEquals("성능 개선 경험", index.search("성능").single().content)
        Files.delete(input.resolve("resume.txt"))
        assertFailsWith<IllegalArgumentException> { index.rebuild() }
        assertEquals(before, Files.readString(file))
        assertFailsWith<IllegalArgumentException> { index.search(" ") }
        assertFailsWith<IllegalArgumentException> { index.search("성능", topK = 0) }
        assertFailsWith<IllegalArgumentException> { index.search("성능", minimumScore = Double.NaN) }
    }
}
