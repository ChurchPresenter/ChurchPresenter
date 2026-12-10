# Design note: show control

Status: **approved**. Phase 2: the rest of roadmap stage 2
(messages, props, clear groups, `LiveShow` wired in) and stage 3 (cue actions, macros, MIDI/OSC).
It builds on `docs/LAYER_MODEL.md`, whose layers, cues and Preview/Take it assumes.

## Why

The layer model put every content type on its own layer, but nothing yet fills two of them and
nothing happens on screen unless someone clicks:

- **The Messages layer is empty.** `Cue.Message` exists and `LiveShow` already clears the other
  layers for it, but no tab, API or renderer puts one up (`CueContent` draws it as nothing).
- **There are no props.** A logo bug, a clock or a live badge has nowhere to live; the clock and
  countdowns exist only as announcement modes, which replace the slide.
- **Clearing is per layer or everything.** There is no "clear the text but keep the video".
- **Automation is a patchwork.** The Calendar's cue engine (`CueItem`, `CueAction`, `RowTiming`,
  `CueRunner`) runs a handful of actions on a schedule, keyboard shortcuts are enum branches in
  `MainDesktopKeys.kt`, remote commands are flows in `CompanionServer`, and each calls its own
  lambda. Two declared actions (`OBS_SCENE`, `ATEM_KEY`) do nothing. There is no MIDI or OSC.
- **`LiveShow` is not wired in.** `PresenterManager.program` is still derived through
  `legacyProgram`, so anything that wants to drive layers directly has to go through
  `setPresentingMode`.

## The model

### LiveShow as the source of program

`PresenterManager` keeps one `LiveShow`, and it holds the layers whose cue is whole on its own --
messages and props. The content layers stay derived from the `Live*` parts (`legacyProgram`): their
cues are built from the *displayed* state the transitions write, frame by frame, and moving every one
of those setters onto `LiveShow` buys nothing the actions below need. `program` is the derived layers
with `LiveShow.program` over them.

Every layer clears on its own through one call, `PresenterManager.clearLayer(layer)`: the slide or
media content (leaving the overlays up), one overlay, or one of `LiveShow`'s layers. Clearing the
display clears `LiveShow` too. The background follows the slide's content and is not cleared alone.
Remote clients reach it through `POST /api/clear?layer=` with `slide`, `media`, `lowerthird`,
`captions`, `announcements` or `messages`. Nothing on screen changes; it is what every action below
speaks to.

The Preview bus stays a second `PresenterManager` in this phase. Moving it onto `LiveShow.preview`
is deferred until something needs it.

### Messages

```kotlin
data class Message(
    val text: String,               // already resolved: tokens filled in
    val template: String? = null,   // the saved template it came from, for the panel and the API
    val durationSeconds: Int? = null,
) : Cue  // layer = MESSAGES
```

- **Going live clears every other layer, then the message goes up alone** (decision 7 of the
  layer note; `LiveShow.goingLive` already does this).
- **It comes down** when its duration runs out, on Clear Messages or Clear All, or when slide
  content goes live -- as a full-screen announcement does today.
- **Templates** are saved in settings: a name, text with `{tokens}`, an optional duration, e.g.
  `Nursery` = "Parent of child #{number}, please come to the nursery". The panel asks for each
  token; the API takes them as fields.
- **Looks** gain `look.messages` (additive, on by default), so a stream key can leave them out.
- **Style**: drawn with the output's announcement look for now -- a message is a short
  announcement. Its own style category waits for themes (roadmap stage 4).
- **Instance Link** gains a `messages` layer to follow.

### Props

Persistent overlays that sit above the slide and the lower third and survive both going live:

| Kind | What it draws |
|---|---|
| Image | A logo bug or any picture, at a position and size |
| Clock | The time, in the announcements' clock format |
| Countdown badge | A small countdown to a time or for a duration, from the announcement timer modes |
| Live badge | A "LIVE" tag, for a stream key |

