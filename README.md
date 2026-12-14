# QuizAbfahrt

A Jeopardy-style quiz board for game nights. The host projects the board on a big screen; participants join from their phones and use them as buzzers or to type in answers. The host awards points after each question, and the game ends with a podium.

Built with Kotlin, Spring Boot and Thymeleaf. The UI is in German.

## Features

- **Quizzes from text files**: write boards in a simple `.txt` format and upload them together with the images they use.
- **Join with a code**: every quiz gets a 6-digit code; participants enter it and a name at `/join`.
- **Phone input**: participants' phones unlock the moment the host opens a question. Depending on the question, they buzz, type in an answer, or sort values together. The order appears live on the big screen, and typed answers show up on the scoring screen.
- **Scoring**: after each answer, the host marks participants as correct (full points) or wrong (minus half the points). Several participants can score on the same question.
- **Final scoreboard**: a podium for places 1–3 and a list of everyone else. Ties share a place, and the following places are skipped (1, 1, 3).
- **Board editor**: create a board or edit an uploaded one in the browser, then download it as a `.txt` file.
- **No database**: quizzes live in memory and expire after 24 hours, along with their images and the device cookies.

## Running locally

Requirements: Java 21 to run Gradle (Gradle 8.14 doesn't run on Java 25 or newer). If no full JDK 21 is installed, Gradle downloads one automatically for compiling.

```bash
./gradlew bootRun
```

Then open <http://localhost:8080>. To use another port: `./gradlew bootRun --args='--server.port=8099'`.

If your default Java is newer than 21, point Gradle at a JDK 21:

```bash
JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 ./gradlew bootRun
```

To build a jar instead: `./gradlew build`, then `java -jar build/libs/QuizAbfahrt-0.0.1-SNAPSHOT.jar`.

### With Docker

No local Java needed:

```bash
docker compose up --build
```

Then open <http://localhost:8080>. This is the same setup as on the server. The image only builds the app; run the tests with Gradle. Configuration properties can be passed as environment variables, for example `QUIZ_MAX_PLAYERS=50` or `QUIZ_TTL=12h` under `environment:` in `compose.yaml`.

## How a quiz works

1. **Create**: on the start page, upload one `.txt` file per board and all images the boards reference. Boards are ordered by file name (`Board_1`, `Board_2`, … `Board_10`). The page lists which referenced images are still missing before you submit.
2. **Lobby**: the host lands on `/host`, which shows the join link, the code and the participants as they join. Put this on the projector.
3. **Join**: participants open `/join` on their phones, enter the code and a name, and keep the page open.
4. **Play**: the host picks a question on the board. Input opens on the phones (buzzer or text, as the question sets it), and the order of who buzzed or answered shows in the corner. "Weiter" reveals the answer and closes the input.
5. **Score**: after the answer, the host sees who buzzed or what each participant typed, and marks who was right or wrong. Clicking a highlighted button again undoes it.
6. **Finish**: "Nächstes Board →" moves on. After the last board it leads to the final scoreboard.

The host is recognised by a cookie set when creating the quiz; only that device can open the board, questions, answers and uploaded images. Participants only ever see their own input page.

Without any participants, the app still works as a plain projected quiz board: the input panel and scoring screen are skipped.

## Board file format

Each file is one board. Every category needs exactly 6 questions; there can be any number of categories. Within a question or answer, fields can come in any order, and fields its type doesn't need can be left out (indentation is optional, blank lines and lines starting with `#` are ignored). A commented template with an example of every question type can be downloaded from the start page ([`Board_Vorlage.txt`](src/main/resources/static/downloads/Board_Vorlage.txt)).

```
category_1:
    name: Geography
    questions:
        question_1:
            type: text
            text: What is the capital of Estonia?
            img: null
            points: 100
            answer:
                type: text
                text: Tallinn
                img: null
        question_2:
            type: img
            text:
            img: skyline.jpg
            points: 200
            answer:
                type: textimage
                text: Space Needle, Seattle
                img: skylineAnswer.jpg
        ...
category_2:
    ...
```

| Field | Values |
|---|---|
| Question `type` | `text` (shows `text`), `img` (shows `img`), `lineup` (`text` is a comma-separated list, revealed item by item with "Aufdecken"), `sort` (participants sort values, see below) |
| Answer `type` | `text`, `img`, `textimage` (image and text), `sort` (the correct order of a sort question; required for and only allowed with `type: sort`) |
| `img` | File name of an uploaded image; leave it out, empty or `null` if the type doesn't need it |
| `points` | Whole number from 0 to 100000. A wrong answer deducts half (rounded down). |
| `input` | Optional, how participants answer: `buzzer` (default), `text` (they type an answer that the host sees when scoring) or `sort` (required for and only allowed with `type: sort`) |
| `text` for `sort` | The values in the correct order, separated by commas (so values can't contain commas). Only the start value is shown at first. |
| `start` | For `sort`: one of the values, shown in the middle of the host screen at the start |

**Sort questions**: the host screen shows the start value; what to sort by is up to the host or the category name. Every participant sees the values still to place in random order, picks one, chooses left or right, and then the correctly placed value to put it next to. A placement is correct if it fits between its neighbours in the correct order, so with 1, 3, 5, 11, 20 placed, 7 can go between 5 and 11, and values that belong further in can still be added later. Participants can place as many values as they like, in any order, and correct placements appear live on the host screen. A wrong placement appears in red where it was put, and the value stays available, so someone else can still place it correctly; then the red one disappears. Whoever placed wrong is locked out for the rest of this question, and once every participant is locked out, the input closes. The question screen never shows the solution. Once every value is placed correctly, the host screen switches to the answer screen: the correct order, with every value that was placed wrong at some point in red. "Weiter" on the question screen ends the round early and leads there too. From the answer screen, "Weiter" leads to the scoring screen, where each participant's placements are listed, e.g. "11 ✔, 3 ✘". In the editor, choosing the type "Sortieren" sets the input and answer to match automatically.

Errors in a file are reported on upload with the file name and line number.

## Board editor

Instead of writing board files by hand, use **Board bearbeiten** on the start page (`/editor`). Start with an empty board or upload an existing file, then:

1. The overview lists the categories and how many questions each has. Add, open, reorder (↑ ↓) or delete categories here.
2. A category shows its questions, which can be reordered the same way; the order is the row on the board. Each question has **Frage bearbeiten** (type, text, image name, points, participant input) and **Antwort bearbeiten** (type, text, image name). The forms check the same rules as the parser, so the result is always a valid file.
3. **Herunterladen** saves the board as a `.txt` file.

Nothing is stored permanently. The draft only exists in memory, tied to the device by a cookie, and is deleted as soon as the file is downloaded, or 6 hours after the last change. Categories may have fewer or more than 6 questions while you work on them; the editor warns about it but still lets you download and upload the file again later. Only playing a quiz requires exactly 6 questions per category. The editor works with image names only; the images themselves are uploaded when creating the quiz.

## Configuration

Set in `src/main/resources/application.properties` or as command-line arguments (`--quiz.ttl=12h`):

| Property | Default | Meaning |
|---|---|---|
| `server.port` | `8080` | HTTP port |
| `quiz.ttl` | `24h` | How long a quiz, its images and its cookies stay alive after creation |
| `quiz.max-sessions` | `10` | Quizzes that can run at the same time |
| `quiz.max-players` | `30` | Participants per quiz |
| `quiz.upload-dir` | `${java.io.tmpdir}/quizabfahrt/images` | Where uploaded images are stored; cleared on startup |
| `spring.servlet.multipart.max-file-size` | `25MB` | Largest single upload |
| `spring.servlet.multipart.max-request-size` | `500MB` | Largest total upload per quiz |

## Deploying on a server

The app runs in a Docker container on `127.0.0.1:8080` (see [`compose.yaml`](compose.yaml)), and [Caddy](https://caddyserver.com) in front of it handles HTTPS with an automatic Let's Encrypt certificate. The `deploy/` folder has the Caddyfile, the deploy scripts and the sudoers rule for a Linux server (Ubuntu/Debian).

The container is limited to 512 MB, with half of it for the Java heap. A load test with 2 quizzes running at the same time, each with 3 boards, 20 uploaded 5 MB images and 20 participants buzzing on every question, needed about 40 MB of live heap and 280 MB in total. Uploaded images are stored on disk and don't count against the heap. For bigger quiz nights, raise `mem_limit` in `compose.yaml`.

**Before you start**, point your domain at the server: an A record for e.g. `quiz.example.de` with the server's IPv4 address. Ports 80 and 443 must be open in the server's firewall.

**One-time setup on the server:**

```bash
sudo apt update
sudo apt install docker.io docker-compose-v2 caddy

sudo mkdir -p /opt/quizabfahrt
sudo install -m 644 compose.yaml /opt/quizabfahrt/compose.yaml                # copy the files from this repo first
sudo install -m 755 deploy/quizabfahrt-deploy /usr/local/bin/quizabfahrt-deploy
```

Copy `deploy/Caddyfile` to `/etc/caddy/Caddyfile`, replacing `quiz.example.de` with your domain, then `sudo systemctl reload caddy`. The container restarts by itself after a reboot.

**Moving from the old systemd setup:** once the setup above is done, stop the old service so the port is free, then deploy:

```bash
sudo systemctl disable --now quizabfahrt
sudo rm /etc/systemd/system/quizabfahrt.service /opt/quizabfahrt/quizabfahrt.jar
sudo systemctl daemon-reload
```

**Deploying (from your computer):**

```bash
deploy/deploy.sh user@your-server
```

This runs the tests, builds the image, copies it to the server and restarts the container. A restart ends all running quizzes, so don't deploy during a quiz night.

## CI/CD with GitHub Actions

[`.github/workflows/ci-cd.yml`](.github/workflows/ci-cd.yml) builds and tests every push and pull request, including the Docker image. Every push to `main` is deployed: the image is copied to the server over SSH, loaded, the container restarted, and the workflow checks that the site responds. Keep in mind that every deploy ends running quizzes.

**One-time setup on the server:** a `deploy` user for GitHub that may only load a new image and restart the container (with `/usr/local/bin/quizabfahrt-deploy`, see above).

```bash
sudo useradd --create-home --shell /bin/bash deploy
sudo install -m 440 deploy/sudoers-deploy /etc/sudoers.d/deploy   # copy the file from this repo first
sudo visudo -c                                                     # must report "parsed OK"
```

**One-time setup on your computer:** create a key pair only for GitHub and allow it on the server.

```bash
ssh-keygen -t ed25519 -f quizabfahrt-deploy -N "" -C "github-actions"
ssh-copy-id -i quizabfahrt-deploy.pub deploy@your-server   # or append the .pub file to /home/deploy/.ssh/authorized_keys
ssh-keyscan -t ed25519 your-server                         # the server's host key, for DEPLOY_KNOWN_HOSTS
```

**One-time setup on GitHub** (repository **Settings → Secrets and variables → Actions**):

| Name | Kind | Value |
|---|---|---|
| `DEPLOY_SSH_KEY` | Secret | Contents of the private key file `quizabfahrt-deploy` |
| `DEPLOY_HOST` | Variable | Server address, e.g. `quiz.example.de` |
| `DEPLOY_USER` | Variable | `deploy` |
| `DEPLOY_KNOWN_HOSTS` | Variable | Output of the `ssh-keyscan` command above |
| `DEPLOY_URL` | Variable | `https://quiz.example.de` |

Then delete the local private key file. The deploy job runs in the GitHub environment `production`; under **Settings → Environments** you can add yourself as a required reviewer, so every deploy needs one more click to confirm.

**Checking on it:** `sudo docker compose -f /opt/quizabfahrt/compose.yaml ps` shows whether it runs, `... logs -f` follows the logs, and `sudo docker stats quizabfahrt-quizabfahrt-1` shows its memory use.

**Notes:**

- Run a single instance: quizzes only exist in that container's memory.
- The app trusts `X-Forwarded-*` headers from proxies on the same machine or private network, so cookies get the `Secure` flag and the lobby shows the public join link. Its port is only published on `127.0.0.1`, so it can't be reached around Caddy.
- Live updates use Server-Sent Events on `/host/events` and `/play/events`. Caddy passes them through without extra configuration. With nginx instead, disable buffering for them (the app also sends `X-Accel-Buffering: no`) and set `proxy_read_timeout` above 30 seconds.
- Anyone who can reach the server can create a quiz. `quiz.max-sessions` and the upload limits keep this in check, but there is no password for creating quizzes.
- POST requests from other origins are rejected, including other subdomains of the same domain, so another app on the same server can't send requests to the quiz with a visitor's cookies.
- Uploaded images must be jpg, png, gif, webp, avif or bmp. Images are served with headers that prevent any script in them from running.
- Every response carries security headers (`SecurityHeadersFilter`): a Content-Security-Policy that only runs scripts carrying the current request's nonce, plus `X-Frame-Options`, `X-Content-Type-Options`, `Referrer-Policy`, and HSTS over HTTPS.

## Project structure

```
src/main/kotlin/projects/kotlin/quizabfahrt/
├── model/                  Board, Category, Question, content and input types
├── application/
│   ├── service/            QuizService (upload + validation), QuestionService
│   │   └── parser/         CompilationEngine: parses the .txt board files
│   ├── session/            QuizSession (players, submissions, scores, ranking) and QuizSessionService (codes, joining, expiry)
│   └── editor/             BoardDraft and BoardEditorService: in-memory drafts for the board editor
└── web/                    Controllers, cookies, live updates (QuizEventBroadcaster)

src/main/resources/
├── templates/              Thymeleaf pages (start, lobby, board, questions, answers, scoring, scoreboard, join, participant input)
├── static/css/             Styles
├── static/images/          Bundled images, usable by any quiz without uploading them
└── boards/                 Example board file

deploy/                     Caddyfile, deploy scripts and sudoers rule for a server
Dockerfile, compose.yaml    Container image and how it runs, locally and on the server
.github/workflows/          CI/CD pipeline
```

Run all tests with `./gradlew check` (also part of `./gradlew build`). This includes the tests for the page scripts in `src/test/js`, which need Node.js 18 or newer and npm: they build pages from the real templates, run them in jsdom and check the participant inputs, the live panel and the sort question screens. `./gradlew test` runs only the Kotlin tests, `./gradlew jsTest` only the page script tests. A new input type's fragment gets its tests in `src/test/js/play.test.js`.

The Content-Security-Policy blocks every script that doesn't carry the request's nonce, including inline event handlers like `onclick="…"`. New `<script>` blocks in templates therefore need `th:attr="nonce=${cspNonce}"`, and event handlers belong in a script via `addEventListener`.

## Adding a question or answer type

A question is `Question(content, answer, settings)`, where `content` and `answer` are `Content` objects: a type plus the values of its fields. Types and fields are declared once, and parser, writer, editor and validation work from these declarations:

- `ContentField` lists the kinds of fields (`text`, `img`) with their maximum length, which the editor checks in the browser and on the server. File fields also declare their allowed extensions, which drive the upload check and the editor hints.
- `EQuestionTypes` and `EAnswerTypes` declare each type's key (the word in board files), its label (shown in the editor) and the fields it needs.
- `Content.of(type, values)` is the only way to create content and rejects values that miss a field the type needs.

To add a type, e.g. an audio question:

1. If it needs a new kind of field, add it to `ContentField`, e.g. `AUDIO("audio", "Audio", maxLength = 100, extensions = listOf("mp3", "ogg"))`.
2. Add the type to `EQuestionTypes` (or `EAnswerTypes`), e.g. `AUDIO("audio", "Audio", setOf(ContentField.AUDIO))`.
3. Create `templates/questions/audio.html` (or `templates/answers/…`) with a fragment named `content` that displays it, using `question.getValue('audio')` (or `getAnswerValue`). `questions/lineup.html` shows a type with its own script.
4. Describe it in the board template (`static/downloads/Board_Vorlage.txt`) and in the board format table above.

The board file format, the editor form with its type dropdown and fields, uploads and the round trip between editor and file need no changes. `TypeTemplatesTest` fails if a type has no fragment, so a forgotten step 3 shows up in the build.

## Adding a question setting

Settings are the values of a question that aren't displayed content, like `points` and `input`. Each one is declared once in `QuestionSetting`, with its key (the word in board files), its label, its default (`null` means required) and how it is read. Parser, writer, editor form and validation work from the list `QuestionSetting.entries`:

- `NumberSetting` takes a whole number within a range; the editor shows a number field with that minimum and maximum.
- `ChoiceSetting` takes one key of a `KeyedType` enum; the editor shows a dropdown.

To add a setting, e.g. a time limit:

1. Declare it in `QuestionSetting` and add it to `entries`, e.g. `data object TimeLimit : NumberSetting("time", "Zeitlimit in Sekunden", default = 0, 0..600)`. For other kinds of values, extend `QuestionSetting` directly with `parse` and `describe`.
2. Read it where it's needed with `question.settings[QuestionSetting.TimeLimit]`, or add a property to `Question` if it's used in several places, like `points`.
3. Describe it in the board template and in the board format table above.

Missing or invalid values are reported with the setting's label, in the editor and with the line number in board files.

## Adding a participant input type

How participants answer is set per question with `input:` and declared in `EInputTypes`:

- `key` (the word in board files) and `label` (shown in the editor and on the big screen).
- `fields`, content fields the question must have for this input, e.g. answer options. The parser and the editor reject questions without them, and the editor shows these fields on the question form.
- `maxLength`, only for inputs that take typed text; the text fragment uses it for its input field.
- `startRound(question)`, the only behaviour an input type has. It creates the `InputRound` that receives all submissions of one question.

An `InputRound` decides everything about submitting:

- `accept(fields)` gets the form fields the phone sent and returns what to record for the participant, or `null` to reject the submission. The recorded value can say whether it was correct, then the scoring screen shows ✔ or ✘ next to it. The scoring screen shows the "Eingabe" column whenever a participant has a recorded value.
- `allowsRepeats`, whether a participant can submit more than once per question (default: once).
- `locksOutOnMistake`, whether a submission recorded as wrong locks that participant out for the rest of the question. The session enforces it, closes the input once everyone is locked out, and tells the phone with `state.lockedOut`.
- `isFinished`, when true the input closes for everyone.
- `getPlayerData()` returns data the phones need, e.g. the options to choose from, and `getHostData()` data for the host's question screen. Both are data classes implementing `RoundData`, sent as JSON whose keys are their property names. Both are visible to everyone (the host screen is projected), so they must never contain the answer.

Two ready-made rounds cover input types without state of their own: `BuzzRound` records an empty submission, and `ValueRound(playerData) { value -> … }` reads the field `value` and records what the function returns, or rejects it on `null`. Inputs whose submissions depend on each other get their own round, like `SortRound`. Its `getHostData` reaches the host's page as `inputData`: a question fragment includes `/js/host-events.js`, which opens the live stream once per page, listens for its `hoststate` events and only reacts if `questionPath` is its own question. The answer page gets the same data of its question as `roundData` (`null` if the question was never opened), e.g. `roundData?.getWrong()`.

A question type can require an input type and an answer type with `input` and `answer` in `EQuestionTypes`, like `sort`. These then only work with that question type, and the editor sets them automatically when the question type is chosen.

The participant page contains one section per input type and shows the one of the current question. Each section comes from `templates/inputs/<key>.html` and registers itself with `registerInput(key, setup)`:

- `setup(section, submit, refresh)` runs once. `section` is the element holding the fragment; `submit(fields)` sends the given form fields, e.g. `submit({ value: 'Paris' })` or `submit()` for a buzz, and updates the page with the answer; `refresh()` renders the last state again, for steps that only happen on the phone, like picking a value before placing it.
- It returns `render(state)`, called on every update. `state` holds `inputKey`, `inputData` (from `getPlayerData`), `inputOpen`, `lockedOut`, `submitted`, `position`, `value` and `score`. `render` updates the section and returns the status text, or `null` for "Warte auf die nächste Frage".

To add an input type, e.g. multiple choice:

1. If it needs a new kind of field, add it to `ContentField`, e.g. `OPTIONS("options", "Antwortmöglichkeiten", maxLength = 1000)`.
2. Add the type to `EInputTypes` with its round:
   ```kotlin
   CHOICE("choice", "Auswahl", fields = setOf(ContentField.OPTIONS)) {
       override fun startRound(question: Question): InputRound {
           val options = question.getList(ContentField.OPTIONS.key)
           return ValueRound(ChoiceData(options)) { value -> options.firstOrNull { it == value.trim() } }
       }
   }
   ```
   with `data class ChoiceData(val options: List<String>) : RoundData` next to the other round data classes.
3. Create `templates/inputs/choice.html` with a fragment named `content`, following `inputs/text.html`, that builds its buttons from `state.inputData.options` and sends `submit({ value: option })`.
4. Add tests for the fragment in `src/test/js/play.test.js`, and describe the type in the board template and in the board format table above.

The board format, the editor's input dropdown and fields, the submission handling, the live panel and the scoring screen need no changes. `TypeTemplatesTest` fails if an input type has no fragment or the fragment doesn't register itself.
