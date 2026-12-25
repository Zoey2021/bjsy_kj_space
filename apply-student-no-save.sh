#!/usr/bin/env bash
# 编辑学生时，改学号会真正写进账号。只重建前端和后端。
set -euo pipefail
cd "${1:-/www/wwwroot/learn-space}"

svc="backend/src/main/java/com/itech/learnspace/service/SchoolManageService.java"
page="frontend/src/views/teacher/TeacherSettings.vue"

if ! grep -q 'noChanged' "$svc"; then
  echo "改学号还不会保存，已停止。请先把压缩包解压覆盖到当前目录"
  exit 1
fi
if ! grep -q '登录账号里的学号也会一起改' "$page"; then
  echo "编辑学生页面还是旧的，已停止"
  exit 1
fi

echo "开始重建前端和后端（不改数据库结构）…"
docker compose build frontend backend
docker compose up -d frontend backend
echo "STUDENT_NO_SAVE_OK"
echo "完成。请用 Cmd+Shift+R 强制刷新，再重新改一次学号。以前点过保存但没改成功的，需要再保存一次。"
