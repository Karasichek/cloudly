# sprout mobile — developer guide

sprout is an unofficial Android client and host for OpenCode. It can either run OpenCode inside an Ubuntu rootfs on the phone (proot, no root) or connect to an `opencode serve` running on a paired computer.

This document covers the code layout, the build and release flow, the runtime, the API contract, the data and UI layers, and the constraints that must not be broken accidentally.

## At a glance

| Item | Value |
|---|---|
| Language / UI | Kotlin 2.4.20, Jetpack Compose, Material 3 Expressive |
| Build | Gradle 9.8.0, AGP 9.4.1, JDK 21 |
| Package | `io.github.karasichek.sprout` (`io.github.karasichek.sprout.debug` for debug builds) |
| Android | `minSdk = 26`, `targetSdk = 28` on purpose |
| ABIs | `arm64-v8a` by default; `armeabi-v7a` is remote-only |
| Local runtime | Ubuntu Base 24.04.5 arm64 + OpenCode 1.19.4 under proot |
| API | OpenCode 1.x REST + SSE |
| Tests | JVM unit tests (incl. two Robolectric screenshot tests that only write PNGs, no assertions); no instrumentation tests |
| Release | GitHub Actions on `v*` tags; arm64 APK + zipped armv7 APK |

## Build and test

Requirements:

- JDK 21
- Android SDK 37.1 (`compileSdk = 37`, `compileSdkMinor = 1`)
- No NDK: proot and its libraries are prebuilt under `app/src/main/jniLibs/arm64-v8a/`

Common commands:

```bash
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
```

The debug APK is at `app/build/outputs/apk/debug/app-debug.apk`. The debug build uses `applicationIdSuffix = ".debug"`, separate ports for the phone bridge and the local OpenCode server (`Prefs.serverPort`: 4196 in debug, 4096 in release), and can be installed next to a release build.

Release build:

```bash
./gradlew :app:assembleRelease \
  -PversionName=26.1.0 \
  -PversionCode=42
```

The 32-bit build has no proot and can only connect to a computer:

```bash
./gradlew :app:assembleRelease -Pabi=armeabi-v7a
```

`assembleRelease` uses the debug signing config locally. CI injects a stable keystore into `~/.android/debug.keystore`; therefore a locally built release APK usually cannot install over a CI-built APK.

### Why `targetSdk = 28`

proot executes binaries from the app's data directory. Android 10 (API 29) and later forbid executing files from `app_data_file`, even for the owning app. That is the same constraint Termux has. The APK is distributed as a file, not through Google Play, so the older target is intentional. Do not raise it without replacing the local execution model.

## Source map

```
app/src/main/java/io/github/karasichek/sprout/
├── OcApp.kt                 Application + Graph dependency root
├── MainActivity.kt          edge-to-edge Compose host, deep links, share intent
├── AssistActivity.kt        full-screen composer host (assistant entry point)
├── AssistService.kt         VoiceInteractionService/session: default-assistant registration
├── BootReceiver.kt          loads Scheduler after BOOT_COMPLETED
├── runtime/                 proot, rootfs, OpenCode server lifecycle, updater
├── api/                     OpenCode HTTP client, SSE hub, JSON models
├── data/                    chat state, catalog, usage, memory, sync, backup,
│                            phone bridge, devices, scheduler, updater
└── ui/
    ├── Nav.kt               route stack and restored navigation memory
    ├── Root.kt              app shell, drawer, tabs, banners, toasts
    ├── screens/             screen files (several screens per file in some cases)
    ├── components/          shared Compose components
    ├── mega/                long-press mega-cloud game (MegaUi, Planet)
    └── theme/               OcTheme, palettes, looks, dimensions, motion

app/src/main/assets/i18n/         ru.tsv + ru.patterns.tsv (Russian translations and patterns)
app/src/main/res/                 icons, fonts, launcher aliases, backup rules
app/src/test/                     JVM unit tests and fixtures
tools/                            QR pairing, bootstrap, promo tooling, i18n/ktlint checks, badges, lite-build
docs/releases/                    release notes, one file per tag
```

