#!/usr/bin/env bash
# 只换第11课课堂小测第5题。只重建后端。
set -euo pipefail
cd "${1:-/www/wwwroot/learn-space}"

json="backend/src/main/resources/seed/g6-up-lesson11-workspace.json"
if ! grep -q '哪个循环条件是对的' "$json"; then
  echo "第5题还是旧题，请先把压缩包解压覆盖到当前目录"
  exit 1
fi
if grep -q '从 1101 开始往下筛' "$json"; then
  echo "第5题里还留着旧选项，已停止"
  exit 1
fi

echo "开始重建后端（不改数据库结构，启动时会换上新的第5题）…"
docker compose build backend
docker compose up -d backend
echo "G6_UP_LESSON11_QUIZ5_OK"
echo "完成。请用 Cmd+Shift+R 强制刷新后再看课堂小测第5题。"
