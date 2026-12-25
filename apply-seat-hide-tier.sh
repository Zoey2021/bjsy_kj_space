#!/usr/bin/env bash
# 座位图先不显示 A/B/C。只重建前端。
set -euo pipefail
cd "${1:-/www/wwwroot/learn-space}"

page="frontend/src/components/teacher/PixelSeatMap.vue"
if grep -q '本课分档' "$page"; then
  echo "座位图还显示着分档，已停止。请先把压缩包解压覆盖到当前目录"
  exit 1
fi
if grep -q 'tierOf' "$page"; then
  echo "座位上还写着档位字母，已停止"
  exit 1
fi
if ! grep -q '需要帮助' "$page"; then
  echo "座位图上的登录和帮助标记不在了，已停止"
  exit 1
fi

echo "开始重建前端（不改后端、不改数据库）…"
docker compose build frontend
docker compose up -d --force-recreate frontend
echo "SEAT_HIDE_TIER_OK"
echo "完成。请用 Cmd+Shift+R 强制刷新。座位上只留下学号、姓名、已登录和需要帮助。"
