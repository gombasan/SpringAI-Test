package com.gombasan.mcpplayground.job

import com.gombasan.mcpplayground.domain.JobPosting
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Repository
import tools.jackson.databind.ObjectMapper
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.security.MessageDigest
import java.util.HexFormat

@Repository
class JobPostingRepository(
    private val objectMapper: ObjectMapper,
    @Value("\${job.postings.directory:./data/job-postings}") directory: String,
) {
    private val directory = Path.of(directory)

    @Synchronized
    fun save(candidate: JobPosting, update: (JobPosting) -> Unit): JobPosting {
        val hash = MessageDigest.getInstance("SHA-256").digest(candidate.sourceUrl.toString().toByteArray())
        val target = directory.resolve("${HexFormat.of().formatHex(hash)}.json")
        val posting = if (Files.notExists(target)) candidate else
            objectMapper.readValue(target.toFile(), JobPosting::class.java)

        posting.fillJobPlanetUrl(candidate.jobPlanetUrl)
        update(posting)

        Files.createDirectories(directory)
        val temporary = Files.createTempFile(directory, ".job-posting-", ".tmp")
        try {
            objectMapper.writerWithDefaultPrettyPrinter().writeValue(temporary.toFile(), posting)
            Files.move(temporary, target, ATOMIC_MOVE, REPLACE_EXISTING)
        } finally {
            Files.deleteIfExists(temporary)
        }
        return posting
    }
}
