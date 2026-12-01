package com.gombasan.mcpplayground.resume

import org.springframework.ai.document.MetadataMode
import org.springframework.ai.embedding.EmbeddingModel
import org.springframework.ai.openai.OpenAiEmbeddingModel
import org.springframework.ai.openai.OpenAiEmbeddingOptions
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.context.annotation.Profile
import java.nio.file.Path
import java.security.MessageDigest
import java.util.HexFormat

@Configuration
@Profile("rag")
class ResumeRagConfiguration {
    @Bean
    fun resumeEmbeddingModel(
        @Value("\${resume.rag.api-key:}") apiKey: String,
        @Value("\${resume.rag.model:text-embedding-3-small}") model: String,
        @Value("\${resume.rag.base-url:https://api.openai.com/v1}") baseUrl: String,
    ): EmbeddingModel {
        require(apiKey.isNotBlank()) { "RAG 실행에는 OPENAI_API_KEY 환경변수가 필요합니다." }
        return OpenAiEmbeddingModel.builder().metadataMode(MetadataMode.NONE)
            .options(OpenAiEmbeddingOptions.builder().apiKey(apiKey).model(model).baseUrl(baseUrl).build())
            .build()
    }

    @Bean
    fun resumeIndex(
        resumeEmbeddingModel: EmbeddingModel,
        @Value("\${resume.rag.documents-directory:./data/resumes}") documentsDirectory: String,
        @Value("\${resume.rag.index-directory:./data/resume-index}") indexDirectory: String,
        @Value("\${resume.rag.model:text-embedding-3-small}") model: String,
    ): ResumeIndex {
        // 다른 모델의 벡터를 함께 검색하지 않도록 모델별 인덱스를 사용합니다.
        val fingerprint = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(model.toByteArray()))
        return ResumeIndex(resumeEmbeddingModel, Path.of(documentsDirectory), Path.of(indexDirectory, "$fingerprint.json"))
    }
}
