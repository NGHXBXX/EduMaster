#!/usr/bin/env bash
# 打包 Windows 免安装版（在 macOS/Linux 上可完成，无需 Windows 机器）
#
# 产物：dist/EduMaster-Windows.zip
# 内容：EduMaster.exe(启动器) + EduMaster.jar + 内置 JRE 17 + 中文字体 + 使用说明
#       注意：API Key 内置在 jar 内的 application.yml 里（唯一配置位置），包里不再放 local.yml
#
# 依赖（一次性准备）：
#   1. target/edumaster-1.0-SNAPSHOT.jar   —— 用 IntelliJ 或 mvn -DskipTests package 生成
#   2. dist/cache/jre-win-x64.zip          —— Windows JRE 17 x64（Adoptium/Temurin）
#   3. .toolchain/goroot                   —— 用于交叉编译启动器 exe
set -euo pipefail
cd "$(dirname "$0")"
ROOT="$PWD"
DIST="$ROOT/dist"
APP="$DIST/EduMaster-Windows"
JAR="target/edumaster-1.0-SNAPSHOT.jar"
JRE_ZIP="$DIST/cache/jre-win-x64.zip"
GO="$ROOT/.toolchain/goroot/bin/go"

echo "== 打包 Windows 免安装版 =="

[ -f "$JRE_ZIP" ] || { echo "✗ 缺少 $JRE_ZIP（Windows JRE 17 x64）"; exit 1; }
[ -x "$GO" ] || { echo "✗ 缺少 Go 工具链 .toolchain/goroot"; exit 1; }

# 0) 同步前端构建产物（若存在），并确保 jar 包含最新前端
if [ -d web/dist ]; then
  bash scripts/sync-frontend.sh
fi
if [ ! -f "$JAR" ] || [ -n "$(find src/main/resources/static -type f -newer "$JAR" 2>/dev/null | head -1)" ]; then
  echo "→ 重新打包 jar（含最新前端）……"
  MVN=""
  if command -v mvn >/dev/null 2>&1; then
    MVN="$(command -v mvn)"
  elif [ -x "/Applications/IntelliJ IDEA.app/Contents/plugins/maven/lib/maven3/bin/mvn" ]; then
    MVN="/Applications/IntelliJ IDEA.app/Contents/plugins/maven/lib/maven3/bin/mvn"
  fi
  [ -n "$MVN" ] || { echo "✗ 未找到 Maven，请先打包 jar"; exit 1; }
  "$MVN" -o -B -DskipTests clean package
fi
[ -f "$JAR" ] || { echo "✗ 缺少 $JAR，请先打包：mvn -DskipTests package"; exit 1; }

echo "✓ 依赖齐全"

rm -rf "$APP"
mkdir -p "$APP/runtime"

# 1) 主程序
cp "$JAR" "$APP/EduMaster.jar"
echo "✓ 已放入 EduMaster.jar ($(du -h "$APP/EduMaster.jar" | cut -f1))"

# 2) 内置 JRE
TMP="$DIST/.tmp-jre"
rm -rf "$TMP"; mkdir -p "$TMP"
unzip -q "$JRE_ZIP" -d "$TMP"
SRC="$(find "$TMP" -maxdepth 1 -mindepth 1 -type d | head -1)"
cp -R "$SRC"/. "$APP/runtime/"
rm -rf "$TMP"
echo "✓ 已解压内置 JRE ($(du -sh "$APP/runtime" | cut -f1))"

# 3) 启动器 exe（交叉编译为 Windows GUI 程序，双击无黑窗口）
export GOROOT="$ROOT/.toolchain/goroot"
export GOPATH="$ROOT/.toolchain/gopath"
export GOMODCACHE="$GOPATH/pkg/mod"
export GOCACHE="$ROOT/.toolchain/gocache"
( cd launcher && GOOS=windows GOARCH=amd64 CGO_ENABLED=0 "$GO" build -trimpath \
    -ldflags "-H windowsgui -s -w" -o "$APP/EduMaster.exe" . )
echo "✓ 已编译启动器 EduMaster.exe ($(du -h "$APP/EduMaster.exe" | cut -f1))"

# 4) 说明文件与关闭脚本
#    API Key 已在 jar 内的 application.yml 里（唯一配置位置），这里不再生成 local.yml

# 中文 txt/ps1 转成 UTF-8 BOM，避免 Windows 记事本 / PowerShell 5.1 中文乱码
python3 - "$ROOT" "$APP" <<'PY'
import pathlib, sys
root, app = (pathlib.Path(p) for p in sys.argv[1:3])
for name in ("使用说明.txt", "stop.ps1"):
    (app / name).write_text((root / "windows" / name).read_text(encoding="utf-8"),
                            encoding="utf-8-sig")
PY
cp windows/stop.bat "$APP/关闭服务.bat"
cp windows/备用启动.bat "$APP/备用启动.bat"

# 5) PDF 中文字体（Noto Sans SC，OFL 授权，可随包分发）
FONT="$DIST/cache/NotoSansSC.ttf"
if [ ! -f "$FONT" ]; then
  echo "→ 下载 Noto Sans SC 中文字体（约 17MB）……"
  curl -fsSL -m 300 -o "$FONT" 'https://raw.githubusercontent.com/google/fonts/main/ofl/notosanssc/NotoSansSC%5Bwght%5D.ttf'
  curl -fsSL -m 60 -o "$DIST/cache/OFL-NotoSansSC.txt" 'https://raw.githubusercontent.com/google/fonts/main/ofl/notosanssc/OFL.txt'
fi
mkdir -p "$APP/fonts"
cp "$FONT" "$APP/fonts/NotoSansSC-Regular.ttf"
cp "$DIST/cache/OFL-NotoSansSC.txt" "$APP/fonts/OFL.txt"
echo "✓ 已放入 PDF 中文字体 ($(du -h "$APP/fonts/NotoSansSC-Regular.ttf" | cut -f1))"

# 6) 打 zip（用 Python zipfile：非 ASCII 文件名会带上 UTF-8 标志位，Windows 解压不乱码）
python3 - "$DIST" "$APP" <<'PY'
import os, pathlib, sys, zipfile
dist, app = pathlib.Path(sys.argv[1]), pathlib.Path(sys.argv[2])
target = dist / "EduMaster-Windows.zip"
if target.exists():
    target.unlink()
with zipfile.ZipFile(target, "w", zipfile.ZIP_DEFLATED, compresslevel=9) as z:
    for path in sorted(app.rglob("*")):
        z.write(path, path.relative_to(dist).as_posix())
print(f"✓ 已生成 {target} ({target.stat().st_size/1048576:.1f} MB)")
PY

echo ""
echo "== 产物清单 =="
find "$APP" -maxdepth 1 -mindepth 1 -exec ls -ldh {} \; | awk '{print "   ", $5, $9}'
echo ""
echo "== 完成 =="
echo "把 $DIST/EduMaster-Windows.zip 发给对方即可。"
