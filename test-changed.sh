#!/usr/bin/env bash
#
# Runs only the jvmTest classes plausibly affected by what you have changed.
#
#   ./test-changed.sh                 # working tree + everything since origin/main
#   ./test-changed.sh --staged-only   # index + working tree only, ignore the branch history
#   ./test-changed.sh --dry-run       # print the gradle command, run nothing
#   ./test-changed.sh --deep          # follow one extra hop through jvmMain callers
#   ./test-changed.sh --no-fallback   # report and exit 0 rather than running the full suite
#
# This is an INNER-LOOP tool. It selects tests by name and by whole-word symbol references, which
# is a heuristic — run the full `./gradlew :composeApp:check` before you commit. What it misses:
#
#   * Transitive reach. A test exercising ScheduleViewModel never names the Constants value it
#     depends on three layers down. `--deep` buys one hop through jvmMain callers and no more.
#   * The 64 *ScreenshotTest suites compose whole app previews, so ANY composable change can move
#     pixels in a suite that never mentions the composable. Touching composables/ or tabs/? Add
#     `--tests '*ScreenshotTest'` by hand.
#   * References made through strings or reflection: testTag literals, Ktor route paths,
#     localisation keys, JSON discriminators, Class.forName.
#   * Deletes and renames. A deleted file declares no symbols; a rename looks like an unrelated
#     add plus a delete.
#   * Non-Kotlin inputs (.spb fixtures, sentry.properties, the version catalog) are reported but
#     never mapped to a suite.
#
# Over-selection is harmless — it only costs time. Under-selection is the risk the list above is
# about, which is why "no test matched" falls back to the full suite rather than reporting green.
#
set -euo pipefail

ROOT="$(git rev-parse --show-toplevel)"
cd "$ROOT"

# CHANGED - made MAIN_SRC into array to make quoting of it in commands more clear and
#          for future extension if needed
MAIN_SRC=(
  "composeApp/src/jvmMain/kotlin"
  "composeApp/src/commonMain/kotlin"
)
TEST_SRC="composeApp/src/jvmTest/kotlin"

# The other modules of this build, by directory — each maps to a `:<dir>:test` task. Read from
# settings.gradle.kts, so a new module is picked up the day it is included.
MODULE_DIRS="$(sed -nE 's/^include\(":([^"]+)"\)/\1/p' settings.gradle.kts \
                  | grep -v '^composeApp$' | paste -sd'|' -)"
MAX_PATTERNS=120          # past this a full run is cheaper than a vast --tests filter
BASE_REF="${BASE_REF:-origin/main}"

DRY_RUN=0; DEEP=0; FALLBACK=1; STAGED_ONLY=0

for arg in "$@"; do
  case "$arg" in
    --dry-run)     DRY_RUN=1 ;;
    --deep)        DEEP=1 ;;
    --no-fallback) FALLBACK=0 ;;
    --staged-only) STAGED_ONLY=1 ;;
    -h|--help)     sed -n '2,30p' "$0"; exit 0 ;;
    *) echo "unknown flag: $arg" >&2; exit 2 ;;
  esac
done

# gradlew suite; When called with no arguments, it runs the full suite
# for every fallback below, Prints the command like a filtered run does
# and under --dry-run stops there -- a fallback used to exec straight past it.
# used by run_full_suite and at the very end of the script if there are arguments to pass
# CHANGED - added helper run_function
run_gradlew() {
  # CHANGED - make cmd into array and accept arguments
  local cmd=( ./gradlew :composeApp:jvmTest -PfastTest "$@" )
  echo
  echo "${cmd[*]}"
  # CHANGED - use (( )) for integer comparison
  if (( DRY_RUN == 1 )); then
    exit 0
  fi
  exec "${cmd[@]}"
}

# The full suite; calls run_gradlew above
# CHANGED - have full_suite call the new helper with no arguments
run_full_suite() {
  run_gradlew
}

# ── 1. What changed ──────────────────────────────────────────────────────────
changed_files() {
  # CHANGED - made mb local as it is not used elsewhere
  local mb
  # CHANGED - add --no-pager for git diff/ls-files
  git --no-pager diff --name-only HEAD                       # unstaged + staged vs HEAD
  git --no-pager ls-files --others --exclude-standard        # brand-new untracked files
  # CHANGED - use (( )) for integer comparison and
  #           move mb setting into main if...then block instead of having nested if statement
  if (( STAGED_ONLY == 0 )) &&
      git rev-parse --verify --quiet "$BASE_REF" >/dev/null &&
      mb="$(git merge-base HEAD "$BASE_REF" 2>/dev/null)"; then
    git --no-pager diff --name-only "$mb" HEAD
  fi
}

