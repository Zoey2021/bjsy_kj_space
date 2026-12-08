#!/usr/bin/env bash
# 学情看板：班级完成率 + 学生个人数据（与班级学情分开）
set -euo pipefail
ROOT="${1:-/www/wwwroot/learn-space}"
cd "$ROOT"
need=(
  backend/src/main/java/com/itech/learnspace/service/LearningInsightsService.java
  backend/src/main/java/com/itech/learnspace/controller/LearningInsightsController.java
  frontend/src/views/teacher/LearningInsights.vue
  frontend/src/api/index.js
  frontend/src/constants/teacherModules.js
)
for f in "${need[@]}"; do
  [[ -f "$f" ]] || { echo "缺少 $f"; exit 1; }
done
echo "重建 backend + frontend…"
docker compose build backend frontend
docker compose up -d --force-recreate backend frontend
echo "完成。教师端 → 评价中心 → 学情看板："
echo "  班级层面看完成率；学生层面点选学生看个人数据。"
