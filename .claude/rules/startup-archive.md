---
paths:
  - "build-logic/src/main/kotlin/cp.app-cds.gradle.kts"
  - "composeApp/cds/**"
  - "composeApp/**/StartupArchive*.kt"
  - "composeApp/**/ArchiveTrust*.kt"
  - "composeApp/build.gradle.kts"
---

### Windows startup archive (`cp.app-cds`, `StartupArchive.kt`)
The Windows app builds its own class-data-sharing archive on the user's PC; the build ships no archive.
- **Why not at build time.** JDK 21 stats every jar an archive was dumped from at its dump-time absolute
  path (existence, size, time in UTC seconds) before it compares classpaths, so a relocated copy is refused
  (`Required classpath entry does not exist`, `timestamp has changed`). The installer cannot reproduce those
  files: each package task writes fresh jar copies, the MSI stores times as DOS local time in 2-second steps
  and reads them back in the installing PC's time zone. An archive dumped from the INSTALLED jars at their
  installed paths maps (any install folder).
- **What the build ships.** `cp.app-cds` puts the JDK's `java.exe` into the runtime image (jlink's
  `--strip-native-commands` removes it; `-Xshare:dump` needs it) and `composeApp/cds/app.classlist` into
  `app/resources` (the dump's `-XX:SharedClassListFile`). `verifyStartupArchiveInputs` fails the package if
  either is missing or `java.exe` does not start as the runtime's own version.
- **How the JVM finds the archive.** The launcher config names one literal path,
  `-XX:SharedArchiveFile=C:\ProgramData\ChurchPresenter\startup\app-<version>.jsa`. The jpackage config expands
  `$APPDIR` and `$ROOTDIR` only (no `%LOCALAPPDATA%`), `Program Files` is not writable at run time, and the JVM
  ignores a named file that is not there (`-Xshare:auto`). So there is no per-user fallback folder; if
  ProgramData cannot be written the app does nothing and the report says `failed (archive folder not writable)`.
  `ChurchPresenter` itself is shared with the web engine's cache and keeps ProgramData's default access rules,
  so the archive has a folder of its own, `startup`.
- **Who may be trusted with that folder (`ArchiveTrust.kt`).** The JVM maps whatever file is at the named path
  before any app code runs, so a folder or file another user made or can write to hands them code in the next
  launch. The app makes `startup` itself, closed to others (`icacls`: SYSTEM and Administrators full, this user
  modify, Users read and run, no inherited rules), and before it reports `ready` or dumps it reads the access
  rules of the folder and every file in it through JNA (SIDs, never account names, which are localized): the
  owner must be this user, Administrators, SYSTEM or TrustedInstaller; no one else may hold a right to add,
  delete or re-own (even "create files only", which would let a file be planted); the folder must be a plain
  folder, not a junction. Otherwise: no dump, and `failed (archive folder not trusted)`. **What the check
  cannot do:** stop the JVM mapping a file that is already there (the launcher's option is fixed and read
  before our code), so a hostile pre-made folder is reported, not neutralized; delete it as an administrator
  and the app makes it anew. A second Windows user of the same install therefore sees `failed (archive folder
  not trusted)` for the first user's folder, builds nothing, and still benefits from the first user's archive
  (the JVM maps it: the jars are the same) — the first user to start the app owns the folder. Files an earlier
  build left directly in `ChurchPresenter` are removed at start-up.
- **When.** `StartupArchiveRunner` (after the single-instance lock) cleans up, reports the state, waits for the
  main window's first frame and a minute of uptime, then starts one dump if the state is `absent`.
  States, in the report header's `startup archive:` line: `absent`, `building`, `ready`, `failed (reason)`.
  Ready means the archive exists and its stamp equals the fingerprint of the classpath's jar paths, sizes and
  times plus the JVM version; a different install of the same version rebuilds once. A dump that failed leaves a
  marker for that fingerprint in `~/.churchpresenter` and is not retried. A lock file (pid and time) keeps a
  second dump out and goes stale when its pid is dead or after 30 minutes.
- **How.** A batch file (`~/.churchpresenter/startup-archive-<version>.cmd`) runs `java -Xshare:dump` at
  below-normal priority into `app-<version>.jsa.tmp`, and only on success copies the stamp and renames the
  archive; on failure it deletes the temporary files and writes the marker. The JVM writes its archive
  read-only, so the script force-deletes a stale archive (another install of the same version) before the
  move and force-deletes the temporary file on failure. It is a process of its own, so
  closing the app does not stop it. Start-up deletes other versions' archives, stamps, locks, temporary files
  and markers.
- **C2 delay (Windows launcher).** The launcher also carries `-XX:Tier4InvocationThreshold=50000`,
  `-XX:Tier4MinInvocationThreshold=6000`, `-XX:Tier4CompileThreshold=150000` and
  `-XX:Tier4BackEdgeThreshold=400000` (HotSpot's defaults ×10), in the same `os.name` gate in
  `composeApp/build.gradle.kts`, so C2's compiler threads stay off the startup path on a small machine.
  They appear in the report header's `jvm options`.
- **Store (MSIX) installs** do nothing: a write to ProgramData from a packaged app is not verified, and the
  report says so. **Not off Windows**, and not when the launcher named no archive (an IDE or Gradle run).
- **Refresh the class list** after a large change to what the app loads before its first window: run a
  packaged build with `-Xshare:off -XX:DumpLoadedClassList=app.classlist`, close the main window, replace
  `composeApp/cds/app.classlist`.