- **A layer of their own, `PROPS`, between Graphics and Announcements**, holding one
  `Cue.Props(on: Set<String>)` -- the ids of the props that are up. One cue per layer stays true,
  and a lower third coming and going never touches the logo bug.
- Prop definitions (kind, position, size, image, format) are saved in settings; switching one on or
  off is a live action, not a settings change.
- Clear All takes props down unless the clear group says otherwise (below); a message, going up
  alone, takes them down too.
- `look.props` (additive) lets an output leave them out.

### Clear groups

A clear group is a named set of layers cleared together: built in are **Clear All** (everything but
the background) and one per layer; a church adds its own, e.g. *Clear text* = Slide + Messages,
*Clear graphics* = Graphics + Props. Saved in settings, reachable from a button, a key, the API and
an action.

## Actions

One vocabulary for everything that changes the show, used by cue actions, macros, keys, the
HTTP/WebSocket API, Companion and MIDI/OSC:

| Action | Arguments | Does |
|---|---|---|
| `set` | a schedule row or item | Puts it on air (`executeProjectItem`) |
| `preview` | a schedule row or item | Cues it on Preview |
| `take` | optional layer | Take (one layer alone is not supported yet) |
| `clear` | layer | Clears one layer |
| `clearAll` | -- | Takes everything off air, as the Clear button does |
| `clearGroup` | group | Clears a clear group |
| `holdScreen` | screen, mode, on | Holds a screen on its last frame or black, or releases it |
| `message` | template, tokens, duration | Puts a message up |
| `prop` | prop, on/off/toggle | Switches a prop |
| `lowerThird` | preset | Runs a lower third |
| `timer` | timer mode, target | Starts an announcement countdown or count-up |
| `media` | play / pause / stop / toggle | Controls the playing media |
| `obsScene` | scene | Switches OBS's program scene |
| `atemKey` | key, on/off | Puts an ATEM keyer on or off air |
| `atemMacro` | macro index | Runs an ATEM macro (a new `:atem` command) |
| `companion` | connection, button, placement | Presses a button on a Companion Satellite surface |
| `next` / `previous` | -- | Goes live with the next or previous schedule row, skipping the steps left in the one on air |
| `advance` / `retreat` | -- | Steps the song, pictures or deck on air a section, picture or slide on or back; at its end, or for anything else, goes live with the next or previous schedule row. Next step or scheduled item in the builder; also two Shortcuts with no default key |
| `tab` | tab | Shows that tab of the main window |
| `bibleOrder` | translations, in order | Sets the Bible stack to those translations, in that order |
| `bibleCycle` | forward or back | Turns the Bible stack a place: the next or previous translation on top |
| `bibleSwap` | -- | Swaps the top two translations of the Bible stack |
| `bibleSearch` | query | Searches the Bible tab: a reference goes there, words list what matches |
| `passage` | reference | Puts that passage live from the Bible tab |
| `song` | number or title | Puts that song live |
| `songSearch` | query | Searches the Songs tab, as if typed in its search box |
| `songSection` | forward or back | Steps the Songs tab to the next or previous section |
| `songTitle` | -- | Puts the selected song's title slide live |
| `songLanguageOrder` | languages, in order | Sets the order a song's languages are shown in |
| `songLanguageCycle` | forward or back | Turns the selected song's languages a place |
| `songbook` | songbook | Shows only that songbook in the Songs tab's list |
| `pictures` | folder | Opens that picture folder in the Pictures tab; nothing goes live |
| `showPictures` | folder | Puts that picture folder live from its first picture |
| `picture` | picture number | Puts that picture of the open folder live |
| `pictureStep` | forward or back | Steps to the next or previous picture |
| `slideshowPlay` | loop, interval, transition, animation | Plays the picture slideshow |
| `slideshowPause` | -- | Pauses the picture slideshow |
| `slideshowToggle` | -- | Plays the picture slideshow, or pauses it when it is playing |
| `presentation` | file | Opens that deck in the Presentation tab; nothing goes live |
| `showPresentation` | file | Puts that deck live from its first slide |
| `slide` | slide number | Puts that slide of the open deck live |
| `slideStep` | forward or back | Steps the deck to the next or previous slide |
| `deckPlay` | loop, interval, transition, animation | Plays the open deck through its slides |
| `deckPause` | -- | Pauses the deck |
| `deckToggle` | -- | Plays the deck, or pauses it when it is playing |
| `presentationBlank` | on, off or toggle | Blanks the presentation's output to black, or brings it back |
| `presentationClear` | -- | Closes the deck and clears it from the output |
| `presentationLoop` | on, off or toggle | Turns the deck's loop on or off |
| `wait` | seconds | Waits before the next action in the list |
| `macro` | name | Runs a macro |
| `mediaOpen` | file | Opens that media file in the Media tab; nothing goes live |
| `mediaShow` | file | Puts that media file live and plays it |
| `mediaVolume` | percent | Sets the media's volume |
| `mediaMute` | on, off or toggle | Mutes or unmutes the media |
| `mediaSubtitles` | on, off or toggle | Shows or hides the media's subtitles |
| `mediaScale` | fit, fill or stretch | Sets how media meets every output |
| `mediaLoop` | on, off or toggle | Turns the media's loop on or off |
| `mediaSeek` | seconds, or on/back by | Moves the media to a time, or on or back by some seconds |
| `announcement` | text | Puts the announcement live |
| `announcementColor` | color | Sets the announcement's text color |
| `announcementBackground` | color | Sets the announcement's background |
| `announcementPosition` | position | Sets where the announcement sits on screen |
| `announcementAlign` | alignment | Sets how the announcement's lines line up |
| `announcementAnimation` | animation | Sets how the announcement comes on |
| `announcementLoops` | loops | Sets how many times a moving announcement goes across |
| `announcementShowFor` | seconds | Sets how long the announcement stays up |
| `announcementSpeed` | seconds | Sets how long one pass of its animation takes |
| `announcementFont` | font, size, bold, italic, underline, shadow | Sets the announcement's font |
| `announcementTimerReset` | -- | Sets the announcement timer back to its start |
| `stopOthers` | -- | Stops every other run going on |
| `macroBackground` | name | Starts that macro without waiting for it |
| `note` | text | Shows the operator a note in the Macros strip |
| `ifLive` | content, live | Runs the next step only when that is (or is not) live |
| `songGoTo` | label | Puts that section of the song up |
| `songLine` | forward or back | Steps the song a line on or back |
| `clearText` | -- | Clears the text and keeps the background |
| `blackout` | on, off or toggle | Turns every screen black, or brings them back |
| `releaseScreens` | -- | Lets go of every held or black screen |
| `selectRow` | row | Selects that schedule row without putting it live |
| `lowerThirdHide` | -- | Takes the lower third off the output |
| `atemCut` | M/E | Cuts the ATEM's preview to program |
| `atemAuto` | M/E | Takes the ATEM's preview to program with its transition |
| `atemPreview` | M/E, input | Puts an input on the ATEM's preview |
| `obsStream` | on, off or toggle | Starts or stops OBS streaming |
| `obsRecord` | on, off or toggle | Starts or stops OBS recording |
| `http` | url, method, body | Sends an HTTP request |
| `oscSend` | address, argument | Sends an OSC message |
| `midiSend` | note or control change, channel, number, value | Sends a MIDI message |
| `tabStep` | forward or back | Moves to the next or previous tab |
| `openWindow` | window | Opens Settings, the Song Library, the Calendar, Statistics or Keyboard Shortcuts |
| `bibleStep` | next or previous verse or chapter | Steps the Bible as its arrow keys do |
| `transpose` | semitones | Moves the Browser Source outputs' chords |
| `songRow` | forward or back | Puts the next or previous song row live |
| `scheduleAdd` | kind, value | Adds a song, file, web page or label to the schedule |
| `scheduleLoad` | file | Opens a saved schedule |
| `pictureFile` | file | Puts one picture live |
| `waitEvent` | row, live or clear | Waits for the schedule, the output or a clear |
| `sound` | file, volume | Plays a sound |
| `vmix` | host, function, input, value | Calls a vMix function |
| `atemAux` | aux, input | Routes an ATEM aux output |
| `atemTransition` | M/E, style | Sets the ATEM's transition |
| `web` | url | Puts a web page live |
| `scene` | name | Puts a Canvas scene live |
| `qaNext` | -- | Puts the next approved question live |
| `qaClear` | -- | Takes the question down |
| `captions` | on, off or toggle | Puts the live captions up or down |
| `mediaFade` | percent, seconds | Fades the media's volume |
| `outputProfile` | screen, profile | Gives an output a profile |
| `outputSwitch` | kind, name, on, off or toggle | Turns NDI, OMT or Browser Source outputs on or off |
| `waitUntil` | time of day | Waits until that time; past it, runs on at once |
| `waitMedia` | -- | Waits for the playing media to stop, once it has started |
| `waitOperator` | prompt | Waits for the operator to press Continue |
| `repeat` | times | Runs the actions after it that many times, or until stopped |

