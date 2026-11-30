package com.gombasan.mcpplayground.job

import com.gombasan.mcpplayground.domain.JobPosting
import org.springframework.ai.mcp.annotation.McpTool
import org.springframework.ai.mcp.annotation.McpToolParam
import org.springframework.stereotype.Component
import java.net.URI
import java.time.LocalDate

@Component
class JobPostingTools(private val repository: JobPostingRepository) {
    @McpTool(
        name = "save_job_posting",
        description = "사용자가 채용공고나 그 공고에 대해 나눈 대화를 저장해 달라고 할 때 사용합니다. " +
            "검색할 수 있으면 해당 회사의 잡플래닛 기업 페이지를 찾아 일치가 확인된 링크만 전달합니다. " +
            "대화 정리를 요청했다면 검토 맥락과 결론을 함께 전달하고, 나머지 메모 항목은 대화에 나온 내용만 담습니다. " +
            "같은 원본 링크의 공고가 있으면 기존 공고에 새 검토 메모를 추가합니다.",
    )
    fun saveJobPosting(
        @McpToolParam(description = "공고에 표시된 회사명") companyName: String,
        @McpToolParam(description = "공고에 표시된 채용 제목") title: String,
        @McpToolParam(description = "개별 채용공고의 원본 URL") sourceUrl: String,
        @McpToolParam(description = "회사 일치를 확인한 잡플래닛 기업 페이지 URL", required = false) jobPlanetUrl: String?,
        @McpToolParam(description = "공고에 명시된 근무지", required = false) location: String?,
        @McpToolParam(description = "지원 마감일(YYYY-MM-DD). 상시 채용이나 채용 시 마감이면 생략", required = false) deadline: String?,
        @McpToolParam(description = "공고의 주요 업무와 지원 요건 요약", required = false) summary: String?,
        @McpToolParam(description = "대화에서 공고를 검토한 계기와 관점", required = false) context: String?,
        @McpToolParam(description = "대화에서 내린 결론이나 남길 핵심", required = false) takeaway: String?,
        @McpToolParam(description = "사용자의 경험이나 선호와 맞는 점", required = false) fitPoints: List<String>?,
        @McpToolParam(description = "지원 판단에 영향을 주는 우려", required = false) concerns: List<String>?,
        @McpToolParam(description = "아직 확인하지 못한 질문", required = false) openQuestions: List<String>?,
        @McpToolParam(description = "사용자가 하기로 한 다음 행동", required = false) nextActions: List<String>?,
    ): JobPosting {
        val hasNote = context != null || takeaway != null ||
            listOf(fitPoints, concerns, openQuestions, nextActions).any { !it.isNullOrEmpty() }
        require(!hasNote || (context != null && takeaway != null)) {
            "검토 메모를 추가하려면 검토 맥락과 결론을 함께 입력해야 합니다."
        }
        val candidate = JobPosting(
            companyName = companyName.trim(),
            title = title.trim(),
            sourceUrl = URI.create(sourceUrl.trim()),
            jobPlanetUrl = jobPlanetUrl?.trim()?.let(URI::create),
            location = location,
            deadline = deadline?.let(LocalDate::parse),
            summary = summary,
        )
        return repository.save(candidate) { posting ->
            if (context != null && takeaway != null) {
                posting.addNote(
                    context, takeaway, fitPoints.orEmpty(), concerns.orEmpty(),
                    openQuestions.orEmpty(), nextActions.orEmpty(),
                )
            }
        }
    }
}
