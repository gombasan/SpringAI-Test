package com.gombasan.mcpplayground.domain

/** AI와 나눈 대화에서 주제별로 남기고 싶은 내용을 정리한 기록. */
data class ConversationNote(
    val topic: String,
    val category: String,
    val content: String,
) {
    init {
        require(topic.isNotBlank()) { "주제는 비어 있을 수 없습니다." }
        require(category.isNotBlank()) { "분류는 비어 있을 수 없습니다." }
        require(content.isNotBlank()) { "저장할 내용은 비어 있을 수 없습니다." }
    }
}
