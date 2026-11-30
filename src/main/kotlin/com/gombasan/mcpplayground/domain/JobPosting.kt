package com.gombasan.mcpplayground.domain

import java.net.URI
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

class JobPosting(
    val companyName: String,
    val title: String,
    val sourceUrl: URI,
    jobPlanetUrl: URI? = null,
    val location: String? = null,
    val deadline: LocalDate? = null,
    val summary: String? = null,
    val id: UUID = UUID.randomUUID(),
    notes: List<JobPostingNote> = emptyList(),
) {
    private val notesById = notes.associateByTo(linkedMapOf()) { it.id }

    var jobPlanetUrl: URI? = jobPlanetUrl
        private set

    val notes: List<JobPostingNote>
        get() = notesById.values.toList()

    init {
        require(notesById.size == notes.size) { "같은 메모 ID를 중복으로 사용할 수 없습니다." }
        require(companyName.isNotBlank()) { "회사명은 비어 있을 수 없습니다." }
        require(title.isNotBlank()) { "공고 제목은 비어 있을 수 없습니다." }
        require(sourceUrl.isHttpUrl()) {
            "공고 링크는 호스트가 있는 HTTP 또는 HTTPS 주소여야 합니다."
        }

        if (jobPlanetUrl != null) {
            validateJobPlanetUrl(jobPlanetUrl)
        }

        require(location == null || location.isNotBlank()) {
            "근무지를 입력하는 경우 공백만 입력할 수 없습니다."
        }
        require(summary == null || summary.isNotBlank()) {
            "요약을 입력하는 경우 공백만 입력할 수 없습니다."
        }
    }

    internal fun fillJobPlanetUrl(url: URI?) {
        if (jobPlanetUrl == null && url != null) {
            validateJobPlanetUrl(url)
            jobPlanetUrl = url
        }
    }

    fun addNote(
        context: String,
        takeaway: String,
        fitPoints: List<String> = emptyList(),
        concerns: List<String> = emptyList(),
        openQuestions: List<String> = emptyList(),
        nextActions: List<String> = emptyList(),
    ): JobPostingNote {
        val note = JobPostingNote(
            UUID.randomUUID(), Instant.now(), context, takeaway,
            fitPoints, concerns, openQuestions, nextActions,
        )
        notesById[note.id] = note
        return note
    }

    /** 메모의 검토 내용을 새 입력 전체로 교체합니다. */
    fun editNote(
        noteId: UUID,
        context: String,
        takeaway: String,
        fitPoints: List<String> = emptyList(),
        concerns: List<String> = emptyList(),
        openQuestions: List<String> = emptyList(),
        nextActions: List<String> = emptyList(),
    ): JobPostingNote {
        val existing = requireNotNull(notesById[noteId]) { "이 공고에서 메모를 찾을 수 없습니다." }
        val edited = JobPostingNote(
            existing.id, existing.createdAt, context, takeaway,
            fitPoints, concerns, openQuestions, nextActions,
        )
        notesById[noteId] = edited
        return edited
    }

    fun removeNote(noteId: UUID): Boolean = notesById.remove(noteId) != null

    private fun validateJobPlanetUrl(url: URI) {
        val host = url.host.orEmpty().lowercase()
        require(url.isHttpUrl() && (host == "jobplanet.co.kr" || host.endsWith(".jobplanet.co.kr"))) {
            "잡플래닛 링크는 jobplanet.co.kr의 HTTP 또는 HTTPS 주소여야 합니다."
        }
    }

    private fun URI.isHttpUrl(): Boolean =
        (scheme.equals("http", ignoreCase = true) || scheme.equals("https", ignoreCase = true)) &&
            !host.isNullOrBlank()
}