There are 51 files in `ui/screens/`; several screens share a file (`SettingsScreen`, `MoreScreens`) and some files are sheets/helpers (`Messages`, `WorkSteps`). Screens are mostly stateless and read state from `Graph` directly; there is no ViewModel layer.

## Startup and dependency graph

`OcApp.onCreate()` calls `Graph.init(this)`. `Graph` is a plain singleton and the only dependency-injection mechanism:

1. Construct `Prefs`, `RuntimePaths`, `Devices`, `OpenCodeApi`, `RuntimeController`.
2. Construct and start `EventHub`, `ChatHub`, `UsageTracker`, `Catalog`, `OcUpdater`.
3. Start `Sync`, `Scheduler`, `PhoneBridge`, `LiveNotify`.
4. Restore `Vault`, sync `Memory`, install the `Brain` plugin, then save the vault periodically.

`Graph.scope` is a `SupervisorJob` on `Dispatchers.Main.immediate`; uncaught background failures become a toast instead of killing the app.

`MainActivity` calls `enableEdgeToEdge()`, resets navigation only on a genuinely fresh launch, then renders `OcTheme { OcRoot() }`. `OcRoot` observes `Graph.runtime.state`, shows the shell, and starts the local server when it is stopped and autostart is enabled. It respects the persisted `userStopped` flag: pressing “Stop server” is not undone by reopening the app.

Navigation is a small route stack in `Nav.kt`, not Navigation Compose. `NavMemory` persists the stack across process death and restores it for up to one hour.

## Runtime layer (`runtime/`)

The local mode has three jobs: install the environment, run `opencode serve`, and keep it alive.

### Install

`RuntimeController.install()`:

1. Downloads Ubuntu Base 24.04.5 arm64 and verifies its SHA-256 (`ROOTFS_URL`, `ROOTFS_SHA`).
2. Extracts it into `filesDir/rootfs` with `TarExtractor`.
3. Configures DNS, CA certificates, `/etc/hosts`, `tzdata`, and lean APT settings.
4. Downloads OpenCode 1.19.4 arm64 and verifies `OC_SHA`; installs it at `/usr/local/bin/opencode`.
5. Runs a smoke test inside the sandbox.
6. Runs `installBootstrap` (git, curl, Node, Python, etc.) and `tidy` to drop caches.
7. Sets `prefs.runtimeReady`.

OpenCode is deliberately pinned. The REST client is written against 1.19.4; changing `OC_VERSION` requires checking every endpoint used by `OpenCodeApi`.

### Server lifecycle

`startServer()` starts `ServerService`, a foreground service. `ServerService` calls `RuntimeController.supervise()`, which loops:

```text
proot -> opencode serve --hostname 127.0.0.1 --port <prefs.serverPort>
cwd: /root/work
env: OPENCODE_SERVER_PASSWORD=<prefs.serverPassword>
     OPENCODE_DISABLE_AUTOUPDATE=true
```

Readiness is polled through `/global/health` for up to 120 seconds. Once running, a watchdog probes health every 15 seconds; three consecutive failures restart the process. Unexpected exits restart with linear backoff capped at 30 seconds. If the last 60 log lines match a provider limit message, the state becomes `Crashed` with a clear message and the restart waits 60 seconds.

`RuntimeState` is the UI contract:

```kotlin
NotInstalled | Installing | InstallFailed | Stopped | Starting | Running(version) | Crashed(message)
```

`stopServer(byUser = true)` sets `prefs.serverStoppedByUser = true`; `startServer()` clears it. Internal stops (backup, updater, `.env` editor) call `stopServer(byUser = false)` so a crash in the middle never leaves autostart disabled; `restartServer()` does stop+start from `Graph.scope`. Keep this behavior when adding another autostart path.

### proot details

