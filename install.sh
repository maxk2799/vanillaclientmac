#!/usr/bin/env bash
# Vanilla install helper for macOS (and Linux, fallback path).
# If you built the proper .dmg/.pkg via `./gradlew installer`, use that
# instead — Launchpad entry + uninstall support in one.
#
# This script is for the portable path: drops the fat jar into ~/Library/
# Application Support/Vanilla, installs a LaunchAgent so the tray daemon
# auto-starts on login, and launches it right away.

set -euo pipefail

ROOT="$(cd "$(dirname "$0")" && pwd)"
FATJAR="$(ls "$ROOT"/build/libs/vanilla-all-*.jar 2>/dev/null | head -n1 || true)"

if [[ -z "$FATJAR" ]]; then
    echo "[vanilla] fat jar not found — run ./gradlew fatJar first." >&2
    exit 1
fi

INSTALL_DIR="$HOME/Library/Application Support/Vanilla"
mkdir -p "$INSTALL_DIR"
cp "$FATJAR" "$INSTALL_DIR/vanilla.jar"
echo "[vanilla] installed to $INSTALL_DIR/vanilla.jar"

# Pick a JDK javaw equivalent. On mac `javaw` doesn't exist; `java` runs without
# a console in LaunchAgent context anyway. Respect JAVA_HOME if set, else use
# the first java on PATH.
JAVA_BIN="${JAVA_HOME:-}"
if [[ -n "$JAVA_BIN" && -x "$JAVA_BIN/bin/java" ]]; then
    JAVA_BIN="$JAVA_BIN/bin/java"
else
    JAVA_BIN="$(command -v java)"
fi
if [[ -z "$JAVA_BIN" ]]; then
    echo "[vanilla] no java on PATH or in JAVA_HOME — install JDK 21+ first." >&2
    exit 1
fi

PLIST_PATH="$HOME/Library/LaunchAgents/com.vanilla.daemon.plist"
mkdir -p "$HOME/Library/LaunchAgents"
cat > "$PLIST_PATH" <<EOF
<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
<plist version="1.0">
<dict>
    <key>Label</key>
    <string>com.vanilla.daemon</string>
    <key>ProgramArguments</key>
    <array>
        <string>$JAVA_BIN</string>
        <string>-jar</string>
        <string>$INSTALL_DIR/vanilla.jar</string>
    </array>
    <key>RunAtLoad</key>
    <true/>
    <key>KeepAlive</key>
    <false/>
    <key>StandardOutPath</key>
    <string>$INSTALL_DIR/vanilla.out</string>
    <key>StandardErrorPath</key>
    <string>$INSTALL_DIR/vanilla.err</string>
    <key>WorkingDirectory</key>
    <string>$INSTALL_DIR</string>
</dict>
</plist>
EOF

launchctl unload "$PLIST_PATH" 2>/dev/null || true
launchctl load "$PLIST_PATH"
echo "[vanilla] launchd agent loaded ($PLIST_PATH)"
echo "[vanilla] daemon running in the menu bar."
