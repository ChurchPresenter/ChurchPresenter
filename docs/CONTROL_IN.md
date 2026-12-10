# MIDI and OSC control (`:control-in`)

**Dev mode only**. Outside dev mode every
port stays closed -- the app hands the hub an empty `ControlSettings` (`ControlWiring.kt`), so saved
mappings and outputs do nothing until dev mode is on again. The **MIDI & OSC** dialog is opened
from the Macro Builder, whose Macros button sits in the preview sidebar's row of buttons.

What this covers: how a lighting desk, Ableton or a stage controller drives the show over MIDI or
OSC, and how the show sends MIDI or OSC back out. Source: `control-in/src/main/kotlin/org/
churchpresenter/controlin/` -- `Trigger.kt`, `ControlSettings.kt`, `Midi.kt`, `Osc.kt`,
`Devices.kt`, `ControlHub.kt`. The settings live in `AppSettings.control`.

## Ports

| Field | Means | Off when |
|---|---|---|
| `midiInput` | The MIDI input device, by its system name (hardware only -- not a software sequencer or synthesizer) | blank |
| `midiOutput` | The MIDI output device, by its system name | blank |
| `oscInPort` | The UDP port OSC is received on, on every interface | `0` |
| `oscOutHost` / `oscOutPort` | Where OSC is sent, over UDP | host blank or port `0` |

Each port shows as off, open or failed (it was named but would not open: the device is gone, the
port is taken). Saving a mapping does not reopen a port; only a port whose own setting changed is
closed and opened again.

## Triggers

A mapping listens for one trigger. Each trigger has a `kind`, stored by these names:

| `kind` | What arrives | Fields that match |
|---|---|---|
| `midiNote` | A MIDI note on (velocity above 0) | `channel`, `number` (the note) |
| `midiCc` | A MIDI control change | `channel`, `number` (the controller), `value` |
| `msc` | A MIDI Show Control SysEx command | `address` (the command), `cue` |
| `osc` | An OSC message (also each message inside a bundle) | `address` (the path), `value` |

A `kind` the build does not know -- one written by a newer build -- never matches; it does not fail
the settings load.

### Matching rules

- **Channel** counts from 1. A trigger `channel` of `0` matches any channel. MSC and OSC ignore it.
- **Notes** match on channel and note number only; the velocity is not compared. A note on with
  velocity 0 is a note off and is ignored, as are note offs, clock and every other message.
- **Control changes** match on channel and controller number, and on `value` unless it is `-1`
  (any). `-1` is the default, so a mapping fires on every move of the fader unless a value is set.
- **MSC** matches the command name case-insensitively, and the `cue` exactly; a blank `cue` matches
  every cue (or none).
- **OSC** matches the address exactly (no wildcards), and `value` unless it is `-1`. The value an
  OSC message is matched on is its **first numeric argument**, truncated to an integer (a float
  `0.9` is `0`); a message with no numeric argument has value `-1`, so it matches only a trigger
  whose `value` is `-1`.
- **Every mapping that matches runs**, in table order -- two mappings on the same pad both fire.
- A malformed MIDI message or OSC packet is dropped, never thrown.

**OSC addresses are user-learned.** The app defines no OSC address space of its own: there is no
built-in `/cp/...` path. Whatever address a desk sends is the address the mapping matches, set by
Learn or typed in.

### Learn

Press **Learn**, then press the pad, move the fader or fire the cue on the device: the next thing
that arrives on an open input becomes the trigger instead of running any mapping. What is saved:

| Arrived | Saved as |
|---|---|
| Note on | `midiNote` with its channel and note; velocity not kept |
| Control change | `midiCc` with its channel and controller; `value` `-1` (any), so learning a fader learns the fader, not the position it was in |
| MSC command | `msc` with its command and cue |
| OSC message | `osc` with its address; `value` `-1` (any) |

Learn waits until something arrives or it is cancelled. Narrow a learned trigger by editing it
afterwards -- set a `value`, or set `channel` to `0` to take any channel.

