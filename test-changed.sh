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

MAIN_SRC=(
  composeApp/src/jvmMain/kotlin
  composeApp/src/commonMain/kotlin
)
# The other modules of this build, by directory — each maps to a `:<dir>:test` task. Read from
# settings.gradle.kts, so a new module is picked up the day it is included.
MODULE_DIRS="$(sed -nE 's/^include\(":([^"]+)"\)/\1/p' settings.gradle.kts | grep -v '^composeApp$' | paste -sd'|' -)"
TEST_SRC="composeApp/src/jvmTest/kotlin"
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
run_gradlew() {
  local cmd=( ./gradlew :composeApp:jvmTest -PfastTest "$@" )
  echo
  echo "${cmd[*]}"
  if (( DRY_RUN == 1 )); then
    exit 0
  fi
  exec "${cmd[@]}"
}

# The full suite; calls run_gradlew above
run_full_suite() { run_gradlew ;}

# ── 1. What changed ──────────────────────────────────────────────────────────
changed_files() {
  local mb
  git diff --name-only HEAD                       # unstaged + staged vs HEAD
  git ls-files --others --exclude-standard        # brand-new untracked files
  if (( STAGED_ONLY == 0 )) && git rev-parse --verify --quiet "$BASE_REF" >/dev/null; then
    mb="$(git merge-base HEAD "$BASE_REF" 2>/dev/null || true)"
    if [[ -n "$mb" ]]; then
      git diff --name-only "$mb" HEAD
    fi
  fi
}

all_changed_files() { changed_files | sort -u ;}
print_arr() {
  if (( $# > 0 )); then
    printf '%s\n' "$@"
  fi
}
sort_arr() {
  if (( $# > 0 )); then
    print_arr "$@" | sort -u
  fi
}

ALL_CHANGED=()
if (( BASH_VERSINFO[0] >= 4 )); then
  mapfile -t ALL_CHANGED < <(all_changed_files) || true
else
  while IFS= read -r f; do
    ALL_CHANGED+=( "$f" )
  done <   <(all_changed_files) || true
fi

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
KT_CHANGED=()
while IFS= read -r f; do
  if [[ -f $f ]]; then
    KT_CHANGED+=( "$f" )
  fi
done <   <(print_arr "${ALL_CHANGED[@]}" | grep -E "$APP_KT") || true

get_non_kt() {
  print_arr "${ALL_CHANGED[@]}" | grep -vE "$APP_KT" | grep -vE "^($MODULE_DIRS)/"
}

get_changed_modules() {
  print_arr "${ALL_CHANGED[@]}" | sed -nE "s#^($MODULE_DIRS)/.*#\1#p" | sort -u
}

NON_KT=()
if (( BASH_VERSINFO[0] >= 4 )); then
  mapfile -t NON_KT < <(get_non_kt) || true
else
  while IFS= read -r f; do
    NON_KT+=( "$f" )
  done <   <(get_non_kt) || true
fi
# Which modules of this build a change touched. They are all modules of the root build now, so each
# is a task on this wrapper — but :composeApp:jvmTest still does not run any of their suites.
MODULES_CHANGED=()
if (( BASH_VERSINFO[0] >= 4 )); then
  mapfile -t MODULES_CHANGED < <(get_changed_modules) || true
else
  while IFS= read -r f; do
    MODULES_CHANGED+=( "$f" )
  done <   <(get_changed_modules) || true
fi

report_modules() {
  local m
  if (( ${#MODULES_CHANGED[@]} == 0 )); then
    return 0
  fi
  echo
  echo "modules touched — :composeApp:jvmTest does not run their suites:"
  for m in "${MODULES_CHANGED[@]}"; do
    echo "  ./gradlew :$m:test"
  done
}

if (( ${#KT_CHANGED[@]} == 0 )); then
  echo "no app Kotlin changed (build files / resources / fixtures / other modules only):"
  if (( ${#NON_KT[@]} > 0 )); then
    print_arr "${NON_KT[@]}" | sed 's/^/  /'
  fi
  report_modules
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
  grep -oE '^[[:space:]]*(public |internal |private |abstract |sealed |open |data |value |enum |annotation )*(class|object|interface)[[:space:]]+[A-Za-z_][A-Za-z0-9_]*' "$f" 2>/dev/null | awk '{print $NF}' || true
  grep -oE '^[[:space:]]*(public |internal |private )?fun[[:space:]]+[A-Z][A-Za-z0-9_]*' "$f" 2>/dev/null | awk '{print $NF}' || true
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
  if ! grep -qE "^[[:space:]]*(internal |public |abstract )?class[[:space:]]+${cls}\b" "$f"; then
    return 1
  fi
  pkg="$(grep -m1 '^package ' "$f" | awk '{print $2}')"
  if [[ -z "$pkg" ]]; then
    return 1
  fi
  echo "${pkg}.${cls}"
}

PATTERNS=(); SYMS=(); UNMAPPED=()

for f in "${KT_CHANGED[@]}"; do
  FILE_SYMS=()
  case "$f" in
    composeApp/src/jvmTest/*)
      if fqn=$(fqn_of_test_file "$f"); then
        PATTERNS+=( "$fqn" )
      else
        if (( BASH_VERSINFO[0] >= 4 )); then
          mapfile -t FILE_SYMS < <(symbols_of "$f") || true
        else
          while IFS= read -r f; do
            FILE_SYMS+=( "$f" )
          done <   <(symbols_of "$f") || true
        fi

        if (( ${#FILE_SYMS[@]} > 0 )); then
          SYMS+=( "${FILE_SYMS[@]}" )          # a changed test-support file
        fi
      fi
      ;;
    *)
      if (( BASH_VERSINFO[0] >= 4 )); then
        mapfile -t FILE_SYMS < <(symbols_of "$f") || true
      else
        while IFS= read -r f; do
          FILE_SYMS+=( "$f" )
        done <   <(symbols_of "$f") || true
      fi

      if (( ${#FILE_SYMS[@]} > 0 )); then
        SYMS+=( "${FILE_SYMS[@]}" )
      fi
      # --deep: one extra hop. A change to a leaf util is usually exercised through its callers,
      # and those callers are what the tests actually name.
      if (( DEEP == 1 )); then
        if (( ${#FILE_SYMS[@]} > 0 )); then
          for s in "${FILE_SYMS[@]}"; do
            #shellcheck disable=SC2013
            for caller in $(grep -rlw --include='*.kt' -- "$s" "${MAIN_SRC[@]}" 2>/dev/null); do
              CALLER_SYMS=()
              if (( BASH_VERSINFO[0] >= 4 )); then
                mapfile -t CALLER_SYMS < <(symbols_of "$caller") || true
              else
                while IFS= read -r f; do
                  CALLER_SYMS+=( "$f" )
                done <   <(symbols_of "$caller") || true
              fi

              if (( ${#CALLER_SYMS[@]} > 0 )); then
                SYMS+=( "${CALLER_SYMS[@]}" )
              fi
            done
          done
        fi
      fi
      ;;
  esac
done
unset FILE_SYMS CALLER_SYMS

# ── 3. Symbols → test classes ────────────────────────────────────────────────
if (( ${#SYMS[@]} > 0 )); then
  if (( BASH_VERSINFO[0] >= 4 )); then
    mapfile -t SYMS < <(sort_arr "${SYMS[@]}") || true
  else
    SORTED_SYMS=()
    while IFS= read -r s; do
        SORTED_SYMS+=( "$s" )
    done <   <(sort_arr "${SYMS[@]}") || true
    SYMS=( "${SORTED_SYMS[@]}" )
    unset SORTED_SYMS
  fi

  for s in "${SYMS[@]}"; do
    hits=()

    # (a) naming convention: Foo.kt -> Foo*Test.kt, FooBarTest.kt, ...
    while IFS= read -r -d '' t; do
      hits+=( "$t" )
    done <   <(find "$TEST_SRC" -name "${s}*Test*.kt" -print0) || true

    # (b) any test file mentioning the symbol as a whole word
    #shellcheck disable=SC2013
    for t in $(grep -rlw --include='*.kt' -- "$s" "$TEST_SRC" 2>/dev/null); do
      hits+=( "$t" )
    done

    found=0
    if (( ${#hits[@]} > 0 )); then
      for t in "${hits[@]}"; do
        if fqn=$(fqn_of_test_file "$t"); then
          PATTERNS+=( "$fqn" )
          found=1
        fi
      done
    fi

    if (( found == 0 )); then
      UNMAPPED+=( "$s" )
    fi
  done
fi

if (( ${#PATTERNS[@]} > 0 )); then
  if (( BASH_VERSINFO[0] >= 4 )); then
    mapfile -t PATTERNS < <(sort_arr "${PATTERNS[@]}") || true
  else
    SORTED_PATTERNS=()
    while IFS= read -r p; do
        SORTED_PATTERNS+=( "$p" )
                done <   <(sort_arr "${PATTERNS[@]}") || true
    PATTERNS=( "${SORTED_PATTERNS[@]}" )
    unset SORTED_PATTERNS
  fi
fi
COUNT=${#PATTERNS[@]}

# ── 4. Decide ────────────────────────────────────────────────────────────────
if (( COUNT == 0 )); then
  echo "Kotlin changed but no test class references it:"
  if (( ${#KT_CHANGED[@]} > 0 )); then
    print_arr "${KT_CHANGED[@]}" | sed 's/^/  /'
  fi
  if (( ${#UNMAPPED[@]} > 0 )); then
    echo "  unmatched symbols: ${UNMAPPED[*]}"
  fi
  if (( FALLBACK == 0 )); then
    echo ">> --no-fallback: running nothing."; exit 0
  fi
  echo ">> That usually means the change is untested. Running the full suite so you find out."
  run_full_suite
fi

if (( COUNT > MAX_PATTERNS )); then
  echo "$COUNT candidate suites — past the point where filtering pays. Running the full suite."
  run_full_suite
fi

ARGS=()

echo "$COUNT suite(s) selected:"

if (( COUNT > 0 )); then
  for pattern in "${PATTERNS[@]}"; do
    ARGS+=( --tests "$pattern" )
  done

  print_arr "${PATTERNS[@]}" | sed 's/^/  /'
fi

if (( ${#NON_KT[@]} > 0 )); then
  echo "note: non-Kotlin changes NOT covered by this selection:"
  print_arr "${NON_KT[@]}" | sed 's/^/  /'
fi
report_modules

if (( ${#ARGS[@]} > 0 )); then
  run_gradlew "${ARGS[@]}"
else
  run_full_suite
fi
