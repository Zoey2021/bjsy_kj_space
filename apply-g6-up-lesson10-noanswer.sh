#!/usr/bin/env bash
# 第10课核对时不公布答案；乱写会弹出「请耐心一点，认真思考」。只重建前端。
set -euo pipefail
cd "${1:-/www/wwwroot/learn-space}"

if grep -q '判断条件应是' frontend/public/lessons/g6-up-lesson10/index.html; then
  echo "第10课核对时还会写出正确答案，已停止。请先把压缩包解压覆盖到当前目录"
  exit 1
fi
if ! grep -q 'notifyCareless' frontend/public/lessons/g6-up-lesson10/index.html; then
  echo "第10课乱写时还不会提醒，已停止"
  exit 1
fi
if ! grep -q "type === 'careless'" frontend/src/views/student/LessonDetail.vue; then
  echo "学生课页还没接上耐心提醒，已停止"
  exit 1
fi
if ! grep -q '20261213h' frontend/src/views/student/LessonDetail.vue; then
  echo "学生课页还是旧的第10课页面，已停止"
  exit 1
fi
if ! grep -q '请耐心一点，认真思考' frontend/src/utils/studentNotice.js; then
  echo "耐心提醒的文字不在，已停止"
  exit 1
fi

echo "开始重建前端（不改后端、不改数据库）…"
docker compose build frontend
docker compose up -d --force-recreate frontend
echo "G6_UP_LESSON10_NOANSWER_OK"
echo "完成。请用 Cmd+Shift+R 强制刷新。填错只提示哪一栏要改；乱写会弹出「请耐心一点，认真思考」。"
