#!/usr/bin/env bash
# Build libdecklink_jni.dylib on macOS (no-CMake quick build)
# Prerequisites:
#   - Xcode command-line tools
#   - BlackMagic DeckLink SDK (framework install NOT required)
#   - JDK 21 installed (JAVA_HOME set)
#
# Usage: ./build_macos.sh [path-to-decklink-sdk-or-headers]

set -e
# CHANGED - use BASH_SOURCE[0] for path to script over $0
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$SCRIPT_DIR"
REPO_DIR="$SCRIPT_DIR/../.."
# CHANGED - add library and header file variables
DECKLINK_LIB='libdecklink_jni.dylib'
DECKLINK_H='DeckLinkAPI.h'

# SDK path: argument or prompt
if [[ -n "$1" ]]; then
    SDK_DIR="$1"
else
    read -rp "Enter DeckLink SDK path (root or Mac/include): " SDK_DIR
fi

if [[ ! -d "$SDK_DIR" ]]; then
    echo "ERROR: SDK directory not found: $SDK_DIR"
    exit 1
fi

# Auto-detect Mac/include subdirectory if given the SDK root
# CHANGED - use header file variable and combine both checks into single [[ ]] block
if [[ ! -f "$SDK_DIR/$DECKLINK_H" && -f "$SDK_DIR/Mac/include/$DECKLINK_H" ]]; then
    SDK_DIR="$SDK_DIR/Mac/include"
    echo "Auto-detected headers in: $SDK_DIR"
fi
# CHANGED - use header file variable
if [[ ! -f "$SDK_DIR/$DECKLINK_H" ]]; then
    echo "ERROR: $DECKLINK_H not found in $SDK_DIR"
    echo "Pass the path containing $DECKLINK_H (e.g. /path/to/SDK/Mac/include)"
    exit 1
fi

# Detect JAVA_HOME if not set
if [[ -z "$JAVA_HOME" ]]; then
    JAVA_HOME=$(/usr/libexec/java_home 2>/dev/null || true)
    if [[ -z "$JAVA_HOME" ]]; then
        echo "ERROR: JAVA_HOME is not set and could not be auto-detected."
        echo "Install a JDK or set JAVA_HOME before running this script."
        exit 1
    fi
    echo "Auto-detected JAVA_HOME: $JAVA_HOME"
fi
# CHANGED - use library file variable
echo "Building $DECKLINK_LIB..."
echo "DeckLink SDK: $SDK_DIR"
echo "JAVA_HOME: $JAVA_HOME"
# CHANGED - use library file variable
clang++ -std=c++17 -shared -o "$DECKLINK_LIB" \
    -I"$JAVA_HOME/include" -I"$JAVA_HOME/include/darwin" \
    -I"$SDK_DIR" \
    -framework CoreFoundation \
    decklink_jni.cpp \
    "$SDK_DIR/DeckLinkAPIDispatch.cpp"
# CHANGED - use library file variable
if [[ -f $DECKLINK_LIB ]]; then
    echo ""
    echo "=== BUILD SUCCESS ==="
    ls -la "$DECKLINK_LIB"

    # Detect architecture for resource folder
    # CHANGED - place `uname -m` call inside conditional check and remove ARCH variable
    if [[ $(uname -m) == arm64 ]]; then
        RES_DIR="macos-arm64"
    else
        RES_DIR="macos-x64"
    fi

    # Copy to resource locations
    # CHANGED - use library file variable and JVM directory variable
    JVM_MAIN="$REPO_DIR/composeApp/src/jvmMain"
    cp -v "$DECKLINK_LIB" "$JVM_MAIN/resources/$RES_DIR/$DECKLINK_LIB"
    cp -v "$DECKLINK_LIB" "$JVM_MAIN/appResources/macos/$DECKLINK_LIB"
    echo "=== Copied to resources and appResources ==="
else
    echo ""
    echo "BUILD FAILED - check errors above"
    exit 1
fi
