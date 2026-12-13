#!/usr/bin/env bash
# Gitee Go 后端质量门禁：JDK21 + Maven 3.9 + 全量单元测试（含 ArchUnit）
#
# 为什么不用 build@maven 自带的 JDK：
# Gitee Go 的 build@maven 插件目前最高只提供 JDK17 / Maven3.6.3，
# 而本项目要求 Java 21，因此这里在插件提供的 CentOS 环境里下载 JDK21 和 Maven3.9。
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
cd "$ROOT_DIR"

JDK_ARCHIVE="OpenJDK21U-jdk_x64_linux_hotspot_21.0.13.1_2.tar.gz"
JDK_URL="https://mirrors.tuna.tsinghua.edu.cn/Adoptium/21/jdk/x64/linux/${JDK_ARCHIVE}"
JDK_HOME="$HOME/.ci-tools/jdk-21"

MAVEN_VERSION="3.9.16"
MAVEN_ARCHIVE="apache-maven-${MAVEN_VERSION}-bin.tar.gz"
MAVEN_URL="https://mirrors.aliyun.com/apache/maven/maven-3/${MAVEN_VERSION}/binaries/${MAVEN_ARCHIVE}"
MAVEN_HOME="$HOME/.ci-tools/apache-maven-${MAVEN_VERSION}"

download() {
  local url="$1"
  local dest="$2"
  if command -v curl >/dev/null 2>&1; then
    curl -fL --retry 3 --connect-timeout 30 "$url" -o "$dest"
  elif command -v wget >/dev/null 2>&1; then
    wget -q "$url" -O "$dest"
  else
    echo "ERROR: curl 和 wget 都不存在，无法下载 JDK/Maven" >&2
    exit 1
  fi
}

mkdir -p "$HOME/.ci-tools"

if [ ! -x "$JDK_HOME/bin/java" ]; then
  echo "==> 下载 JDK 21: $JDK_URL"
  tmp_jdk="$(mktemp -d)"
  download "$JDK_URL" "$tmp_jdk/jdk.tar.gz"
  tar -xzf "$tmp_jdk/jdk.tar.gz" -C "$tmp_jdk"

  # Adoptium 压缩包内第一层目录（例如 jdk-21.0.13.1+2）
  shopt -s nullglob
  jdk_dirs=("$tmp_jdk"/*/)
  if [ "${#jdk_dirs[@]}" -ne 1 ]; then
    echo "ERROR: JDK 压缩包解压后目录数量异常: ${#jdk_dirs[@]}" >&2
    exit 1
  fi
  mv "${jdk_dirs[0]}" "$JDK_HOME"
  rm -rf "$tmp_jdk"
fi

if [ ! -x "$MAVEN_HOME/bin/mvn" ]; then
  echo "==> 下载 Maven ${MAVEN_VERSION}: $MAVEN_URL"
  tmp_maven="$(mktemp -d)"
  download "$MAVEN_URL" "$tmp_maven/maven.tar.gz"
  tar -xzf "$tmp_maven/maven.tar.gz" -C "$tmp_maven"
  mv "$tmp_maven/apache-maven-${MAVEN_VERSION}" "$MAVEN_HOME"
  rm -rf "$tmp_maven"
fi

export JAVA_HOME="$JDK_HOME"
export PATH="$JAVA_HOME/bin:$MAVEN_HOME/bin:$PATH"

echo "==> Java"
java -version
echo "==> Maven"
mvn -version

echo "==> 后端全量测试（含 ArchUnit）"
mvn -B -ntp \
  -s tools/ci/maven-settings.xml \
  -f backend/pom.xml \
  test
