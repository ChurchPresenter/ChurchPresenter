# `:server` — Agent Notes

Rules, structure and commands for this module only. The repo-wide rules are in the root `AGENT.md`.

## What it is

The **companion server** and **Instance Link**: the Ktor REST and WebSocket API that phones,
tablets, Bitfocus Companion and other ChurchPresenter instances talk to. Also here:

- its routes and DTOs;
- the browser-source hub;
- the ATEM bridge;
- the Cloudflare tunnel and the signage players' encrypted link;
- calendar sync through the relay;
- the Instance Link client, its view model and its log (`InstanceLinkLogger`);
- the remote-event types the approval dialog shows.

A real Gradle module of this build: `include(":server")`, `implementation(project(":server"))`. A plain
Kotlin module with no Compose. Its consumers are `:composeApp`, `:server-ui`, `:app-settings` and
`:dialogs`.

It takes `:core-models`, `:settings`, `:shared-ui` (its usage events and text helpers),
`:diagnostics`, `:calendar`, `:lower-third-engine`, `:presentation-engine`, `:atem`, `:dictionary`,
`:bible`, `:songs`, `:slides-engine` and `:qa`, and nothing of `:composeApp`'s.

## Seams to the app

- **What a remote client asks for is applied by the app**, in `composeApp`'s `remote/` package:
  - `RemoteApply` applies a primary's live state to `PresenterManager`;
  - `RemoteProjection` projects a schedule item;
  - `RemoteScheduleItems` adds one to the schedule;
  - `RemoteMirroring` decides what a follower mirrors.

  They tie the live output, the statistics (`:statistics`) and the schedule together, so they stay
  app-side. Nothing in this module calls them; the app wires the server's callbacks to them.
- **Build values are passed in**:
  - `CompanionServer(appVersion = …)` is the app's `BuildConfig.APP_VERSION`.
  - The calendar relay is `RelayEndpoints`, given to `CalendarSyncService`. The app's
    `builtInRelayEndpoints` comes from GitHub Secrets. `RelayEndpoints.NONE`, the default, means no
    relay — what a build without the secrets has.
- **App tests that check wiring read public views**, not internals: `liveState`,
  `presentationIsLive`, `offersTranspose(index)`.

## Package

**`org.churchpresenter.server`**.

## Tests

- **JUnit 4 on junit-vintage**, like the app's suite: the tests use `@get:Rule TemporaryFolder` and
  `@BeforeClass`. The `kotlin-test` capability pin in `build.gradle.kts` keeps `kotlin-test` on its
  JUnit 4 flavour. Remove it, and those rules silently stop running.
- **One fork.** The suites bind real loopback ports, so `testPort(base)` (`ServerTestSupport.kt`)
  is the base itself. The ATEM upload suites the app had to run serially are serial here anyway.
- `TestSingletons.latchToTestHome()` / `latchSkikoNativeLibrary()` pin the once-per-JVM paths before
  a test swaps `user.home`, as in the app.

## Rules

- `internal` stops at the module edge. What `:composeApp` calls is public; nothing else is.
- **Don't add a dependency on `:composeApp`'s types.** Code that needs the live output, statistics
  or the schedule belongs in the app's `remote/`, reached through a callback.
- **cloudflared is pinned.** `src/main/resources/tunnel/cloudflared-builds.properties` names one
  release and the SHA-256 of each platform's asset; `TunnelManager` downloads that exact URL, refuses
  bytes that do not match (`verifiedDownload`), and replaces an install whose `cloudflared.version`
  marker names another pin. Never point it at `latest`. A test that plants a stand-in binary must
  write the marker too, or the manager fetches the real one.
- **Compare a key or password with `MessageDigest.isEqual`**, never `==`/`!=`.
- **The schedule view page is open without a key.** `ScheduleViewRow` is its own list of fields:
  never send it a `ScheduleItem` or its DTO, a path or an address, and keep it off the tunnel.
- **The web planner stays off the tunnel.** `/planner` and `/api/planner/` answer `404` to a request
  carrying `CF-Connecting-IP`, like the schedule view. A browser's rows arrive as `RemoteRow` and are
  rebuilt by `Resolver.resolveNewRow`; its edits are the window's own (`:calendar-core`'s
  `ServiceEdits.kt`, `RowEdits.kt`, `SectionEdits.kt`), applied by `PlannerCalendar` under one lock.
  Never write `calendar.json` from a route any other way: the window and the relay sync see the file
  change and merge it by service.
- **A new route or WebSocket event ships documented.** `ApiDocumentedTest` reads every route from the
  running server's routing tree, and every `Constants.WS_EVENT_*`/`WS_CMD_*` value, and fails on any
  missing from `COMPANION_API.md` — a route as `` `METHOD /path` `` (`` `WS /path` `` for a socket),
  exactly as Ktor registers it, with its auth and dev-mode status in the Route Index.

## Commands

```bash
./gradlew :server:test :server:detekt
./gradlew :server:jacocoTestCoverageVerification
```
