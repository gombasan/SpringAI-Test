package com.gombasan.mcpplayground.resume

import org.springframework.ai.document.Document
import org.springframework.ai.reader.pdf.PagePdfDocumentReader
import org.springframework.ai.reader.tika.TikaDocumentReader
import org.springframework.ai.transformer.splitter.TokenTextSplitter
import org.springframework.core.io.FileSystemResource
import java.nio.file.Files
import java.nio.file.Path
import java.util.UUID
import kotlin.io.path.extension

class ResumeDocumentLoader {
    private val splitter = TokenTextSplitter.builder()
        .withChunkSize(600).withChunkOverlap(80)
        .withMinChunkSizeChars(100).withMinChunkLengthToEmbed(1).build()

    fun load(directory: Path): List<Document> {
        require(Files.isDirectory(directory)) { "이력서 폴더를 찾을 수 없습니다: $directory" }
        val files = Files.list(directory).use { entries ->
            entries.filter { Files.isRegularFile(it) && it.extension.lowercase() in setOf("txt", "md", "pdf", "docx") }
                .sorted().toList()
        }
        require(files.isNotEmpty()) { "등록할 TXT, Markdown, PDF 또는 DOCX 이력서를 폴더에 넣어 주세요." }
        return files.flatMap { file ->
            val resource = FileSystemResource(file)
            val documents = when (file.extension.lowercase()) {
                "pdf" -> PagePdfDocumentReader(resource).get()
                "docx" -> TikaDocumentReader(resource).get()
                else -> listOf(Document(Files.readString(file)))
            }
            val chunks = documents.flatMap { document ->
                if (document.text.isNullOrBlank()) emptyList() else splitter.apply(listOf(document))
            }
            require(chunks.isNotEmpty()) { "텍스트를 추출할 수 없습니다: ${file.fileName}. 스캔 PDF는 OCR이 필요합니다." }
            chunks.mapIndexed { index, chunk ->
                val source = file.fileName.toString()
                val metadata = chunk.metadata.toMutableMap()
                metadata["source"] = source
                metadata["chunkIndex"] = index
                metadata["modifiedAt"] = Files.getLastModifiedTime(file).toInstant().toString()
                Document(
                    UUID.nameUUIDFromBytes("$source:$index:${chunk.text}".toByteArray()).toString(),
                    chunk.text!!,
                    metadata,
                )
            }
        }
    }
}
