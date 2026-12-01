#!/usr/bin/env bash
# EduMaster 一键启动演示脚本
# 用法：./run-demo.sh            （默认 8080 端口）
#       PORT=9090 ./run-demo.sh  （自定义端口）
set -euo pipefail
cd "$(dirname "$0")"

PORT="${PORT:-8080}"
JAR="target/edumaster-1.0-SNAPSHOT.jar"

echo "== EduMaster 演示启动检查 =="

# 1) JDK 检查（需要 17+）
if ! command -v java >/dev/null 2>&1; then
  echo "✗ 未找到 java，请先安装 JDK 17"; exit 1
fi
JAVA_MAJOR="$(java -version 2>&1 | head -1 | sed -E 's/.*version "([0-9]+).*/\1/')"
if [ "${JAVA_MAJOR:-0}" -lt 17 ] 2>/dev/null; then
  echo "✗ 需要 JDK 17+，当前为 ${JAVA_MAJOR}"; exit 1
fi
echo "✓ JDK ${JAVA_MAJOR}"

# 2) DeepSeek API Key 检查
#    Key 的唯一配置位置是 src/main/resources/application.yml（内置默认值），
#    这里只做一次兜底校验；临时换 Key 用环境变量 DEEPSEEK_API_KEY 覆盖即可。
if [ -z "${DEEPSEEK_API_KEY:-}" ] \
   && ! grep -qE '^[[:space:]]*api-key:[[:space:]]*sk-' src/main/resources/application.yml 2>/dev/null; then
  echo "✗ 未检测到 DeepSeek API Key"
  echo "  请检查 src/main/resources/application.yml 的 ai.api-key，"
  echo "  或启动前 export DEEPSEEK_API_KEY=sk-你的Key（临时生效，不改文件）"
  exit 1
fi
if [ -n "${DEEPSEEK_API_KEY:-}" ]; then
  echo "✓ API Key：使用环境变量 DEEPSEEK_API_KEY（覆盖内置默认值）"
else
  echo "✓ API Key：使用 application.yml 内置演示 Key"
fi

# 3) 同步前端构建产物（若存在），并在必要时（重新）打包 jar
FRONTEND_DIRTY=0
if [ -d web/dist ]; then
  bash scripts/sync-frontend.sh
  FRONTEND_DIRTY=1
fi

if [ ! -f "$JAR" ] || [ "$FRONTEND_DIRTY" = "1" ]; then
  if [ ! -f "$JAR" ]; then echo "→ 未找到 $JAR，开始打包……"; else echo "→ 前端已更新，重新打包 jar……"; fi
  MVN=""
  if command -v mvn >/dev/null 2>&1; then
    MVN="$(command -v mvn)"
  elif [ -x "/Applications/IntelliJ IDEA.app/Contents/plugins/maven/lib/maven3/bin/mvn" ]; then
    MVN="/Applications/IntelliJ IDEA.app/Contents/plugins/maven/lib/maven3/bin/mvn"
  fi
  if [ -z "$MVN" ]; then
    echo "✗ 未找到 Maven：请在 IntelliJ IDEA 里执行 package，或安装 Maven 后重试"; exit 1
  fi
  "$MVN" -o -B -DskipTests clean package
fi
echo "✓ 已就绪：$JAR"

# 4) 端口占用检查
if command -v lsof >/dev/null 2>&1 && lsof -nP -iTCP:"$PORT" -sTCP:LISTEN >/dev/null 2>&1; then
  echo "✗ 端口 $PORT 已被占用，请先关闭或改用：PORT=9090 ./run-demo.sh"; exit 1
fi

echo ""
echo "======================================================"
echo "  浏览器打开： http://localhost:${PORT}"
echo "  演示账号：   teacher / 123456"
echo "  停止服务：   Ctrl + C"
echo "======================================================"
echo ""

exec java -jar "$JAR" --server.port="$PORT"