### MIDI Show Control

An MSC message is `F0 7F <device> 02 <format> <command> [cue ...] F7`. The device id and command
format are not checked. The cue is the ASCII bytes after the command, up to the first `00` (the cue
list and path that may follow are not kept). Supported commands, by their stored name:

| Byte | `address` |
|---|---|
| `01` | `GO` |
| `02` | `STOP` |
| `03` | `RESUME` |
| `04` | `TIMED_GO` |
| `05` | `LOAD` |
| `06` | `SET` |
| `07` | `FIRE` |
| `08` | `ALL_OFF` |
| `09` | `RESTORE` |
| `0A` | `RESET` |
| `0B` | `GO_OFF` |

Any other command byte, and any other SysEx, is ignored.

### OSC

OSC 1.0 over UDP, with a codec of the app's own. Messages and bundles (`#bundle`, nested bundles
unpacked; the time tag is ignored -- everything runs on arrival) are read. Argument types read:
`i`, `f`, `h`, `d`, `s`, `b`, `T`, `F`, `N`, `I`. A message with no type-tag string is read as having
no arguments.

## Actions

A mapping runs a list of show-control actions, in order, exactly as a macro does (one run per
press, through the app's `ActionRunner`). Each action is a JSON object whose `type` is its serial
name; the other fields are its arguments. Fields an action does not have are ignored, and a `type`
this build does not know is kept and skipped.

| `type` | Fields | Does |
|---|---|---|
| `set` | `rowId`, or `item` (a schedule item); `plays` (default 1, 0 loops) | Puts a schedule row, or the item carried, on air |
| `preview` | `rowId`, or `item` | Cues it on Preview |
| `take` | `layer` (blank = every layer) | Takes what is cued to air |
| `clear` | `layer` (e.g. `SLIDE`, `MESSAGES`) | Takes one layer off air |
| `clearAll` | -- | Takes everything off air, as the Clear button does |
| `clearGroup` | `group` (id or name) | Clears an operator's clear group |
| `holdScreen` | `screen` (number from 1, or `all`), `mode` (`hold`, `blank`), `on` (`true`, `false`, or absent to toggle) | Holds a screen on its last frame or black, or releases it |
| `message` | `text`, or `template` with `tokens`; `durationSeconds` | Puts a message up |
| `prop` | `prop` (id or name), `on` (`true`, `false`, or absent to toggle) | Switches a prop |
| `lowerThird` | `preset` (name) | Runs a lower-third preset |
| `timer` | `mode` (`duration`, `clock`, `count_up`), `seconds`, `until` (`HH:mm`) | Starts an announcement timer |
| `media` | `command` (`play`, `pause`, `stop`, `toggle`) | Controls the loaded media |
| `obsScene` | `scene` | Switches OBS's program scene |
| `atemKey` | `downstream`, `mixEffect`, `keyer` (from 0), `on` | Puts an ATEM keyer on or off air |
| `atemMacro` | `index` (from 0) | Runs an ATEM macro |
| `companion` | `connection`, `button`, `placement` (`TAB`, `LEFT_SIDEBAR`, `RIGHT_SIDEBAR`, or blank for any) | Presses a button on a Companion Satellite surface |
| `next` | -- | Goes live with the next schedule row |
| `previous` | -- | Goes live with the previous schedule row |
| `advance` | -- | Steps the song, pictures or deck on air one section, picture or slide on; at its end, or for anything else, goes live with the next schedule row |
| `retreat` | -- | Steps back the same way, then goes live with the previous schedule row |
| `tab` | `tab` (`BIBLE`, `SONGS`, …) | Shows that tab of the main window |
| `bibleOrder` | `translations` (file names, in order) | Sets the Bible stack to those translations, in that order |
| `bibleCycle` | `forward` (true or false) | Turns the Bible stack a place: the next or previous translation on top |
| `bibleSwap` | -- | Swaps the top two translations of the Bible stack |
| `bibleSearch` | `query` | Searches the Bible tab: a reference goes there, words list what matches |
| `passage` | `reference` (`Psalm 23:1-6`) | Puts that passage live from the Bible tab |
| `song` | `query` (a number or a title) | Puts that song live |
| `songSearch` | `query` | Searches the Songs tab, as if typed in its search box |
| `songSection` | `forward` (true or false) | Steps the Songs tab to the next or previous section |
| `songTitle` | -- | Puts the selected song's title slide live |
| `songLanguageOrder` | `languages` (slots, `0` the primary) | Sets the order a song's languages are shown in |
| `songLanguageCycle` | `forward` (true or false) | Turns the selected song's languages a place |
| `songbook` | `songbook` (blank for all) | Shows only that songbook in the Songs tab's list |
| `pictures` | `folder` | Opens that picture folder in the Pictures tab; nothing goes live |
| `showPictures` | `folder` | Puts that picture folder live from its first picture |
| `picture` | `index` (from 0) | Puts that picture of the open folder live |
| `pictureStep` | `forward` (true or false) | Steps to the next or previous picture |
| `slideshowPlay` | `loop`, `interval` (seconds), `transitionMs`, `animation` (`CROSSFADE`, `FADE`, `SLIDE_LEFT`, `SLIDE_RIGHT`, `NONE`); each absent keeps the Pictures tab's | Plays the picture slideshow |
| `slideshowPause` | -- | Pauses the picture slideshow |
| `slideshowToggle` | -- | Plays the picture slideshow, or pauses it when it is playing |
| `presentation` | `file` | Opens that deck in the Presentation tab; nothing goes live |
| `showPresentation` | `file` | Puts that deck live from its first slide |
| `slide` | `index` (from 0) | Puts that slide of the open deck live |
| `slideStep` | `forward` (true or false) | Steps the deck to the next or previous slide |
| `deckPlay` | `loop`, `interval` (seconds), `transitionMs`, `animation`; each absent keeps the Presentation tab's | Plays the open deck through its slides |
| `deckPause` | -- | Pauses the deck |
| `deckToggle` | -- | Plays the deck, or pauses it when it is playing |
| `presentationBlank` | `on` (true, false, or absent to toggle) | Blanks the presentation's output to black, or brings it back |
| `presentationClear` | -- | Closes the deck and clears it from the output |
| `presentationLoop` | `on` (true, false, or absent to toggle) | Turns the deck's loop on or off |
| `wait` | `seconds` (decimal) | Waits before the next action |
| `macro` | `name` | Runs a macro |
| `mediaOpen` | `file` | Opens that media file in the Media tab; nothing goes live |
| `mediaShow` | `file` | Puts that media file live and plays it |
| `mediaVolume` | `percent` (0 to 100) | Sets the media's volume |
| `mediaMute` | `on` (true, false, or absent to toggle) | Mutes or unmutes the media |
| `mediaSubtitles` | `on` (true, false, or absent to toggle) | Shows or hides the media's subtitles |
| `mediaScale` | `mode` (`FIT`, `FILL`, `STRETCH`) | Sets how media meets every output |
| `mediaLoop` | `on` (true, false, or absent to toggle) | Turns the media's loop on or off |
| `mediaSeek` | `seconds`, `relative` (true to move by them) | Moves the media to a time, or on or back by some seconds |
| `announcement` | `text` (blank keeps the tab's) | Puts the announcement live |
| `announcementColor` | `color` (`#RRGGBB`) | Sets the announcement's text color |
| `announcementBackground` | `color` (`#RRGGBB`, or `#00000000` for none) | Sets the announcement's background |
| `announcementPosition` | `position` (`Top Left` ... `Bottom Right`) | Sets where the announcement sits on screen |
| `announcementAlign` | `alignment` (`Left`, `Center`, `Right`) | Sets how the announcement's lines line up |
| `announcementAnimation` | `animation` (`SLIDE_FROM_BOTTOM`, `SLIDE_FROM_TOP`, `SLIDE_FROM_LEFT`, `SLIDE_FROM_RIGHT`, `FADE`, `NONE`) | Sets how the announcement comes on |
| `announcementLoops` | `loops` (0 = until cleared) | Sets how many times a moving announcement goes across |
| `announcementShowFor` | `seconds` (0 = until cleared) | Sets how long the announcement stays up |
| `announcementSpeed` | `seconds` | Sets how long one pass of its animation takes |
| `announcementFont` | `font`, `size`, `bold`, `italic`, `underline`, `shadow`; each absent keeps the tab's | Sets the announcement's font |
| `announcementTimerReset` | -- | Sets the announcement timer back to its start |
| `stopOthers` | -- | Stops every other run going on -- other macros and schedule rows' actions |
| `macroBackground` | `name` | Starts that macro and runs on without waiting for it |
| `note` | `text` | Shows the operator a note in the Macros strip; nothing goes on the output |
| `ifLive` | `content` (`ANY`, `NOTHING`, `BIBLE`, `LYRICS`, `MEDIA` ...), `live` (true or false) | Runs the next step only when that is live -- or, `live` false, when it is not |
| `songGoTo` | `label` (`Chorus`, `Verse 2`, `Bridge`) | Puts that section of the song up |
| `songLine` | `forward` (true or false) | Steps the song a line on or back |
| `clearText` | -- | Clears the text from the output and keeps its background |
| `blackout` | `on` (true, false, or absent to toggle) | Turns every screen black, or brings them back |
| `releaseScreens` | -- | Lets go of every held or black screen |
| `selectRow` | `rowId` | Selects that schedule row without putting it live |
| `lowerThirdHide` | -- | Takes the lower third off the output |
| `atemCut` | `mixEffect` (from 0) | Cuts the ATEM's preview to program |
| `atemAuto` | `mixEffect` (from 0) | Takes the ATEM's preview to program with its set transition |
| `atemPreview` | `mixEffect` (from 0), `input` (the switcher's number: 1 is Camera 1) | Puts that input on the ATEM's preview |
| `obsStream` | `on` (true, false, or absent to toggle) | Starts or stops OBS streaming |
| `obsRecord` | `on` (true, false, or absent to toggle) | Starts or stops OBS recording |
| `http` | `url`, `method` (`GET`, `POST`, `PUT`, `DELETE`), `body` | Sends an HTTP request; an error status fails the step |
| `oscSend` | `address`, `argument` | Sends an OSC message on the OSC output port |
| `midiSend` | `controlChange` (true or false), `channel` (from 1), `number`, `value` | Sends a MIDI note or control change on the MIDI output port |
| `tabStep` | `forward` (true or false) | Moves to the next or previous tab of the main window |
| `openWindow` | `window` (`SETTINGS`, `SONG_LIBRARY`, `CALENDAR`, `STATISTICS`, `SHORTCUTS`) | Opens that window |
| `bibleStep` | `step` (`NEXT_VERSE`, `PREVIOUS_VERSE`, `NEXT_CHAPTER`, `PREVIOUS_CHAPTER`) | Steps the Bible as its arrow keys do |
| `transpose` | `steps` (semitones, negative goes down) | Moves the chords the Browser Source outputs show |
| `songRow` | `forward` (true or false) | Puts the next or previous song row of the schedule live |
| `scheduleAdd` | `kind` (`song`, `file`, `web`, `label`), `value` | Adds a row to the schedule without putting it live |
| `scheduleLoad` | `file` | Opens that saved schedule |
| `pictureFile` | `file` | Puts that one picture live |
| `waitEvent` | `event` (`row`, `live`, `clear`) | Waits until the schedule moves on, something goes live, or the output is cleared |
| `sound` | `file` (WAV, AIFF or AU), `volume` (0-100) | Plays a sound without waiting for it |
| `vmix` | `host`, `function`, `input`, `value` | Calls a vMix function over its web API |
| `atemAux` | `aux` (from 0), `input` | Sends an input to an ATEM aux output |
| `atemTransition` | `mixEffect` (from 0), `style` (`MIX`, `DIP`, `WIPE`, `DVE`, `STING`) | Sets the transition an ATEM auto runs |
| `web` | `url` | Puts that web page live |
| `scene` | `name` | Puts that saved Canvas scene live |
| `qaNext` | -- | Puts the next approved Q&A question live |
| `qaClear` | -- | Takes the Q&A question off the output |
| `captions` | `on` (true, false, or absent to toggle) | Puts the live captions up or takes them down |
| `mediaFade` | `percent` (0-100), `seconds` | Fades the media's volume to that level |
| `outputProfile` | `screen` (a number, or `all`), `profile` (its name) | Gives the output that profile |
| `outputSwitch` | `kind` (`ndi`, `omt`, `browser`), `name` (blank for all), `on` (true, false, or absent to toggle) | Turns those outputs on or off |
| `waitUntil` | `time` (`10:29:30` or `10:30`) | Waits until that time of day; past it, runs on at once |
| `waitMedia` | -- | Waits for the playing media to stop, once it has started |
| `waitOperator` | `prompt` | Waits for the operator to press Continue, showing them the prompt |
| `repeat` | `times` (0 = until stopped) | Runs the actions after it that many times |

Layers are named as the live show spells them (`SLIDE`, `MESSAGES`, ...). See `Action.kt` in
`:show-control` and `docs/SHOW_CONTROL.md`, Actions.

## Outputs

The same table in reverse: when the show does something, send a MIDI or OSC message -- for a
lighting desk to follow the service.

| `on` | Sent when |
|---|---|
| `goLive` | Something new goes on air (a content type that was not live before) |
| `take` | Take puts the Preview bus on air |
| `clear` | The last thing on air comes down, leaving nothing live |

What is sent (`message`, an `OutMessage`):

| `kind` | Sends | Fields |
|---|---|---|
| `midiNote` | A note on at velocity `value` (1--127) then its note off, on `midiOutput` | `channel` (1--16), `number`, `value` |
| `midiCc` | One control change, on `midiOutput` | `channel`, `number`, `value` (0--127) |
| `osc` | One OSC message to `oscOutHost`:`oscOutPort` | `address`, `argument` -- sent as an int if it reads as one, else a float, else a string; blank sends no argument |

Out-of-range MIDI numbers are clamped. A send to a port that is not open, or that fails, is
dropped. `msc` is not an output kind; nothing is sent for it.

## Example

One mapping and one output, as they are stored in `AppSettings.control`:

```json
{
  "midiInput": "nanoKONTROL2",
  "oscInPort": 9000,
  "oscOutHost": "192.168.1.40",
  "oscOutPort": 8000,
  "mappings": [
    {
      "id": "map-walk-in",
      "name": "Walk in",
      "trigger": { "kind": "midiNote", "channel": 1, "number": 60, "value": -1, "address": "", "cue": "" },
      "actions": [
        { "type": "message", "template": "Welcome", "durationSeconds": 30 },
        { "type": "wait", "seconds": 2.0 },
        { "type": "macro", "name": "Walk in" }
      ]
    },
    {
      "id": "map-clear",
      "name": "Desk clear",
      "trigger": { "kind": "osc", "channel": 1, "number": 0, "value": -1, "address": "/desk/clear", "cue": "" },
      "actions": [ { "type": "clearAll" } ]
    }
  ],
  "outputs": [
    {
      "id": "out-live",
      "on": "goLive",
      "message": { "kind": "osc", "channel": 1, "number": 0, "value": 127, "address": "/eos/macro/5/fire", "argument": "" }
    }
  ]
}
```

Fields left at their defaults may be omitted: a trigger's `channel` is `1`, `number` `0`, `value`
`-1`, `address` and `cue` blank; an output's `message.kind` is `midiNote` with `value` `127`.
