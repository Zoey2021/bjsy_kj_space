#!/usr/bin/env bash
# 在服务器 /www/wwwroot/learn-space 执行：
# 1) 上传并解压 lesson-flow-20261203.zip 覆盖本目录
# 2) bash apply-lesson-flow.sh
set -euo pipefail
ROOT="${1:-/www/wwwroot/learn-space}"
cd "$ROOT"

need=(
  frontend/src/views/teacher/ActivityEditorHub.vue
  frontend/src/views/teacher/ScaffoldWorkbench.vue
  backend/src/main/java/com/itech/learnspace/service/TeacherCourseService.java
)
for f in "${need[@]}"; do
  if [[ ! -f "$f" ]]; then
    echo "缺少 $f，请先解压 lesson-flow-20261203.zip"
    exit 1
  fi
done
if ! grep -q '学习评价初稿' frontend/src/views/teacher/ActivityEditorHub.vue; then
  echo "课时配置页还不是新版，请确认解压覆盖成功"
  exit 1
fi
if ! grep -q 'buildDraftQuiz' backend/src/main/java/com/itech/learnspace/service/TeacherCourseService.java; then
  echo "后端还没有小测初稿，请确认解压覆盖成功"
  exit 1
fi

echo "重建 frontend + backend…"
docker compose build --no-cache frontend backend
docker compose up -d frontend backend

echo "完成。"
echo "校验通过标记：LESSON_FLOW_OK"
echo "教师：备课中心 → 课时配置 → 上传 HTML → 核对小测和评价 → 确认发布 → 分层脚手架 → 学生端预览"
