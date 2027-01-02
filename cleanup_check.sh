#!/usr/bin/env bash
# ChurchPresenter Code Quality Report
# Run this before committing to verify code quality standards

echo "╔════════════════════════════════════════════════════════╗"
echo "║     ChurchPresenter Code Quality Report                ║"
echo "╚════════════════════════════════════════════════════════╝"
echo ""

# Count wildcard imports
WILDCARDS=$(grep -r 'import.*\.\*' --include='*.kt' composeApp/src/ 2>/dev/null | wc -l | tr -d ' ')
echo "📦 Wildcard imports: $WILDCARDS"
if (( WILDCARDS > 0 )); then
    echo "   ❌ FAIL - Should be 0"
else
    echo "   ✅ PASS"
fi

# Count Material 2 imports (androidx.compose.material.icons.* is Material 3's icon library and
# is explicitly allowed — see DEVELOPMENT_GUIDE.md's "Use Material 3 icons" rule — so it's excluded
# here rather than being flagged as a false Material 2 violation)
# Anchored to the start of the line, as an import is written: the indented imports inside a test's
# sample source are text, not imports.
MATERIAL2=$(grep -rE '^import androidx\.compose\.material\.[^3]' --include='*.kt' composeApp/src/ 2>/dev/null \
                | grep -cv 'import androidx\.compose\.material\.icons' \
                | tr -d ' ')
echo "🎨 Material 2 imports: $MATERIAL2"
if (( MATERIAL2 > 0 )); then
    echo "   ❌ FAIL - Should be 0"
else
    echo "   ✅ PASS"
fi

# Count prints, System.err included: the app's diagnostics go through org.churchpresenter.diagnostics.Log.
# Word-boundaried so e.g. "getCaCertFingerprint(" doesn't match "print(" as a substring.
PRINTS=$(grep -rE '\b(println|print)\(' --include='*.kt' composeApp/src/jvmMain/kotlin/ 2>/dev/null \
                | wc -l | tr -d ' ')
echo "🐛 Debug print statements: $PRINTS"
if (( PRINTS > 0 )); then
    echo "   ⚠️  WARN - Should be 0"
else
    echo "   ✅ PASS"
fi

# Count fully qualified type names used inline (e.g. in a function signature). Four kinds of line
# are excluded, because none of them is the thing the rule forbids — writing the long form where an
# import already binds the name:
#
#   import ...                  the correct, required way to reference a type
#   @file:OptIn(...::class)     a file-level annotation, which sits above the import block and is
#                               conventionally written out in full; 283 of these alone, so leaving
#                               them in made the count permanently non-zero
#   ...Api::class,              an opt-in annotation's marker arguments when it is wrapped over
#                               several lines -- an `Api` class literal alone on its line, which
#                               grep sees apart from the @OptIn that opened it
#   "androidx. ...              a package path written as a string, such as a lint rule's test sample
#
#   * / // / /*                 KDoc links like [androidx.compose.ui.test.ComposeUiTest], which need
#                               the full path precisely when the type is NOT imported
#
# Without those exclusions this reported 306 against a documented target of 0 — a check that cannot
# pass is a check nobody reads, and it was hiding 21 real violations in the noise.
QUALIFIED=$(grep -rE 'androidx\.compose\.[a-z]*\.[a-zA-Z]*\.[A-Z]' --include='*.kt' composeApp/src/ 2>/dev/null \
                | grep -vE '^\S*:\s*import\b' \
                | grep -vE '@file:OptIn|@OptIn' \
                | grep -vE '^\S*:\s*[A-Za-z0-9_.]+Api::class,?\s*$' \
                | grep -vE '^\S*:\s*(\*|//|/\*)' \
                | grep -cv '"androidx\.' \
                | tr -d ' ')
echo "📝 Fully qualified type names: $QUALIFIED"
if (( QUALIFIED > 0 )); then
    echo "   ⚠️  WARN - Should be 0"
else
    echo "   ✅ PASS"
fi

# ── The modules ──────────────────────────────────────────────────────────────────────────────
# Every other module of the build (settings.gradle.kts), main and test sources. The print check
# covers main sources only and skips what prints on purpose: CLI tools under a `tools/` package,
# bible-engine's standalone-launch files (Main.kt, AppConfig.kt), and lines behind its
# `verboseLog` flag. DEVELOPMENT_GUIDE.md's decision log lists the same exceptions.
echo ""
echo "Modules:"
get_modules() {
    grep -oE 'include\(":[A-Za-z-]+"\)' settings.gradle.kts \
        | sed -E 's/include\(":(.*)"\)/\1/' \
        | grep -v '^composeApp$'
}

MODULES=()
if (( BASH_VERSINFO[0] >= 4 )); then
    mapfile -t MODULES < <(get_modules) || true
else
    while IFS= read -r f; do
        MODULES+=( "$f" )
    done <   <(get_modules)
fi

