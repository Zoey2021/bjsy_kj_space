#!/usr/bin/env bash
# 在 /www/wwwroot/learn-space 执行。给文字大作战加上教师统一开关。
set -euo pipefail
cd "${1:-/www/wwwroot/learn-space}"

if ! grep -q 'learn_typing_battle_setting' backend/src/main/java/com/itech/learnspace/service/TypingBattleService.java; then
  echo "后端还没有文字大作战开关，请先解压 typing-battle-switch-20261208.zip"
  exit 1
fi
if ! grep -q 'typing-battle/teacher/settings' backend/src/main/java/com/itech/learnspace/controller/TypingBattleController.java; then
  echo "开关接口没覆盖上，请确认压缩包已解压到网站目录"
  exit 1
fi
if ! grep -q '学生端开放中' frontend/src/views/teacher/StudentViewHub.vue; then
  echo "教师端科技世界还没有开关"
  exit 1
fi
if ! grep -q '暂未开放文字大作战' frontend/src/views/student/TechSpace.vue; then
  echo "学生端科技空间还没跟上开关"
  exit 1
fi
if ! grep -q 'id="screen-closed"' frontend/public/typing-battle/index.html; then
  echo "游戏页面还没加上关闭提示"
  exit 1
fi

echo "重建 frontend 和 backend（沿用已下载的依赖，不重新清空缓存）…"
docker compose build frontend backend
docker compose up -d frontend backend

echo "完成。"
echo "校验通过标记：TYPING_BATTLE_SWITCH_OK"
echo "教师：科技世界 → 文字大作战卡片上的开关"
echo "关掉后，学生在科技空间里看到「暂未开放」，也不能开始游戏"