- **A new module, `:show-control`**: the `Action` type, the list runner and the trigger mappings,
  with no Compose and nothing of the app's -- the app supplies one `ShowHost` interface of the calls
  above, built from what already exists (`CalendarHost`/`fireCue`, `ScheduleActions`,
  `OBSWebSocketManager.setScene`, `AtemClient.setKeyOnAir`, `CompanionSatelliteViewModel
  .pressButton`, `LowerThirdSequencer.run`, the announcement timer, `MediaViewModel`).
- **Serialized with an explicit `@SerialName` on every action**, never a class name, so the module
  can move without orphaning anyone's schedule (the rule in `settings/AGENT.md`). Unknown actions in
  a newer file are kept and skipped, as `CueAction` strings are today.
- **A list runs in order**, one coroutine per run; `wait` suspends it. A run is cancelled when its
  row fires again, or on Clear All.
- **The Calendar's cue sheet keeps working**: `CueAction`'s strings (`project`, `countdown`,
  `goLive`, `scene`, `blank`) become actions, and `obsScene`/`atemKey` start doing what they say.

### Cue actions

Each schedule row can carry a list of actions that run **when the row reaches the air**:

- Stored beside the rows in the `.schedule` file, keyed by row id, like `notes` and `timing`
  (`ScheduleFileV2.actions`). Older files read unchanged; older builds ignore the field.