MOD_CRITICAL=0
MOD_WARNINGS=0
MOD_DIRTY=0
for MOD in "${MODULES[@]}"; do
    [[ -d "$MOD/src" ]] || continue
    M_WILD=$(grep -rE '^import .*\.\*$' --include='*.kt' "$MOD/src" 2>/dev/null \
                | wc -l | tr -d ' ')
    M_M2=$(grep -rE '^import androidx\.compose\.material\.' --include='*.kt' "$MOD/src" 2>/dev/null \
                | grep -cv 'import androidx\.compose\.material\.icons' \
                | tr -d ' ')
    M_PRINT=$(grep -rE '\b(println|print)\(' --include='*.kt' "$MOD/src/main" 2>/dev/null \
                | grep -v 'System\.err\.println' \
                | grep -cvE '/tools/|bible-engine/.*/(Main|AppConfig)\.kt:|verboseLog' \
                | tr -d ' ')
    M_FQN=$(grep -rE 'androidx\.compose\.[a-z]*\.[a-zA-Z]*\.[A-Z]' --include='*.kt' "$MOD/src" 2>/dev/null \
                | grep -vE '^\S*:\s*import\b' \
                | grep -vE '@file:OptIn|@OptIn' \
                | grep -vE '^\S*:\s*[A-Za-z0-9_.]+Api::class,?\s*$' \
                | grep -vE '^\S*:\s*(\*|//|/\*)' \
                | grep -cv '"androidx\.' | tr -d ' ')
    (( CURR_MOD_CRITICAL = M_WILD + M_M2 )) || true
    (( CURR_MOD_WARNINGS = M_PRINT + M_FQN )) || true
    (( MOD_CRITICAL += CURR_MOD_CRITICAL )) || true
    (( MOD_WARNINGS += CURR_MOD_WARNINGS )) || true
    if (( (CURR_MOD_CRITICAL + CURR_MOD_WARNINGS) > 0 )); then
        (( MOD_DIRTY++ )) || true
        printf "   ❌ %-22s wildcard %s · Material 2 %s · prints %s · FQN %s\n" "$MOD" "$M_WILD" "$M_M2" "$M_PRINT" "$M_FQN"
    fi
done
if (( MOD_DIRTY == 0 )); then
    echo "   ✅ PASS — ${#MODULES[@]} modules clean"
fi

echo ""
echo "Building project to check for warnings..."
echo ""

# Build and check for unused code. `compileKotlin` with no project path compiles every JVM module;
# stderr is captured too, which is where the compiler's warnings go. Everything is recompiled: an
# up-to-date or cached task prints no warnings, so without that the counts below read 0.
BUILD_OUTPUT=$(mktemp)
trap 'rm -f "$BUILD_OUTPUT"' EXIT
if ! ./gradlew compileKotlinJvm compileKotlin --no-daemon --rerun-tasks --no-build-cache > "$BUILD_OUTPUT" 2>&1; then
    echo "❌ The build failed, so unused code could not be counted."
    tail -20 "$BUILD_OUTPUT"
    exit 1
fi

UNUSED_IMPORTS=$(grep -c 'Unused import' "$BUILD_OUTPUT" | tr -d ' ')
echo "📥 Unused imports: $UNUSED_IMPORTS"

UNUSED_PARAMS=$(grep -c 'Parameter.*never used' "$BUILD_OUTPUT" | tr -d ' ')
echo "🔧 Unused parameters: $UNUSED_PARAMS"

UNUSED_FUNCS=$(grep -c 'Function.*never used' "$BUILD_OUTPUT" | tr -d ' ')
echo "⚙️  Unused functions: $UNUSED_FUNCS"

UNUSED_PROPS=$(grep -c 'Property.*never used' "$BUILD_OUTPUT" | tr -d ' ')
echo "💾 Unused properties: $UNUSED_PROPS"

echo ""
echo "╔════════════════════════════════════════════════════════╗"
echo "║                    Summary                              ║"
echo "╚════════════════════════════════════════════════════════╝"

# Calculate pass/fail
CRITICAL=0
WARNINGS=0

for critical_check in "$WILDCARDS" "$MATERIAL2" "$MOD_CRITICAL"; do
    if (( critical_check > 0 )); then
        (( CRITICAL++ )) || true
    fi
done

for warn_check in "$PRINTS" "$QUALIFIED" "$UNUSED_IMPORTS" "$MOD_WARNINGS"; do
    if (( warn_check > 0 )); then
        (( WARNINGS++ )) || true
    fi
done

if (( ( CRITICAL + WARNINGS ) == 0 )); then
    echo "✅ All checks passed! Code is ready to commit."
    exit 0
elif (( CRITICAL == 0 )); then
    echo "⚠️  Code has $WARNINGS warning(s). Review and fix before committing."
    exit 0
else
    echo "❌ Code has $CRITICAL critical issue(s)! Fix before committing."
    exit 1
fi
