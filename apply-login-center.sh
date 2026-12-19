#!/usr/bin/env bash
# 登录卡片居中放大，封面透明度 60%。只重建前端。
set -euo pipefail
ROOT="${1:-/www/wwwroot/learn-space}"
cd "$ROOT"

if [[ ! -f frontend/src/views/Login.vue ]]; then
  echo "缺少登录页文件，已停止。请确认压缩包已解压到 $ROOT"
  exit 1
fi
if ! grep -A8 '^\.cover-img' frontend/src/views/Login.vue | grep -q 'opacity: 0.6'; then
  echo "封面透明度还不是 60%，已停止"
  exit 1
fi
if ! grep -A6 '^\.login-page' frontend/src/views/Login.vue | grep -q 'justify-content: center'; then
  echo "登录卡片还没有居中，已停止"
  exit 1
fi
if ! grep -q 'min(500px, 100%)' frontend/src/views/Login.vue; then
  echo "登录卡片还没有加大，已停止"
  exit 1
fi

echo "开始重建前端（不改后端、不改数据库）…"
docker compose build frontend
docker compose up -d --force-recreate frontend
echo "LOGIN_CENTER_OK"
echo "完成。请用 Cmd+Shift+R 强制刷新登录页。"
