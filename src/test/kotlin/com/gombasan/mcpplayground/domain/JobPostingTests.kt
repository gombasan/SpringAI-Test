package com.gombasan.mcpplayground.domain

import java.net.URI
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class JobPostingTests {
    @Test
    fun `notes keep their order and identity when edited`() {
        val posting = jobPosting()
        val questions = mutableListOf("온콜 담당 주기는?")
        val first = posting.addNote("첫 공고 검토", "온콜 여부를 확인할 것", openQuestions = questions)
        val second = posting.addNote("면접 준비", "Spring 경험을 강조할 것")

        questions.clear()
        assertEquals(listOf("온콜 담당 주기는?"), first.openQuestions)
        assertTrue(second.openQuestions.isEmpty())

        val edited = posting.editNote(first.id, "운영 조건 검토", "온콜 주기를 확인할 것")

        assertEquals(listOf(first.id, second.id), posting.notes.map { it.id })
        assertEquals(first.createdAt, edited.createdAt)
        assertEquals("운영 조건 검토", posting.notes.first().context)
        assertEquals("온콜 주기를 확인할 것", posting.notes.first().takeaway)
        assertTrue(posting.removeNote(first.id))
        assertEquals(listOf(second.id), posting.notes.map { it.id })
    }

    @Test
    fun `a posting rejects blank notes and cannot change another posting's note`() {
        val posting = jobPosting()
        val note = posting.addNote("첫 공고 검토", "확인할 내용")
        val otherPosting = jobPosting()

        assertFailsWith<IllegalArgumentException> { posting.addNote(" ", "확인할 내용") }
        assertFailsWith<IllegalArgumentException> { posting.editNote(note.id, "운영 조건 검토", " ") }
        assertFailsWith<IllegalArgumentException> {
            posting.addNote("운영 조건 검토", "검토 완료", concerns = listOf(" "))
        }
        assertFailsWith<IllegalArgumentException> {
            otherPosting.editNote(note.id, "다른 검토", "다른 내용")
        }
        assertFalse(otherPosting.removeNote(note.id))
        assertEquals(listOf("확인할 내용"), posting.notes.map { it.takeaway })
        assertTrue(otherPosting.notes.isEmpty())
    }

    private fun jobPosting() = JobPosting(
        companyName = "Example",
        title = "백엔드 개발자",
        sourceUrl = URI.create("https://example.com/jobs/backend"),
    )
}
