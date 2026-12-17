#!/bin/bash
set -euo pipefail

# Helper script to build BorrowBuddy APK cleanly from an exFAT external volume
# by placing Gradle's lockable project cache on local APFS storage.
SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
export ANDROID_HOME="$HOME/Library/Android/sdk"
CACHE_DIR="$HOME/.gradle/project-cache/BorrowBuddyAndroid"

mkdir -p "$CACHE_DIR"
rm -rf "$SCRIPT_DIR/.gradle"

TASK="${1:-assembleRelease}"
cd "$SCRIPT_DIR"
./gradlew --project-cache-dir "$CACHE_DIR" "$TASK" --no-daemon
