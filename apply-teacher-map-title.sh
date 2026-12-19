#!/usr/bin/env bash
# 教师课程地图右侧不再重复显示「课程地图」。只重建前端。
set -euo pipefail
cd "${1:-/www/wwwroot/learn-space}"

if grep -q 'page-title">课程地图' frontend/src/views/teacher/TeacherCourseMap.vue; then
  echo "右侧还留着「课程地图」标题，已停止。请先把压缩包解压覆盖到当前目录"
  exit 1
fi
if ! grep -q '选择配套或校本教材' frontend/src/views/teacher/TeacherCourseMap.vue; then
  echo "课程地图页面不完整，已停止"
  exit 1
fi

echo "开始重建前端（不改后端、不改数据库）…"
docker compose build frontend
docker compose up -d --force-recreate frontend
echo "TEACHER_MAP_TITLE_OK"
echo "完成。请用 Cmd+Shift+R 强制刷新。教师端左边仍是「课程地图」，右边大标题已去掉。"
