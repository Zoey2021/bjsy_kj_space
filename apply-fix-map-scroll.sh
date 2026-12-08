#!/usr/bin/env bash
# 修复学生端课程地图 / 年级目录无法下拉滚动
set -euo pipefail
ROOT="${1:-/www/wwwroot/learn-space}"
cd "$ROOT"
need=(
  frontend/src/layouts/StudentLayout.vue
  frontend/src/views/student/CourseMap.vue
  frontend/src/views/student/TextbookOutline.vue
)
for f in "${need[@]}"; do
  [[ -f "$f" ]] || { echo "缺少 $f"; exit 1; }
done
echo "重建 frontend…"
docker compose build frontend
docker compose up -d --force-recreate frontend
echo "完成。请学生强制刷新后："
echo "  课程内容首页、年级「目录导航」（如六年级上册）均应可下拉看到后续单元。"
