#!/usr/bin/env bash
# 学期初档位留下，六年级上课时按提示和完成情况自动升降。
# 会重建前端和后端。新表由后端启动时自动建好。
set -euo pipefail
cd "${1:-/www/wwwroot/learn-space}"

if ! grep -q 'student_tier_state' backend/src/main/java/com/itech/learnspace/config/StudentTierMigration.java; then
  echo "档位记录还没接上，已停止。请先把压缩包解压覆盖到当前目录"
  exit 1
fi
if ! grep -q 'onExtraHint' backend/src/main/java/com/itech/learnspace/service/ScaffoldService.java; then
  echo "点提示后还不会调档，已停止"
  exit 1
fi
if ! grep -q '跟随学习' frontend/src/views/teacher/TeacherPretestG6.vue; then
  echo "前测页还没有随学习调档，已停止"
  exit 1
fi

echo "开始重建前端和后端（不改已有成绩）…"
docker compose build frontend backend
docker compose up -d --force-recreate frontend backend
echo "LIVE_TIER_OK"
echo "完成。请用 Cmd+Shift+R 强制刷新。六年级前测里可以看到学期初档、当前档和变化记录。"
