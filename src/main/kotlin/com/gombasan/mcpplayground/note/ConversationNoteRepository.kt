package com.gombasan.mcpplayground.note

import com.gombasan.mcpplayground.domain.ConversationNote
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Repository
import tools.jackson.databind.ObjectMapper
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.util.UUID

@Repository
class ConversationNoteRepository(
    private val objectMapper: ObjectMapper,
    @Value("\${conversation.notes.directory:./data/notes}") directory: String,
) {
    private val directory: Path = Path.of(directory)

    fun save(note: ConversationNote): SavedConversationNote {
        val saved = SavedConversationNote(UUID.randomUUID().toString(), note)
        Files.createDirectories(directory)
        val target = directory.resolve("${saved.id}.json")
        val temporary = Files.createTempFile(directory, ".note-", ".tmp")
        try {
            Files.writeString(
                temporary,
                objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(saved),
            )
            Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE)
        } finally {
            Files.deleteIfExists(temporary)
        }
        return saved
    }
}

data class SavedConversationNote(val id: String, val note: ConversationNote)
