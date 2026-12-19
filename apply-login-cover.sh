#!/usr/bin/env bash
# 更换登录页背景图。只重建前端。
set -euo pipefail
ROOT="${1:-/www/wwwroot/learn-space}"
cd "$ROOT"

if [[ ! -f frontend/public/login-cover.png ]]; then
  echo "缺少新的登录背景图，已停止。请确认压缩包已解压到 $ROOT"
  exit 1
fi
if ! grep -q 'login-cover.png?v=20261213e' frontend/src/views/Login.vue; then
  echo "登录页还没有改到新背景，已停止"
  exit 1
fi
size=$(wc -c < frontend/public/login-cover.png | tr -d ' ')
if [[ "$size" -lt 800000 ]]; then
  echo "背景图不是这一张新图，已停止"
  exit 1
fi

echo "开始重建前端（不改后端、不改数据库）…"
docker compose build frontend
docker compose up -d --force-recreate frontend
echo "LOGIN_COVER_OK"
echo "完成。请用 Cmd+Shift+R 强制刷新登录页。"
