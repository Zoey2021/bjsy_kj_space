#!/usr/bin/env bash
# 学生点「需要提示」后不再反复刷新，提示条不再闪。只重建前端。
set -euo pipefail
cd "${1:-/www/wwwroot/learn-space}"

panel="frontend/src/components/student/ActivityScaffoldPanel.vue"
page="frontend/src/views/student/LessonDetail.vue"

if grep -q 'props.activityIndex, levelCode.value, props.content' "$panel"; then
  echo "提示条还会跟着内容反复重置，已停止。请先把压缩包解压覆盖到当前目录"
  exit 1
fi
if ! grep -q "if (lv === current) return" "$page"; then
  echo "课页还会在档位没变时整页刷新，已停止"
  exit 1
fi

echo "开始重建前端（不改后端、不改数据库）…"
docker compose build frontend
docker compose up -d --force-recreate frontend
echo "STUDENT_HINT_FLICKER_OK"
echo "完成。请用 Cmd+Shift+R 强制刷新。学生再点「需要提示」，提示条应停住，不再闪。"
