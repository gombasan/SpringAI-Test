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

## 이력서 RAG 실험

`rag` 프로필을 사용하면 OpenAI 임베딩 API와 로컬 `SimpleVectorStore`를 사용하는 이력서 검색 도구가 추가됩니다. 서버는 관련 원문과 출처만 반환하고, MCP 클라이언트의 AI가 이를 근거로 추천 답변을 작성합니다. 서버에 별도의 답변 생성 모델은 필요하지 않습니다.

### 준비와 실행

1. `data/resumes/` 폴더를 만들고 UTF-8 TXT·Markdown, 텍스트 PDF 또는 DOCX 파일을 넣습니다. 첫 버전은 해당 폴더 바로 아래의 파일만 읽으며 하위 폴더는 읽지 않습니다. 스캔 PDF의 OCR은 지원하지 않습니다.
2. 터미널에서 `OPENAI_API_KEY`를 설정합니다. 실제 키는 저장소나 대화에 붙여 넣지 않습니다. `.env` 파일은 자동으로 읽지 않습니다.
3. 기존 서버가 8080 포트를 사용 중이면 종료한 뒤 아래 명령으로 실행합니다.

```sh
export JAVA_HOME=$(/usr/libexec/java_home -v 21)
# OPENAI_API_KEY를 현재 터미널 환경에 설정한 뒤 실행합니다.
./gradlew bootRun --args='--spring.profiles.active=rag'
```

`rag` 프로필 없이 실행하면 기존 공고·메모 도구만 등록되며 API 키가 필요하지 않습니다. `rag` 프로필에 키가 없으면 명확한 오류와 함께 시작을 중단합니다. 시작 시 자동 문서 등록이나 임베딩 API 호출은 하지 않습니다.

### MCP에서 실험하기

주소는 기존과 같은 `http://127.0.0.1:8080/mcp`입니다. 추가된 도구가 보이도록 MCP 클라이언트를 재연결한 다음 다음과 같이 요청합니다.

1. **“로컬 이력서 폴더의 문서를 검색용으로 등록해 줘.”** → `index_resume_documents`
2. **“성능 개선과 운영 경험을 강조하는 공고에 활용할 내 경력을 찾아줘. 원본 파일도 알려줘.”** → `search_resume_experiences`
3. **“저장된 고위드 공고를 조회하고, 공고의 요구사항에 맞는 내 경험을 검색해 이력서에 넣을 내용을 추천해 줘.”** → 공고 조회 + 이력서 검색

검색 도구 인자 예시:

```json
{"query":"API 성능 개선과 운영 경험", "topK":5, "minimumScore":0.3}
```

`topK`는 1~20이며 기본값은 5입니다. `minimumScore`는 0~1이며 기본값은 0.3입니다. 임계값은 실험 시작값으로, 실제 문서와 질문에 맞춰 조절합니다. 결과는 `content` 원문, `metadata.source` 파일명, `chunkIndex`, 수정 시각, `score`를 포함합니다. PDF는 리더가 제공하는 페이지 메타데이터도 보존합니다. DOCX·텍스트에는 페이지를 임의로 부여하지 않습니다. 유사도는 지원 적합도나 합격 확률이 아닙니다.

### 저장과 재등록 동작

- 등록 시 문서 텍스트, 검색 시 질문이 OpenAI 임베딩 API로 전송되며 사용 비용이 발생합니다. 사용 모델은 기본 `text-embedding-3-small`입니다.
- 문서는 토큰 기준으로 분할하며 조각 경계에 겹침을 둡니다. 프로젝트별 의미 구분을 보장하는 분할은 아직 아니므로, 실제 검색 결과에서 맥락이 충분히 보존되는지 확인해야 합니다.
- 인덱스는 `data/resume-index/`의 모델별 JSON 파일에 저장하고 재시작 시 읽습니다. 원본 파일은 변경하지 않습니다. 실험용 메모리 저장소이므로 대규모·다중 서버 운영용은 아닙니다.
- 파일을 추가·수정·삭제한 뒤에는 등록 도구를 다시 호출해야 합니다. 재등록은 폴더 전체를 다시 임베딩하고 인덱스를 교체하므로 중복 조각은 누적되지 않지만 전체 문서에 비용이 다시 발생합니다.
- 임베딩·추출·저장에 실패하면 기존 인덱스를 유지합니다. 지원 파일이 없거나 텍스트를 추출할 수 없는 파일이 있으면 등록을 거부합니다. 따라서 빈 폴더로 기존 인덱스를 지우지는 않습니다.
- 모델을 변경하면 별도의 인덱스를 사용하므로 다시 등록해야 합니다. 같은 인덱스 폴더에 여러 서버가 동시에 쓰는 구성은 지원하지 않습니다.

폴더와 모델은 `resume.rag.documents-directory`, `resume.rag.index-directory`, `resume.rag.model`로 변경할 수 있습니다. 키는 `application-rag.yml`에서 `OPENAI_API_KEY` 환경변수를 참조합니다.

### 검증 범위

`./gradlew test`는 로컬 임베딩 API 대역을 사용해 실제 Spring AI OpenAI 클라이언트의 HTTP 요청, MCP 도구 등록·검색, 출처 반환을 검증합니다. 인덱스 재시작 복원, 문서 수정·삭제 반영, 재등록 중복 방지와 실패 시 기존 인덱스 보존도 검증합니다. 테스트는 실제 API 키나 외부 호출을 사용하지 않으므로, 실제 모델의 한국어 검색 품질은 별도로 확인해야 합니다.

참고: [Spring AI ETL](https://docs.spring.io/spring-ai/reference/api/etl-pipeline.html), [OpenAI 임베딩 연동](https://docs.spring.io/spring-ai/reference/api/embeddings/openai-embeddings.html)
