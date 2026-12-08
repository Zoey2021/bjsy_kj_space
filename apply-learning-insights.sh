#!/usr/bin/env bash
# 部署「评价中心 · 学情看板」P0
# 在服务器 /www/wwwroot/learn-space：
#   unzip -o learning-insights.zip && bash apply-learning-insights.sh
set -euo pipefail
ROOT="${1:-/www/wwwroot/learn-space}"
cd "$ROOT"

need=(
  backend/src/main/java/com/itech/learnspace/service/LearningInsightsService.java
  backend/src/main/java/com/itech/learnspace/controller/LearningInsightsController.java
  frontend/src/views/teacher/LearningInsights.vue
  frontend/src/constants/teacherModules.js
  frontend/src/layouts/TeacherLayout.vue
  frontend/src/router/index.js
  frontend/src/api/index.js
  frontend/src/api/request.js
)
for f in "${need[@]}"; do
  if [[ ! -f "$f" ]]; then
    echo "缺少 $f"
    exit 1
  fi
done

echo "重建 frontend + backend（学情看板）…"
docker compose build frontend backend
docker compose up -d --force-recreate backend frontend

echo "等待 backend…"
sleep 40
docker compose logs --tail=60 backend | grep -E 'LearningInsights|Started LearnSpace|ERROR' || true

echo ""
echo "完成。验收路径："
echo "  1) 教师登录 → 评价中心 → 学情看板（/teacher/learning-insights）"
echo "  2) 选班 + 选课：第6课 / 第7课 / 第一单元小测 → 查看 KPI、薄弱点、学生表"
echo "  3) 点「导出本班学情」；第7课可导出含 .py 的 zip"
echo "  4) 一级导航「班级学情」仍为课堂运营（催交/乐园授权），文案已区分"