- `ProotCommand.build()` invokes proot with `--link2symlink`, `--kill-on-exit`, `--root-id`, `--rootfs`, `/dev`, `/proc` and `/sys` binds.
- Android hides parts of `/proc`; `ProotCommand` creates fake `loadavg`, `stat`, `uptime`, and `version` files that Bun/Node can read.
- `Sandbox.dispatcher` is a fixed pool of 8 daemon threads. Any long-running guest command or server supervision must run there, not on the UI dispatcher.
- `RuntimePaths.safeHost()` / `resolveGuestPath()` reject `..` and symlink escapes. Never build a host path with `File(rootfs, userInput)`.

### Paths

| Path | Meaning |
|---|---|
| `filesDir/rootfs` | Ubuntu guest root |
| `filesDir/rootfs/usr/local/bin/opencode` | pinned OpenCode binary |
| `filesDir/dl` | downloads |
| `filesDir/tmp` | proot temp |
| `filesDir/lib/libtalloc.so.2` | renamed proot dependency |
| `/root/work` | default guest working directory |
| `/root/chats` | chat sessions |
| `/root/memory` | memory shelves |
| `/root/uploads` | attachments copied for the agent |
| `/root/.config/opencode/AGENTS.md` | generated memory/skill instructions |

## API and realtime (`api/`)

`OpenCodeApi` targets the active device, or `http://127.0.0.1:<serverPort>` when no device is selected. All requests use HTTP Basic auth with user `opencode` and the configured server password.

Timeouts: 5 s connect, 60 s read, 90 s call. The SSE client disables the call timeout, uses a 30 s read timeout, and relies on the server's 10 s heartbeat.

Main endpoint groups in `OpenCodeApi.kt`:

- health and probes
- sessions: list, create, get, rename, archive, delete, fork, summarize, abort, revert/unrevert
- messages, todos, diffs
- prompts and permissions/questions
- providers, auth, models, OAuth
- config, agents, commands, skills, tools
- MCP status/connect/disconnect/add
- projects, files, file content

`EventHub` keeps one `/global/event` SSE connection for the active target. It reconnects with exponential backoff (500 ms → 8 s), ignores malformed events instead of dying, and increments `generation` after a stable connection so subscribers reload snapshots. A 4xx stream response is treated as permanent and stops retrying with a visible reason.

`ChatHub` consumes events and applies message/part deltas to the in-memory chat. `Chat.load()` merges server messages by id and preserves local optimistic messages (`zzzz-local-*`). Do not replace this with a blind list overwrite; events may arrive while the initial fetch is running.

## Data layer (`data/`)

| Component | Responsibility |
|---|---|
| `Prefs` | Compose-state-backed `SharedPreferences` (`oc`) for every setting |
| `ChatHub` / `Chat` | session list, open chat, optimistic sends, SSE merge, undo, toasts |
| `Catalog` | providers, models, agents, commands, selection and ranking |
| `UsageTracker` | cost/token history, official limits, backfill |
| `Memory` | `/root/memory` shelves, system prompt block, import/export, `AGENTS.md` sync |
| `Vault` | copy of auth, rules, config and memory outside the rootfs; restored before the runtime needs them |
| `Sync` | LAN sync of chats and memory with paired computers |
| `Backup` | full backup/restore archive, excluding caches and generated logs |
| `Updater` | GitHub release check, download, SHA check, smoke test, install |
| `PhoneBridge` | localhost HTTP server for the phone MCP, previews, and LLM fixes |
| `Scheduler`, `LiveNotify`, `Brain`, `Team`, `MegaSearch` | scheduled tasks, notifications, prompt plugin, subagents, research mode |

`UsageTracker` is the single writer for usage history (`usage.json`), and memory/session caches are keyed by file revision or data generation rather than rebuilt on every send.

`PhoneBridge` listens on `127.0.0.1:4097` (release) or `:4197` (debug):

