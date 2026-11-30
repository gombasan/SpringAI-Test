package com.gombasan.mcpplayground.domain

import java.time.Instant
import java.util.UUID

class JobPostingNote internal constructor(
    val id: UUID,
    val createdAt: Instant,
    val context: String,
    val takeaway: String,
    fitPoints: List<String> = emptyList(),
    concerns: List<String> = emptyList(),
    openQuestions: List<String> = emptyList(),
    nextActions: List<String> = emptyList(),
) {
    val fitPoints: List<String> = java.util.List.copyOf(fitPoints)
    val concerns: List<String> = java.util.List.copyOf(concerns)
    val openQuestions: List<String> = java.util.List.copyOf(openQuestions)
    val nextActions: List<String> = java.util.List.copyOf(nextActions)

    init {
        require(context.isNotBlank()) { "검토 맥락은 비어 있을 수 없습니다." }
        require(takeaway.isNotBlank()) { "검토 결론은 비어 있을 수 없습니다." }
        require(
            listOf(this.fitPoints, this.concerns, this.openQuestions, this.nextActions)
                .all { entries -> entries.all { it.isNotBlank() } },
        ) { "목록에 빈 항목을 넣을 수 없습니다." }
    }
}
