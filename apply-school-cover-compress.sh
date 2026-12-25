#!/usr/bin/env bash
# 压缩校本课程封面。只重建前端。
set -euo pipefail
ROOT="${1:-/www/wwwroot/learn-space}"
cd "$ROOT"

cover_dir="frontend/public/course-covers"
need=(
  kechuang-up.png
  kechuang-down.png
  wawa-tech-up.png
  wawa-tech-down.png
  ai-enlighten-up.png
  ai-enlighten-down.png
  pbl-project-learning.png
  interdisciplinary-learning.png
  school-innovation-down.png
)

for name in "${need[@]}"; do
  file="$cover_dir/$name"
  if [[ ! -f "$file" ]]; then
    echo "缺少校本封面 $name，已停止。请先把压缩包解压覆盖到 $ROOT"
    exit 1
  fi
  size=$(wc -c < "$file" | tr -d ' ')
  if [[ "$size" -gt 45000 ]]; then
    echo "校本封面 $name 还是旧的大图，已停止。请确认压缩包已覆盖"
    exit 1
  fi
done

if ! grep -q '20261225a' frontend/src/utils/courseCover.js; then
  echo "课程页还没有换上新封面地址，已停止"
  exit 1
fi
if ! grep -q 'courseCoverSrc' frontend/src/views/student/CourseMap.vue; then
  echo "学生课程页还没有改到新封面，已停止"
  exit 1
fi
if ! grep -q 'courseCoverSrc' frontend/src/views/teacher/TeacherCourseMap.vue; then
  echo "教师课程页还没有改到新封面，已停止"
  exit 1
fi

echo "开始重建前端（不改后端、不改数据库）…"
docker compose build frontend
docker compose up -d --force-recreate frontend
echo "SCHOOL_COVER_COMPRESS_OK"
echo "完成。请用 Cmd+Shift+R 强制刷新课程内容页。"
