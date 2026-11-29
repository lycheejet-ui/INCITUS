#!/bin/bash
# INCITUS v3.1 构建脚本(macOS / Linux)
# 用法:./build.sh [debug | release | test | lint | all]
set -e

ROOT="$(cd "$(dirname "$0")" && pwd)"
TOOLCHAIN="$ROOT/../.toolchain"

# 优先使用工程内工具链,其次回退到系统 JAVA_HOME
if [ -d "$TOOLCHAIN/jdk-17.0.20.1+1/Contents/Home" ]; then
  export JAVA_HOME="$TOOLCHAIN/jdk-17.0.20.1+1/Contents/Home"
elif [ -d "$TOOLCHAIN/jdk-17.0.20.1+1" ]; then
  export JAVA_HOME="$TOOLCHAIN/jdk-17.0.20.1+1"
fi

if [ -n "$JAVA_HOME" ]; then
  export PATH="$JAVA_HOME/bin:$PATH"
fi

if [ -x "$TOOLCHAIN/gradle-8.9/bin/gradle" ]; then
  GRADLE="$TOOLCHAIN/gradle-8.9/bin/gradle"
else
  GRADLE="$ROOT/gradlew"
fi

cd "$ROOT"

case "${1:-debug}" in
  debug)   "$GRADLE" --no-daemon assembleDebug ;;
  release) "$GRADLE" --no-daemon assembleRelease ;;
  test)    "$GRADLE" --no-daemon testDebugUnitTest ;;
  lint)    "$GRADLE" --no-daemon lintDebug ;;
  all)     "$GRADLE" --no-daemon testDebugUnitTest lintDebug assembleDebug assembleRelease ;;
  *)       echo "用法: ./build.sh [debug|release|test|lint|all]"; exit 1 ;;
esac

echo ""
echo "产物:"
find "$ROOT/app/build/outputs/apk" -name "*.apk" -exec ls -lh {} \; 2>/dev/null || true
