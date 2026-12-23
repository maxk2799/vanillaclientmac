#!/bin/bash

echo "Vanilla Client Uninstaller"
echo "=========================="
echo ""

# Remove from Applications
if [ -d "/Applications/Vanilla.app" ]; then
    echo "Removing /Applications/Vanilla.app..."
    rm -rf "/Applications/Vanilla.app"
    echo "✓ Removed application"
else
    echo "○ Application not found in /Applications"
fi

# Remove support files
if [ -d "~/Library/Application Support/Vanilla" ]; then
    echo "Removing ~/Library/Application Support/Vanilla..."
    rm -rf ~/Library/Application Support/Vanilla
    echo "✓ Removed support files"
else
    echo "○ Support files not found"
fi

# Remove cache files
if [ -d "~/Library/Caches/Vanilla" ]; then
    echo "Removing ~/Library/Caches/Vanilla..."
    rm -rf ~/Library/Caches/Vanilla
    echo "✓ Removed cache files"
else
    echo "○ Cache files not found"
fi

# Remove logs
if [ -d "~/Library/Logs/Vanilla" ]; then
    echo "Removing ~/Library/Logs/Vanilla..."
    rm -rf ~/Library/Logs/Vanilla
    echo "✓ Removed log files"
else
    echo "○ Log files not found"
fi

# Remove preference files
if [ -f "~/Library/Preferences/com.vanilla.client.plist" ]; then
    echo "Removing preference file..."
    rm -rf ~/Library/Preferences/com.vanilla.client.plist
    echo "✓ Removed preferences"
else
    echo "○ Preference file not found"
fi

echo ""
echo "=========================="
echo "Uninstall complete!"
echo "All Vanilla Client files removed."
echo ""

# Ask to quit
osascript -e 'tell app "Finder" to quit' 2>/dev/null

exit 0
