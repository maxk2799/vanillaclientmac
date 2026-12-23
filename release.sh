#!/bin/bash
# Release script for Vanilla Client - builds for Mac and Windows
# Run on macOS to build both platforms

set -e

VERSION="${1:-1.0.0}"
echo "=== Building release version ${VERSION} ==="

# Build the fat jar
echo "=== Building fat jar ==="
gradle wrapper --gradle-version 8.10 2>/dev/null || true
./gradlew fatJar --no-daemon -PreleaseVersion="${VERSION}"

JAR_NAME="vanilla-all-${VERSION}.jar"
echo "Built: build/libs/${JAR_NAME}"

# Create release directory
mkdir -p release
cd release

# Build macOS DMG
echo "=== Building macOS DMG ==="
jpackage \
  --type dmg \
  --name Vanilla \
  --app-version "${VERSION}" \
  --vendor Vanilla \
  --description "Vanilla Client" \
  --dest . \
  --input ../build/libs \
  --main-jar "${JAR_NAME}" \
  --main-class com.vanilla.loader.Loader \
  --mac-package-name Vanilla \
  --mac-package-identifier com.vanilla.client \
  --add-modules java.base,java.desktop,java.management,java.net.http,java.naming,jdk.attach,jdk.management,jdk.unsupported,jdk.crypto.ec,jdk.crypto.cryptoki \
  --java-options -Xms64m \
  --java-options -Xmx256m \
  --java-options -Dvanilla.version="${VERSION}" \
  --java-options -Dhttps.protocols=TLSv1.3,TLSv1.2

echo "Built: Vanilla-*.dmg"

# Build macOS PKG (optional installer)
echo "=== Building macOS PKG ==="
jpackage \
  --type pkg \
  --name Vanilla \
  --app-version "${VERSION}" \
  --vendor Vanilla \
  --description "Vanilla Client" \
  --dest . \
  --input ../build/libs \
  --main-jar "${JAR_NAME}" \
  --main-class com.vanilla.loader.Loader \
  --mac-package-name Vanilla \
  --mac-package-identifier com.vanilla.client \
  --add-modules java.base,java.desktop,java.management,java.net.http,java.naming,jdk.attach,jdk.management,jdk.unsupported,jdk.crypto.ec,jdk.crypto.cryptoki \
  --java-options -Xms64m \
  --java-options -Xmx256m \
  --java-options -Dvanilla.version="${VERSION}"

echo "Built: Vanilla-*.pkg"

# Build Windows portable (app-image zip)
echo "=== Building Windows portable ==="
jpackage \
  --type app-image \
  --name Vanilla \
  --app-version "${VERSION}" \
  --vendor Vanilla \
  --description "Vanilla Client" \
  --dest . \
  --input ../build/libs \
  --main-jar "${JAR_NAME}" \
  --main-class com.vanilla.loader.Loader \
  --win-console false \
  --add-modules java.base,java.desktop,java.management,java.net.http,java.naming,jdk.attach,jdk.management,jdk.unsupported,jdk.crypto.ec,jdk.crypto.cryptoki \
  --java-options -Xms64m \
  --java-options -Xmx256m \
  --java-options -Dvanilla.version="${VERSION}"

# Note: Windows app-image will be built for the host OS (macOS)
# For true Windows builds, use GitHub Actions or build on Windows
echo "Windows app-image created (built on macOS, test on Windows)"

# List all built artifacts
echo "=== Release artifacts ==="
ls -lh *.dmg *.pkg Vanilla-* 2>/dev/null || true

echo ""
echo "=== Build complete ==="
echo "macOS DMG: Vanilla-${VERSION}-macos-x64.dmg"
echo "macOS PKG: Vanilla-${VERSION}.pkg"
echo "Windows: Vanilla/ folder (copy to Windows to test)"
echo ""
echo "For proper Windows EXE installer, use GitHub Actions workflow or build on Windows."