- **With preview mode on they run on Take**, through the same deferral the Preview bus already
  uses for statistics (`PreviewBus.onAir`), so cueing a row never switches OBS.
- Stepping within the item on air (the next verse, the next section) does not fire them again.
- `CueRunner`'s rule still holds: when the operator has taken over, an automatic run yields.

### Macros

A macro is a named action list in settings, run from:

- a **Macros panel** of buttons;
- a **key**: any macro can be bound in the shortcut settings, beside the built-in actions;
- **HTTP** `POST /api/macro/{name}` and the WebSocket `macro` command;
- **Companion**, as actions and button feedback;
- **MIDI and OSC** (below).

A macro may run another; nesting deeper than 8 stops with a warning rather than looping.

### MIDI and OSC

A new module, `:control-in`:

- **MIDI in** through `javax.sound.midi` (in the JDK): notes, control changes and MIDI Show Control.
- **OSC in** over UDP, with a small codec of our own: OSC 1.0 messages and bundles are a few hundred
  lines, and nothing in the build reads OSC today.
- **A mapping table** in settings: a trigger (`note 60 on channel 1`, `/cp/macro/walk-in`) to an
  action or macro, with **Learn**: press the pad, pick the action.
- **Out**: the same table in reverse -- on go-live, take and clear, send a note or an OSC message,
  for lighting desks.
- The device and socket layers stay thin; parsing and mapping are plain functions, tested headless.

The reference for the trigger kinds, matching, Learn, MSC and the outputs is `docs/CONTROL_IN.md`.

## Output isolation