- `/mcp` — Streamable HTTP MCP server named `phone`: notifications, clipboard read/write, camera, Downloads, links, opening apps, previews, sharing, driving the app's browser (`browser_open`, `browser_snapshot`, `browser_click`, `browser_type`, `browser_eval`, `browser_screenshot`, `browser_back`, `browser_reload`) and the assistant screen screenshot (`assist_screenshot`, the PNG saved by `AssistService` in `cacheDir/assist/screen.png`). Screenshot tools answer with MCP image content. `tools/phone-cli.py` wraps the same endpoint for the shell.
- `/preview/<token>/<path>` — project files for the built-in preview browser.
- `/llm/<token>/...` — pass-through with `ToolCallFix` for providers with broken tool calls.

The MCP config is written into the guest's `opencode.jsonc` when the server starts. The preview token is separate from the MCP bearer token so a page that can see its own URL cannot call `/mcp`.

## UI layer (`ui/`)

- `Root.kt` owns the drawer, bottom tabs, server banner, undo bar, toast host and screen transition. Screen transitions are hand-built; swiping back has a separate no-animation path.
- `Nav.kt` is the route stack. `openChat`, `openChatInstant` (no animation), `root`, `push`, `pop`, and `popAfterSwipe` are the navigation primitives.
- `theme/Theme.kt` provides `OcColors`, typography, shapes and the UI scale. `Prefs.uiScale` defaults to `90` (Compact) and can be `90 | 100 | 110 | 120`.
- `theme/Looks.kt` defines the visual editions. `cloud` (sprout) is the product default and the only active look today (`Looks.all = listOf(cloud)`, `Looks.of(...)` falls back to cloud); other looks survive only as legacy palette/frame branches. A `Look` controls palette, frame, message style, corner radius, pill shape and send-button color.
- `components/AppWindows.kt` defines top-level `Dialog`/`Popup` functions in the `ui.components` package (import them as `components.Dialog`/`components.Popup` outside the package; there is no `AppWindows` object) that carry the current `LocalDensity`. Dialog and popup windows do not inherit the activity's density, so **all new dialogs and popups must use these** or they will ignore Display size.
- `screens/` contains the screens. New UI should use existing components (`Txt`, `Ico`, `Spinner`, pill/button helpers) rather than raw Material widgets.
- `PreviewScreen` is a full-screen rounded `Dialog` hosting a `WebView` with the Chrome engine, a two-line title, back/reload/open-external actions, and live reload. While it is on screen it registers its `WebView` with `BrowserBridge` (`data/BrowserBridge.kt`), which the MCP browser tools drive through `evaluateJavascript` only — no `addJavascriptInterface`, so web pages get no JS bridge back into the app.

### Localization

The app is written in English and translated at render time. User-visible literals should go through `Txt(...)`; `I18n.t()` looks up `app/src/main/assets/i18n/ru.tsv` and then applies regex patterns for dynamic strings from `ru.patterns.tsv` plus the built-in `ruPatterns` list in `I18n.kt` (the built-in list is checked first).

When adding a string:

1. Add the English literal in code.
2. Add an exact `en<TAB>ru` row to `ru.tsv` if it is static.
3. Add a regex pattern to `app/src/main/assets/i18n/ru.patterns.tsv` if it contains counts, names, paths or model ids (the built-in `ruPatterns` in `I18n.kt` is checked first, so prefer the TSV for new strings).
4. Check the Russian locale on a narrow screen; long translations must wrap, not clip.

`I18n` falls back to English when a key is missing. Missing translations are a bug, not a crash.

## Security model

- The phone MCP and preview server bind only to `127.0.0.1`.
- MCP requests require `Authorization: Bearer <random token>`; the token is generated with `SecureRandom` and stored in `Prefs`.
- Preview requests use a different random token and are scoped to project files. The preview and MCP servers currently share an origin and port; do not treat the preview as a full origin isolation boundary.
- Guest file access must go through `RuntimePaths.safeHost()` or `resolveGuestPath()`. This blocks `..` and symlink escapes.
- Remote device addresses entered without a scheme default to HTTPS; only `localhost`, `127.0.0.1` and `::1` default to HTTP. The QR pairing script supplies an explicit `http://` URL for the LAN.
- Bug reports redact `Authorization` and Basic/Bearer values. Never log passwords, tokens, API keys, or full request headers.
- APK updates verify a SHA-256 when GitHub provides one; the updater smoke-tests a new OpenCode binary and keeps a rollback copy.

