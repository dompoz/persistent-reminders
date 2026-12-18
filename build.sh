#!/usr/bin/env bash
set -euo pipefail

export JAVA_HOME=/usr/lib/jvm/java-17-temurin
export ANDROID_HOME=/home/dom/Android/Sdk

DEBUG_APK="app/build/outputs/apk/debug/app-debug.apk"
RELEASE_APK="app/build/outputs/apk/release/app-release.apk"
RELEASE_AAB="app/build/outputs/bundle/release/app-release.aab"
DEBUG_PACKAGE="com.pinktakhyper.bindi_reminders.debug"
MINIFIED_APK="app/build/outputs/apk/debugMinified/app-debugMinified.apk"
MAIN_ACTIVITY="com.pinktakhyper.persist.MainActivity"

cd "$(dirname "$0")"

case "${1:-build}" in
  build)
    echo "Building debug APK and release AAB..."
    ./gradlew :app:assembleDebug :app:bundleRelease

    echo ""
    echo "Outputs:"
    echo "  APK: $DEBUG_APK"
    echo "  AAB: $RELEASE_AAB"
    ;;

  test)
    echo "Running unit tests..."
    ./gradlew :app:testDebugUnitTest
    ;;

  deploy)
    DEVICE="${2:-}"

    echo "Building debug APK..."
    ./gradlew :app:assembleDebug

    echo "Installing debug APK (keeping existing data)..."
    adb ${DEVICE:+-s "$DEVICE"} install -r "$DEBUG_APK"

    echo "Launching $DEBUG_PACKAGE..."
    adb ${DEVICE:+-s "$DEVICE"} shell am start -n "$DEBUG_PACKAGE/$MAIN_ACTIVITY"

    echo ""
    echo "Debug build installed and launched."
    ;;

  deploy-minified)
    DEVICE="${2:-}"

    echo "Building debugMinified APK (R8 on, debuggable)..."
    ./gradlew :app:assembleDebugMinified

    echo "Installing debugMinified APK (keeping existing data)..."
    adb ${DEVICE:+-s "$DEVICE"} install -r "$MINIFIED_APK"

    echo "Launching $DEBUG_PACKAGE..."
    adb ${DEVICE:+-s "$DEVICE"} shell am start -n "$DEBUG_PACKAGE/$MAIN_ACTIVITY"
    ;;

  deploy-release)
    DEVICE="${2:-}"

    if [ ! -f keystore.properties ]; then
      echo "keystore.properties is missing: release builds need signing." >&2
      exit 1
    fi

    echo "Building release APK..."
    ./gradlew :app:assembleRelease

    echo "Installing release APK (keeping existing data)..."
    adb ${DEVICE:+-s "$DEVICE"} install -r "$RELEASE_APK"

    echo ""
    echo "Release build installed."
    ;;

  *)
    echo "Usage: $0 [build|test|deploy|deploy-minified|deploy-release] [adb-device-id]"
    exit 1
    ;;
esac
