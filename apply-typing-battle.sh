#!/usr/bin/env bash
# 在 /www/wwwroot/learn-space 执行。重建前端和后端。
set -euo pipefail
cd "${1:-/www/wwwroot/learn-space}"

if ! grep -q '班级排行榜' frontend/public/typing-battle/index.html; then
  echo "缺少文字大作战页面，请先解压 typing-battle-20261203.zip"
  exit 1
fi
if ! grep -q 'typing-battle/score' backend/src/main/java/com/itech/learnspace/controller/TypingBattleController.java; then
  echo "缺少排行榜接口，请确认压缩包已覆盖后端源码"
  exit 1
fi
if ! grep -q '文字大作战' frontend/src/constants/techSpace.js; then
  echo "科技奥秘入口还没改好"
  exit 1
fi

echo "重建 frontend 和 backend（沿用已下载的依赖，不重新清空缓存）…"
docker compose build frontend backend
docker compose up -d frontend backend

echo "完成。"
echo "校验通过标记：TYPING_BATTLE_OK"
echo "学生：科技空间 → 科技奥秘"
echo "教师：科技世界 → 文字大作战，可看排行榜"