## Tests and CI

Tests live in `app/src/test/java/io/github/karasichek/sprout/` and run on the JVM:

- `ApiLayerTest` — HTTP/JSON contract, error parsing, URL handling
- `ApiModelsTest` — serialization of API models; tar extraction fixture (`fx/`)
- `DataLayerTest` — pure data helpers (chat kind, limits, devices, attachments, skills, review diff, memory import, timeline; no `Chat`/`Sync` tests — they need the API/Android)
- `RuntimeLayerTest` — guest path resolver, storage use, download digest, log redaction
- `ToolCallFixTest` — provider tool-call repair
- `CsvTest` — CSV parsing
- `ChessTest`, `I18nTest` — chess move generation (perft/SAN/engine); built-in `ruPatterns` (the TSV dictionaries need Android assets and are not loaded on the JVM)
- `ContrastTest`, `UiThemeTest`, `UiComponentsTest`, `UiScreensTest` — design tokens, formatting and pure UI helpers
- `ui/ComposerShotsTest`, `ui/TopBarShotsTest` — Robolectric renders that only write PNGs to `build/shots/`; they assert nothing, so visual regressions still pass

Fixtures are in `app/src/test/resources/fx/`. `unitTests.isReturnDefaultValues = true`, so Android framework stubs return defaults; keep pure logic testable without a device.

CI:

- `.github/workflows/tests.yml` runs `./gradlew --no-daemon :app:testDebugUnitTest` on pushes and pull requests to `main`, plus `node --check` on the brain plugin and ktlint on changed files (`tools/ktlint-changed.sh`).
- `.github/workflows/release.yml` runs the same tests, then builds arm64 and armv7 APKs on a `v*` tag.
- `versionName` is the tag without `v`; `versionCode` is the GitHub run number.
- `*-rc-*` tags are published as prereleases. Betas are normal releases.
- Release assets: `sprout-<tag>.apk` and `sprout-<tag>-armv7.apk.zip`.
- Tags, stages and the one-direction rule are in [VERSIONING.md](VERSIONING.md).

Always run the unit tests and `git diff --check` before proposing a release. A release can only be verified end-to-end in GitHub Actions if no Android SDK is available locally.

## Conventions and pitfalls

- Keep the app's dependency graph in `Graph`; do not add a DI framework for a single screen.
- Do long guest work on `Sandbox.dispatcher`.
- Use `safeHost()` for every guest path that came from the network or the agent.
- Do not replace event-driven chat state with a full reload that drops optimistic messages.
- Do not raise `targetSdk` without revalidating proot execution.
- Do not change the pinned OpenCode version without exercising session, message, provider, MCP and SSE endpoints.
- Use `Dialog` / `Popup` from `ui.components` (`AppWindows.kt`) for any new overlay.
- Add Russian translations and patterns with every new visible string.
- Preserve the hero moments: pixel clouds, the mascot, message-send animation, slow random cloud drift.
- Keep provider names out of the model pill; the pill shows only the selected model.

## Known constraints

- Local execution is arm64-only. The armv7 build is a remote client.
- `targetSdk = 28` is required for proot but is not Play-compatible.
- The preview server and the MCP server share a port and origin; token separation is not origin isolation.
- The client is pinned to OpenCode 1.19.4. Newer OpenCode releases may change endpoints or SSE payloads.
- There is no instrumentation test suite and no emulator workflow. The UI tests cover pure helpers and design tokens; the two Robolectric screenshot tests render PNGs without assertions, and rendering/interaction are otherwise verified manually on a device.
- Only the `cloud` look is active (`Looks.all = listOf(cloud)`); legacy branches for other looks remain in code. The product direction is a single sprout design.
