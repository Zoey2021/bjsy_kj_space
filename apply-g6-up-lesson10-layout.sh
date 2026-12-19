#!/usr/bin/env bash
# 第10课探究一：去掉大标题，流程图在左、填写在右。只重建前端。
set -euo pipefail
cd "${1:-/www/wwwroot/learn-space}"

if ! grep -q 'act1-split' frontend/public/lessons/g6-up-lesson10/index.html; then
  echo "第10课还是上下排列，已停止。请先把压缩包解压覆盖到当前目录"
  exit 1
fi
if grep -q '<h1>韩信点兵' frontend/public/lessons/g6-up-lesson10/index.html; then
  echo "第10课页面还留着「韩信点兵 · 三个探究活动」大标题，已停止"
  exit 1
fi
if ! grep -q '20261213g' frontend/src/views/student/LessonDetail.vue; then
  echo "学生课页还是旧的第10课页面，已停止。请先把压缩包解压覆盖到当前目录"
  exit 1
fi
if ! grep -q 'flex-wrap: nowrap' frontend/src/views/student/LessonDetail.vue; then
  echo "需要帮助和刷新本栏还可能分成两行，已停止"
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
echo "G6_UP_LESSON10_LAYOUT_OK"
echo "完成。请用 Cmd+Shift+R 强制刷新。第10课探究一应左边是流程图，右边是填写。"