Every output window composes on the operator UI's event thread and shares its Compose snapshot
state, and the off-screen outputs (`ComposeScenePump`) confine themselves to that thread on
purpose, to avoid a snapshot-observer lock inversion. So a hung operator UI freezes every output,
and a second render thread inside the same process cannot share that state safely.

This phase does three things, in order:

1. **A watchdog**: in a debug build, a frame of the event thread over budget is logged with its
   stack (`Log.warn`, so it reaches the crash report's breadcrumbs). The thread-dump code from the
   test suite's hung-test reporter moves into `:diagnostics` to serve both.
2. **The output paths stop touching the disk while composing** -- the file checks in the background,
   song background, looping video, lower-third cache and follower media paths.
3. **A spike on an output process**: the program, as plain cues plus the state behind them, sent to
   a separate process that draws the outputs. The decision -- build it, or stop at the watchdog -- is
   recorded here after the spike, with the cost measured.

### Decision: the watchdog and the disk fixes ship; the output process does not, yet

The spike was a reading of the code, not a prototype; the cost of a stall was then measured. It found:

- **Every output window and every off-screen output share the event thread by design.** The on-screen
  windows compose on it, and `ComposeScenePump` and `LowerThirdOffscreenRenderer` are confined to it
  because their scenes share Compose's global snapshot observers with the operator UI (the 2026-08-29
  lock inversion). A second render thread in the same process cannot be made safe, so isolation
  means a second process.
- **The program is mostly data, and not all of it.** `Cue` is plain values for verses, songs,
  messages, props, announcements, lower thirds, backgrounds and web pages. But it also names things
  that only exist inside this process: a presentation deck with its animation timeline and cached
  slide images, a scene fed by cameras, screen capture and NDI/OMT receivers, a VLC player for
  video, the Lottie render cache and the settings the looks resolve against. An output process
  needs its own copy of every one, kept in step.
- **The cost is a new piece of the app, not a change to one.** It needs a wire format for the
  program and every state behind it, a second JVM to launch, supervise and restart, its own
  decoders and capture inputs, and a way to keep it in step with settings. It would also change what
  "the output window" is on every platform.
- **What a UI hang costs today is bounded by what the watchdog now reports.** A frozen event thread
  freezes every output with the last frame still on screen; the watchdog names where it was stuck,
  and the five disk calls that could cause it on the output paths are gone.

#### Measured

`./gradlew :composeApp:isolationBenchmark` (2026-10-08, the reference Mac: macOS 26.5.1, Apple
silicon, Metal, 60 Hz) puts one on-screen output window up drawing a changing song verse, and blocks
the event thread on a schedule with the same `UiStallInjector` a dev build takes from
`-Dchurchpresenter.injectUiStall=<ms>,<everySec>`:

| Injected stall | Longest output gap | Dropped frames in 8 s |
|---:|---:|---:|
| none | 17.7 ms | 0 |
| 100 ms | 117.7 ms | 7 |
| 500 ms | 520.7 ms | 5 |
| 2000 ms | 2012.0 ms | 2 |

Inside one process there is **no isolation at all**: the output freezes for the whole stall plus a
frame, once per stall. Against that, the one-hour soak (`soakTest -PsoakMinutes=60`,
`benchmarks/budgets.md`) runs a scripted service with `UiWatchdog` counting and records **no stall
past 250 ms; the longest the event thread took to answer was 62 ms** — under four frames.

So decision 7 stands on that evidence: ship the watchdog and the I/O fixes, and leave the output
process until a stall is seen in the field that they do not explain. If it is built, start with the narrowest process that helps -- one
that only holds the last frame of a window and keeps the projector black-free if the UI dies --
before moving any composition into it.

### Release builds report their stalls

A stall "seen in the field" needs a watchdog in the field, so `UiWatchdog` now runs in every build,
started in `main.kt` once `CrashReporter` is set up. `UiStallReporter` decides what each stall is:

- **The budget follows the outputs**: 100 ms (six frames at 60 Hz) while any output shows content,
  500 ms otherwise in a release build, 250 ms in a debug build. A ping keeps the budget it was posted
  with.
