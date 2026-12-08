#!/usr/bin/env bash
# 第一单元小测：完成后「学习建议」（个性化错题解析）
# 在服务器 /www/wwwroot/learn-space：
#   unzip -o unit-quiz-advice.zip && bash apply-unit-quiz-advice.sh
set -euo pipefail
ROOT="${1:-/www/wwwroot/learn-space}"
cd "$ROOT"

need=(
  backend/src/main/resources/seed/g6-up-unit1-quiz.json
  backend/src/main/java/com/itech/learnspace/service/UnitQuizService.java
  backend/src/main/java/com/itech/learnspace/controller/LearnController.java
  frontend/src/views/student/UnitQuizAdvice.vue
  frontend/src/views/student/UnitQuizStudent.vue
  frontend/src/components/textbook/TextbookDirectory.vue
)
for f in "${need[@]}"; do
  if [[ ! -f "$f" ]]; then
    echo "缺少 $f"
    exit 1
  fi
done

echo "重建 frontend + backend…"
docker compose build frontend backend
docker compose up -d --force-recreate backend frontend

echo "等待 backend…"
sleep 45
docker compose logs --tail=40 backend | grep -E '单元小测|Unit1Quiz|Started LearnSpace|ERROR' || true

echo "完成。学生完成第一单元小测后："
echo "  1) 小测结果页出现「学习建议」"
echo "  2) 目录卡片在已完成时出现「学习建议」按钮"
echo "  3) 内容按本人错题生成解析与复习建议（不含总分）"
