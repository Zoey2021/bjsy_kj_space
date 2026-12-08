#!/usr/bin/env bash
# 六年级上册第1～18课唯一课序号 + 过期判定按课序号
# 在服务器 /www/wwwroot/learn-space：
#   unzip -o g6-up-lesson-nos.zip && bash apply-g6-up-lesson-nos.sh
set -euo pipefail
ROOT="${1:-/www/wwwroot/learn-space}"
cd "$ROOT"

need=(
  frontend/src/constants/g6UpLessons.js
  frontend/src/constants/expiredLessons.js
  frontend/src/views/student/LessonDetail.vue
  frontend/src/components/textbook/TextbookDirectory.vue
  database/fix_g6_up_lesson_nos.sql
)
for f in "${need[@]}"; do
  if [[ ! -f "$f" ]]; then
    echo "缺少 $f"
    exit 1
  fi
done

if grep -F 'sortOrders' frontend/src/constants/expiredLessons.js >/dev/null 2>&1; then
  echo "错误：expiredLessons.js 仍含 sortOrders"
  exit 1
fi
if ! grep -F 'G6_UP_EXPIRED_LESSON_NOS' frontend/src/constants/expiredLessons.js >/dev/null; then
  echo "错误：expiredLessons.js 未使用全册课序号"
  exit 1
fi

echo "写入数据库：第N课 sort_order = N …"
docker exec -i learn-mysql mysql -ulearnuser -plearnpass123 learn_space < database/fix_g6_up_lesson_nos.sql

echo "重建 frontend…"
docker compose build frontend
docker compose up -d --force-recreate frontend

echo "等待…"
sleep 8
echo "完成。"
echo "唯一标识：六年级上「第1课」～「第18课」= lessonNo 1～18；已过期仅 [1,2,3,4]。"
echo "验收：学生登录 → 目录点第8课应可进入；第1～4课仍显示已过期。"
