#!/usr/bin/env bash
# 把「需要帮助、需要提示、刷新本栏、全屏操作」放在同一行。只重建前端。
set -euo pipefail
cd "${1:-/www/wwwroot/learn-space}"

if grep -q 'activity-assist' frontend/src/views/student/LessonDetail.vue; then
  echo "帮助和提示还在单独一行，已停止。请先把压缩包解压覆盖到当前目录"
  exit 1
fi
if ! grep -q 'HelpButton' frontend/src/views/student/LessonDetail.vue; then
  echo "学生课页还没有帮助按钮，已停止"
  exit 1
fi
if ! grep -q '刷新本栏' frontend/src/views/student/LessonDetail.vue; then
  echo "学生课页还没有刷新按钮，已停止"
  exit 1
fi
if ! grep -q 'flex-wrap: nowrap' frontend/src/views/student/LessonDetail.vue; then
  echo "四个按钮还可能被挤成两行，已停止"
  exit 1
fi
if grep -q 'carelessFill' frontend/src/views/student/LessonDetail.vue; then
  if ! grep -q 'hasCarelessAnswers' frontend/src/utils/carelessFill.js; then
    echo "课页还缺胡乱填写检查文件，已停止。请确认压缩包已解压覆盖"
    exit 1
  fi
  if ! grep -q '请耐心一点，认真思考' frontend/src/utils/studentNotice.js; then
    echo "课页还缺提示框文件，已停止。请确认压缩包已解压覆盖"
    exit 1
  fi
fi

echo "开始重建前端（不改后端、不改数据库）…"
docker compose build frontend
docker compose up -d --force-recreate frontend
echo "ACTIVITY_TOOLBAR_ROW_OK"
echo "完成。请用 Cmd+Shift+R 强制刷新学生课页。需要帮助、需要提示、刷新本栏、全屏操作应在同一行。"
