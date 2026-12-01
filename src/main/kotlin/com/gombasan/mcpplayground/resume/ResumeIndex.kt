package com.gombasan.mcpplayground.resume

import org.springframework.ai.embedding.EmbeddingModel
import org.springframework.ai.vectorstore.SearchRequest
import org.springframework.ai.vectorstore.SimpleVectorStore
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING

class ResumeIndex(
    private val embeddingModel: EmbeddingModel,
    private val documentsDirectory: Path,
    private val indexFile: Path,
) {
    private var store = newStore().also { if (Files.exists(indexFile)) it.load(indexFile.toFile()) }
    private var indexed = Files.exists(indexFile)

    private fun newStore() = SimpleVectorStore.builder(embeddingModel).build()

    /** 전체를 새로 만들고 저장이 끝난 경우에만 교체해 실패 시 기존 검색 데이터를 유지합니다. */
    @Synchronized
    fun rebuild(): ResumeIndexResult {
        val documents = ResumeDocumentLoader().load(documentsDirectory)
        val replacement = newStore()
        replacement.add(documents)
        val target = indexFile.toAbsolutePath()
        Files.createDirectories(target.parent)
        val temporary = Files.createTempFile(target.parent, ".resume-index-", ".tmp")
        try {
            replacement.save(temporary.toFile())
            Files.move(temporary, target, ATOMIC_MOVE, REPLACE_EXISTING)
        } finally {
            Files.deleteIfExists(temporary)
        }
        store = replacement
        indexed = true
        return ResumeIndexResult(documents.map { it.metadata.getValue("source").toString() }.distinct().size, documents.size)
    }

    @Synchronized
    fun search(query: String, topK: Int = 5, minimumScore: Double = 0.3): List<ResumeMatch> {
        require(query.isNotBlank()) { "검색 질문은 비어 있을 수 없습니다." }
        require(topK in 1..20) { "topK는 1부터 20 사이여야 합니다." }
        require(minimumScore.isFinite() && minimumScore in 0.0..1.0) { "minimumScore는 0부터 1 사이여야 합니다." }
        check(indexed) { "먼저 index_resume_documents를 호출해 이력서를 등록해 주세요." }
        return store.similaritySearch(
            SearchRequest.builder().query(query.trim()).topK(topK).similarityThreshold(minimumScore).build(),
        ).map { ResumeMatch(it.id, it.text.orEmpty(), it.metadata, it.score) }
    }
}

data class ResumeIndexResult(val fileCount: Int, val chunkCount: Int)
data class ResumeMatch(val id: String, val content: String, val metadata: Map<String, Any>, val score: Double?)
