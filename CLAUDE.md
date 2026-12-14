# CLAUDE.md

## Project overview
- Name: QuizAbfahrt
- One-line summary: Jeopardy-style quiz board for game nights. The host projects the board, participants join on their phones with a 6-digit code and buzz, type or sort their answers.
- Goal: run a quiz night from `.txt` board files and uploaded images, without accounts or a database.
- Status: active, deployed at https://quiz.leonpali.de
- Audience: the owner and friends at game nights. The UI is German.

## Tech stack
- Kotlin 2.3, JDK 21 (Gradle toolchain), Spring Boot 4.1 (Spring 7, Tomcat 11, Jackson 3 under `tools.jackson`), Thymeleaf.
- Gradle 8.14 wrapper, Groovy DSL (`build.gradle`).
- Page script tests: Node.js 18+ and npm, jsdom pinned in `src/test/js/package-lock.json`.
- Server: Ubuntu VPS behind Caddy, Docker container from `compose.yaml` (copied to `/opt/quizabfahrt/`), limited to 512 MB. CI loads the image through `/usr/local/bin/quizabfahrt-deploy`. Files in `deploy/`.

## Repository layout
- Entry point: `src/main/kotlin/projects/kotlin/quizabfahrt/QuizAbfahrtApplication.kt`
- `model/`: board, question, content and input types (`Content`, `ContentField`, `EQuestionTypes`, `EAnswerTypes`, `EInputTypes`, `QuestionSetting`, `InputRound` with `SortRound`).
- `application/service/parser/`: `CompilationEngine` (board file parser) and `BoardWriter`.
- `application/session/`: `QuizSession` (players, input rounds, scores, ranking; its helper classes are file-private) and `QuizSessionService`.
- `application/editor/`: in-memory board editor drafts.
- `web/`: controllers, argument resolvers (`@HostSession`, `@EditorDraft`, `QuestionRef`), filters, SSE broadcaster.
- `src/main/resources/templates/`: pages plus one fragment per type in `questions/`, `answers/`, `inputs/`.
- `src/main/resources/static/js/host-events.js`: the host's single live stream, dispatches `hoststate` events.
- `src/test/js/`: page script tests (`harness.js` builds pages from the real templates).
- Ignored: `build/`, `src/test/js/node_modules/`.

## Commands
- Build and all tests: `JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 ./gradlew build`
- Kotlin tests only: `./gradlew test`. Page script tests only: `./gradlew jsTest` (or `node --test` in `src/test/js`).
- Run locally: `./gradlew bootRun`, then http://localhost:8080
- Deploy: automatic via GitHub Actions on push to `main` (`.github/workflows/ci-cd.yml`). A deploy restarts the service and ends running quizzes.

## Architecture and decisions
- Quizzes live in memory and expire after 24h. No database, by design.
- Live updates use SSE (`QuizEventBroadcaster`). Every host page gets its stream only through `host-events.js`.
- Types are declared once and everything else works from the declarations: content fields, question/answer types, input types, question settings (`points`, `input`). Adding a type should need its declaration, a template fragment and docs, nothing else. The README sections "Adding a ..." describe the steps; keep them current.
- `Content.of` and the `Question` constructor are the only construction points and validate. `Question` checks type pairings (a sort question requires the sort input and answer).
- Input types only create rounds (`startRound`). `BuzzRound` and `ValueRound` cover stateless inputs; rounds decide repeats (`allowsRepeats`), lockout (`locksOutOnMistake`) and finishing. Round data are typed `RoundData` classes; their property names are the JSON keys the page scripts read.
- Phones and the projected host screen must never receive the solution.
- Phones submit form fields to `/play/submit`; each round reads only its own fields.
- URLs are 1-based, code is 0-based; `QuestionRef` converts in one place.
- CSP allows only scripts with the request nonce: every `<script>` needs `th:attr="nonce=${cspNonce}"`, no inline event handlers.
- `CompilationEngine` deliberately keeps its Scanner-based structure with `@Synchronized`. Don't rewrite it into a per-file parser unasked (the owner reverted that once).

## Coding conventions
- Self-documenting code; comments only where behaviour or an edge case is not obvious.
- Put data logic as methods on the owning class (`session.getScore(player)`), `get...` naming. Avoid long call chains.
- In Thymeleaf, call methods (`${question.getValue('img')}`), no property chains like `a.b.c`.
- Keep duplication low and follow the existing patterns before adding new ones.
- No em dashes or en dashes in any text.

## Testing
- JUnit 6 with kotlin-test, MockMvc via `spring-boot-starter-webmvc-test`.
- Model and session logic get unit tests, HTTP flows get `QuizFlowTest`/`EditorControllerTest`, page scripts get tests in `src/test/js`.
- `TypeTemplatesTest` fails when a type has no fragment.
- New behaviour comes with tests; check that they fail when the behaviour is broken.

## Git and workflow
- Single `main` branch, pushing deploys.
- The owner commits and pushes. Never commit or push unless asked; suggest a commit message instead.
- Commit messages: short imperative summary, optional body. No attribution lines.
- Force-push only with explicit confirmation.

## How Claude should work with me
- Reply language: English. Code, comments and docs in English; UI texts in German.
- Concise replies; prose by default, bullets for steps or comparisons.
- Ask before destructive changes, large refactors, adding dependencies or changing public behaviour that the request didn't cover.

## Off limits
- Secrets (deploy SSH key) live only in GitHub secrets. Never commit or print them.
- Don't share the owner's personal details with external services.
