#!/usr/bin/env bash
# 把前端仓库（web/，React+Vite）的构建产物同步到后端静态资源目录，
# 使后端 jar 能同源托管前端（避免跨域与 Cookie 问题）。
#
# 用法：
#   ./scripts/sync-frontend.sh            # 仅复制（前提：web/dist 已存在）
#   ./scripts/sync-frontend.sh --build    # 先在前端仓库里 pnpm build 再复制
set -euo pipefail
cd "$(dirname "$0")/.."
ROOT="$PWD"
WEB="$ROOT/web"
DIST="$WEB/dist"
TARGET="$ROOT/src/main/resources/static"

if [ "${1:-}" = "--build" ]; then
  [ -f "$WEB/package.json" ] || { echo "✗ 未找到前端仓库 $WEB/package.json"; exit 1; }
  NODE="/Users/liujingyu05/.dsh/dsh-runtimes/dsh-primary-runtime/dependencies/node/bin/node"
  PNPM="/Users/liujingyu05/.dsh/dsh-runtimes/dsh-primary-runtime/dependencies/pnpm/bin/pnpm.mjs"
  if command -v pnpm >/dev/null 2>&1; then
    (cd "$WEB" && pnpm build)
  elif [ -x "$NODE" ] && [ -f "$PNPM" ]; then
    (cd "$WEB" && "$NODE" "$PNPM" run build)
  else
    echo "✗ 未找到 pnpm，请先安装 pnpm 或手动构建前端"; exit 1
  fi
fi

[ -f "$DIST/index.html" ] || { echo "✗ 缺少 $DIST/index.html，请先在前端仓库执行 pnpm build"; exit 1; }

# 只删非隐藏文件，保留 static/.gitignore
rm -rf "$TARGET"/* 
mkdir -p "$TARGET"
cp -R "$DIST"/. "$TARGET"/
echo "✓ 已把 $DIST 同步到 $TARGET（$(find "$TARGET" -type f | wc -l | tr -d ' ') 个文件）"