# CHANGED - make ALL_CHANGED into array
ALL_CHANGED=()
mapfile -t ALL_CHANGED < <(changed_files | sort -u) || true
if (( ${#ALL_CHANGED[@]} == 0 )); then
  echo "nothing changed."
  exit 0
fi

# The app's own Kotlin only. Every other module of this build has its own suite that
# :composeApp:jvmTest cannot run, so a --tests pattern derived from one would match nothing. Those
# are reported at the end instead.
APP_KT='^composeApp/src/(jvmMain|commonMain|jvmTest|commonTest)/kotlin/.*\.kt$'

# Only files that still exist: a pattern derived from a deleted file matches nothing, and Gradle
# fails the whole invocation with "No tests found for given includes".

# CHANGED - Make these into arrays
KT_CHANGED=(); NON_KT=(); MODULES_CHANGED=()

# CHANGED - set KT_CHANGED / NON_KT by looping through ALL_CHANGED and using
#           [[ $f =~ pattern ]] to check where they should go by regex and append into array
#           this avoids using calls to grep and sed unnecesarily
for f in "${ALL_CHANGED[@]}"; do
  if [[ $f =~ ${APP_KT} ]]; then
    KT_CHANGED+=( "$f" )
  elif ! [[ $f =~ ^($MODULE_DIRS)/ ]]; then
    NON_KT+=( "$f" )
  fi

  if [[ $f =~ ^($MODULE_DIRS)/ ]]; then
    # Which modules of this build a change touched. They are all modules of the root build now, so each
    # is a task on this wrapper — but :composeApp:jvmTest still does not run any of their suites.
    MODULES_CHANGED+=( "${f%%/*}" )
  fi
done

mapfile -t MODULES_CHANGED < <(printf '%s\n' "${MODULES_CHANGED[@]}" | sort -u) || true

report_modules() {
  # CHANGED - check if MODULES_CHANGED unset using its array length
  (( ${#MODULES_CHANGED[@]} > 0 )) || return 0
  echo
  echo "modules touched — :composeApp:jvmTest does not run their suites:"
  # CHANGED - make m local as it's not used elsewhere
  local m
  # CHANGED - loop over MODULES_CHANGED as array
  for m in "${MODULES_CHANGED[@]}"; do
    echo "  ./gradlew :$m:test"
  done
}

# CHANGED - check if KT_CHANGED unset using its array length
if (( ${#KT_CHANGED[@]} == 0 )); then
  echo "no app Kotlin changed (build files / resources / fixtures / other modules only):"
  # CHANGED - print NON_KT as array
  printf '%s\n' "${NON_KT[@]}" | sed 's/^/  /'
  report_modules
  # CHANGED - use (( )) for integer comparison
  if (( FALLBACK == 0 )); then
    echo ">> --no-fallback: running nothing."
    exit 0
  fi
  echo ">> nothing to map from; running the full suite."
  run_full_suite
fi

# ── 2. Symbols to look for ───────────────────────────────────────────────────
# The file's own base name, every top-level type it declares, and every capitalised top-level
# function (i.e. every @Composable). Deliberately NOT lowercase functions or properties: `fun load`
# matches half the suite and the result stops being a filter.
symbols_of() {
  local f="$1"
  basename "$f" .kt
  grep -oE '^[[:space:]]*(public |internal |private |abstract |sealed |open |data |value |enum |annotation )*(class|object|interface)[[:space:]]+[A-Za-z_][A-Za-z0-9_]*' "$f" 2>/dev/null | awk '{print $NF}'
  grep -oE '^[[:space:]]*(public |internal |private )?fun[[:space:]]+[A-Z][A-Za-z0-9_]*' "$f" 2>/dev/null | awk '{print $NF}'
  # A file with neither (a top-level `val`, a lowercase-only helper) would otherwise leave the
  # function's status at grep's 1, which `set -e` turns into a silent abort at the call site.
  return 0
}

# A jvmTest file becomes a --tests pattern only if it declares a class of its own name. Support
# files (MediaTabTestSupport.kt, AppPreviewSupport.kt, TestSingletons.kt) fail that check and fall
# through to the symbol search, which correctly fans out to every suite that uses them.
fqn_of_test_file() {
  local f="$1" cls pkg
  cls="$(basename "$f" .kt)"
  grep -qE "^[[:space:]]*(internal |public |abstract )?class[[:space:]]+${cls}\b" "$f" || return 1
  pkg="$(grep -m1 '^package ' "$f" | awk '{print $2}')"
  [[ -n "$pkg" ]] || return 1
  echo "${pkg}.${cls}"
}

# CHANGED - make into arrays
PATTERNS=(); SYMS=(); UNMAPPED=()

# CHANGED - loop over KT_CHANGED as array
for f in "${KT_CHANGED[@]}"; do
  # CHANGED - add file symbols array
  FILE_SYMBOLS=()
  case "$f" in
    composeApp/src/jvmTest/*)
      if fqn=$(fqn_of_test_file "$f"); then
        # CHANGED - append fqn into PATTERNS array
        PATTERNS+=( "$fqn" )
      else
        # a changed test-support file
        # CHANGED - get symbols and append into SYMS array
        mapfile -t FILE_SYMBOLS < <(symbols_of "$f") || true
        SYMS+=( "${FILE_SYMBOLS[@]}" )
      fi
      ;;
    *)
      # CHANGED - get symbols and append into SYMS array
      mapfile -t FILE_SYMBOLS < <(symbols_of "$f") || true
      SYMS+=( "${FILE_SYMBOLS[@]}" )
      # --deep: one extra hop. A change to a leaf util is usually exercised through its callers,
      # and those callers are what the tests actually name.
      if (( DEEP == 1 )); then
        # CHANGED - loop over the already-stored file symbol array
        for s in "${FILE_SYMBOLS[@]}"; do
          # CHANGED - treat MAIN_SRC as array
          #shellcheck disable=SC2013
          for caller in $(grep -rlw --include='*.kt' -- "$s" "${MAIN_SRC[@]}" 2>/dev/null); do
            # CHANGED - add caller symbol array
            CALLER_SYMBOLS=()
            # CHANGED - get symbols and append into SYMS array
            mapfile -t CALLER_SYMBOLS < <(symbols_of "$caller") || true
            SYMS+=( "${CALLER_SYMBOLS[@]}" )
          done
        done
      fi
      ;;
  esac
done

# ── 3. Symbols → test classes ────────────────────────────────────────────────
mapfile -t SYMS < <(printf '%s\n' "${SYMS[@]}" | sort -u) || true
# CHANGED - loop over SYMS as array
for s in "${SYMS[@]}"; do
  # CHANGED - change hits to array
  hits=()
  # (a) naming convention: Foo.kt -> Foo*Test.kt, FooBarTest.kt, ...
  # CHANGED - loop over find output in read-while loop with using find from process substitution
  while IFS= read -r -d '' t; do
    hits+=( "$t" )
  done <   <(find "$TEST_SRC" -type f -name "${s}*Test*.kt" -print0)
  # (b) any test file mentioning the symbol as a whole word
  #shellcheck disable=SC2013
  for t in $(grep -rlw --include='*.kt' -- "$s" "$TEST_SRC" 2>/dev/null); do
    hits+=( "$t" )
  done
  found=0
  # CHANGED - loop over hits as array
  for t in "${hits[@]}"; do
    if fqn=$(fqn_of_test_file "$t"); then
      # CHANGED - append fqn to PATTERNS array
      PATTERNS+=( "$fqn" )
      found=1
    fi
  done
  # CHANGED - use (( )) for int comparison
  if (( found == 0 )); then
    # CHANGED - append to array
    UNMAPPED+=( "$s" )
  fi
done

mapfile -t PATTERNS < <(printf '%s\n' "${PATTERNS[@]}" | sort -u) || true
# CHANGED - get count from PATTERNS length
COUNT=${#PATTERNS[@]}

# ── 4. Decide ────────────────────────────────────────────────────────────────
# CHANGED - use (( )) for integer comparison
if (( COUNT == 0 )); then
  echo "Kotlin changed but no test class references it:"
  # CHANGED - print KT_CHANGED as array
  printf '%s\n' "${KT_CHANGED[@]}" | sed 's/^/  /'
  echo "  unmatched symbols: ${UNMAPPED[*]}"
  # CHANGED - use (( )) for integer comparison
  if (( FALLBACK == 0 )); then
    echo ">> --no-fallback: running nothing."
    exit 0
  fi
  echo ">> That usually means the change is untested. Running the full suite so you find out."
  run_full_suite
fi

# CHANGED - use (( )) for integer comparison
if (( COUNT > MAX_PATTERNS )); then
  echo "$COUNT candidate suites — past the point where filtering pays. Running the full suite."
  run_full_suite
fi

# CHANGED - make ARGS array and loop over PATTERNS array to create it
ARGS=()
for pattern in "${PATTERNS[@]}"; do
  ARGS+=( --tests "$pattern" )
done

echo "$COUNT suite(s) selected:"
# CHANGED - print PATTERNS as array
printf '%s\n' "${PATTERNS[@]}" | sed 's/^/  /'
# CHANGED - use (( )) for integer comparison
if (( ${#NON_KT[@]} > 0 )); then
  echo "note: non-Kotlin changes NOT covered by this selection:"
  # CHANGED - print NON_KT as array
  printf '%s\n' "${NON_KT[@]}" | sed 's/^/  /'
fi
report_modules
# CHANGED - call run_gradlew helper instead of writing out same code again
run_gradlew "${ARGS[@]}"
