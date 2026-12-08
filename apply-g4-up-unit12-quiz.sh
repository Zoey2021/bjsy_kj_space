#!/usr/bin/env bash
# 部署四年级上「第一、二单元小测」（挂在第4课后；配置与六年级第一单元小测同套机制）
# 在服务器 /www/wwwroot/learn-space：
#   unzip -o g4-up-unit12-quiz.zip && bash apply-g4-up-unit12-quiz.sh
set -euo pipefail
ROOT="${1:-/www/wwwroot/learn-space}"
cd "$ROOT"

need=(
  backend/src/main/resources/seed/g4-up-unit12-quiz.json
  backend/src/main/java/com/itech/learnspace/config/G4UpUnit12QuizSeeder.java
  backend/src/main/java/com/itech/learnspace/service/UnitQuizService.java
  frontend/src/views/student/UnitQuizStudent.vue
  frontend/public/lessons/g4-up-unit12-quiz/student.html
  frontend/public/lessons/g4-up-unit12-quiz/teacher.html
)
for f in "${need[@]}"; do
  if [[ ! -f "$f" ]]; then
    echo "缺少 $f"
    exit 1
  fi
done

echo "重建 frontend + backend（四年级一二单元小测）…"
docker compose build frontend backend
docker compose up -d --force-recreate backend frontend

echo "等待 backend…"
sleep 40
docker compose logs --tail=60 backend | grep -E '第一、二单元小测|Unit12Quiz|unit_quiz|Started LearnSpace|ERROR' || true

echo "完成。入口：四年级上册 → 第一单元 → 第4课之后「第一、二单元小测」"
echo "学生：在线作答提交，自动批改见等级；教师：单元小测批改页同六年级机制。"
