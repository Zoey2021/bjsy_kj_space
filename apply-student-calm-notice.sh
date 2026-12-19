#!/usr/bin/env bash
# 学生乱填时弹出「请耐心一点，认真思考」。只重建前端。
set -euo pipefail
ROOT="${1:-/www/wwwroot/learn-space}"
cd "$ROOT"

need=(
  frontend/src/utils/carelessFill.js
  frontend/src/utils/studentNotice.js
  frontend/src/styles/glass.css
  frontend/src/main.js
  frontend/src/views/student/UnitQuizStudent.vue
  frontend/src/views/student/LessonDetail.vue
)
for f in "${need[@]}"; do
  if [[ ! -f "$f" ]]; then
    echo "缺少 $f，已停止。请确认压缩包已解压到 $ROOT"
    exit 1
  fi
done

if ! grep -q "请耐心一点，认真思考" frontend/src/utils/studentNotice.js; then
  echo "提示语还没写上，已停止"
  exit 1
fi
if ! grep -q "hasCarelessAnswers" frontend/src/views/student/UnitQuizStudent.vue; then
  echo "单元小测还没有检查乱填，已停止"
  exit 1
fi
if ! grep -q "hasCarelessAnswers" frontend/src/views/student/LessonDetail.vue; then
  echo "课页提交还没有检查乱填，已停止"
  exit 1
fi
if ! grep -q "calm-notice" frontend/src/styles/glass.css; then
  echo "大提示框样式还没接上，已停止"
  exit 1
fi
if ! grep -q "styles/glass.css" frontend/src/main.js; then
  echo "前端没有接上提示样式，已停止"
  exit 1
fi

echo "开始重建前端（不改后端、不改数据库）…"
docker compose build frontend
docker compose up -d --force-recreate frontend
echo "STUDENT_CALM_NOTICE_OK"
echo "完成。学生请用 Cmd+Shift+R 强制刷新后再作答。"
