# MCP Playground

Kotlin을 공부하며 MCP를 실험하기 위한 Spring Boot 기본 프로젝트입니다.
Spring AI MCP 서버를 통해 AI와 나눈 대화에서 남기고 싶은 내용을 로컬 파일로 저장합니다.

## 개발 환경

- Spring Boot 4.2.0
- Spring AI 2.1.0
- Kotlin 2.4.21
- Java 21
- Gradle Kotlin DSL (Gradle Wrapper 포함)

## 실행

JDK 21을 사용하도록 IDE의 Project SDK와 Gradle JVM을 설정합니다.
macOS 터미널에서는 아래와 같이 실행할 수 있습니다.

```sh
export JAVA_HOME=$(/usr/libexec/java_home -v 21)
./gradlew bootRun
```

별도 터미널에서 확인합니다.

```sh
curl 'http://localhost:8080/api/hello?name=Spring'
```

응답: `{"message":"Hello, Spring!"}`

```sh
./gradlew test  # 테스트
./gradlew build # 실행 가능한 JAR 생성 (build/libs)
```

## 코드를 읽는 순서

1. `src/main/kotlin/com/gombasan/mcpplayground/McpPlaygroundApplication.kt`: `fun main`은 실행 진입점이며, `runApplication`으로 서버를 시작합니다.
2. `src/main/kotlin/com/gombasan/mcpplayground/HelloController.kt`: `fun`은 함수, `name: String`은 매개변수와 타입, `$name`은 문자열 템플릿입니다.
3. 같은 파일의 `HelloResponse`: `data class`는 데이터를 담는 클래스로, `val`은 다시 대입할 수 없는 프로퍼티입니다. 응답은 JSON으로 변환됩니다.
4. `build.gradle.kts`: Kotlin 문법으로 플러그인, 의존성, Java 버전을 설정합니다.

## 대화 정리 도메인

`ConversationNote`는 AI와 나눈 대화에서 남기고 싶은 내용을 담습니다.

| 필드 | 의미 | 예시 |
| --- | --- | --- |
| `topic` | 대화의 주제 | Kotlin의 null 안전성 |
| `category` | 주제의 분류 | 개발 공부 |
| `content` | 해당 주제에서 저장하고 싶은 내용 | nullable 타입은 `?`로 표시하고, `?.`로 안전하게 접근한다. |

세 필드는 모두 필수이며 빈 문자열이나 공백만 입력할 수 없습니다. 분류는 자유롭게 입력하는 문자열입니다.

## MCP 서버 사용

서버를 `./gradlew bootRun`으로 실행한 뒤 AI 클라이언트의 MCP 서버 설정에 다음 주소를 추가합니다.

- 전송 방식: Streamable HTTP
- URL: `http://localhost:8080/mcp`
- 도구: `save_conversation_note`

클라이언트가 `mcpServers`와 `url` 형식의 설정을 지원한다면 다음과 같이 등록할 수 있습니다.
실제 설정 위치와 키는 사용하는 클라이언트에 따라 다릅니다.

```json
{
  "mcpServers": {
    "conversation-notes": {
      "url": "http://localhost:8080/mcp"
    }
  }
}
```

연결한 AI에게 “지금 설명한 Kotlin null 안전성 내용을 저장해 줘”라고 요청하면,
AI가 아래 인자로 도구를 호출합니다.

```json
{
  "topic": "Kotlin의 null 안전성",
  "category": "Kotlin",
  "content": "nullable 타입은 ?로 표시하고, ?.로 안전하게 접근한다."
}
```

저장 결과는 `id`와 `note`를 반환합니다. 기록은 작업 디렉터리 기준 `data/notes/<id>.json`에
저장되며 서버를 재시작해도 유지됩니다. 저장 경로는 `conversation.notes.directory` 설정으로 변경할 수 있습니다.
저장할 때마다 새로운 기록이 생성됩니다. 조회·수정·삭제 도구는 아직 없습니다.

서버는 로컬 개발용으로 `127.0.0.1`에 바인딩되며 인증은 구성하지 않았습니다.
외부 공개 시 인증 구성이 필요합니다. 서버에 LLM API 키를 넣을 필요는 없습니다.

구현은 `note/ConversationNoteTools.kt`(MCP 도구) → `domain/ConversationNote.kt`(입력 검증)
→ `note/ConversationNoteRepository.kt`(JSON 파일 저장) 순서로 읽으면 됩니다.

`./gradlew test`는 실제 HTTP MCP 연결을 통해 초기화, 도구 검색, 저장 결과와 파일 내용,
빈 주제 입력 거부를 검증합니다. 테스트 파일은 임시 디렉터리에만 저장합니다.

참고: [Spring AI MCP 서버 공식 문서](https://docs.spring.io/spring-ai/reference/api/mcp/mcp-server-boot-starter-docs.html)

## 채용공고와 검토 메모 저장

같은 `/mcp`에서 `save_job_posting`을 호출할 수 있습니다. AI에게 “이 공고와 지금까지 나눈 검토 내용을 정리해 줘”라고 요청하면 공고 정보와 메모를 한 번에 보낼 수 있습니다.

```json
{
  "companyName": "Example",
  "title": "백엔드 개발자",
  "sourceUrl": "https://example.com/jobs/backend",
  "context": "Spring 운영 경험이 공고의 요건에 맞는지 검토함.",
  "takeaway": "지원 후보로 보관하고 온콜 조건을 확인하기로 함.",
  "openQuestions": ["온콜 담당 주기는 어떻게 되나요?"]
}
```

공고만 저장할 때는 `companyName`, `title`, `sourceUrl`을 전달합니다. 메모를 함께 저장하려면 `context`와 `takeaway`를 모두 전달합니다. `fitPoints`, `concerns`, `openQuestions`, `nextActions`는 선택 목록입니다. AI가 해당 회사의 잡플래닛 기업 페이지를 확인한 경우 `jobPlanetUrl`도 전달할 수 있습니다.

같은 원본 URL로 다시 호출하면 기존 공고에 새 메모가 추가됩니다. 기존 잡플래닛 링크가 비어 있으면 새 호출에서 받은 링크로 채웁니다. 공고와 메모는 `job.postings.directory` 설정이 가리키는 폴더에 공고별 JSON 파일로 저장합니다. 기본 경로는 `./data/job-postings`입니다.

## 저장된 채용공고 조회

- `list_job_postings`: 인자 없이 호출하면 저장된 공고의 `id`, `companyName`, `title`, `sourceUrl`, `noteCount`를 회사명·제목·ID 순으로 반환합니다. 저장된 공고가 없으면 빈 목록을 반환합니다.
- `get_job_posting`: 목록에서 받은 `id`를 전달하면 공고 전체와 모든 검토 메모를 반환합니다. 잘못된 ID나 존재하지 않는 공고 ID는 도구 오류로 반환합니다.

새 대화에서 “저장한 공고를 보여 줘”, “그 공고를 검토할 때 어떤 우려와 질문이 있었지?”라고 요청하면 목록 조회 후 상세 조회로 저장된 검토 맥락을 이어갈 수 있습니다. 저장하지 않은 대화 내용은 조회되지 않습니다.
