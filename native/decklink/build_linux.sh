#!/usr/bin/env bash
# Build libdecklink_jni.so on Linux (no-CMake quick build)
# Prerequisites:
#   - GCC/G++ with C++17 support
#   - BlackMagic Desktop Video drivers installed
#   - BlackMagic DeckLink SDK headers (drivers install them to /usr/include)
#   - JDK 21 installed (JAVA_HOME set)
#
# Usage: ./build_linux.sh [path-to-decklink-sdk-headers]

set -e
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$SCRIPT_DIR"
REPO_DIR="$SCRIPT_DIR/../.."

DECKLINK_LIB='libdecklink_jni.so'
DECKLINK_H='DeckLinkAPI.h'

# SDK path: argument or prompt
if [[ -n "$1" ]]; then
    SDK_DIR="$1"
else
    read -rp "Enter DeckLink SDK path (root or Linux/include): " SDK_DIR
fi

if [[ ! -d "$SDK_DIR" ]]; then
    echo "ERROR: SDK directory not found: $SDK_DIR"
    exit 1
fi

# Auto-detect Linux/include subdirectory if given the SDK root
if [[ ! -f "$SDK_DIR/$DECKLINK_H" && -f "$SDK_DIR/Linux/include/$DECKLINK_H" ]]; then
    SDK_DIR="$SDK_DIR/Linux/include"
    echo "Auto-detected headers in: $SDK_DIR"
fi

if [[ ! -f "$SDK_DIR/$DECKLINK_H" ]]; then
    echo "ERROR: $DECKLINK_H not found in $SDK_DIR"
    echo "Pass the path containing $DECKLINK_H (e.g. /path/to/SDK/Linux/include)"
    exit 1
fi

# Detect JAVA_HOME if not set
if [[ -z "$JAVA_HOME" ]]; then
    # Try javac location first
    if command -v javac &>/dev/null; then
        JAVA_HOME="$(dirname "$(dirname "$(readlink -f "$(command -v javac)")")")"
    # Fallback: find any JDK 21 under /usr/lib/jvm
    elif FOUND_JVM="$(find /usr/lib/jvm -maxdepth 1 -type d -name '*21*' 2>/dev/null | head -1)" && [[ -n "$FOUND_JVM" ]]; then
        JAVA_HOME="$FOUND_JVM"
    else
        echo "ERROR: JAVA_HOME is not set and could not be auto-detected."
        echo "Install a JDK or set JAVA_HOME before running this script."
        exit 1
    fi
    echo "Auto-detected JAVA_HOME: $JAVA_HOME"
fi

echo "Building $DECKLINK_LIB..."
echo "DeckLink SDK: $SDK_DIR"
echo "JAVA_HOME: $JAVA_HOME"

g++ -std=c++17 -shared -fPIC -o "$DECKLINK_LIB" \
    -I"$JAVA_HOME/include" -I"$JAVA_HOME/include/linux" \
    -I"$SDK_DIR" \
    decklink_jni.cpp \
    "$SDK_DIR/DeckLinkAPIDispatch.cpp" \
    -ldl

if [[ -f $DECKLINK_LIB ]]; then
    echo ""
    echo "=== BUILD SUCCESS ==="
    ls -la "$DECKLINK_LIB"

    # Copy to resource locations
    JVM_MAIN="$REPO_DIR/composeApp/src/jvmMain"
    cp -v "$DECKLINK_LIB" "$JVM_MAIN/resources/linux-x64/$DECKLINK_LIB"
    cp -v "$DECKLINK_LIB" "$JVM_MAIN/appResources/linux/$DECKLINK_LIB"
    echo "=== Copied to resources and appResources ==="
else
    echo ""
    echo "BUILD FAILED - check errors above"
    exit 1
fi
