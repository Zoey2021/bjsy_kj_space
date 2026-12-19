#!/usr/bin/env bash
# 六年级上册第9课探究一：运行时间改为「微秒，保留 2 位小数」。只重建前端。
set -euo pipefail
cd "${1:-/www/wwwroot/learn-space}"

html="frontend/public/lessons/g6-up-lesson9/index.html"
vue="frontend/src/views/student/LessonDetail.vue"

if grep -q '保留 7 位小数' "$html"; then
  echo "探究一还写着保留 7 位小数，已停止。请先把压缩包解压覆盖到当前目录"
  exit 1
fi
if ! grep -q '微秒，保留 2 位小数' "$html"; then
  echo "探究一还没改成微秒，已停止。请先把压缩包解压覆盖到当前目录"
  exit 1
fi
if ! grep -q '20261215a' "$vue"; then
  echo "课页缓存版本还没更新，已停止"
  exit 1
fi

echo "开始重建前端（不改后端、不改数据库）…"
docker compose build frontend
docker compose up -d --force-recreate frontend
echo "G6_UP_LESSON9_TIMEUNIT_OK"
echo "完成。请用 Cmd+Shift+R 强制刷新。第9课探究一的时间列应显示「微秒，保留 2 位小数」。"
