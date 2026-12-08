#!/usr/bin/env bash
# 第一单元小测第16题（1）：放宽「投票的作品 / 投票的内容」等采分，并重判已考班级
# 在服务器 /www/wwwroot/learn-space：
#   unzip -o unit-quiz-q16-rescore.zip && bash apply-unit-quiz-q16-rescore.sh
set -euo pipefail
ROOT="${1:-/www/wwwroot/learn-space}"
cd "$ROOT"

need=(
  backend/src/main/resources/seed/g6-up-unit1-quiz.json
  backend/src/main/java/com/itech/learnspace/service/UnitQuizService.java
  backend/src/main/java/com/itech/learnspace/config/UnitQuizQ16RescoreSeeder.java
  backend/src/main/java/com/itech/learnspace/config/G6UpUnit1QuizSeeder.java
)
for f in "${need[@]}"; do
  if [[ ! -f "$f" ]]; then
    echo "缺少 $f"
    exit 1
  fi
done

echo "重建 backend（更新试卷采分点 + 启动时重判已提交答卷）…"
docker compose build backend
docker compose up -d --force-recreate backend

echo "等待 backend…"
sleep 45
docker compose logs --tail=80 backend | grep -E '第16题|重判|Unit1Quiz|Started LearnSpace|ERROR' || true

echo "完成。已按新规则重算分数与 A/B/C/D 等级；教师端刷新批改页即可看到变化。"
