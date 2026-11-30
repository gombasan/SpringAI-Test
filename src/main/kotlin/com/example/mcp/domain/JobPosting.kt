package com.example.mcp.domain

import java.net.URI
import java.time.LocalDate

data class JobPosting(
    val companyName: String,
    val title: String,
    val sourceUrl: URI,
    val jobPlanetUrl: URI? = null,
    val location: String? = null,
    val deadline: LocalDate? = null,
    val summary: String? = null,
) {
    init {
        require(companyName.isNotBlank()) { "회사명은 비어 있을 수 없습니다." }
        require(title.isNotBlank()) { "공고 제목은 비어 있을 수 없습니다." }
        require(sourceUrl.isHttpUrl()) {
            "공고 링크는 호스트가 있는 HTTP 또는 HTTPS 주소여야 합니다."
        }

        if (jobPlanetUrl != null) {
            val host = jobPlanetUrl.host.orEmpty().lowercase()
            require(
                jobPlanetUrl.isHttpUrl() &&
                    (host == "jobplanet.co.kr" || host.endsWith(".jobplanet.co.kr")),
            ) {
                "잡플래닛 링크는 jobplanet.co.kr의 HTTP 또는 HTTPS 주소여야 합니다."
            }
        }

        require(location == null || location.isNotBlank()) {
            "근무지를 입력하는 경우 공백만 입력할 수 없습니다."
        }
        require(summary == null || summary.isNotBlank()) {
            "요약을 입력하는 경우 공백만 입력할 수 없습니다."
        }
    }

    private fun URI.isHttpUrl(): Boolean =
        (scheme.equals("http", ignoreCase = true) || scheme.equals("https", ignoreCase = true)) &&
            !host.isNullOrBlank()
}
