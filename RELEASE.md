# Release Guide

This guide explains how to build releases for macOS and Windows.

## Quick Start

### Option 1: GitHub Actions (Recommended)

1. Create a git tag: `git tag v1.0.0`
2. Push the tag: `git push origin v1.0.0`
3. The release workflow will automatically build and publish

Or manually trigger:
- Go to Actions → "Build Release" → Run workflow
- Enter version number (e.g., `1.0.0`)

### Option 2: Local Build

**On macOS:**
```bash
./release.sh 1.0.0
```

**On Windows:**
```cmd
release.bat 1.0.0
```

## Build Outputs

### macOS
- `Vanilla-1.0.0-macos-x64.dmg` - Disk image installer
- `Vanilla-1.0.0.pkg` - Package installer (for LaunchAgent)

### Windows
- `Vanilla-1.0.0-windows-x64.exe` - Full installer with shortcuts
- `Vanilla-portable-windows-x64-1.0.0.zip` - Portable version (no install)

### Both
- `vanilla-all-1.0.0.jar` - Fat jar with all dependencies

## Requirements

### Local Build
- JDK 21+ (with `jpackage`)
- Gradle 8.10+
- On Windows: WiX Toolset v3 for EXE installer (optional)

### GitHub Actions
- No local requirements - builds in the cloud

## Manual Release Steps

1. Update version in `gradle.properties` or pass `-PreleaseVersion=X`
2. Build: `./gradlew fatJar -PreleaseVersion=1.0.0`
3. Run release script: `./release.sh 1.0.0`
4. Test the installers
5. Create git tag: `git tag v1.0.0`
6. Push tag: `git push origin v1.0.0`

## Troubleshooting

### jpackage not found
Ensure you're using JDK 21+: `java -version`

### WiX errors on Windows
Download WiX Toolset v3 from https://wixtoolset.org/releases/

### Build fails on Gradle
Try: `./gradlew clean fatJar --no-daemon`
