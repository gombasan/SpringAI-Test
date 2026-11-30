package com.gombasan.mcpplayground.note

import com.gombasan.mcpplayground.domain.ConversationNote
import org.springframework.ai.mcp.annotation.McpTool
import org.springframework.ai.mcp.annotation.McpToolParam
import org.springframework.stereotype.Component

@Component
class ConversationNoteTools(private val repository: ConversationNoteRepository) {

    @McpTool(
        name = "save_conversation_note",
        description = "사용자가 AI와 나눈 대화 내용을 저장해 달라고 요청했을 때 사용합니다. " +
            "대화에서 주제, 분류, 사용자가 남기고 싶은 내용을 정리하여 저장합니다.",
    )
    fun saveConversationNote(
        @McpToolParam(description = "저장할 대화의 주제") topic: String,
        @McpToolParam(description = "주제의 분류. 예: Kotlin, 개발, 아이디어") category: String,
        @McpToolParam(description = "사용자가 저장하고 싶어 하는 실제 내용") content: String,
    ): SavedConversationNote {
        return repository.save(ConversationNote(topic, category, content))
    }
}
