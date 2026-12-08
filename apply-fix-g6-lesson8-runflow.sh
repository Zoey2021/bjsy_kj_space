#!/usr/bin/env bash
# 六年级上册第8课探究二：左右分屏 + 第2张流程图走线修正
set -euo pipefail
ROOT="${1:-/www/wwwroot/learn-space}"
cd "$ROOT"
need=(
  frontend/public/lessons/g6-up-lesson8/index.html
  frontend/public/lessons/g6-up-lesson8/process.html
  frontend/src/views/student/LessonDetail.vue
)
for f in "${need[@]}"; do
  [[ -f "$f" ]] || { echo "缺少 $f"; exit 1; }
done
echo "重建 frontend…"
docker compose build frontend
docker compose up -d --force-recreate frontend
echo "完成。强制刷新后看探究二第2张：连线不应再穿过节点。"