- **Startup is skipped**: nothing counts until 30 s after the main window's first frame. A first
  launch stalls for a second or more while it loads.
- **A release build sends each stall to Sentry** as a warning titled "UI thread stalled", carrying
  the event thread's stack from while it was stuck, `stall.live` and `stall.length` tags, and the
  exact length as an extra. It groups on the first frame of the app's own code, so one cause is one
  issue. At most ten a run; a debug build only logs them, so a breakpoint never reaches Sentry.
  Not every stall is worth sending (`diagnostics/AGENT.md`, "What is sent").
- **Telemetry counts the services.** Each run records how long an output was live and how many
  stalls past 500 ms began while it was; the next launch's ping sends them as `liveMinutes` and
  `liveStalls`. A run with live minutes is a service.

**The gate.** Once a release with this has been out four to six weeks: if more than 1% of services
have a live stall past 500 ms, the output process is scheduled. The hot stacks are fixed either way.

### The output guard: a crash shows the last slide, not the desktop

A hang freezes the last frame, which an audience may not notice; a crash takes the output windows
away and puts the desktop on the projector. The output guard (`:output-guard`, dev mode only) is the
narrowest process that helps: it moves no composition out of the app.

- **It is the app started again** with `--output-guard <folder>`; `main` runs the guard and nothing
  else. It opens one borderless window per output, at normal level under the output's always-on-top
  window, showing the output's last still — black before the first.
- **The app keeps it told** through a memory-mapped file: its pid, a heartbeat from a thread of its
  own, a tick from the event thread, whether anything is live, and where each output is. A moment
  after anything on air changes, it saves a still of each output — read from the window's Skia
  surface, off the event thread — and the live Bible and song state.
- **When the app dies** the guard raises its windows over everything on those screens, starts the
  app again with `--relaunched-by-output-guard`, and leaves once the new app's outputs are up. The
  new app puts the live verse or song slide back on air; other content comes back empty.
- **On a hang** it covers the outputs with their stills only when *Cover a frozen app* is on, after
  3 s without a tick while live, and drops back when the app answers.
- **A quit on purpose** — the switch off, the app closing, a shutdown hook — tells it to leave.

Checked on macOS (2026-10-15): a guard window stays under a live output even when pushed to the
front at its own level, and covers the screen, over other apps' windows, the moment the app is
killed. Windows and Linux are not yet checked; Wayland gives no window order between clients.

## Migration

Each step shippable on its own, each keeping every existing test green:

1. **`LiveShow` wired in** for the layers held whole, and `clearLayer` for every layer (no visible change).
2. **Messages**: cue, renderer, templates, look switch, API, Instance Link layer, panel.
3. **Props**: the `PROPS` layer, definitions, renderer, panel, API.
4. **Clear groups**.
5. **`:show-control`**: actions, runner and host; the cue sheet's actions mapped onto it, OBS and
   ATEM made real.
6. **Cue actions** on schedule rows, and their editor.
7. **Macros**: panel, keys, API, Companion.
8. **MIDI and OSC** in and out (`:control-in`).
9. **Watchdog, output-path I/O, isolation spike.**

Steps 1–3 and 9 must show no regression on the render benchmark and the soak test.

## Decisions (proposed -- confirm or change at review)

1. **Messages** are their own content type on the Messages layer, drawn with the announcement look
   until themes; slide content going live takes them down.
2. **Props** get a layer of their own (`PROPS`, above Graphics), so a logo bug and a lower third are
   up at once.
3. **Clear groups** are user-defined sets of layers; Clear All keeps the background.
4. **One action vocabulary** in `:show-control`, serialized by explicit names; the Calendar's
   `CueAction` strings map onto it.
5. **Cue actions run on air**, so on Take in preview mode, and not again on stepping.
6. **OSC** with a codec of our own rather than a library; MIDI through the JDK.
7. **Output isolation** starts with the watchdog and the I/O fixes; an output process is decided after
   a spike. *Confirmed by measurement (Output isolation, Measured): a stall freezes every output for
   its full length, and an hour of service produces none past 250 ms.*
