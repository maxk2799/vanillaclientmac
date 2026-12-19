#!/usr/bin/env bash
# Vanilla uninstall helper for macOS.
set -euo pipefail

PLIST_PATH="$HOME/Library/LaunchAgents/com.vanilla.daemon.plist"
INSTALL_DIR="$HOME/Library/Application Support/Vanilla"

launchctl unload "$PLIST_PATH" 2>/dev/null || true
rm -f "$PLIST_PATH"
rm -rf "$INSTALL_DIR"

# Kill any still-running daemon
pkill -f "vanilla\.jar" 2>/dev/null || true

echo "[vanilla] removed."
