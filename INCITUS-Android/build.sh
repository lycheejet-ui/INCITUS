#!/bin/bash
# INCITUS v3.1 构建脚本（macOS / Linux）
# 默认使用 Gradle Wrapper（./gradlew）与系统 JDK 17；不再假设仓库内存在可选的 .toolchain/
# 用法: ./build.sh [debug | release | test | lint | all]
set -euo pipefail

ROOT="$(cd "$(dirname "$0")" && pwd)"
TOOLCHAIN="$ROOT/../.toolchain"
GRADLE="$ROOT/gradlew"

if [ ! -f "$GRADLE" ]; then
  echo "错误: 未找到 Gradle Wrapper ($GRADLE)。请确认位于 INCITUS-Android 工程目录。" >&2
  exit 1
fi
if [ ! -x "$GRADLE" ]; then
  chmod +x "$GRADLE"
fi

java_major_of() {
  local java_bin="$1"
  local ver
  ver="$("$java_bin" -version 2>&1 | awk -F'"' '/version/ {print $2; exit}')"
  if [[ "$ver" == 1.* ]]; then
    echo "$ver" | cut -d. -f2
  else
    echo "$ver" | cut -d. -f1
  fi
}

select_jdk17() {
  if [ -n "${JAVA_HOME:-}" ] && [ -x "$JAVA_HOME/bin/java" ]; then
    local maj
    maj="$(java_major_of "$JAVA_HOME/bin/java" || echo 0)"
    if [ "$maj" -ge 17 ] 2>/dev/null; then
      return 0
    fi
    echo "提示: 当前 JAVA_HOME ($JAVA_HOME) 版本为 Java $maj，需要 JDK 17+，继续查找可用 JDK..." >&2
  fi

  if command -v java >/dev/null 2>&1; then
    local sys_java sys_maj sys_home
    sys_java="$(command -v java)"
    sys_maj="$(java_major_of "$sys_java" || echo 0)"
    if [ "$sys_maj" -ge 17 ] 2>/dev/null; then
      sys_home="$("$sys_java" -XshowSettings:properties -version 2>&1 | awk -F'= ' '/java\.home = / {print $2; exit}')"
      if [ -n "$sys_home" ]; then
        export JAVA_HOME="$sys_home"
      fi
      return 0
    fi
  fi

  if [ -x /usr/libexec/java_home ]; then
    local mac_jdk mac_maj
    mac_jdk="$(/usr/libexec/java_home -v 17 -F 2>/dev/null || true)"
    if [ -n "$mac_jdk" ] && [ -x "$mac_jdk/bin/java" ]; then
      mac_maj="$(java_major_of "$mac_jdk/bin/java" || echo 0)"
      if [ "$mac_maj" -ge 17 ] 2>/dev/null; then
        export JAVA_HOME="$mac_jdk"
        export PATH="$JAVA_HOME/bin:$PATH"
        return 0
      fi
    fi
  fi

  # 可选回退：仅当开发者本地额外放置了 .toolchain/ 时使用
  if [ -x "$TOOLCHAIN/jdk-17.0.20.1+1/Contents/Home/bin/java" ]; then
    export JAVA_HOME="$TOOLCHAIN/jdk-17.0.20.1+1/Contents/Home"
    export PATH="$JAVA_HOME/bin:$PATH"
    return 0
  elif [ -x "$TOOLCHAIN/jdk-17.0.20.1+1/bin/java" ]; then
    export JAVA_HOME="$TOOLCHAIN/jdk-17.0.20.1+1"
    export PATH="$JAVA_HOME/bin:$PATH"
    return 0
  fi

  echo "错误: 未检测到 JDK 17+。请安装 Temurin JDK 17 并设置 JAVA_HOME（例如 export JAVA_HOME=/path/to/jdk-17）。" >&2
  exit 1
}

check_android_sdk() {
  if [ -n "${ANDROID_HOME:-}" ] || [ -n "${ANDROID_SDK_ROOT:-}" ]; then
    return 0
  fi
  if [ -f "$ROOT/local.properties" ] && grep -Eq '^sdk\.dir=.+' "$ROOT/local.properties"; then
    return 0
  fi
  echo "错误: 未配置 Android SDK。请设置 ANDROID_HOME，或在 $ROOT/local.properties 中添加 sdk.dir=/path/to/Android/sdk。" >&2
  exit 1
}

select_jdk17
check_android_sdk

cd "$ROOT"

case "${1:-debug}" in
  debug)   "$GRADLE" --no-daemon assembleDebug ;;
  release) "$GRADLE" --no-daemon assembleRelease ;;
  test)    "$GRADLE" --no-daemon testDebugUnitTest ;;
  lint)    "$GRADLE" --no-daemon lintDebug ;;
  all)     "$GRADLE" --no-daemon testDebugUnitTest lintDebug assembleDebug assembleRelease ;;
  *)
    echo "用法: ./build.sh [debug | release | test | lint | all]" >&2
    exit 1
    ;;
esac

echo ""
echo "产物 (${ROOT}/app/build/outputs/apk/):"
find "$ROOT/app/build/outputs/apk" -name "*.apk" -exec ls -lh {} \; 2>/dev/null || true
